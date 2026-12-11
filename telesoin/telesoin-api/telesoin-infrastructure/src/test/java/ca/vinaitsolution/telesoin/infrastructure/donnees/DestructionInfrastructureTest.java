package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Plan;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S06, FONC-S07 — périmètre et ordre de l'effacement, et mise en page de l'attestation. Que
 * l'effacement atteigne réellement ces lignes, et elles seules, est prouvé sur PostgreSQL
 * (DestructionSurPostgresTest).
 */
@DisplayName("Destruction, périmètre et ordre (FONC-S06, FONC-S07)")
class DestructionInfrastructureTest {

    private static TableDuSchema table(String nom, String... colonnes) {
        return new TableDuSchema(nom, "Table " + nom, Arrays.stream(colonnes)
                .map(colonne -> new TableDuSchema.ColonneDuSchema(colonne, "character varying", true, "Colonne"))
                .toList());
    }

    private static final List<TableDuSchema> SCHEMA = List.of(
            table("etablissement", "code", "nom"),
            table("usager", "identifiant", "etablissement", "nam"),
            table("mesure", "id", "usager_id", "etablissement"),
            table("alerte", "id", "usager_id", "etablissement"),
            table("alerte_transition", "id", "alerte_id"),
            table("jeu_seuils", "id", "usager_id"),
            table("jeu_seuils_ligne", "jeu_seuils_id", "parametre"),
            table("compte_utilisateur", "identifiant", "identifiant_metier", "etablissement", "empreinte_mot_de_passe"),
            table("second_facteur", "compte", "secret"),
            table("compte_role", "compte", "role"),
            table("module_catalogue", "cle"),
            table("questionnaire_version", "id", "etablissement"),
            table("questionnaire_question", "id", "questionnaire_version_id"),
            table("journal_utilisation", "id", "etablissement", "usager_id"),
            table("appareil", "numero_de_serie", "etablissement", "usager_courant"),
            table("instruction_destruction", "identifiant", "etablissement", "usager"),
            table("databasechangelog", "id"));

    private static final List<Relation> RELATIONS = List.of(
            new Relation("second_facteur", "compte", "compte_utilisateur", "identifiant"),
            new Relation("questionnaire_question", "questionnaire_version_id", "questionnaire_version", "id"),
            new Relation("alerte_transition", "alerte_id", "alerte", "id"),
            new Relation("jeu_seuils_ligne", "jeu_seuils_id", "jeu_seuils", "id"));

    private static Map<String, String> filtres(Plan plan) {
        return plan.effacees().stream().collect(Collectors.toMap(TableAEffacer::nom, TableAEffacer::filtre));
    }

    private static Map<String, String> motifs(Plan plan) {
        return plan.conservees().stream().collect(Collectors.toMap(Conservation::table, Conservation::motif));
    }

    private static List<TableDuSchema> avec(TableDuSchema... ajouts) {
        List<TableDuSchema> schema = new ArrayList<>(SCHEMA);
        schema.addAll(List.of(ajouts));
        return schema;
    }

    @Nested
    @DisplayName("Au terme du contrat")
    class FinDeContrat {

        private final Plan plan = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.ETABLISSEMENT, SCHEMA, RELATIONS);

        @Test
        @DisplayName("tout ce que l'export emporte est effacé, secrets d'authentification compris")
        void toutLExport() {
            assertThat(filtres(plan)).containsOnlyKeys("usager", "mesure", "alerte", "alerte_transition", "jeu_seuils",
                    "jeu_seuils_ligne", "compte_utilisateur", "second_facteur", "compte_role", "questionnaire_version",
                    "questionnaire_question", "journal_utilisation", "appareil");
            assertThat(filtres(plan).get("usager")).isEqualTo("etablissement = :etablissement");
            assertThat(filtres(plan).get("second_facteur")).isEqualTo("\"compte\" in (select \"identifiant\" from "
                    + "\"compte_utilisateur\" where etablissement = :etablissement)");
        }

        @Test
        @DisplayName("des tables partagées avec le catalogue commun, seules les lignes propres à l'établissement")
        void lignesPropres() {
            assertThat(filtres(plan).get("questionnaire_version")).isEqualTo("\"etablissement\" = :etablissement")
                    .doesNotContain("is null");
            assertThat(filtres(plan).get("questionnaire_question")).contains("\"questionnaire_version\"");
        }

        @Test
        @DisplayName("le registre, les preuves de la destruction et le commun restent, chacun avec son motif")
        void conservees() {
            assertThat(motifs(plan)).containsOnlyKeys("etablissement", "instruction_destruction", "module_catalogue",
                    "databasechangelog");
            assertThat(motifs(plan).get("instruction_destruction")).contains("3 ans");
        }

        @Test
        @DisplayName("les tables techniques en majuscules de SQL Server restent, reconnues sans égard à la casse")
        void tablesTechniquesEnMajuscules() {
            List<TableDuSchema> surSqlServer = new java.util.ArrayList<>(SCHEMA.stream()
                    .filter(table -> !table.nom().equals("databasechangelog")).toList());
            surSqlServer.add(table("DATABASECHANGELOG", "id"));
            surSqlServer.add(table("SPRING_SESSION", "primary_id"));

            Plan surSqlServerPlan = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.ETABLISSEMENT,
                    surSqlServer, RELATIONS);

            assertThat(motifs(surSqlServerPlan)).containsKeys("DATABASECHANGELOG", "SPRING_SESSION");
            assertThat(filtres(surSqlServerPlan)).doesNotContainKeys("DATABASECHANGELOG", "SPRING_SESSION");
            assertThat(PerimetreDeLExport.exclue("SPRING_SESSION_ATTRIBUTES")).isTrue();
            assertThat(PerimetreDeLExport.exclue("usager")).isFalse();
        }

        @Test
        @DisplayName("une table que rien ne classe fait refuser la destruction, au lieu d'être laissée en silence")
        void nonClassee() {
            List<TableDuSchema> secretOrphelin = avec(table("code_de_secours", "compte", "empreinte"));

            assertThatThrownBy(() -> new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.ETABLISSEMENT,
                    secretOrphelin, RELATIONS)).isInstanceOf(IllegalStateException.class).hasMessageContaining("code_de_secours");
        }
    }

    @Nested
    @DisplayName("Sur instruction, pour un usager")
    class PourUnUsager {

        private final Plan plan = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.USAGER, SCHEMA, RELATIONS);

        @Test
        @DisplayName("son dossier, son compte et ce qui en dépend; toujours ancré sur l'établissement")
        void dossierEtCompte() {
            assertThat(filtres(plan)).containsOnlyKeys("usager", "mesure", "alerte", "alerte_transition", "jeu_seuils",
                    "jeu_seuils_ligne", "compte_utilisateur", "second_facteur", "compte_role");
            assertThat(filtres(plan).get("usager")).isEqualTo("\"identifiant\" = :usager and \"etablissement\" = :etablissement");
            assertThat(filtres(plan).get("mesure")).contains(":usager", ":etablissement");
            assertThat(filtres(plan).get("jeu_seuils")).contains("\"usager_id\" = :usager", "\"usager\"", ":etablissement");
            assertThat(filtres(plan).get("compte_utilisateur")).contains(":usagerTexte", ":etablissement");
            assertThat(filtres(plan).get("compte_role")).contains("\"compte_utilisateur\"");
        }

        @Test
        @DisplayName("le journal scellé, le parc et les preuves restent, avec leur motif")
        void conservees() {
            assertThat(motifs(plan)).containsOnlyKeys("journal_utilisation", "appareil", "instruction_destruction");
            assertThat(motifs(plan).get("journal_utilisation")).contains("chaînage d'empreintes");
        }

        @Test
        @DisplayName("une conservation sans table dans le schéma n'est pas inscrite")
        void conservationAbsente() {
            List<TableDuSchema> sansParc = SCHEMA.stream().filter(table -> !table.nom().equals("appareil")).toList();

            assertThat(motifs(new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.USAGER, sansParc, RELATIONS)))
                    .doesNotContainKey("appareil");
        }

        @Test
        @DisplayName("une table qui nomme un usager autrement que par usager_id doit être classée")
        void colonneDUsagerNonClassee() {
            assertThatThrownBy(() -> new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.USAGER,
                    avec(table("rendez_vous", "id", "usager")), RELATIONS))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("rendez_vous");
        }

        @Test
        @DisplayName("une table nouvelle qui porte usager_id est effacée d'office")
        void nouvelleTable() {
            Plan etendu = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.USAGER,
                    avec(table("journal_de_bord", "id", "usager_id", "etablissement")), RELATIONS);

            assertThat(filtres(etendu)).containsKey("journal_de_bord");
        }
    }

    @Nested
    @DisplayName("Pièces jointes nommées (ADR-0091)")
    class PourDesPieces {

        private final List<TableDuSchema> schema = avec(
                table("piece_jointe", "identifiant", "etablissement", "usager_id"),
                table("piece_jointe_retrait", "piece_id", "etablissement", "usager_id"),
                table("partage_piece_partenaire", "identifiant", "piece_id", "etablissement", "usager_id"),
                table("retrait_partage_piece", "partage_id", "etablissement", "usager_id"),
                table("piece_visee_par_destruction", "instruction", "piece_id", "etablissement", "usager"));
        private final List<Relation> relations = List.of(
                new Relation("piece_jointe_retrait", "piece_id", "piece_jointe", "identifiant"),
                new Relation("retrait_partage_piece", "partage_id", "partage_piece_partenaire", "identifiant"),
                new Relation("mesure", "usager_id", "usager", "identifiant"));

        @Test
        @DisplayName("les seules pièces nommées par l'instruction, leurs retraits et leurs partages; rien d'autre du dossier")
        void piecesNommees() {
            Plan plan = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.PIECES_JOINTES, schema, relations);

            assertThat(filtres(plan)).containsOnlyKeys("piece_jointe", "piece_jointe_retrait", "partage_piece_partenaire",
                    "retrait_partage_piece");
            assertThat(filtres(plan).get("piece_jointe")).contains("\"piece_visee_par_destruction\"",
                    ":instructionId", ":etablissement", ":usager");
            assertThat(filtres(plan).get("partage_piece_partenaire")).contains("\"piece_id\" in");
            assertThat(filtres(plan).get("piece_jointe_retrait")).contains("\"piece_jointe\"");
            assertThat(plan.conservees()).isEmpty();
        }

        @Test
        @DisplayName("sans table de partages, les pièces seules; une table qui nomme un usager n'a pas à être classée")
        void sansPartages() {
            List<TableDuSchema> sansPartage = avec(table("piece_jointe", "identifiant", "etablissement", "usager_id"),
                    table("rendez_vous", "id", "usager"));

            assertThat(filtres(new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.PIECES_JOINTES, sansPartage,
                    RELATIONS))).containsOnlyKeys("piece_jointe");
        }

        @Test
        @DisplayName("la preuve de la destruction de pièces demeure, pour un usager comme au terme du contrat")
        void preuveConservee() {
            List<Relation> toutes = new ArrayList<>(RELATIONS);
            toutes.addAll(relations);
            assertThat(motifs(new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.USAGER, schema, toutes)))
                    .containsKey("piece_visee_par_destruction");
            assertThat(motifs(new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.ETABLISSEMENT, schema,
                    toutes))).containsKey("piece_visee_par_destruction");
        }
    }

    @Nested
    @DisplayName("Ordre")
    class Ordre {

        private static List<List<String>> noms(List<List<TableAEffacer>> lots) {
            return lots.stream().map(lot -> lot.stream().map(TableAEffacer::nom).toList()).toList();
        }

        @Test
        @DisplayName("une table passe avant celle qu'elle désigne et avant celle que sa sélection lit")
        void enfantsDAbord() {
            List<TableAEffacer> tables = List.of(new TableAEffacer("a_parent", "x = 1"),
                    new TableAEffacer("b_enfant", "\"p\" in (select \"id\" from \"a_parent\")"),
                    new TableAEffacer("c_petit_enfant", "y = 2"),
                    new TableAEffacer("d_libre", "z = 3"));
            List<Relation> relations = List.of(new Relation("c_petit_enfant", "e", "b_enfant", "id"),
                    new Relation("a_parent", "parent", "a_parent", "id"),
                    new Relation("hors_plan", "x", "a_parent", "id"));

            assertThat(noms(OrdreDeDestruction.lots(tables, relations)))
                    .containsExactly(List.of("c_petit_enfant"), List.of("b_enfant"), List.of("a_parent"), List.of("d_libre"));
        }

        @Test
        @DisplayName("des tables qui se désignent mutuellement s'effacent ensemble, en un lot")
        void cycle() {
            List<TableAEffacer> tables = List.of(new TableAEffacer("demande", "e = 1"), new TableAEffacer("paquet", "e = 1"),
                    new TableAEffacer("fichier", "e = 1"));
            List<Relation> relations = List.of(new Relation("demande", "paquet_remis", "paquet", "id"),
                    new Relation("paquet", "demande", "demande", "id"), new Relation("fichier", "paquet_id", "paquet", "id"));

            assertThat(noms(OrdreDeDestruction.lots(tables, relations)))
                    .containsExactly(List.of("fichier"), List.of("demande", "paquet"));
        }

        @Test
        @DisplayName("les rattachements aux comptes ordonnent aussi : le rôle passe avant le compte")
        void rattachements() {
            List<TableAEffacer> tables = List.of(new TableAEffacer("compte_utilisateur", "e = 1"),
                    new TableAEffacer("compte_role", "e = 1"));

            assertThat(noms(OrdreDeDestruction.lots(tables, List.of())))
                    .containsExactly(List.of("compte_role"), List.of("compte_utilisateur"));
        }
    }

    @Test
    @DisplayName("l'attestation est mise en page en PDF, mot pour mot")
    void pdf() throws Exception {
        AttestationDeDestruction attestation = new AttestationDeDestruction("Attestation de destruction",
                List.of(new AttestationDeDestruction.Rubrique("Données effacées", List.of("usager : 1 ligne(s)")),
                        new AttestationDeDestruction.Rubrique("Hors de ce traitement", List.of("Sauvegardes : non touchées."))));

        byte[] octets = AttestationEnPdf.rendre(attestation);

        assertThat(new String(octets, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        PdfReader lecteur = new PdfReader(octets);
        String texte = new PdfTextExtractor(lecteur).getTextFromPage(1);
        assertThat(texte).contains("Attestation de destruction", "Données effacées", "usager : 1 ligne(s)",
                "Sauvegardes : non touchées.");
        assertThat(lecteur.getInfo()).containsEntry("Title", "Attestation de destruction");
        lecteur.close();
    }

    @Test
    @DisplayName("une sélection ne compte pas sa propre table parmi celles qu'elle lit")
    void tablesLues() {
        assertThat(new TableAEffacer("t", "\"a\" in (select \"id\" from \"t\")").tablesLues()).containsOnly("a", "id");
    }
}
