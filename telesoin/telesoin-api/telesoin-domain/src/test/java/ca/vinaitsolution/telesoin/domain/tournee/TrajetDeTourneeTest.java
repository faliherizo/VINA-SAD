package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le trajet du jour emporté pour la carte de l'appareil, et sa minimisation (critère 6.4, ADR-0104). */
@DisplayName("Trajet de la tournée (ADR-0104)")
class TrajetDeTourneeTest {

    private static final TrajetDeTournee.Position CLSC = new TrajetDeTournee.Position(48.4489, -68.523);
    private static final UUID PREMIERE = UUID.randomUUID();
    private static final UUID SECONDE = UUID.randomUUID();
    private static final List<TrajetDeTournee.Arret> ARRETS = List.of(
            new TrajetDeTournee.Arret(PREMIERE, new TrajetDeTournee.Position(48.43, -68.54)),
            new TrajetDeTournee.Arret(SECONDE, new TrajetDeTournee.Position(48.455, -68.48)));

    @Test
    @DisplayName("toutes les visites emportées : le trajet reste entier, tracé compris")
    void entier() {
        TrajetDeTournee trajet = new TrajetDeTournee(CLSC, ARRETS, Optional.of("_p~iF~ps|U"));

        assertThat(trajet.restreintA(Set.of(PREMIERE, SECONDE, UUID.randomUUID()))).contains(trajet);
    }

    @Test
    @DisplayName("une visite non emportée est retirée, et le tracé qui y menait avec elle")
    void minimise() {
        TrajetDeTournee trajet = new TrajetDeTournee(CLSC, ARRETS, Optional.of("_p~iF~ps|U"));

        assertThat(trajet.restreintA(Set.of(SECONDE))).hasValueSatisfying(reduit -> {
            assertThat(reduit.arrets()).extracting(TrajetDeTournee.Arret::occurrence).containsExactly(SECONDE);
            assertThat(reduit.trace()).isEmpty();
            assertThat(reduit.depart()).isEqualTo(CLSC);
        });
        assertThat(trajet.restreintA(Set.of())).isEmpty();
    }

    @Test
    @DisplayName("un tracé vide ou absent vaut aucun tracé; sans départ ou sans visite, pas de trajet")
    void regles() {
        assertThat(new TrajetDeTournee(CLSC, ARRETS, Optional.of(" ")).trace()).isEmpty();
        assertThat(new TrajetDeTournee(CLSC, ARRETS, null).trace()).isEmpty();
        assertThatThrownBy(() -> new TrajetDeTournee(null, ARRETS, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TrajetDeTournee(CLSC, null, Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TrajetDeTournee(CLSC, List.of(), Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au moins une visite");
    }
}
