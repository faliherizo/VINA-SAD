package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.web.VuesDeRapportController.SaisieDeVue;
import org.junit.jupiter.api.Test;

class VuesDeRapportControllerTest {

    private static SaisieDeVue saisieAvecPartage(String partage) {
        return new SaisieDeVue("Ma vue", null, null, null, null, null, null, partage, null);
    }

    @Test
    void unPartageInconnuEstRefuseEnNommantLeChampEtLaValeur() {
        assertThatThrownBy(() -> VuesDeRapportController.partage(saisieAvecPartage("PUBLIC")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Partage inconnu : « PUBLIC ».")
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif())
                        .hasValueSatisfying(motif -> assertThat(motif.cle())
                                .isEqualTo("refus.infrastructure.web.inconnu")));
    }

    @Test
    void sansPartageLaVueEstPersonnelle() {
        assertThat(VuesDeRapportController.partage(saisieAvecPartage(null)).portee())
                .isEqualTo(PorteeDuPartage.PERSONNELLE);
    }
}
