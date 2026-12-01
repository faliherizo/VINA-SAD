package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.changelog.ChangeSet;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Addenda 1 Q18 et Q25 sur la vraie base (Liquibase 212, ADR-0173) : la matrice des signatures — règles déclinées par
 * type de plan, étapes ordonnées par groupe — relue telle qu'écrite; circuits figés sur les documents signés; deux
 * décisions concurrentes au même ordre refusées par la clé; règles et dossiers d'avant la matrice repris en circuits
 * équivalents; ajout seul et cloisonnement des nouvelles tables.
 */
@DisplayName("Circuit de signatures par groupes ordonnés sur PostgreSQL (addenda 1 Q18, Q25)")
class CircuitDeSignatureSurPostgresTest extends SurPostgresReel {

    private static final String CHANGELOG = "db/changelog/db.changelog-master.yaml";
    private static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    private static final Instant LE = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private static final LocalDate JOUR = LocalDate.of(2026, 12, 1);
    private static final String SOINS = "6b0d2f4c-0e1a-4b2c-9d3e-4f5a6b7c8d9e";
    private static final Intervenant AUTRICE = new Intervenant("inf.pg", "Julie PG",
            List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.empty());
    private static final Intervenant ROY = new Intervenant("sup.roy", "Marc Roy",
            List.of(new Intervenant.Role("SUPERVISION", "Supervision")), Optional.empty());
    private static final Intervenant LEBLANC = new Intervenant("sup.leblanc", "Anne Leblanc",
            List.of(new Intervenant.Role("SUPERVISION", "Supervision")), Optional.empty());
    private static final Intervenant COTE = new Intervenant("chef.cote", "Ève Côté", List.of(), Optional.empty(),
            List.of(new Intervenant.Equipe(SOINS, "Soins à domicile")));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotDossiersDeSignature dossiers;
    @Autowired private DepotReglesDeSignature regles;

    @Value("${spring.datasource.url}") private String url;
    @Value("${spring.datasource.username}") private String utilisateur;
    @Value("${spring.datasource.password}") private String motDePasse;

    private static ExigencesDeSignature circuit() {
        return new ExigencesDeSignature(true, List.of(
                new EtapeDuCircuit(1, Etape.COSIGNATURE, GroupeDeSignataires.role("SUPERVISION"), 2),
                new EtapeDuCircuit(2, Etape.APPROBATION, GroupeDeSignataires.equipe(SOINS), 1)));
    }

    private DossierDeSignature signer(IdentifiantEtablissement ici, ExigencesDeSignature exigences) {
        DocumentSignable document = new DocumentSignable(new DocumentSignable.Reference(PLAN,
                UUID.randomUUID() + "-v1"), ici, new IdentifiantUsager(UUID.randomUUID()), "inf.pg", "PSI", "contenu",
                new Declinaison(SOINS), false);
        DossierDeSignature signe = DossierDeSignature.signer(UUID.randomUUID(), document,
                new DossierDeSignature.RegleAppliquee(1, exigences), AUTRICE, LE, UUID.randomUUID());
        dossiers.ouvrir(signe);
        return signe;
    }

    @Test
    @DisplayName("une règle déclinée se relit avec ses étapes, dans sa seule case; un même rang publié deux fois : refusé")
    void matrice() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Declinaison psi = new Declinaison(UUID.randomUUID().toString());
        ReglesDeSignature vierges = regles.regles(ici, PLAN, psi);
        RegleDeSignature premiere = vierges.publier(UUID.randomUUID(), JOUR, circuit(),
                new RegleDeSignature.Publication("admin.pg", LE, "Matrice PSI"), JOUR);
        regles.publier(premiere);

        assertThat(regles.regles(ici, PLAN, psi).versions()).containsExactly(premiere);
        assertThat(regles.regles(ici, PLAN).versions()).as("la règle générale reste vide").isEmpty();
        assertThat(regles.regles(ici, PLAN, new Declinaison(UUID.randomUUID().toString())).versions()).isEmpty();
        RegleDeSignature concurrente = vierges.publier(UUID.randomUUID(), JOUR, ExigencesDeSignature.AUCUNE,
                new RegleDeSignature.Publication("admin.b", LE, "Autre"), JOUR);
        assertThatThrownBy(() -> regles.publier(concurrente)).isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.infrastructure.signature.circuit.publication-concurrente"));
        RegleDeSignature generale = regles.regles(ici, PLAN).publier(UUID.randomUUID(), JOUR,
                ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("admin.pg", LE, "Générale"), JOUR);
        regles.publier(generale);
        assertThat(regles.regles(ici, PLAN).versions()).as("même rang, autre case : accepté").containsExactly(generale);
    }

    @Test
    @DisplayName("le circuit figé se relit; le dossier reste en file tant que toutes les étapes ne sont pas faites")
    void parcours() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, circuit());
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("contenu");
        dossiers.consigner(signe.cosigner(ROY, empreinte, LE.plusSeconds(60), UUID.randomUUID()));

        DossierDeSignature relu = dossiers.dossier(ici, signe.document().reference()).orElseThrow();
        assertThat(relu.regle()).isEqualTo(signe.regle());
        assertThat(relu.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
        assertThat(dossiers.enAttente(ici)).hasSize(1);

        DossierDeSignature cosigne = relu.cosigner(LEBLANC, empreinte, LE.plusSeconds(120), UUID.randomUUID());
        dossiers.consigner(cosigne);
        assertThat(dossiers.enAttente(ici)).as("l'approbation reste à donner").hasSize(1);
        dossiers.consigner(cosigne.approuver(COTE, empreinte, LE.plusSeconds(180), UUID.randomUUID()));

        DossierDeSignature complet = dossiers.dossier(ici, signe.document().reference()).orElseThrow();
        assertThat(complet.etat()).isEqualTo(EtatDeSignature.SIGNE);
        assertThat(complet.actes()).extracting(acte -> acte.signataire().identifiant())
                .containsExactly("inf.pg", "sup.roy", "sup.leblanc", "chef.cote");
        assertThat(jdbc.queryForList("select ordre from acte_de_signature where document_signe = ? order by ordre",
                Integer.class, signe.document().identifiant())).containsExactly(0, 1, 2, 3);
        assertThat(dossiers.enAttente(ici)).isEmpty();
    }

    @Test
    @DisplayName("deux cosignatures concurrentes au même ordre : la seconde est refusée par la clé")
    void concurrence() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, circuit());
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("contenu");
        dossiers.consigner(signe.cosigner(ROY, empreinte, LE, UUID.randomUUID()));
        assertThatThrownBy(() -> dossiers.consigner(signe.cosigner(LEBLANC, empreinte, LE, UUID.randomUUID())))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Test
    @DisplayName("les étapes sont en ajout seul, cloisonnées par établissement et commentées")
    void ajoutSeulEtCloisonnement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierDeSignature signe = signer(ici, circuit());
        assertThatThrownBy(() -> jdbc.update("update etape_de_document_signe set signatures_requises = 1 "
                + "where document_signe = ?", signe.document().identifiant())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from etape_de_document_signe where document_signe = ?",
                signe.document().identifiant())).hasMessageContaining("ajout seul");
        RegleDeSignature regle = regles.regles(ici, PLAN).publier(UUID.randomUUID(), JOUR, circuit(),
                new RegleDeSignature.Publication("admin.pg", LE, "m"), JOUR);
        regles.publier(regle);
        assertThatThrownBy(() -> jdbc.update("delete from etape_de_regle_de_signature where regle = ?",
                regle.identifiant())).hasMessageContaining("ajout seul");
        for (String table : List.of("etape_de_regle_de_signature", "etape_de_document_signe")) {
            assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = ?", Boolean.class,
                    table)).as("cloisonnée : " + table).isTrue();
            assertThat(jdbc.queryForObject("select obj_description(?::regclass, 'pg_class')", String.class, table))
                    .as("commentée : " + table).contains("ADR-0173");
            assertThat(jdbc.queryForObject("select count(*) from information_schema.columns c where c.table_name = ? "
                    + "and col_description(?::regclass, c.ordinal_position) is null", Integer.class, table, table))
                    .as("chaque colonne commentée : " + table).isZero();
        }
    }

    /**
     * La démonstration ne contient aucune règle ni aucun document signé : la reprise se prouve sur une base neuve du
     * même serveur, migrée jusqu'à la veille de 212, garnie de règles et de signatures à l'ancienne, puis migrée
     * jusqu'au bout.
     */
    @Test
    @DisplayName("les règles et les circuits d'avant la matrice sont repris en circuits équivalents, sans perte")
    void repriseDeLExistant() throws Exception {
        String nom = "migration_212_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.execute("create database " + nom);
        String urlNeuve = url.replaceFirst("/[^/?]+(\\?|$)", "/" + nom + "$1");
        try (Connection connexion = DriverManager.getConnection(urlNeuve, utilisateur, motDePasse)) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connexion));
            Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
            Contexts demo = new Contexts("demo");
            List<ChangeSet> aVenir = liquibase.listUnrunChangeSets(demo, new LabelExpression());
            int avant212 = (int) aVenir.stream().takeWhile(changeset -> !changeset.getId().startsWith("212-")).count();
            liquibase.update(avant212, demo, new LabelExpression());

            JdbcTemplate ancienne = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            UUID complete = UUID.randomUUID();
            UUID approbation = UUID.randomUUID();
            UUID simple = UUID.randomUUID();
            garnirALAncienne(ancienne, complete, approbation, simple);

            liquibase.update(demo);

            assertThat(etapes(ancienne, "etape_de_regle_de_signature", "regle", complete))
                    .containsExactly("1:COSIGNATURE:ROLE:SUPERVISION:1", "2:APPROBATION:ROLE:PILOTAGE:1");
            assertThat(etapes(ancienne, "etape_de_regle_de_signature", "regle", approbation))
                    .containsExactly("1:APPROBATION:ROLE:PILOTAGE:1");
            assertThat(etapes(ancienne, "etape_de_regle_de_signature", "regle", simple)).isEmpty();
            assertThat(etapes(ancienne, "etape_de_document_signe", "document_signe", complete))
                    .containsExactly("1:COSIGNATURE:ROLE:SUPERVISION:1", "2:APPROBATION:ROLE:PILOTAGE:1");
            assertThat(ancienne.queryForObject("select declinaison from regle_de_signature where identifiant = ?",
                    String.class, complete)).isEqualTo("*");
            assertThat(ancienne.queryForObject("select usager_id from etape_de_document_signe where document_signe = ? "
                    + "and rang = 1", UUID.class, complete)).isNotNull();
            assertThat(ancienne.queryForObject("select ordre from acte_de_signature where document_signe = ?",
                    Integer.class, complete)).as("l'acte d'avant garde un ordre vide").isNull();
        } finally {
            jdbc.execute("drop database if exists " + nom + " with (force)");
        }
    }

    /** Trois règles et un document signé, tels que 087 les écrivait : rôles en colonnes. */
    private static void garnirALAncienne(JdbcTemplate ancienne, UUID complete, UUID approbation, UUID simple) {
        String regle = "insert into regle_de_signature (identifiant, etablissement, type_document, version, "
                + "en_vigueur_le, signature_requise, role_cosignataire, role_approbateur, publiee_par, publiee_le, "
                + "motif) values (?, 'SQ-CN', ?, 1, current_date, ?, ?, ?, 'admin', now(), 'avant')";
        ancienne.update(regle, complete, "version-de-plan", true, "SUPERVISION", "PILOTAGE");
        ancienne.update(regle, approbation, "fiche-de-formulaire", true, null, "PILOTAGE");
        ancienne.update(regle, simple, "note-d-intervention", false, null, null);
        ancienne.update("insert into document_signe (identifiant, etablissement, usager_id, type_document, document, "
                + "auteur, titre, empreinte, regle_version, signature_requise, role_cosignataire, role_approbateur) "
                + "values (?, 'SQ-CN', ?, 'version-de-plan', 'plan-v1', 'inf.a', 'PTI', ?, 1, true, 'SUPERVISION', "
                + "'PILOTAGE')", complete, UUID.randomUUID(), "a".repeat(64));
        ancienne.update("insert into acte_de_signature (identifiant, document_signe, etablissement, usager_id, etape, "
                + "issue, signataire, nom, qualite, libelle_qualite, survenu_le) select ?, identifiant, etablissement, "
                + "usager_id, 'SIGNATURE', 'ACCORDEE', 'inf.a', 'A', 'INTERVENANT', 'Intervenant', now() "
                + "from document_signe where identifiant = ?", UUID.randomUUID(), complete);
    }

    private static List<String> etapes(JdbcTemplate base, String table, String cle, UUID proprietaire) {
        return base.queryForList("select rang, nature, groupe_nature, groupe, signatures_requises from " + table
                + " where " + cle + " = ? order by rang", proprietaire).stream()
                .map((Map<String, Object> ligne) -> ligne.get("rang") + ":" + ligne.get("nature") + ":"
                        + ligne.get("groupe_nature") + ":" + ligne.get("groupe") + ":" + ligne.get("signatures_requises"))
                .toList();
    }
}
