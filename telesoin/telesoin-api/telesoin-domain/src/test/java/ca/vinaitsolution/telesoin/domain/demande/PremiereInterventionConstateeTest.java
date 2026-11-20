package ca.vinaitsolution.telesoin.domain.demande;

import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.CYCLE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.RECUE;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.acte;
import static ca.vinaitsolution.telesoin.domain.demande.DemandeDeServiceTest.recue;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Lot G — critère 2.3 du Devis (ADR-0043) : le premier service rendu rattaché à une demande en constate la
 * première intervention, sans déclaration à la main; le jalon ne se pose qu'une fois, jamais sur une demande
 * annulée, ni hors de l'intervalle entre la réception et maintenant.
 */
@DisplayName("Première intervention constatée par un service rendu (critère 2.3)")
class PremiereInterventionConstateeTest {

    @Test
    @DisplayName("le premier service rendu pose le jalon, une seule fois")
    void unSeulJalon() {
        DemandeDeService demande = recue();
        var debut = RECUE.plus(Duration.ofHours(2));

        assertThat(demande.constaterPremiereIntervention(debut, acte())).isTrue();
        assertThat(demande.premiereInterventionA()).contains(debut);
        assertThat(demande.constaterPremiereIntervention(debut.plusSeconds(60), acte())).isFalse();
        assertThat(demande.premiereInterventionA()).contains(debut);
    }

    @Test
    @DisplayName("ni demande annulée, ni date absente, avant la réception ou à venir")
    void horsDesBornes() {
        DemandeDeService annulee = recue();
        annulee.transiter(CYCLE, "ANNULER", "Doublon", acte());
        assertThat(annulee.constaterPremiereIntervention(RECUE.plusSeconds(60), acte())).isFalse();

        DemandeDeService demande = recue();
        assertThat(demande.constaterPremiereIntervention(null, acte())).isFalse();
        assertThat(demande.constaterPremiereIntervention(RECUE.minusSeconds(1), acte())).isFalse();
        assertThat(demande.constaterPremiereIntervention(MAINTENANT.plusSeconds(1), acte())).isFalse();
        assertThat(demande.premiereInterventionA()).isEmpty();
    }
}
