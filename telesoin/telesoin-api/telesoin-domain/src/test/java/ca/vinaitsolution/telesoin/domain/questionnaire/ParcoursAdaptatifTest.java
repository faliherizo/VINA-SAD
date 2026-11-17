package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Parcours adaptatif — section 10.3 de l'avis : « adapter le parcours selon les réponses ».
 *
 * <p>Deux mécanismes que rien n'oblige à confondre : ce qu'on <strong>demande</strong> (la question
 * conditionnelle) et ce qui <strong>s'ensuit</strong> (la règle de suite). Les deux échouent de la
 * même façon quand ils sont mal déclarés — <em>en silence</em>. Une condition qui référence un code
 * inexistant ne s'affiche jamais ; une règle qui référence une option qui n'existe pas ne se
 * déclenche jamais. Dans les deux cas l'auteur croit avoir ajouté quelque chose, et personne ne le
 * détrompe. D'où une validation à l'écriture, et ces tests.
 */
@DisplayName("Parcours adaptatif d'un questionnaire")
class ParcoursAdaptatifTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement ETABLISSEMENT =
            new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    private static Question essoufflement() {
        return new Question("ESSOUFFLEMENT", "Votre essoufflement aujourd'hui", null,
                TypeQuestion.ECHELLE,
                List.of(new Choix("HABITUEL", "Comme d'habitude"),
                        new Choix("UN_PEU_PLUS", "Un peu plus"),
                        new Choix("BEAUCOUP_PLUS", "Beaucoup plus")),
                true);
    }

    private static Question depuisQuand() {
        return new Question("DEPUIS_QUAND", "Depuis combien de jours ?", null, TypeQuestion.ECHELLE,
                List.of(new Choix("AUJOURD_HUI", "Aujourd'hui"),
                        new Choix("DEUX_TROIS", "Deux ou trois jours"),
                        new Choix("PLUS", "Plus longtemps")),
                true)
                .conditionnee(new ConditionAffichage("ESSOUFFLEMENT",
                        Set.of("UN_PEU_PLUS", "BEAUCOUP_PLUS")));
    }

    private static VersionQuestionnaire version(List<Question> questions, List<RegleReponse> regles) {
        return new VersionQuestionnaire("MPOC", 1, "Suivi quotidien", questions, regles,
                MAINTENANT.minusSeconds(3600));
    }

    @Nested
    @DisplayName("Ce qu'on demande")
    class QuestionsPosees {

        @Test
        @DisplayName("masque la question de relance quand rien n'a changé")
        void brancheNonEmpruntee() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            List<Question> posees = version.questionsPosees(Map.of("ESSOUFFLEMENT", "HABITUEL"));

            // Chaque question sans objet est une occasion d'abandonner le questionnaire.
            assertThat(posees).extracting(Question::code).containsExactly("ESSOUFFLEMENT");
        }

        @Test
        @DisplayName("pose la question de relance quand la réponse l'appelle")
        void brancheEmpruntee() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            List<Question> posees =
                    version.questionsPosees(Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS"));

            assertThat(posees).extracting(Question::code)
                    .containsExactly("ESSOUFFLEMENT", "DEPUIS_QUAND");
        }

        @Test
        @DisplayName("ne pose rien tant que la question dont elle dépend est sans réponse")
        void sansReponseAnterieure() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            assertThat(version.questionsPosees(Map.of())).extracting(Question::code)
                    .containsExactly("ESSOUFFLEMENT");
        }

        @Test
        @DisplayName("refuse une condition qui désigne une question absente")
        void questionAbsente() {
            Question orpheline = essoufflement().conditionnee(
                    ConditionAffichage.siLaReponseEst("QUESTION_FANTOME", "OUI"));

            assertThatThrownBy(() -> version(List.of(orpheline), List.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("absente");
        }

        @Test
        @DisplayName("refuse une condition qui regarde vers l'aval")
        void dependanceVersLAval() {
            // La question serait masquée à jamais : sa condition s'évalue avant que la réponse
            // dont elle dépend n'existe.
            Question premiere = essoufflement()
                    .conditionnee(ConditionAffichage.siLaReponseEst("DEPUIS_QUAND", "PLUS"));

            assertThatThrownBy(() -> version(List.of(premiere, depuisQuand()), List.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("après elle");
        }

        @Test
        @DisplayName("refuse une condition qui attend une option inexistante")
        void optionInexistante() {
            Question relance = depuisQuand().conditionnee(
                    ConditionAffichage.siLaReponseEst("ESSOUFFLEMENT", "UN_PEU_PLU"));

            assertThatThrownBy(() -> version(List.of(essoufflement(), relance), List.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("qu'elle n'offre pas");
        }

        @Test
        @DisplayName("refuse une condition sans réponse déclenchante")
        void conditionVide() {
            assertThatThrownBy(() -> new ConditionAffichage("ESSOUFFLEMENT", Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Ce qu'on exige, et ce qu'on accepte")
    class Soumission {

        private ReponseQuestionnaire soumettre(VersionQuestionnaire version,
                                               Map<String, String> reponses) {
            return ReponseQuestionnaire.soumettre(version,
                    new ReponseQuestionnaire.Soumission(USAGER, ETABLISSEMENT, MAINTENANT,
                            USAGER.toString(), ModeCollecte.SAISIE_USAGER, reponses));
        }

        @Test
        @DisplayName("n'exige pas une question obligatoire que le parcours a masquée")
        void obligatoireMasquee() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            // Sans cela le questionnaire serait impossible à terminer : la relance est obligatoire,
            // mais elle n'a pas été posée.
            assertThatCode(() -> soumettre(version, Map.of("ESSOUFFLEMENT", "HABITUEL")))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("exige la relance dès que la branche est empruntée")
        void obligatoirePosee() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            assertThatThrownBy(() -> soumettre(version, Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("DEPUIS_QUAND");
        }

        @Test
        @DisplayName("refuse une réponse à une question que le parcours n'a pas posée")
        void reponseHorsParcours() {
            VersionQuestionnaire version = version(List.of(essoufflement(), depuisQuand()), List.of());

            // Sans ce refus, le dossier porterait un symptôme qu'on n'a jamais demandé, et
            // l'analyse compterait des réponses obtenues de personnes à qui la question n'a pas
            // été posée.
            assertThatThrownBy(() -> soumettre(version,
                    Map.of("ESSOUFFLEMENT", "HABITUEL", "DEPUIS_QUAND", "PLUS")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("posée dans ce parcours");
        }
    }

    @Nested
    @DisplayName("Ce qui s'ensuit")
    class ReglesDeSuite {

        private final RegleReponse rappeler = new RegleReponse("RAPPEL-MPOC", "ESSOUFFLEMENT",
                Set.of("BEAUCOUP_PLUS"), "Rappeler l'usager : essoufflement nettement accru",
                Duration.ofHours(4));

        @Test
        @DisplayName("se déclenche sur la réponse attendue")
        void declenchement() {
            VersionQuestionnaire version =
                    version(List.of(essoufflement(), depuisQuand()), List.of(rappeler));

            assertThat(version.reglesDeclencheesPar(
                    Map.of("ESSOUFFLEMENT", "BEAUCOUP_PLUS", "DEPUIS_QUAND", "PLUS")))
                    .containsExactly(rappeler);
        }

        @Test
        @DisplayName("ne se déclenche pas sur une autre réponse")
        void autreReponse() {
            VersionQuestionnaire version =
                    version(List.of(essoufflement(), depuisQuand()), List.of(rappeler));

            assertThat(version.reglesDeclencheesPar(Map.of("ESSOUFFLEMENT", "HABITUEL"))).isEmpty();
        }

        @Test
        @DisplayName("ignore une réponse résiduelle à une question masquée")
        void reponseResiduelle() {
            RegleReponse surLaRelance = new RegleReponse("RAPPEL-DUREE", "DEPUIS_QUAND",
                    Set.of("PLUS"), "Rappeler : essoufflement prolongé", Duration.ofHours(4));
            VersionQuestionnaire version =
                    version(List.of(essoufflement(), depuisQuand()), List.of(surLaRelance));

            // La branche n'a pas été empruntée : la règle qui en dépend ne doit rien déclencher,
            // sans quoi corriger une réponse antérieure laisserait derrière elle des tâches
            // fondées sur un chemin que l'usager n'a finalement pas pris.
            assertThat(version.reglesDeclencheesPar(
                    Map.of("ESSOUFFLEMENT", "HABITUEL", "DEPUIS_QUAND", "PLUS"))).isEmpty();
        }

        @Test
        @DisplayName("refuse une règle qui porte sur une question absente")
        void regleOrpheline() {
            RegleReponse orpheline = RegleReponse.siLaReponseEst("R1", "FANTOME", "OUI", "Rappeler");

            assertThatThrownBy(() -> version(List.of(essoufflement()), List.of(orpheline)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("absente");
        }

        @Test
        @DisplayName("refuse une règle qui attend une option inexistante")
        void optionInexistante() {
            RegleReponse fautive = RegleReponse.siLaReponseEst("R1", "ESSOUFFLEMENT",
                    "BEAUCOUP_PLUSS", "Rappeler");

            assertThatThrownBy(() -> version(List.of(essoufflement()), List.of(fautive)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("qu'elle n'offre pas");
        }

        @Test
        @DisplayName("refuse deux règles de même code")
        void codesEnDouble() {
            RegleReponse une = RegleReponse.siLaReponseEst("R1", "ESSOUFFLEMENT", "UN_PEU_PLUS", "A");
            RegleReponse deux = RegleReponse.siLaReponseEst("R1", "ESSOUFFLEMENT", "BEAUCOUP_PLUS", "B");

            assertThatThrownBy(() -> version(List.of(essoufflement()), List.of(une, deux)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("même code");
        }

        @Test
        @DisplayName("exige une consigne : « à faire » sans quoi ne se fait pas")
        void consigneObligatoire() {
            assertThatThrownBy(() -> new RegleReponse("R1", "ESSOUFFLEMENT", Set.of("HABITUEL"),
                    "  ", Duration.ofHours(4)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une échéance au-delà d'un mois")
        void delaiDeraisonnable() {
            assertThatThrownBy(() -> new RegleReponse("R1", "ESSOUFFLEMENT", Set.of("HABITUEL"),
                    "Rappeler", Duration.ofDays(45)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("trente jours");
        }
    }
}
