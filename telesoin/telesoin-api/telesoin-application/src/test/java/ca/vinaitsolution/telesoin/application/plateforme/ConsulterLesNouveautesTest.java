package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.LivraisonInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import ca.vinaitsolution.telesoin.domain.plateforme.Nouveautes;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Consulter les nouveautés (FONC-S12)")
class ConsulterLesNouveautesTest {

    private static final VersionDeLApplication VERSION =
            new VersionDeLApplication("0.1.0-SNAPSHOT", Optional.of("5354a8b"), Optional.empty());

    private static NoteDeLivraison note(int jour, String commit) {
        return new NoteDeLivraison(LocalDate.of(2026, 11, jour), commit, "Livraison " + commit, List.of());
    }

    @Test
    @DisplayName("réunit la version servie et les notes, la plus récente d'abord")
    void reunit() {
        ConsulterLesNouveautes consulter = new ConsulterLesNouveautes(() -> VERSION,
                () -> List.of(note(16, "1f50b5d"), note(17, "cd2ac48")));

        Nouveautes nouveautes = consulter.executer();

        assertThat(nouveautes.version()).isEqualTo(VERSION);
        assertThat(nouveautes.notes()).extracting(NoteDeLivraison::commit).containsExactly("cd2ac48", "1f50b5d");
    }

    @Test
    @DisplayName("ne sert pas des notes contradictoires : un commit noté deux fois est refusé")
    void refuseLesDoublons() {
        ConsulterLesNouveautes consulter = new ConsulterLesNouveautes(() -> VERSION,
                () -> List.of(note(16, "1f50b5d"), note(17, "1f50b5d")));

        assertThatThrownBy(consulter::executer).isInstanceOf(LivraisonInvalide.class);
    }
}
