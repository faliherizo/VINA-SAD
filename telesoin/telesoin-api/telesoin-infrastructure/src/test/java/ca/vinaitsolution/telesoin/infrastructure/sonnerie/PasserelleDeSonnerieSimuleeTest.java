package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le bac à sable tient le contrat du port (US-634), consigne ses poussées et reste borné. */
@DisplayName("Passerelle de sonnerie simulée : contrat du port (US-634)")
class PasserelleDeSonnerieSimuleeTest implements ContratDeLaPasserelleDeSonnerie {

    private final PasserelleDeSonnerieSimulee simulee = new PasserelleDeSonnerieSimulee(VoieDeSonnerie.FCM);

    @Override
    public PasserelleDeSonnerie passerelle() {
        return simulee;
    }

    @Override
    public VoieDeSonnerie voieAttendue() {
        return VoieDeSonnerie.FCM;
    }

    @Override
    public JetonDeSonnerie appareilInscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.FCM, "appareil:" + "a".repeat(40));
    }

    @Override
    public JetonDeSonnerie appareilDesinscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.FCM, PasserelleDeSonnerieSimulee.PREFIXE_PERIME + "a".repeat(40));
    }

    @Override
    public Map<String, String> derniereChargeRecue() {
        return simulee.poussees().getLast().signal().chargeUtile();
    }

    @Test
    @DisplayName("les poussées les plus anciennes s'effacent au-delà de la capacité")
    void bornee() {
        for (int rang = 0; rang <= PasserelleDeSonnerieSimulee.CAPACITE; rang++) {
            simulee.pousser(appareilInscrit(), signal(rang == 0 ? SignalDeSonnerie.Geste.TAIRE
                    : SignalDeSonnerie.Geste.SONNER));
        }
        assertThat(simulee.poussees()).hasSize(PasserelleDeSonnerieSimulee.CAPACITE)
                .allSatisfy(poussee -> assertThat(poussee.signal().sonne()).isTrue());
    }
}
