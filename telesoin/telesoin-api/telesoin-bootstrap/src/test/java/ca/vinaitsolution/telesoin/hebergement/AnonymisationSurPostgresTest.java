package ca.vinaitsolution.telesoin.hebergement;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import liquibase.Scope;
import liquibase.command.CommandScope;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * Anonymisation d'une copie de la base (Devis 16.12, US-475) : le script livré ({@code outils/anonymisation}), sa
 * liste de champs, sur une base PostgreSQL migrée et peuplée de la cohorte de démonstration. Chaque valeur
 * identifiante d'origine est ensuite cherchée dans <strong>toutes</strong> les colonnes textuelles de la base.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Anonymisation outillée d'une copie de la base (Devis 16.12, US-475)")
class AnonymisationSurPostgresTest {

    private static final String SCRIPTS = "/tmp/anonymisation";

    private PostgreSQLContainer<?> base;
    private final Set<String> identifiants = new LinkedHashSet<>();
    private final List<LocalDate> naissances = new ArrayList<>();
    private final Map<String, String> comptesDOrigine = new java.util.HashMap<>();
    private final List<String[]> textesLibres = new ArrayList<>();
    private long textesLibresDOrigine;

    @BeforeAll
    @SuppressWarnings("resource") // arrêté en fin de classe
    void preparer() throws Exception {
        base = new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("copie").withUsername("telesoin")
                .withPassword("telesoin");
        base.start();
        preparerLeServeur(base);
        Scope.child(Map.of(Scope.Attr.resourceAccessor.name(), new ClassLoaderResourceAccessor()), () ->
                new CommandScope("update").addArgumentValue("url", base.getJdbcUrl())
                        .addArgumentValue("username", proprietaire()).addArgumentValue("password", motDePasse())
                        .addArgumentValue("changelogFile", "db/changelog/db.changelog-master.yaml")
                        .addArgumentValue("contexts", "demo").execute());
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet usagers = instruction.executeQuery(
                     "select nam, nom, prenom, telephone, courriel, date_naissance from usager")) {
            while (usagers.next()) {
                for (int colonne = 1; colonne <= 5; colonne++) {
                    String valeur = usagers.getString(colonne);
                    if (valeur != null && valeur.length() >= 4) {
                        identifiants.add(valeur);
                    }
                }
                naissances.add(usagers.getDate(6).toLocalDate());
            }
        }
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet comptes = instruction.executeQuery("select identifiant, identifiant_metier from compte_utilisateur")) {
            while (comptes.next()) {
                comptesDOrigine.put(comptes.getString(1), comptes.getString(2));
                identifiants.add(comptes.getString(1));
            }
        }
        inscrireAuRegistreDUnPlan();
        lireLesTextesLibres();
        base.copyFileToContainer(MountableFile.forHostPath("../../outils/anonymisation"), SCRIPTS);
    }

    /**
     * Une inscription close d'un registre de plan (ADR-0142), absente de la cohorte de démonstration : ses paraphes
     * (initiales, close_par) tiennent en huit lettres, et le motif « * *_par » ne doit pas leur imposer un pseudonyme
     * de compte trop long pour la colonne.
     */
    private void inscrireAuRegistreDUnPlan() throws SQLException {
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement()) {
            instruction.execute("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, "
                    + "titre) select gen_random_uuid(), u.etablissement, u.identifiant, (select id from "
                    + "valeur_referentiel limit 1), 'Plan du registre' from usager u order by u.identifiant limit 1");
            instruction.execute("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, "
                    + "numero, en_vigueur_le, auteur, enregistree_a) select gen_random_uuid(), p.identifiant, "
                    + "p.etablissement, p.usager_id, 1, current_date, 'auteur-du-registre', now() "
                    + "from plan_intervention p where p.titre = 'Plan du registre'");
            instruction.execute("insert into plan_intervention_inscription (version_id, etablissement, usager_id, rang, "
                    + "inscription_cle, section, numero, inscrite_le, initiales, valeurs, close_le, close_par) "
                    + "select v.identifiant, v.etablissement, v.usager_id, 1, gen_random_uuid(), 'constats', 1, "
                    + "current_date, 'MTLQ', '{}', current_date, 'MTLQ' from plan_intervention_version v "
                    + "where v.auteur = 'auteur-du-registre'");
        }
        identifiants.add("MTLQ");
    }

    /** US-627 : la liste livrée des textes libres, et combien de textes saisis la cohorte y porte avant. */
    private void lireLesTextesLibres() throws Exception {
        for (String ligne : java.nio.file.Files.readAllLines(java.nio.file.Path.of(
                "../../outils/anonymisation/textes-libres.conf"))) {
            String utile = ligne.strip();
            if (!utile.isEmpty() && !utile.startsWith("#")) {
                textesLibres.add(utile.split("\\s+"));
            }
        }
        textesLibresDOrigine = textesSaisis();
    }

    /** Les valeurs non vides des textes libres de la liste qui ne sont pas encore anonymisées. */
    private long textesSaisis() throws SQLException {
        long saisis = 0;
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement()) {
            for (String[] colonne : textesLibres) {
                try (ResultSet compte = instruction.executeQuery("select count(*) from \"" + colonne[0] + "\" where \""
                        + colonne[1] + "\" <> '' and \"" + colonne[1] + "\" <> 'Texte anonymisé'")) {
                    compte.next();
                    saisis += compte.getLong(1);
                }
            }
        }
        return saisis;
    }

    @AfterAll
    void arreter() {
        if (base != null) {
            base.stop();
        }
    }

    /** Le propriétaire du schéma, sous lequel migrations et anonymisation se jouent : ici, le super-utilisateur. */
    protected String proprietaire() {
        return "telesoin";
    }

    protected String motDePasse() {
        return "telesoin";
    }

    /** Ce qui précède les migrations sur le serveur démarré, sous son super-utilisateur : rien ici. */
    protected void preparerLeServeur(PostgreSQLContainer<?> serveur) throws SQLException {
        // Le super-utilisateur du conteneur est lui-même le propriétaire.
    }

    protected PostgreSQLContainer<?> base() {
        return base;
    }

    private Connection connexion() throws SQLException {
        return DriverManager.getConnection(base.getJdbcUrl(), proprietaire(), motDePasse());
    }

    private ExecResult anonymiser(String baseNommee) throws Exception {
        return base.execInContainer("sh", "-c", "PGUSER=" + proprietaire() + " PGDATABASE=copie TELESOIN_ANONYMISATION_BASE="
                + baseNommee + " sh " + SCRIPTS + "/anonymiser.sh");
    }

    @Test
    @Order(1)
    @DisplayName("une base qui n'est pas celle nommée n'est pas touchée")
    void baseNommee() throws Exception {
        ExecResult refus = anonymiser("production");

        assertThat(refus.getExitCode()).isNotZero();
        assertThat(refus.getStdout() + refus.getStderr()).contains("ne nomme pas la base");
        assertThat(restantes()).as("rien n'a changé").isNotEmpty();
    }

    @Test
    @Order(2)
    @DisplayName("après l'anonymisation, aucune valeur identifiante d'origine ne subsiste dans aucune colonne de la base")
    void aucuneValeurNeSubsiste() throws Exception {
        assertThat(identifiants).as("cohorte de démonstration chargée").hasSizeGreaterThan(10);

        ExecResult resultat = anonymiser("copie");

        assertThat(resultat.getExitCode()).as(resultat.getStderr()).isZero();
        assertThat(restantes()).isEmpty();
    }

    @Test
    @Order(3)
    @DisplayName("les NAM fictifs sont valides et uniques; les naissances ne gardent que l'année")
    void donneesExploitables() throws Exception {
        List<String> nams = new ArrayList<>();
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet usagers = instruction.executeQuery("select nam, date_naissance from usager")) {
            while (usagers.next()) {
                nams.add(usagers.getString(1));
                LocalDate naissance = usagers.getDate(2).toLocalDate();
                assertThat(naissance.getDayOfYear()).isOne();
            }
        }
        assertThat(nams).hasSize(naissances.size()).doesNotHaveDuplicates()
                .allMatch(NumeroAssuranceMaladie::estValide);
    }

    @Test
    @Order(3)
    @DisplayName("les identifiants de connexion sont des pseudonymes stables, cohérents entre colonnes et tables, et "
            + "les clés étrangères tiennent (ADR-0135)")
    void identifiantsDeConnexionPseudonymises() throws Exception {
        assertThat(comptesDOrigine).as("comptes de démonstration chargés").hasSizeGreaterThan(5);
        Map<String, String> apres = new java.util.HashMap<>();
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet comptes = instruction.executeQuery("select identifiant, identifiant_metier from compte_utilisateur")) {
            while (comptes.next()) {
                apres.put(comptes.getString(1), comptes.getString(2));
            }
        }
        assertThat(apres).hasSameSizeAs(comptesDOrigine);
        assertThat(apres.keySet()).allMatch(identifiant -> identifiant.matches("compte-[0-9a-f]{16}"))
                .doesNotContainAnyElementsOf(comptesDOrigine.keySet());
        long personnel = comptesDOrigine.entrySet().stream().filter(compte -> compte.getKey().equals(compte.getValue()))
                .count();
        assertThat(apres.entrySet().stream().filter(compte -> compte.getKey().equals(compte.getValue())).count())
                .as("même identifiant de connexion et identité métier : même pseudonyme").isEqualTo(personnel);
        assertThat(apres.values()).as("l'identité métier d'un usager titulaire (UUID de sa fiche) reste intacte")
                .containsAll(comptesDOrigine.values().stream().filter(valeur -> valeur.matches("[0-9a-f-]{36}"))
                        .toList());
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet orphelins = instruction.executeQuery("select count(*) from compte_role r where not exists "
                     + "(select 1 from compte_utilisateur c where c.identifiant = r.compte)")) {
            orphelins.next();
            assertThat(orphelins.getLong(1)).as("rôles toujours rattachés à leur compte").isZero();
        }
    }

    @Test
    @Order(3)
    @DisplayName("US-627 — paramétrage de base : chaque texte libre de la liste livrée est anonymisé, aucun ne subsiste")
    void textesLibresAnonymises() throws Exception {
        assertThat(textesLibres).as("liste livrée non vide (paramétrage de base)").hasSizeGreaterThan(50);
        assertThat(textesLibresDOrigine).as("textes saisis par la cohorte de démonstration").isPositive();

        assertThat(textesSaisis()).as("textes libres d'origine restants").isZero();
    }

    @Test
    @Order(3)
    @DisplayName("les paraphes d'un registre de plan deviennent trois lettres stables, à la taille de leur colonne")
    void paraphesDuRegistre() throws Exception {
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet paraphes = instruction.executeQuery(
                     "select initiales, close_par from plan_intervention_inscription where section = 'constats'")) {
            assertThat(paraphes.next()).as("inscription du registre préparée").isTrue();
            assertThat(paraphes.getString(1)).matches("[A-P]{3}").isEqualTo(paraphes.getString(2));
        }
    }

    @Test
    @Order(4)
    @DisplayName("une colonne de la liste absente de la base fait tout échouer, sans rien écrire")
    void colonneAbsente() throws Exception {
        base.execInContainer("sh", "-c", "cp " + SCRIPTS + "/champs-identifiants.conf /tmp/faux.conf && "
                + "echo 'usager colonne_inexistante texte' >> /tmp/faux.conf");
        String avant = premierNom();

        ExecResult resultat = base.execInContainer("sh", "-c", "PGUSER=" + proprietaire() + " PGDATABASE=copie "
                + "TELESOIN_ANONYMISATION_BASE=copie sh " + SCRIPTS + "/anonymiser.sh /tmp/faux.conf");

        assertThat(resultat.getExitCode()).isNotZero();
        assertThat(resultat.getStderr()).contains("absente de la base");
        assertThat(premierNom()).isEqualTo(avant);
    }

    private String premierNom() throws SQLException {
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement();
             ResultSet nom = instruction.executeQuery("select nom from usager order by identifiant limit 1")) {
            nom.next();
            return nom.getString(1);
        }
    }

    /** Chaque valeur d'origine encore présente, avec la colonne où elle l'est. */
    private List<String> restantes() throws SQLException {
        List<String> trouvees = new ArrayList<>();
        try (Connection connexion = connexion(); Statement instruction = connexion.createStatement()) {
            List<String[]> colonnes = new ArrayList<>();
            try (ResultSet liste = instruction.executeQuery("select table_schema, table_name, column_name "
                    + "from information_schema.columns where table_schema in ('public') and data_type in "
                    + "('character varying', 'text', 'json', 'jsonb', 'character') and table_name not like 'databasechangelog%'")) {
                while (liste.next()) {
                    colonnes.add(new String[] {liste.getString(1), liste.getString(2), liste.getString(3)});
                }
            }
            for (String[] colonne : colonnes) {
                try (ResultSet valeurs = instruction.executeQuery("select \"" + colonne[2] + "\"::text from \""
                        + colonne[0] + "\".\"" + colonne[1] + "\" where \"" + colonne[2] + "\" is not null")) {
                    while (valeurs.next()) {
                        String contenu = valeurs.getString(1);
                        for (String identifiant : identifiants) {
                            if (Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(identifiant) + "(?![\\p{L}\\p{N}])")
                                    .matcher(contenu).find()) {
                                trouvees.add(colonne[1] + "." + colonne[2] + " : " + identifiant);
                            }
                        }
                    }
                }
            }
        }
        return trouvees.stream().distinct().toList();
    }
}
