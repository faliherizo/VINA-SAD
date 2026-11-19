package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Définition enrichie conservée en JSON (Liquibase 079, ADR-0032) : aller-retour, absence, altération. */
@DisplayName("Définition enrichie en JSON (lot A3)")
class DefinitionEnrichieJsonTest {

    @Test
    @DisplayName("relit à l'identique ce qu'elle écrit : propriétés, sections, validations, applicabilité")
    void allerRetour() {
        List<Question> questions = List.of(
                new Question("POIDS", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true, null,
                        ProprietesDuChamp.depuis("MESURES", null, null, "MESURE.POIDS")),
                new Question("DOUBLE", "Double", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis("MESURES", "POIDS > 1", "POIDS * 2", null)),
                Question.ouiNon("SIMPLE", "Simple ?", false));
        Applicabilite applicabilite = new Applicabilite(Set.of("INFIRMIERE"), null, null, null, null, Set.of("DOMICILE"));
        String colonne = DefinitionEnrichieJson.ecrire(questions, List.of(Section.repetable("MESURES", "Mesures", 3)),
                List.of(ValidationCroisee.depuis("V", "POIDS < 500", "Corrigez le poids.", "POIDS")), applicabilite);

        DefinitionEnrichieJson.Lue lue = DefinitionEnrichieJson.lire(colonne);

        assertThat(lue.proprietesDe("DOUBLE")).isEqualTo(questions.get(1).proprietes());
        assertThat(lue.proprietesDe("POIDS").source()).isEqualTo("MESURE.POIDS");
        assertThat(lue.proprietesDe("SIMPLE")).isEqualTo(ProprietesDuChamp.AUCUNE);
        assertThat(lue.sections()).containsExactly(Section.repetable("MESURES", "Mesures", 3));
        assertThat(lue.validations()).singleElement()
                .satisfies(validation -> assertThat(validation.expression().source()).isEqualTo("POIDS < 500"));
        assertThat(lue.applicabilite()).isEqualTo(applicabilite);
    }

    @Test
    @DisplayName("n'écrit rien pour une définition du moteur d'origine, et la relit comme telle")
    void origine() {
        assertThat(DefinitionEnrichieJson.ecrire(List.of(Question.ouiNon("Q", "Q ?", true)), List.of(), List.of(),
                Applicabilite.UNIVERSELLE)).isNull();
        assertThat(DefinitionEnrichieJson.lire(null)).isEqualTo(DefinitionEnrichieJson.Lue.AUCUNE);
        assertThat(DefinitionEnrichieJson.lire(" ")).isEqualTo(DefinitionEnrichieJson.Lue.AUCUNE);
    }

    @Test
    @DisplayName("refuse une colonne altérée plutôt que de l'ignorer, et signale un document inécrivable")
    void alteration() {
        assertThatThrownBy(() -> DefinitionEnrichieJson.lire("{pas du json"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("illisible");
        assertThatThrownBy(() -> DocumentsJson.ecrire(new Object()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("impossible à écrire");
        assertThat(DocumentsJson.lire("{\"A\":\"1\"}", new TypeReference<Map<String, String>>() {
        })).containsEntry("A", "1");
    }
}
