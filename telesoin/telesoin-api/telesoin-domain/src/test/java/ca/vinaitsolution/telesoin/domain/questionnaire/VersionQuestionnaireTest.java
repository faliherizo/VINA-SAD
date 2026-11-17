package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'une version de questionnaire refuse d'être.
 *
 * <p>Une version publiée est référencée par les réponses déjà données : elle ne se corrige pas. Un
 * questionnaire dont deux questions partagent un code produirait des réponses qu'on ne saurait plus
 * rattacher — et le défaut n'apparaîtrait qu'à l'analyse, des mois plus tard, sur des données qu'on
 * ne peut plus recueillir à nouveau.
 */
class VersionQuestionnaireTest {

    private static final Instant EN_VIGUEUR = Instant.parse("2026-08-01T12:00:00Z");

    private static Question question(String code) {
        return new Question(code, "Êtes-vous essoufflé au repos ?", null, TypeQuestion.OUI_NON,
                List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true, null);
    }

    @Test
    @DisplayName("elle comporte au moins une question")
    void exigeUneQuestion() {
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi quotidien",
                List.of(), EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins une question");
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi quotidien",
                null, EN_VIGUEUR))
                .as("une liste absente vaut une liste vide")
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("deux questions ne partagent pas le même code")
    void refuseDeuxCodesIdentiques() {
        /*
         * C'est par le code qu'une réponse se rattache à sa question. Deux questions homonymes
         * produiraient des réponses inexploitables, et le défaut ne se verrait qu'à l'analyse.
         */
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi quotidien",
                List.of(question("ESSOUFFLEMENT"), question("ESSOUFFLEMENT")), EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("même code");
    }

    @Test
    @DisplayName("elle porte un code, un titre, une date d'entrée en vigueur et un numéro")
    void exigeSesIdentifiants() {
        List<Question> questions = List.of(question("ESSOUFFLEMENT"));

        assertThatThrownBy(() -> new VersionQuestionnaire(" ", 1, "Titre", questions, EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 0, "Titre", questions, EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("commence à 1");
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, " ", questions, EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("titre");
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Titre", questions, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("entrée en vigueur");
    }

    @Test
    @DisplayName("ses listes sont recopiées : la version figée ne suit pas son brouillon")
    void recopieSesListes() {
        List<Question> mutable = new java.util.ArrayList<>(List.of(question("ESSOUFFLEMENT")));
        VersionQuestionnaire version =
                new VersionQuestionnaire("MPOC-J", 1, "Suivi quotidien", mutable, EN_VIGUEUR);

        mutable.clear();

        assertThat(version.questions()).hasSize(1);
        assertThatThrownBy(() -> version.questions().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("une version sans règle de suite reste licite : c'est la forme la plus courante")
    void accepteUneVersionSansRegle() {
        VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "Suivi quotidien",
                List.of(question("ESSOUFFLEMENT")), EN_VIGUEUR);

        assertThat(version.regles()).isEmpty();
        assertThat(version.numeroVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("un parcours adaptatif ne se déclare que s'il y a vraiment un embranchement")
    void parcoursAdaptatif() {
        VersionQuestionnaire lineaire = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(question("ESSOUFFLEMENT"), question("TOUX")), EN_VIGUEUR);
        VersionQuestionnaire adaptatif = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(question("ESSOUFFLEMENT"),
                        conditionnee("SECRETIONS", "ESSOUFFLEMENT", "OUI")), EN_VIGUEUR);

        assertThat(lineaire.comporteUnParcoursAdaptatif()).isFalse();
        assertThat(adaptatif.comporteUnParcoursAdaptatif()).isTrue();
    }

    @Test
    @DisplayName("une question conditionnelle n'est obligatoire que si elle est posée")
    void obligatoireSeulementSiPosee() {
        /*
         * Sans cette distinction, un usager resterait bloqué sur une question qu'on ne lui montre
         * pas : le formulaire refuserait un envoi dont il ne peut pas voir la cause.
         */
        VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(question("ESSOUFFLEMENT"),
                        conditionnee("SECRETIONS", "ESSOUFFLEMENT", "OUI")), EN_VIGUEUR);

        assertThat(version.questionsPosees(Map.of("ESSOUFFLEMENT", "NON")))
                .extracting(Question::code).containsExactly("ESSOUFFLEMENT");
        assertThat(version.questionsObligatoiresPosees(Map.of("ESSOUFFLEMENT", "NON")))
                .extracting(Question::code).containsExactly("ESSOUFFLEMENT");
        assertThat(version.questionsObligatoiresPosees(Map.of("ESSOUFFLEMENT", "OUI")))
                .extracting(Question::code).containsExactly("ESSOUFFLEMENT", "SECRETIONS");
        assertThat(version.questionsObligatoiresPosees(null))
                .as("sans réponse, l'embranchement n'est pas franchi")
                .extracting(Question::code).containsExactly("ESSOUFFLEMENT");
    }

    @Test
    @DisplayName("une condition ne peut dépendre que d'une question déjà posée")
    void laConditionRegardeVersLArriere() {
        /*
         * Dépendre d'une question posée plus loin — ou d'elle-même — rendrait la condition
         * insatisfiable : la question n'apparaîtrait jamais, sans aucun message d'erreur.
         */
        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(conditionnee("SECRETIONS", "ESSOUFFLEMENT", "OUI"),
                        question("ESSOUFFLEMENT")), EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("posée après elle");

        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(conditionnee("SECRETIONS", "SECRETIONS", "OUI")), EN_VIGUEUR))
                .as("une question ne peut pas dépendre d'elle-même")
                .isInstanceOf(RegleMetierViolee.class);

        assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(conditionnee("SECRETIONS", "INEXISTANTE", "OUI")), EN_VIGUEUR))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("absente du questionnaire");

        VersionQuestionnaire valide = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                List.of(question("ESSOUFFLEMENT"),
                        conditionnee("SECRETIONS", "ESSOUFFLEMENT", "OUI")), EN_VIGUEUR);
        assertThat(valide.question("SECRETIONS")).isPresent();
        assertThat(valide.question("INEXISTANTE")).isEmpty();
    }

    private static Question conditionnee(String code, String codeSource, String valeur) {
        return new Question(code, "Vos sécrétions ont-elles changé ?", null, TypeQuestion.OUI_NON,
                List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true,
                new ConditionAffichage(codeSource, java.util.Set.of(valeur)));
    }
}
