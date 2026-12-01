package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.RefusRsipa.attendu;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Lecture d'un fichier exporté du RSIPA, ligne par ligne (addenda 1, Q13; ADR-0177)")
class LectureDuFichierRsipaTest {

    static final String ENTETE = "NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;TYPE_EVALUATION;"
            + "NO_EVALUATION;SOMMAIRE_OEMC";
    static final String LOUISE = "TREL48031201";
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 1);
    private static final FormatDImportRsipa GABARIT = FormatDImportRsipa.gabaritDHypothese();

    static FichierRsipa fichier(String... lignes) {
        return new FichierRsipa("export-rsipa.csv", String.join("\r\n", lignes).getBytes(StandardCharsets.UTF_8));
    }

    private static List<LigneRsipa> lire(String... lignes) {
        return LectureDuFichierRsipa.lire(fichier(lignes), GABARIT, AUJOURDHUI);
    }

    private static LigneRsipa uneLigne(String ligne) {
        return lire(ENTETE, ligne).getFirst();
    }

    @Test
    @DisplayName("une évaluation complète se lit telle que le RSIPA l'a calculée, numérotée comme au tableur")
    void evaluationComplete() {
        List<LigneRsipa> lues = lire(ENTETE, "", LOUISE + ";R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;"
                + "\"Aide au bain; \"\"répit\"\" souhaité\"", "   ");

        assertThat(lues).hasSize(1);
        LigneRsipa ligne = lues.getFirst();
        assertThat(ligne.numero()).as("en-tête 1, ligne vide 2").isEqualTo(3);
        EvaluationRsipaLue evaluation = ligne.evaluation().orElseThrow();
        assertThat(evaluation.identification().nam()).contains(new NumeroAssuranceMaladie(LOUISE));
        assertThat(evaluation.identification().identifiantSource()).contains("R-1001");
        assertThat(evaluation.identification().nom()).contains("Tremblay");
        assertThat(evaluation.contenu().evalueeLe()).isEqualTo(LocalDate.of(2026, 11, 3));
        assertThat(evaluation.contenu().profil().rang()).isEqualTo(7);
        assertThat(evaluation.contenu().score().orElseThrow().valeur()).isEqualByComparingTo("-38.5");
        assertThat(evaluation.contenu().precisions().type()).contains("Réévaluation");
        assertThat(evaluation.contenu().precisions().numero()).contains("E-77");
        assertThat(evaluation.contenu().precisions().sommaire()).contains("Aide au bain; \"répit\" souhaité");
    }

    @Test
    @DisplayName("les colonnes se retrouvent par leur en-tête, dans tout ordre et à la casse près; la première l'emporte")
    void colonnesParEnTete() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "Usager");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "Date");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "Profil");
        FormatDImportRsipa format = new FormatDImportRsipa(1, new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8,
                SeparateurRsipa.VIRGULE, EcritureDesDatesRsipa.JJ_MM_AAAA, "RSIPA"), colonnes,
                Optional.of(new FormatDImportRsipa.Declaration("réel", "pilote", java.time.Instant.EPOCH)));

        List<LigneRsipa> lues = LectureDuFichierRsipa.lire(fichier(" profil ,DATE,usager,profil", "4,03/11/2026,R-9,12"),
                format, AUJOURDHUI);

        EvaluationRsipaLue evaluation = lues.getFirst().evaluation().orElseThrow();
        assertThat(evaluation.contenu().profil().rang()).isEqualTo(4);
        assertThat(evaluation.identification().nam()).isEmpty();
        assertThat(evaluation.contenu().score()).isEmpty();
    }

    @Test
    @DisplayName("une ligne courte : les cellules absentes sont vides, pas fautives")
    void ligneCourte() {
        EvaluationRsipaLue evaluation = uneLigne(LOUISE + ";;;2026-11-03;3").evaluation().orElseThrow();

        assertThat(evaluation.identification().identifiantSource()).isEmpty();
        assertThat(evaluation.contenu().precisions()).isEqualTo(ContenuDEvaluationRsipa.Precisions.aucune());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "IDENTIFIANT_ABSENT          | ;;Tremblay;2026-11-03;7",
        "NAM_INVALIDE                | TREL48031299;;;2026-11-03;7",
        "IDENTIFIANT_SOURCE_INVALIDE | ;-R1;;2026-11-03;7",
        "DATE_ABSENTE                | " + LOUISE + ";;;;7",
        "DATE_ILLISIBLE              | " + LOUISE + ";;;03/11/2026;7",
        "DATE_FUTURE                 | " + LOUISE + ";;;2026-12-02;7",
        "PROFIL_ABSENT               | " + LOUISE + ";;;2026-11-03;",
        "PROFIL_INVALIDE             | " + LOUISE + ";;;2026-11-03;15",
        "SCORE_INVALIDE              | " + LOUISE + ";;;2026-11-03;7;12",
        "FORMULE_DE_TABLEUR          | " + LOUISE + ";;;2026-11-03;7;;=HYPERLINK(\"x\")",
        "FORMULE_DE_TABLEUR          | " + LOUISE + ";;@Tremblay;2026-11-03;7",
        "LIGNE_ILLISIBLE             | " + LOUISE + ";;;2026-11-03;7;;\"ouvert",
    })
    @DisplayName("une ligne fautive est rejetée seule, avec son motif")
    void motifs(MotifRsipa motif, String ligne) {
        LigneRsipa lue = uneLigne(ligne);

        assertThat(lue.rejet()).contains(motif);
        assertThat(lue.evaluation()).isEmpty();
        assertThat(motif.estUnRejet()).isTrue();
    }

    @Test
    @DisplayName("un texte trop long, un caractère de contrôle ou une ligne démesurée sont rejetés")
    void textesEtLongueurs() {
        assertThat(uneLigne(LOUISE + ";;;2026-11-03;7;;" + "x".repeat(61)).rejet()).contains(MotifRsipa.TEXTE_TROP_LONG);
        assertThat(uneLigne(LOUISE + ";;;2026-11-03;7;;Ré\u0007évaluation").rejet())
                .contains(MotifRsipa.LIGNE_ILLISIBLE);
        assertThat(uneLigne(LOUISE + ";;;2026-11-03;7;;;;" + "x".repeat(4_000)).rejet())
                .contains(MotifRsipa.LIGNE_ILLISIBLE);
        assertThat(uneLigne(LOUISE + ";".repeat(200)).rejet()).contains(MotifRsipa.LIGNE_ILLISIBLE);
    }

    @Nested
    @DisplayName("le fichier entier est refusé")
    class FichierRefuse {

        @Test
        @DisplayName("s'il n'est pas de l'encodage déclaré")
        void encodage() {
            attendu(() -> LectureDuFichierRsipa.lire(new FichierRsipa("a.csv", new byte[] {(byte) 0xC3, 0x28}),
                    GABARIT, AUJOURDHUI), "rsipa-encodage-etranger");
        }

        @Test
        @DisplayName("s'il ne porte que des blancs, ou rien après son en-tête")
        void vide() {
            attendu(() -> lire(" ", "\t"), "rsipa-fichier-vide");
            attendu(() -> lire(ENTETE, " "), "rsipa-aucune-evaluation");
        }

        @Test
        @DisplayName("si son en-tête ne se découpe pas, ou n'a pas les colonnes que le format nomme")
        void entete() {
            attendu(() -> lire("\"NAM;DATE", "x"), "rsipa-entete-illisible");
            attendu(() -> lire("NAM;DATE_EVALUATION;PROFIL_ISO_SMAF", "x"), "rsipa-colonnes-absentes");
        }

        @Test
        @DisplayName("s'il porte plus de 5 000 évaluations")
        void tropDeLignes() {
            String[] lignes = new String[LectureDuFichierRsipa.LIGNES_MAXIMUM + 2];
            lignes[0] = ENTETE;
            java.util.Arrays.fill(lignes, 1, lignes.length, LOUISE + ";;;2026-11-03;7");

            attendu(() -> lire(lignes), "rsipa-trop-de-lignes");
        }
    }

    @Nested
    @DisplayName("les pièces de la lecture")
    class Pieces {

        @Test
        @DisplayName("le fichier : nommé, non vide, au plus 2 Mio; ses octets ne se modifient pas")
        void fichierRecu() {
            attendu(() -> new FichierRsipa(null, new byte[1]), "rsipa-fichier-nomme");
            attendu(() -> new FichierRsipa("x".repeat(201), new byte[1]), "rsipa-fichier-nomme");
            attendu(() -> new FichierRsipa("a\nb.csv", new byte[1]), "rsipa-fichier-nomme");
            attendu(() -> new FichierRsipa("=a.csv", new byte[1]), "rsipa-fichier-nomme");
            attendu(() -> new FichierRsipa("a.csv", null), "rsipa-fichier-vide");
            attendu(() -> new FichierRsipa("a.csv", new byte[0]), "rsipa-fichier-vide");
            attendu(() -> new FichierRsipa("a.csv", new byte[FichierRsipa.TAILLE_MAXIMALE + 1]),
                    "rsipa-fichier-trop-gros");
            byte[] octets = {1, 2};
            FichierRsipa fichier = new FichierRsipa(" a.csv ", octets);
            octets[0] = 9;
            fichier.octets()[1] = 9;
            assertThat(fichier.octets()).containsExactly(1, 2);
            assertThat(fichier.nom()).isEqualTo("a.csv");
            assertThat(fichier.empreinte()).hasSize(64);
        }

        @Test
        @DisplayName("le découpage : guillemets doublés, cellule encadrée vide, guillemet ouvert, deux cents cellules")
        void decoupage() {
            assertThat(DecoupageRsipa.decouper("\"a\"\"b\";\"\";c", ';')).contains(List.of("a\"b", "", "c"));
            assertThat(DecoupageRsipa.decouper("\"a;b", ';')).isEmpty();
            assertThat(DecoupageRsipa.decouper(";".repeat(199), ';')).hasValueSatisfying(cellules ->
                    assertThat(cellules).hasSize(200));
            assertThat(DecoupageRsipa.decouper(";".repeat(200), ';')).isEmpty();
        }

        @Test
        @DisplayName("le profil : un entier de 1 à 14, jamais recalculé")
        void profil() {
            assertThat(ProfilIsoSmaf.lire("14")).contains(new ProfilIsoSmaf(14));
            assertThat(ProfilIsoSmaf.lire("01")).contains(new ProfilIsoSmaf(1));
            for (String fautif : List.of("", "0", "15", "123", "7a", "-3")) {
                assertThat(ProfilIsoSmaf.lire(fautif)).as(fautif).isEmpty();
            }
            attendu(() -> new ProfilIsoSmaf(0), "profil-iso-smaf-de-1-a-14");
            attendu(() -> new ProfilIsoSmaf(15), "profil-iso-smaf-de-1-a-14");
        }

        @Test
        @DisplayName("le score SMAF : de 0 à -87, au dixième au plus, virgule ou point")
        void score() {
            assertThat(ScoreSmaf.lire("-80")).contains(new ScoreSmaf(new BigDecimal("-80")));
            assertThat(ScoreSmaf.lire("-12,5").orElseThrow().valeur()).isEqualByComparingTo("-12.5");
            assertThat(ScoreSmaf.lire("0")).isPresent();
            assertThat(new ScoreSmaf(new BigDecimal("-80")).valeur().toPlainString()).isEqualTo("-80");
            assertThat(new ScoreSmaf(new BigDecimal("-12.0")).valeur().toPlainString()).isEqualTo("-12");
            for (String fautif : List.of("5", "-88", "-12.25", "douze", "")) {
                assertThat(ScoreSmaf.lire(fautif)).as(fautif).isEmpty();
            }
            for (String fautif : List.of("1", "-87.5", "-12.25")) {
                attendu(() -> new ScoreSmaf(new BigDecimal(fautif)), "score-smaf-de-0-a-moins-87");
            }
            attendu(() -> new ScoreSmaf(null), "score-smaf-de-0-a-moins-87");
        }
    }
}
