package ca.vinaitsolution.telesoin.domain.mesure;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Machine à états des occurrences attendues — décision d'architecture AD-04.
 *
 * <p>C'est le test qui démontre la réponse à la question 5 de l'avis : distinguer une mesure non
 * prise d'une mesure prise mais non transmise.
 */
@DisplayName("Occurrence de mesure attendue")
class MesureAttendueTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant ECHEANCE = Instant.parse("2027-11-15T08:00:00Z");
    private static final Duration TOLERANCE = Duration.ofHours(2);

    private MesureAttendue occurrence() {
        return MesureAttendue.planifier(new PlanificationMesure(
                USAGER, ETABLISSEMENT, Parametre.POIDS, ECHEANCE, TOLERANCE, 1));
    }

    private Mesure mesureDePoids(Instant priseA, Instant recueA) {
        return Mesure.automatique(USAGER, ETABLISSEMENT, Parametre.POIDS, new BigDecimal("78.4"),
                priseA, recueA, "BAL-0001");
    }

    @Test
    @DisplayName("naît planifiée, avec une fenêtre centrée sur son échéance")
    void naitPlanifiee() {
        MesureAttendue attendue = occurrence();

        assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.PLANIFIEE);
        assertThat(attendue.fenetre().debut()).isEqualTo(ECHEANCE.minus(TOLERANCE));
        assertThat(attendue.fenetre().fin()).isEqualTo(ECHEANCE.plus(TOLERANCE));
    }

    @Nested
    @DisplayName("Mesure reçue à temps")
    class ADeTemps {

        @Test
        @DisplayName("est satisfaite lorsque la mesure tombe dans la fenêtre")
        void estSatisfaite() {
            MesureAttendue attendue = occurrence();
            Instant priseA = ECHEANCE.plus(Duration.ofMinutes(10));

            boolean rattachee = attendue.rapprocher(mesureDePoids(priseA, priseA), priseA);

            assertThat(rattachee).isTrue();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.SATISFAITE);
            assertThat(attendue.basculeRetroactiveA()).isEmpty();
        }

        @Test
        @DisplayName("refuse une mesure prise hors de la fenêtre de tolérance")
        void refuseHorsFenetre() {
            MesureAttendue attendue = occurrence();
            Instant priseA = ECHEANCE.plus(Duration.ofHours(5));

            boolean rattachee = attendue.rapprocher(mesureDePoids(priseA, priseA), priseA);

            assertThat(rattachee).isFalse();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.PLANIFIEE);
        }

        @Test
        @DisplayName("refuse une mesure d'un autre paramètre")
        void refuseUnAutreParametre() {
            MesureAttendue attendue = occurrence();
            Instant priseA = ECHEANCE;
            Mesure temperature = Mesure.automatique(USAGER, ETABLISSEMENT, Parametre.TEMPERATURE,
                    new BigDecimal("37.1"), priseA, priseA, "THE-0001");

            assertThat(attendue.rapprocher(temperature, priseA)).isFalse();
        }
    }

    @Nested
    @DisplayName("Échéance dépassée")
    class Echue {

        @Test
        @DisplayName("devient non prise lorsque la fenêtre se referme sans donnée")
        void devientNonPrise() {
            MesureAttendue attendue = occurrence();
            Instant apres = ECHEANCE.plus(Duration.ofHours(3));

            assertThat(attendue.echoir(apres)).isTrue();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.NON_PRISE);
        }

        @Test
        @DisplayName("ne bascule pas tant que la fenêtre est encore ouverte")
        void neBasculePasTropTot() {
            MesureAttendue attendue = occurrence();

            assertThat(attendue.echoir(ECHEANCE.plus(Duration.ofMinutes(30)))).isFalse();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.PLANIFIEE);
        }

        @Test
        @DisplayName("n'échoit pas deux fois")
        void nEchoitPasDeuxFois() {
            MesureAttendue attendue = occurrence();
            Instant apres = ECHEANCE.plus(Duration.ofHours(3));
            attendue.echoir(apres);

            assertThat(attendue.echoir(apres.plus(Duration.ofHours(1)))).isFalse();
        }
    }

    @Nested
    @DisplayName("Retransmission différée — le cœur de la question 5")
    class RetransmissionDifferee {

        @Test
        @DisplayName("bascule rétroactivement de non prise à prise mais non transmise")
        void basculeRetroactivement() {
            MesureAttendue attendue = occurrence();
            Instant echec = ECHEANCE.plus(Duration.ofHours(3));
            attendue.echoir(echec);
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.NON_PRISE);

            // Trois jours plus tard, la passerelle revient en ligne et retransmet une mesure
            // dont l'HEURE DE PRISE tombe dans la fenêtre : l'usager avait bien pris sa mesure.
            Instant priseA = ECHEANCE.plus(Duration.ofMinutes(20));
            Instant recueA = ECHEANCE.plus(Duration.ofDays(3));

            boolean rattachee = attendue.rapprocher(mesureDePoids(priseA, recueA), recueA);

            assertThat(rattachee).isTrue();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.PRISE_NON_TRANSMISE);
            assertThat(attendue.basculeRetroactiveA()).contains(recueA);
        }

        @Test
        @DisplayName("la bascule est tracée séparément de la résolution initiale")
        void laBasculeEstTracee() {
            MesureAttendue attendue = occurrence();
            Instant echec = ECHEANCE.plus(Duration.ofHours(3));
            attendue.echoir(echec);
            Instant recueA = ECHEANCE.plus(Duration.ofDays(3));
            attendue.rapprocher(mesureDePoids(ECHEANCE, recueA), recueA);

            assertThat(attendue.resolueA()).contains(echec);
            assertThat(attendue.basculeRetroactiveA()).contains(recueA);
        }

        @Test
        @DisplayName("compte comme transmise dans le taux de complétude, contrairement à une mesure non prise")
        void compteCommeTransmise() {
            assertThat(StatutMesureAttendue.PRISE_NON_TRANSMISE.compteCommeTransmise()).isTrue();
            assertThat(StatutMesureAttendue.NON_PRISE.compteCommeTransmise()).isFalse();
        }

        @Test
        @DisplayName("une occurrence déjà satisfaite n'est pas modifiée par une mesure tardive")
        void uneOccurrenceSatisfaiteNeBougePlus() {
            MesureAttendue attendue = occurrence();
            attendue.rapprocher(mesureDePoids(ECHEANCE, ECHEANCE), ECHEANCE);

            boolean rattachee = attendue.rapprocher(
                    mesureDePoids(ECHEANCE.plusSeconds(60), ECHEANCE.plus(Duration.ofDays(1))),
                    ECHEANCE.plus(Duration.ofDays(1)));

            assertThat(rattachee).isFalse();
            assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.SATISFAITE);
        }
    }

    @Test
    @DisplayName("une occurrence annulée ne compte ni comme prise ni comme manquée")
    void annulation() {
        MesureAttendue attendue = occurrence();
        attendue.annuler(ECHEANCE);

        assertThat(attendue.statut()).isEqualTo(StatutMesureAttendue.ANNULEE);
        assertThat(attendue.statut().estResolue()).isTrue();
        assertThat(attendue.statut().compteCommeTransmise()).isFalse();
    }
}
