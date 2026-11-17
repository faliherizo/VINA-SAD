package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Le catalogue des séries de questions proposées aux pilotes cliniques.
 *
 * <p>Une série est un point de départ que le pilote adapte. Ce qui la rend choisissable est son
 * <em>intention</em> : sans elle, deux séries voisines se ressemblent, et le choix se fait au
 * hasard du titre.
 */
@DisplayName("Catalogue des séries de questions")
class SerieDeQuestionsTest {

    @ParameterizedTest
    @EnumSource(SerieDeQuestions.class)
    @DisplayName("chaque série porte un code, un titre, une intention et des questions")
    void chaqueSerieEstUtilisable(SerieDeQuestions serie) {
        assertThat(serie.codeSuggere()).isNotBlank();
        assertThat(serie.titre()).isNotBlank();
        assertThat(serie.intention()).isNotBlank();
        assertThat(serie.questions()).isNotEmpty();
        assertThat(serie.questions()).allSatisfy(question -> {
            assertThat(question.code()).isNotBlank();
            assertThat(question.libelle()).isNotBlank();
        });
    }

    @ParameterizedTest
    @EnumSource(SerieDeQuestions.class)
    @DisplayName("le code suggéré est directement utilisable comme code de questionnaire")
    void leCodeSuggereEstMachinable(SerieDeQuestions serie) {
        /*
         * Le pilote reprend ce code tel quel à la création : s'il ne passait pas le contrôle de
         * BrouillonQuestionnaire, la suggestion serait refusée au moment de l'enregistrement.
         */
        assertThat(serie.codeSuggere()).matches("^[A-Z0-9][A-Z0-9-]{1,63}$");
    }

    @ParameterizedTest
    @EnumSource(SerieDeQuestions.class)
    @DisplayName("deux questions d'une même série ne partagent pas leur code")
    void codesDistinctsDansUneSerie(SerieDeQuestions serie) {
        assertThat(serie.questions()).extracting(Question::code).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("une série se retrouve par son code, quelle que soit la casse")
    void parCode() {
        assertThat(SerieDeQuestions.parCode("MPOC-SYMPTOMES"))
                .contains(SerieDeQuestions.MPOC_SYMPTOMES);
        assertThat(SerieDeQuestions.parCode("mpoc-symptomes"))
                .contains(SerieDeQuestions.MPOC_SYMPTOMES);
    }

    @Test
    @DisplayName("un code inconnu ne renvoie rien plutôt qu'une série approchante")
    void parCodeInconnu() {
        assertThat(SerieDeQuestions.parCode("MPOC")).isEmpty();
        assertThat(SerieDeQuestions.parCode("")).isEmpty();
    }

    @Test
    @DisplayName("deux séries ne partagent pas le même code suggéré")
    void codesDistinctsEntreSeries() {
        assertThat(SerieDeQuestions.values())
                .extracting(SerieDeQuestions::codeSuggere)
                .doesNotHaveDuplicates();
    }
}
