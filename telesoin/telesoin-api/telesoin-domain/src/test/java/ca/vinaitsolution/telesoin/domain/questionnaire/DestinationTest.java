package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Destination d'un formulaire (DYN-07)")
class DestinationTest {

    private static final Instant T0 = Instant.parse("2027-01-01T00:00:00Z");
    private static final List<Question> QUESTIONS = List.of(Question.ouiNon("CHUTE", "Chute?", true));

    private static VersionQuestionnaire version(Destination destination) {
        return new VersionQuestionnaire("GRILLE", 1, "Grille", QUESTIONS, List.of(), T0, destination);
    }

    @Test
    @DisplayName("une version porte toujours sa destination; par défaut, l'usager")
    void obligatoire() {
        assertThatThrownBy(() -> version(null)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("destination");
        assertThat(new VersionQuestionnaire("Q", 1, "Q", QUESTIONS, T0).destination()).isEqualTo(Destination.USAGER);
        assertThat(new VersionQuestionnaire("Q", 1, "Q", QUESTIONS, List.of(), T0).destination())
                .isEqualTo(Destination.USAGER);
    }

    @Test
    @DisplayName("une réponse venue de l'autre destination est refusée, en nommant la bonne")
    void exigerDestination() {
        assertThatCode(() -> version(Destination.INTERVENANT).exigerDestination(Destination.INTERVENANT))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> version(Destination.INTERVENANT).exigerDestination(Destination.USAGER))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("l'intervenant");
        assertThatThrownBy(() -> version(Destination.USAGER).exigerDestination(Destination.INTERVENANT))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("l'usager");
    }

    @Test
    @DisplayName("le brouillon reprend sa destination conservée, l'usager à défaut, et la transmet à la publication")
    void brouillon() {
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.reconstituer("GRILLE",
                new IdentifiantEtablissement("SQ-GIM"), "Grille", QUESTIONS, "pilote", T0);
        assertThat(brouillon.destineA(null).destination()).isEqualTo(Destination.USAGER);
        assertThat(brouillon.destineA(Destination.INTERVENANT).publier(2, T0).destination())
                .isEqualTo(Destination.INTERVENANT);
        assertThatThrownBy(() -> brouillon.destiner(null, "pilote", T0)).isInstanceOf(RegleMetierViolee.class);
        brouillon.destiner(Destination.USAGER, "pilote", T0.plusSeconds(1));
        assertThat(brouillon.modifieA()).isEqualTo(T0.plusSeconds(1));
    }
}
