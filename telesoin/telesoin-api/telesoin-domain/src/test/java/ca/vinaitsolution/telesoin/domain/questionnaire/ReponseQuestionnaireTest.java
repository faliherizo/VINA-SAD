package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Questionnaires et réponses.
 *
 * <p>La validation à la soumission n'est pas un raffinement : une réponse incomplète ou portant sur
 * une question inconnue ne se détecte, sans elle, qu'au moment de l'analyse — c'est-à-dire douze mois
 * plus tard, quand il n'est plus possible de redemander à l'usager.
 */
@DisplayName("Questionnaire et réponses")
class ReponseQuestionnaireTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T09:00:00Z");

    private VersionQuestionnaire questionnaireMpoc() {
        return new VersionQuestionnaire("MPOC-SYMPTOMES", 1, "Comment allez-vous aujourd'hui ?",
                List.of(
                        Question.echelle("essoufflement", "Votre essoufflement aujourd'hui",
                                List.of("Comme d'habitude", "Un peu plus", "Beaucoup plus")),
                        Question.ouiNon("expectorations", "Vos sécrétions ont-elles changé ?", true),
                        new Question("commentaire", "Autre chose ?", null, TypeQuestion.TEXTE, List.of(), false)),
                MAINTENANT.minusSeconds(86400));
    }

    private ReponseQuestionnaire.Soumission soumission(Map<String, String> reponses) {
        return new ReponseQuestionnaire.Soumission(USAGER, ETABLISSEMENT, MAINTENANT, "usager.demo",
                ModeCollecte.SAISIE_USAGER, reponses);
    }

    @Nested
    @DisplayName("Structure d'un questionnaire")
    class Structure {

        @Test
        @DisplayName("refuse une échelle sans au moins deux graduations")
        void refuseUneEchellePauvre() {
            assertThatThrownBy(() -> Question.echelle("x", "Échelle", List.of("Une seule")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins deux choix");
        }

        @Test
        @DisplayName("refuse deux questions partageant le même code")
        void refuseDesCodesEnDouble() {
            assertThatThrownBy(() -> new VersionQuestionnaire("Q", 1, "Titre",
                    List.of(Question.ouiNon("a", "Première", true),
                            Question.ouiNon("a", "Seconde", true)),
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même code");
        }

        @Test
        @DisplayName("refuse un questionnaire sans question")
        void refuseUnQuestionnaireVide() {
            assertThatThrownBy(() -> new VersionQuestionnaire("Q", 1, "Titre", List.of(), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins une question");
        }

        @Test
        @DisplayName("retrouve une question par son code et liste les obligatoires")
        void retrouveEtListe() {
            VersionQuestionnaire questionnaire = questionnaireMpoc();

            assertThat(questionnaire.question("expectorations")).isPresent();
            assertThat(questionnaire.question("inexistante")).isEmpty();
            assertThat(questionnaire.questionsObligatoires()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("Recevabilité d'une valeur")
    class Recevabilite {

        @Test
        @DisplayName("accepte oui ou non, quelle que soit la casse")
        void accepteOuiNon() {
            Question question = Question.ouiNon("q", "Question", true);

            assertThat(question.accepte("oui")).isTrue();
            assertThat(question.accepte("NON")).isTrue();
            assertThat(question.accepte("peut-être")).isFalse();
        }

        @Test
        @DisplayName("n'accepte qu'une graduation prévue")
        void accepteUneGraduationPrevue() {
            Question question = Question.echelle("q", "Question", List.of("Peu", "Moyen", "Beaucoup"));

            assertThat(question.accepte("Moyen")).isTrue();
            assertThat(question.accepte("Énormément")).isFalse();
        }

        @Test
        @DisplayName("accepte une valeur numérique avec virgule ou point")
        void accepteUnNombre() {
            Question question = new Question("q", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true);

            assertThat(question.accepte("72")).isTrue();
            assertThat(question.accepte("72,5")).isTrue();
            assertThat(question.accepte("72.5")).isTrue();
            assertThat(question.accepte("beaucoup")).isFalse();
        }

        @Test
        @DisplayName("une question facultative tolère une valeur vide, pas une question obligatoire")
        void toleranceSelonLObligation() {
            assertThat(new Question("q", "Note", null, TypeQuestion.TEXTE, List.of(), false).accepte(""))
                    .isTrue();
            assertThat(Question.ouiNon("q", "Question", true).accepte(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("Soumission")
    class Soumission {

        @Test
        @DisplayName("accepte une soumission complète et conserve le mode de collecte")
        void accepteUneSoumissionComplete() {
            ReponseQuestionnaire reponse = ReponseQuestionnaire.soumettre(questionnaireMpoc(),
                    soumission(Map.of("essoufflement", "UN_PEU_PLUS", "expectorations", "non")));

            assertThat(reponse.reponseA("essoufflement")).contains("UN_PEU_PLUS");
            assertThat(reponse.modeCollecte()).isEqualTo(ModeCollecte.SAISIE_USAGER);
            assertThat(reponse.numeroVersion()).isEqualTo(1);
            assertThat(reponse.codeQuestionnaire()).isEqualTo("MPOC-SYMPTOMES");
        }

        @Test
        @DisplayName("refuse une question obligatoire sans réponse, en la nommant")
        void refuseUneObligatoireManquante() {
            assertThatThrownBy(() -> ReponseQuestionnaire.soumettre(questionnaireMpoc(),
                    soumission(Map.of("essoufflement", "UN_PEU_PLUS"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("expectorations");
        }

        @Test
        @DisplayName("refuse une question inconnue")
        void refuseUneQuestionInconnue() {
            assertThatThrownBy(() -> ReponseQuestionnaire.soumettre(questionnaireMpoc(),
                    soumission(Map.of("essoufflement", "UN_PEU_PLUS", "expectorations", "non",
                            "inventee", "valeur"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Question inconnue");
        }

        @Test
        @DisplayName("refuse une valeur hors des choix prévus")
        void refuseUneValeurHorsChoix() {
            assertThatThrownBy(() -> ReponseQuestionnaire.soumettre(questionnaireMpoc(),
                    soumission(Map.of("essoufflement", "CATASTROPHIQUE", "expectorations", "non"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("non recevable");
        }

        @Test
        @DisplayName("la question facultative peut être omise")
        void laFacultativePeutEtreOmise() {
            ReponseQuestionnaire reponse = ReponseQuestionnaire.soumettre(questionnaireMpoc(),
                    soumission(Map.of("essoufflement", "COMME_D_HABITUDE", "expectorations", "oui")));

            assertThat(reponse.reponseA("commentaire")).isEmpty();
        }

        @Test
        @DisplayName("exige un auteur identifié")
        void exigeUnAuteur() {
            assertThatThrownBy(() -> new ReponseQuestionnaire(UUID.randomUUID(), USAGER, ETABLISSEMENT,
                    "Q", 1, MAINTENANT, "  ", ModeCollecte.SAISIE_USAGER, Map.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("auteur");
        }
    }
}
