package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que les pièces d'un questionnaire refusent d'être.
 *
 * <p>Une option sans code, une condition sans question source, une réponse sans auteur : chacune
 * produirait une donnée qu'on ne saurait plus interpréter au moment de l'analyse — c'est-à-dire
 * après la collecte, quand il est trop tard pour la refaire.
 */
@DisplayName("Invariantes du questionnaire")
class InvariantesDuQuestionnaireTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    @Nested
    @DisplayName("Option de réponse")
    class OptionDeReponse {

        @Test
        @DisplayName("elle exige un code et un libellé, nuls comme vides")
        void exigeCodeEtLibelle() {
            assertThatThrownBy(() -> new Choix(null, "Oui"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new Choix(" ", "Oui"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Choix("OUI", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new Choix("OUI", "  "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un code dérivé du libellé perd les accents et la ponctuation")
        void codeDeriveDuLibelle() {
            /*
             * Le code voyage dans les fichiers remis à l'équipe d'évaluation. « Épuisé ! » et
             * « epuise » y désigneraient la même réponse sans se ressembler, et le décompte
             * séparerait ce qui devrait être compté ensemble.
             */
            assertThat(Choix.depuisLeLibelle("Beaucoup plus").code()).isEqualTo("BEAUCOUP_PLUS");
            assertThat(Choix.depuisLeLibelle("Épuisé !").code()).isEqualTo("EPUISE");
            assertThat(Choix.depuisLeLibelle("  Oui  ").libelle()).isEqualTo("Oui");
        }

        @Test
        @DisplayName("un libellé sans aucun caractère exploitable reçoit un code de repli")
        void codeDeRepli() {
            // Sans repli, un libellé fait de seule ponctuation ferait échouer la création d'une
            // option que le pilote pensait avoir saisie.
            assertThat(Choix.depuisLeLibelle("!!!").code()).isEqualTo("OPTION");
        }

        @Test
        @DisplayName("un libellé absent est refusé avant toute dérivation")
        void libelleAbsent() {
            assertThatThrownBy(() -> Choix.depuisLeLibelle(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Choix.depuisLeLibelle("   "))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Question")
    class UneQuestion {

        @Test
        @DisplayName("elle exige un code, un libellé et un type")
        void exigeSesElements() {
            List<Choix> ouiNon = List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non"));

            assertThatThrownBy(() -> new Question(null, "L", null, TypeQuestion.OUI_NON,
                    ouiNon, true, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new Question(" ", "L", null, TypeQuestion.OUI_NON,
                    ouiNon, true, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Question("C", null, null, TypeQuestion.OUI_NON,
                    ouiNon, true, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> new Question("C", " ", null, TypeQuestion.OUI_NON,
                    ouiNon, true, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Question("C", "L", null, null, ouiNon, true, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("type");
        }

        @Test
        @DisplayName("une aide vide vaut absence d'aide")
        void aideVide() {
            // Une aide vide affichée sous la question ajoute une ligne blanche que l'usager lit
            // comme un texte manquant.
            List<Choix> ouiNon = List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non"));

            assertThat(new Question("C", "L", "  ", TypeQuestion.OUI_NON, ouiNon, true, null)
                    .aide()).isNull();
            assertThat(new Question("C", "L", null, TypeQuestion.OUI_NON, ouiNon, true, null)
                    .aide()).isNull();
            assertThat(new Question("C", "L", "  Comparez  ", TypeQuestion.OUI_NON, ouiNon,
                    true, null).aide()).isEqualTo("Comparez");
        }

        @Test
        @DisplayName("deux options ne partagent pas leur code")
        void optionsDistinctes() {
            assertThatThrownBy(() -> new Question("C", "L", null, TypeQuestion.CHOIX_UNIQUE,
                    List.of(new Choix("A", "Un"), new Choix("A", "Deux")), true, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une question de texte libre n'exige aucune option")
        void texteLibreSansOption() {
            Question libre = new Question("NOTE", "Autre chose à signaler ?", null,
                    TypeQuestion.TEXTE, null, false, null);

            assertThat(libre.choix()).isEmpty();
            assertThat(libre.libellesDesChoix()).isEmpty();
            assertThat(libre.obligatoire()).isFalse();
        }

        @Test
        @DisplayName("les libellés des options se lisent dans l'ordre où elles sont posées")
        void libellesDesChoix() {
            Question echelle = new Question("FATIGUE", "Votre fatigue", null, TypeQuestion.ECHELLE,
                    List.of(new Choix("HABITUELLE", "Comme d'habitude"),
                            new Choix("PLUS", "Plus marquée")), true, null);

            assertThat(echelle.libellesDesChoix())
                    .containsExactly("Comme d'habitude", "Plus marquée");
        }
    }

    @Nested
    @DisplayName("Condition d'affichage")
    class Condition {

        @Test
        @DisplayName("elle désigne toujours la question dont elle dépend")
        void exigeSaSource() {
            assertThatThrownBy(() -> new ConditionAffichage(null, Set.of("OUI")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionAffichage("  ", Set.of("OUI")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une condition sans valeur attendue est refusée : elle ne se déclencherait jamais")
        void valeursAbsentes() {
            /*
             * Acceptée, elle rendrait la question conditionnelle invisible en toutes circonstances,
             * et l'auteur la croirait posée — un embranchement mort qu'aucune relecture du
             * questionnaire ne révèle.
             */
            assertThatThrownBy(() -> new ConditionAffichage("ESSOUFFLEMENT", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionAffichage("ESSOUFFLEMENT", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionAffichage("ESSOUFFLEMENT", Set.of("  ")))
                    .as("des valeurs toutes vides reviennent à n'en avoir aucune")
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les valeurs vides sont écartées, les autres élaguées")
        void valeursElaguees() {
            // Une valeur vide dans la liste ne correspondrait à aucune réponse : la condition ne
            // se déclencherait jamais, sans que rien ne le signale.
            ConditionAffichage condition =
                    new ConditionAffichage(" ESSOUFFLEMENT ", Set.of(" OUI ", "  ", "NON"));

            assertThat(condition.codeQuestion()).isEqualTo("ESSOUFFLEMENT");
            assertThat(condition.valeursAttendues()).containsExactlyInAnyOrder("OUI", "NON");
        }
    }

    @Nested
    @DisplayName("Règle de suite")
    class Regle {

        @Test
        @DisplayName("elle désigne sa question et porte une consigne")
        void exigeQuestionEtConsigne() {
            assertThatThrownBy(() -> new RegleReponse("R1", null, Set.of("OUI"), "Appelez", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleReponse("R1", " ", Set.of("OUI"), "Appelez", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleReponse("R1", "TOUX", Set.of("OUI"), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleReponse("R1", "TOUX", Set.of("OUI"), "  ", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une règle sans valeur déclenchante est refusée : elle ne partirait jamais")
        void valeursAbsentes() {
            assertThatThrownBy(() -> new RegleReponse("R1", "TOUX", null, "Appelez", null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("la croirait active");
            assertThatThrownBy(() -> new RegleReponse("R1", "TOUX", Set.of(), "Appelez", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("sans délai fixé, le rappel part le lendemain et non dans l'heure")
        void delaiParDefaut() {
            // Un rappel déclenché dans l'heure suivant une réponse inquiétante multiplierait les
            // relances sur une personne qui vient tout juste de signaler son état.
            assertThat(new RegleReponse("R1", "TOUX", Set.of("OUI"), "Appelez", null).delai())
                    .isEqualTo(RegleReponse.DELAI_PAR_DEFAUT);
        }
    }

    @Nested
    @DisplayName("Réponse à un questionnaire")
    class Reponse {

        private ReponseQuestionnaire construire(IdentifiantUsager usager,
                IdentifiantEtablissement etablissement, String code, Instant quand, String auteur,
                ModeCollecte mode, Map<String, String> reponses) {
            return new ReponseQuestionnaire(UUID.randomUUID(), usager, etablissement, code, 1,
                    quand, auteur, mode, reponses);
        }

        @Test
        @DisplayName("elle porte son usager, son établissement et son questionnaire")
        void exigeSonRattachement() {
            assertThatThrownBy(() -> construire(null, CIUSSS, "MPOC-J", T0, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> construire(USAGER, null, "MPOC-J", T0, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, null, T0, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("questionnaire");
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, " ", T0, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("elle porte un horodatage, un auteur et un mode de collecte")
        void exigeSaProvenance() {
            /*
             * Qui a répondu — l'usager, un proche, une intervenante — change l'interprétation
             * clinique de la réponse. Sans le mode de collecte, « pas essoufflé » rapporté par un
             * tiers se lirait comme une déclaration de la personne elle-même.
             */
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, "MPOC-J", null, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("horodatage");
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, "MPOC-J", T0, null,
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("auteur");
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, "MPOC-J", T0, " ",
                    ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> construire(USAGER, CIUSSS, "MPOC-J", T0, "usager",
                    null, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("mode de collecte");
            assertThatThrownBy(() -> new ReponseQuestionnaire(null, USAGER, CIUSSS, "MPOC-J", 1,
                    T0, "usager", ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("des réponses absentes valent aucune réponse")
        void reponsesAbsentes() {
            ReponseQuestionnaire vide = construire(USAGER, CIUSSS, "MPOC-J", T0, "usager",
                    ModeCollecte.SAISIE_USAGER, null);

            assertThat(vide.reponses()).isEmpty();
            assertThat(vide.reponseA("TOUX")).isEmpty();
        }

        @Test
        @DisplayName("une soumission sans réponse est licite : la validation vient après")
        void soumissionSansReponse() {
            ReponseQuestionnaire.Soumission soumission = new ReponseQuestionnaire.Soumission(
                    USAGER, CIUSSS, T0, "usager", ModeCollecte.SAISIE_USAGER, null);

            assertThat(soumission.reponses()).isEmpty();
        }

        @Test
        @DisplayName("une réponse enregistrée se relit par le code de sa question")
        void relecture() {
            ReponseQuestionnaire reponse = construire(USAGER, CIUSSS, "MPOC-J", T0, "usager",
                    ModeCollecte.SAISIE_USAGER, Map.of("TOUX", "OUI"));

            assertThat(reponse.reponseA("TOUX")).contains("OUI");
            assertThat(reponse.reponseA("ABSENTE")).isEmpty();
        }
    }
}
