package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.tournee.PreuveDeTerrain;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0118 — ce que la tournée emporte d'un formulaire, et le mécanisme qu'une preuve hors ligne désigne. */
@DisplayName("Adaptateurs des formulaires de terrain et des preuves hors ligne (ADR-0118)")
class AdaptateursDesFormulairesDeTerrainTest {

    private static final Instant LE = Instant.parse("2027-03-01T12:00:00Z");

    @Test
    @DisplayName("un formulaire simple s'emporte avec ses questions, choix et conditions; un autre, sans")
    void formulaires() {
        VersionQuestionnaire simple = new VersionQuestionnaire("CHUTES", 2, "Risque de chute", List.of(
                Question.ouiNon("Q1", "Chute?", true),
                new Question("Q2", "Gravité", "Selon la personne", TypeQuestion.CHOIX_UNIQUE,
                        List.of(new Choix("A", "Légère"), new Choix("B", "Grave")), false,
                        new ConditionAffichage("Q1", Set.of("OUI", "PEUT-ETRE")))), List.of(), LE,
                Destination.INTERVENANT);
        FormulaireDeTournee emporte = AdaptateursDesFormulairesDeTerrain.formulaire(simple);
        assertThat(emporte.remplissable()).isTrue();
        assertThat(emporte.questions()).hasSize(2);
        FormulaireDeTournee.QuestionDeTournee gravite = emporte.questions().get(1);
        assertThat(gravite.aide()).isEqualTo("Selon la personne");
        assertThat(gravite.choix()).extracting(FormulaireDeTournee.ChoixDeTournee::libelle)
                .containsExactly("Légère", "Grave");
        assertThat(gravite.condition().valeursAttendues()).containsExactly("OUI", "PEUT-ETRE");
        assertThat(emporte.questions().getFirst().condition()).isNull();

        VersionQuestionnaire dates = new VersionQuestionnaire("DATES", 1, "Dates", List.of(
                new Question("D", "Quand?", null, TypeQuestion.DATE, List.of(), true)), List.of(), LE,
                Destination.INTERVENANT);
        assertThat(AdaptateursDesFormulairesDeTerrain.formulaire(dates)).satisfies(enLigne -> {
            assertThat(enLigne.remplissable()).isFalse();
            assertThat(enLigne.questions()).isEmpty();
        });
    }

    @Test
    @DisplayName("la preuve hors ligne désigne le mécanisme")
    void mecanisme() {
        assertThat(ConfigurationTournee.mecanisme(null)).isEqualTo(ModeDeConfirmation.PAR_L_INTERVENANT);
        assertThat(ConfigurationTournee.mecanisme(new PreuveDeTerrain(new PreuveDeTerrain.Signature("J", "USAGER",
                null), null))).isEqualTo(ModeDeConfirmation.SIGNATURE_DE_L_USAGER);
        assertThat(ConfigurationTournee.mecanisme(new PreuveDeTerrain(null, new PreuveDeTerrain.Position(1.0, 2.0,
                3.0, null)))).isEqualTo(ModeDeConfirmation.GEOLOCALISATION);
    }
}
