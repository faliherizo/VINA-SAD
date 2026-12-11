package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Critères 11.1 et 11.3 (US-619, ADR-0222, Liquibase 266) : l'extraction pseudonymisée SAD élargie aux plans,
 * évaluations, notes, orientations, mandats et heures autorisées, éprouvée sur PostgreSQL réel.
 *
 * <ul>
 *   <li><strong>pseudonymisation</strong> : aucune vue ne laisse sortir un identifiant brut du dossier, ni le nom, le NAM
 *       ou un texte libre; l'usager y porte le même pseudonyme salé que dans {@code analytique.demandes}, et les clés
 *       des objets se recoupent d'une vue à l'autre sous la même fonction;</li>
 *   <li><strong>cloisonnement</strong> : l'application ne lit que l'établissement de la session, un compte de lecture que
 *       le sien, quel que soit le réglage de session; aucune table source ne lui est ouverte.</li>
 * </ul>
 */
@DisplayName("Extraction pseudonymisée SAD élargie sur PostgreSQL (critères 11.1 et 11.3; Liquibase 266)")
class ExtractionPseudonymiseeSadSurPostgresTest extends SurPostgresReel {

    private static final List<String> VUES_SAD = List.of("plans", "evaluations", "notes", "orientations", "mandats",
            "heures_autorisees");

    /** Unités de l'organisation montrées en clair, comme dans occurrences et services_rendus : aucune personne. */
    private static final Set<String> EQUIPES = Set.of("equipe", "equipe_emettrice", "equipe_destinataire");

    private static final Set<String> TEXTES_LIBRES = Set.of("titre", "problematique", "objectif", "moyens", "resume",
            "texte", "motif", "motif_rectification", "motif_fin", "motif_reponse", "motif_cessation", "besoins",
            "reference_decision", "numero_evaluation", "sommaire_oemc", "auteur", "nom", "usager_id", "identifiant",
            "accepte_par", "termine_par", "proposee_par", "repondue_par", "inscrite_par", "importee_par");

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource source;
    @Autowired private LecteurAnalytique lecteur;
    @Autowired private RegistreDesComptesDeLecture registre;
    @Autowired private GenerateurDeMotsDePasse generateur;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @Test
    @DisplayName("les six vues SAD entrent au catalogue par le seul schéma, chaque colonne documentée")
    void catalogue() {
        CatalogueAnalytique catalogue = lecteur.catalogue();
        assertThat(catalogue.vues()).extracting(vue -> vue.nom()).containsAll(VUES_SAD);
        VUES_SAD.forEach(nom -> assertThat(catalogue.exigerVue(nom).colonnes()).as(nom).isNotEmpty()
                .allSatisfy(colonne -> assertThat(colonne.description()).isNotBlank()));
    }

    @Test
    @DisplayName("l'application lit le dossier de son établissement seul, sans identifiant brut, nom, NAM ni texte libre")
    void pseudonymiseeEtCloisonneePourLApplication() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        DossierSadDEssai.Dossier dossier = DossierSadDEssai.peupler(jdbc, ici, UUID.randomUUID());
        DossierSadDEssai.Dossier autre = DossierSadDEssai.peupler(jdbc, ailleurs, UUID.randomUUID());
        String pseudonyme = lire(ici, "demandes").getFirst().get("usager");

        for (String vue : VUES_SAD) {
            List<Map<String, String>> lignes = lire(ici, vue);
            assertThat(lignes).as(vue).isNotEmpty().allSatisfy(ligne -> {
                assertThat(ligne.get("etablissement")).isEqualTo(ici.code());
                assertThat(ligne.get("usager")).as("même pseudonyme que analytique.demandes").isEqualTo(pseudonyme);
                assertThat(String.join("|", ligne.values())).as(vue)
                        .doesNotContain(texte(dossier.identifiantsBruts())).doesNotContain(texte(autre.identifiantsBruts()))
                        .doesNotContainIgnoringCase(DossierSadDEssai.MARQUES_IDENTIFIANTES.get(0))
                        .doesNotContainIgnoringCase(DossierSadDEssai.MARQUES_IDENTIFIANTES.get(1))
                        .doesNotContain(DossierSadDEssai.MARQUES_IDENTIFIANTES.get(2))
                        .doesNotContainIgnoringCase(DossierSadDEssai.MARQUES_IDENTIFIANTES.get(3));
            });
        }
        assertThat(lire(ailleurs, "plans")).extracting(ligne -> ligne.get("etablissement")).containsOnly(ailleurs.code());
    }

    @Test
    @DisplayName("chaque vue rend ses champs structurés; les clés pseudonymisées se recoupent d'une vue à l'autre")
    void contenuEtRecoupements() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DossierSadDEssai.peupler(jdbc, ici, UUID.randomUUID());

        List<Map<String, String>> plans = lire(ici, "plans");
        assertThat(plans).hasSize(2).extracting(ligne -> ligne.get("plan")).containsOnly(plans.getFirst().get("plan"));
        Map<String, String> derniere = plans.stream().filter(ligne -> "vrai".equals(ligne.get("derniere_version")))
                .findFirst().orElseThrow();
        assertThat(derniere).containsEntry("version", "2").containsEntry("objectifs", "3")
                .containsEntry("objectifs_actifs", "1").containsEntry("objectifs_atteints", "1")
                .containsEntry("objectifs_cesses", "1").containsEntry("responsabilites_partenaires", "1")
                .containsEntry("type_de_plan", "Plan d'intervention interdisciplinaire");

        List<Map<String, String>> evaluations = lire(ici, "evaluations");
        assertThat(evaluations).hasSize(2).filteredOn(ligne -> "vrai".equals(ligne.get("derniere_evaluation")))
                .singleElement().satisfies(ligne -> assertThat(ligne).containsEntry("profil_iso_smaf", "9")
                        .containsEntry("evaluee_le", "2026-09-01").containsEntry("type_evaluation", "Réévaluation"));

        List<Map<String, String>> notes = lire(ici, "notes");
        assertThat(notes).hasSize(2);
        assertThat(notes).filteredOn(ligne -> "vrai".equals(ligne.get("rectifiee"))).singleElement()
                .satisfies(ligne -> assertThat(ligne).containsEntry("rectification", "faux")
                        .containsEntry("addenda", "1").containsEntry("heures_avant_consignation", "1.5")
                        .containsEntry("type_de_note", "Suivi à domicile").containsEntry("service", "Aide à domicile"));
        assertThat(notes).filteredOn(ligne -> "vrai".equals(ligne.get("rectification"))).hasSize(1);

        Map<String, String> orientation = lire(ici, "orientations").getFirst();
        Map<String, String> mandat = lire(ici, "mandats").getFirst();
        assertThat(orientation).containsEntry("statut", "ACCEPTEE").containsEntry("destinataire_type", "PARTENAIRE")
                .containsEntry("heures_avant_reponse", "6.0").containsEntry("nombre_de_commentaires", "1");
        assertThat(mandat).containsEntry("orientation", orientation.get("orientation"))
                .containsEntry("partenaire", orientation.get("partenaire"))
                .containsEntry("demande", orientation.get("demande")).containsEntry("en_cours", "faux")
                .containsEntry("jours_de_mandat", "30.0")
                .containsEntry("type_de_partenaire", "Entreprise d'économie sociale");
        assertThat(derniere.get("demande")).isEqualTo(orientation.get("demande")).hasSize(64);

        List<Map<String, String>> heures = lire(ici, "heures_autorisees");
        Map<String, String> remplacee = heures.stream().filter(ligne -> "vrai".equals(ligne.get("remplacee")))
                .findFirst().orElseThrow();
        assertThat(remplacee).containsEntry("periodicite", "MOIS").containsEntry("heures_par_semaine", "12.00")
                .containsEntry("en_vigueur", "faux");
        assertThat(heures).filteredOn(ligne -> "faux".equals(ligne.get("remplacee"))).singleElement()
                .satisfies(ligne -> assertThat(ligne).containsEntry("remplace", remplacee.get("autorisation"))
                        .containsEntry("heures_par_semaine", "10.00").containsEntry("en_vigueur", "vrai"));
    }

    @Test
    @DisplayName("un compte de lecture ne lit que son établissement, sous les mêmes pseudonymes, et aucune table source")
    void compteDeLecture() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        DossierSadDEssai.peupler(jdbc, ici, UUID.randomUUID());
        DossierSadDEssai.peupler(jdbc, ailleurs, UUID.randomUUID());
        String pseudonyme = lire(ici, "plans").getFirst().get("usager");
        MotDePasseDeLecture motDePasse = generateur.generer();
        CompteDeLecture compte = ouvrir(ici, motDePasse);

        try (Connection bi = DriverManager.getConnection(adresse(), compte.nom().valeur(), motDePasse.valeur());
             Statement lecture = bi.createStatement()) {
            lecture.execute("set telesoin.etablissement = '" + ailleurs.code() + "'");
            for (String vue : VUES_SAD) {
                assertThat(colonne(lecture, "select distinct etablissement || '|' || usager from analytique." + vue))
                        .as(vue).containsExactly(ici.code() + "|" + pseudonyme);
            }
            for (String table : List.of("plan_intervention", "plan_intervention_element", "evaluation_rsipa",
                    "note_intervention", "note_intervention_addenda", "demande_orientation", "mandat_partenaire",
                    "partenaire_version", "heures_autorisees")) {
                assertThatThrownBy(() -> lecture.executeQuery("select * from public." + table)).as(table)
                        .isInstanceOf(SQLException.class)
                        .satisfies(echec -> assertThat(((SQLException) echec).getSQLState()).isEqualTo("42501"));
            }
        }
    }

    @Test
    @DisplayName("chaque vue SAD est une barrière filtrée par etablissement_lu(), sans colonne de texte libre ni UUID brut")
    void architectureDesVues() {
        for (String vue : VUES_SAD) {
            assertThat(jdbc.queryForObject("select coalesce(array_to_string(reloptions, ','), '') from pg_class "
                    + "where oid = ('analytique.' || ?)::regclass", String.class, vue)).as(vue)
                    .contains("security_barrier=true");
            assertThat(jdbc.queryForObject("select pg_get_viewdef(('analytique.' || ?)::regclass)", String.class, vue))
                    .as(vue).contains("etablissement_lu()");
            assertThat(jdbc.queryForObject("select has_table_privilege('telesoin_analytique', ('analytique.' || ?)"
                    + "::regclass, 'SELECT') and has_table_privilege('telesoin_application', ('analytique.' || ?)"
                    + "::regclass, 'SELECT')", Boolean.class, vue, vue)).as(vue).isTrue();
            jdbc.queryForList("select column_name || ':' || data_type from information_schema.columns "
                    + "where table_schema = 'analytique' and table_name = ?", String.class, vue).forEach(colonne -> {
                        String nom = colonne.substring(0, colonne.indexOf(':'));
                        assertThat(TEXTES_LIBRES).as(vue + "." + colonne).doesNotContain(nom);
                        assertThat(colonne.endsWith(":uuid") && !EQUIPES.contains(nom)).as(vue + "." + colonne).isFalse();
                    });
        }
    }

    private List<Map<String, String>> lire(IdentifiantEtablissement etablissement, String vue) {
        ResultatAnalytique resultat = lecteur.lire(etablissement, lecteur.catalogue().toutes(vue),
                PageDeLecture.premieres(100));
        List<Map<String, String>> lignes = new ArrayList<>();
        for (List<Cellule> cellules : resultat.lignes()) {
            Map<String, String> ligne = new LinkedHashMap<>();
            for (int rang = 0; rang < cellules.size(); rang++) {
                ligne.put(resultat.entetes().get(rang), cellules.get(rang).enTexte());
            }
            lignes.add(ligne);
        }
        return lignes;
    }

    private static String[] texte(List<UUID> identifiants) {
        return identifiants.stream().map(UUID::toString).toArray(String[]::new);
    }

    private CompteDeLecture ouvrir(IdentifiantEtablissement ici, MotDePasseDeLecture motDePasse) {
        CompteDeLecture compte = CompteDeLecture.accorde(NomDeCompteDeLecture.pour(ici, UUID.randomUUID().toString()
                .substring(0, 8)), ici, "exploitation.essai", Instant.parse("2026-12-10T14:00:00Z"));
        cloisonnement.contourner(MotifDeContournement.EXPLOITATION, () -> {
            registre.ouvrir(compte, motDePasse);
            return null;
        });
        return compte;
    }

    private String adresse() throws SQLException {
        try (Connection application = source.getConnection()) {
            return application.getMetaData().getURL();
        }
    }

    private static List<String> colonne(Statement lecture, String requete) throws SQLException {
        List<String> lus = new ArrayList<>();
        try (ResultSet lignes = lecture.executeQuery(requete)) {
            while (lignes.next()) {
                lus.add(lignes.getString(1));
            }
        }
        return lus;
    }
}
