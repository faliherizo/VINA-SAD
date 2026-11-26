package ca.vinaitsolution.telesoin.domain.bdd.journal;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.journal.PeriodeDesTemoins;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Quand;
import java.time.Duration;

/** Étapes de la période de dépôt des témoins du journal (US-522, Devis 16.14, ADR-0135). */
public class EtapesDeLaPeriodeDesTemoins {

    private PeriodeDesTemoins periode;
    private RegleMetierViolee refus;

    @Quand("la période de dépôt des témoins n'est pas réglée")
    public void parDefaut() {
        periode = PeriodeDesTemoins.parDefaut();
    }

    @Quand("la période de dépôt des témoins est réglée à {int} minutes")
    public void reglee(int minutes) {
        try {
            periode = new PeriodeDesTemoins(Duration.ofMinutes(minutes));
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("les témoins sont déposés toutes les {int} minutes")
    public void deposes(int minutes) {
        assertThat(periode.duree()).isEqualTo(Duration.ofMinutes(minutes));
    }

    @Alors("le réglage est refusé : {string}")
    public void refuse(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
