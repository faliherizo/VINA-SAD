package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link PasserelleDeSonnerie} (US-634, ADR-0251), joué contre le bac à sable et contre chaque
 * adaptateur réel face à son simulateur : une poussée acceptée est remise, un appareil désinscrit rend un jeton
 * périmé — jamais une exception —, et ce qui arrive à l'appareil est la charge utile sans contenu clinique.
 */
interface ContratDeLaPasserelleDeSonnerie {

    Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    UUID APPEL = UUID.fromString("0bd6c2f4-5b1e-4f3c-9a4e-3f4b8d2a1c11");

    PasserelleDeSonnerie passerelle();

    VoieDeSonnerie voieAttendue();

    /** Un appareil que la voie connaît. */
    JetonDeSonnerie appareilInscrit();

    /** Un appareil que la voie dit désinscrit. */
    JetonDeSonnerie appareilDesinscrit();

    /** La charge utile que l'appareil a reçue à la dernière poussée, telle que la voie la lui remet. */
    Map<String, String> derniereChargeRecue();

    default SignalDeSonnerie signal(SignalDeSonnerie.Geste geste) {
        return new SignalDeSonnerie(APPEL, geste, true, MAINTENANT.plusSeconds(120));
    }

    @Test
    default void laVoieEstCelleAnnoncee() {
        assertThat(passerelle().voie()).isEqualTo(voieAttendue());
    }

    @Test
    default void unAppareilInscritRecoitLaPousseeSansContenuClinique() {
        IssueDeSonnerie issue = passerelle().pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));

        assertThat(issue).isInstanceOf(IssueDeSonnerie.Remise.class);
        assertThat(derniereChargeRecue()).containsExactlyInAnyOrderEntriesOf(
                signal(SignalDeSonnerie.Geste.SONNER).chargeUtile());
    }

    @Test
    default void taireSePousseCommeSonner() {
        assertThat(passerelle().pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.TAIRE)))
                .isInstanceOf(IssueDeSonnerie.Remise.class);
        assertThat(derniereChargeRecue()).containsEntry("geste", "TAIRE");
    }

    @Test
    default void unAppareilDesinscritRendUnJetonPerimeSansException() {
        assertThat(passerelle().pousser(appareilDesinscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isInstanceOf(IssueDeSonnerie.JetonPerime.class);
    }
}
