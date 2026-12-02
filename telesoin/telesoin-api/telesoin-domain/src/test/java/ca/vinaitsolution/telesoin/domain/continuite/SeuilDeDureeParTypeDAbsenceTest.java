package ca.vinaitsolution.telesoin.domain.continuite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-584 — le seuil de durée d'un type d'absence choisit ce que la continuité propose (critères 2.7, 5.5, 5.12,
 * ADR-0186) : transfert temporaire au-delà, réaffectation à l'occurrence en deçà, le jour en cours à l'occurrence.
 */
@DisplayName("Continuité : seuil de durée par type d'absence")
class SeuilDeDureeParTypeDAbsenceTest {

    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final SeuilDeTransfertTemporaire CINQ = new SeuilDeTransfertTemporaire(5);
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final MotifDeChangement ABSENCE = MotifDeChangement.de(new IdentifiantValeur(new UUID(4, 1)), null);

    private static JoursDAbsence jours(LocalDate du, LocalDate au) {
        return new JoursDAbsence(du, au);
    }

    @Nested
    @DisplayName("Le seuil")
    class Seuil {

        @Test
        @DisplayName("compte d'un à 365 jours")
        void bornes() {
            assertThat(new SeuilDeTransfertTemporaire(1).jours()).isEqualTo(1);
            assertThat(new SeuilDeTransfertTemporaire(365).jours()).isEqualTo(365);
            assertThatThrownBy(() -> new SeuilDeTransfertTemporaire(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("de 1 à 365 jours");
            assertThatThrownBy(() -> new SeuilDeTransfertTemporaire(366)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se lit de l'attribut du type, ou vaut cinq jours s'il manque ou ne se lit pas")
        void lecture() {
            assertThat(SeuilDeTransfertTemporaire.selon(Optional.of(" 10 ")).jours()).isEqualTo(10);
            assertThat(SeuilDeTransfertTemporaire.selon(Optional.empty()).jours()).isEqualTo(5);
            assertThat(SeuilDeTransfertTemporaire.selon(Optional.of("dix")).jours()).isEqualTo(5);
            assertThatThrownBy(() -> SeuilDeTransfertTemporaire.selon(Optional.of("0")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("est dépassé au-delà de son nombre de jours, non à ce nombre")
        void depasse() {
            assertThat(CINQ.estDepassePar(5)).isFalse();
            assertThat(CINQ.estDepassePar(6)).isTrue();
        }
    }

    @Nested
    @DisplayName("Les jours d'absence")
    class Jours {

        @Test
        @DisplayName("comptent le premier et le dernier jour")
        void nombre() {
            assertThat(jours(LUNDI, LUNDI).nombre()).isEqualTo(1);
            assertThat(jours(LUNDI, LUNDI.plusDays(4)).nombre()).isEqualTo(5);
        }

        @Test
        @DisplayName("ont un premier et un dernier jour, dans l'ordre")
        void ordre() {
            assertThatThrownBy(() -> jours(LUNDI, LUNDI.minusDays(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> jours(null, LUNDI)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> jours(LUNDI, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("La proposition")
    class Proposition {

        @Test
        @DisplayName("en deçà du seuil : réaffecter à l'occurrence sur toute l'absence")
        void courte() {
            PropositionDeContinuite proposition = PropositionDeContinuite.pour(
                    jours(LUNDI.plusDays(1), LUNDI.plusDays(5)), CINQ, LUNDI);
            assertThat(proposition.voie()).isEqualTo(VoieDeContinuite.REAFFECTATION_A_L_OCCURRENCE);
            assertThat(proposition.aLOccurrence()).contains(jours(LUNDI.plusDays(1), LUNDI.plusDays(5)));
            assertThat(proposition.enTransfert()).isEmpty();
        }

        @Test
        @DisplayName("au-delà du seuil, à venir : transfert temporaire sur toute l'absence")
        void longueAVenir() {
            PropositionDeContinuite proposition = PropositionDeContinuite.pour(
                    jours(LUNDI.plusDays(1), LUNDI.plusDays(11)), CINQ, LUNDI);
            assertThat(proposition.voie()).isEqualTo(VoieDeContinuite.TRANSFERT_TEMPORAIRE);
            assertThat(proposition.enTransfert()).contains(jours(LUNDI.plusDays(1), LUNDI.plusDays(11)));
            assertThat(proposition.aLOccurrence()).isEmpty();
        }

        @Test
        @DisplayName("au-delà du seuil, en cours : aujourd'hui à l'occurrence, le transfert dès demain")
        void longueEnCours() {
            PropositionDeContinuite proposition = PropositionDeContinuite.pour(
                    jours(LUNDI.minusDays(3), LUNDI.plusDays(11)), CINQ, LUNDI);
            assertThat(proposition.voie()).isEqualTo(VoieDeContinuite.TRANSFERT_TEMPORAIRE);
            assertThat(proposition.aLOccurrence()).contains(jours(LUNDI, LUNDI));
            assertThat(proposition.enTransfert()).contains(jours(LUNDI.plusDays(1), LUNDI.plusDays(11)));
            assertThat(proposition.absence().nombre()).isEqualTo(15);
        }

        @Test
        @DisplayName("au-delà du seuil, commençant aujourd'hui : aujourd'hui à l'occurrence")
        void longueDesAujourdHui() {
            PropositionDeContinuite proposition = PropositionDeContinuite.pour(
                    jours(LUNDI, LUNDI.plusDays(9)), CINQ, LUNDI);
            assertThat(proposition.aLOccurrence()).contains(jours(LUNDI, LUNDI));
            assertThat(proposition.enTransfert()).contains(jours(LUNDI.plusDays(1), LUNDI.plusDays(9)));
        }

        @Test
        @DisplayName("au-delà du seuil mais finissant aujourd'hui : le jour en cours reste à l'occurrence")
        void longueFinissantAujourdHui() {
            PropositionDeContinuite proposition = PropositionDeContinuite.pour(
                    jours(LUNDI.minusDays(13), LUNDI), CINQ, LUNDI);
            assertThat(proposition.voie()).isEqualTo(VoieDeContinuite.REAFFECTATION_A_L_OCCURRENCE);
            assertThat(proposition.aLOccurrence()).contains(jours(LUNDI, LUNDI));
            assertThat(proposition.enTransfert()).isEmpty();
        }

        @Test
        @DisplayName("une absence terminée ne se propose plus")
        void terminee() {
            assertThatThrownBy(() -> PropositionDeContinuite.pour(jours(LUNDI.minusDays(13), LUNDI.minusDays(1)),
                    CINQ, LUNDI)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("terminée");
        }

        @Test
        @DisplayName("nomme l'absence, le seuil et la voie")
        void complete() {
            assertThatThrownBy(() -> new PropositionDeContinuite(null, CINQ, VoieDeContinuite.TRANSFERT_TEMPORAIRE,
                    null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PropositionDeContinuite(jours(LUNDI, LUNDI), null,
                    VoieDeContinuite.TRANSFERT_TEMPORAIRE, null, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PropositionDeContinuite(jours(LUNDI, LUNDI), CINQ, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            PropositionDeContinuite sansParties = new PropositionDeContinuite(jours(LUNDI, LUNDI), CINQ,
                    VoieDeContinuite.REAFFECTATION_A_L_OCCURRENCE, null, null);
            assertThat(sansParties.aLOccurrence()).isEmpty();
            assertThat(sansParties.enTransfert()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Le transfert temporaire")
    class TransfertTemporaire {

        private static OccurrenceDIntervention occurrence(LocalDate jour) {
            Instant debut = jour.atTime(14, 0).toInstant(ZoneOffset.UTC);
            return new OccurrenceDIntervention(UUID.randomUUID(), new UUID(9, 9), ICI,
                    new IdentifiantEquipe(new UUID(1, 1)), Optional.of(new IdentifiantUsager(new UUID(2, 2))), jour,
                    new Intervalle(debut, debut.plusSeconds(3600)), false, null,
                    List.of(new Participant("inf.a", "pilote", MAINTENANT, null, List.of())));
        }

        private static PerimetreDuTransfert temporaire() {
            return new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(), LUNDI.plusDays(1),
                    Optional.of(LUNDI.plusDays(5)));
        }

        @Test
        @DisplayName("ne vise que les occurrences jusqu'à son dernier jour")
        void borne() {
            PerimetreDuTransfert perimetre = temporaire();
            assertThat(perimetre.estTemporaire()).isTrue();
            assertThat(perimetre.vise(occurrence(LUNDI.plusDays(5)), MAINTENANT)).isTrue();
            assertThat(perimetre.vise(occurrence(LUNDI.plusDays(6)), MAINTENANT)).isFalse();
            PerimetreDuTransfert sansTerme = new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(),
                    LUNDI.plusDays(1), null);
            assertThat(sansTerme.estTemporaire()).isFalse();
            assertThat(sansTerme.vise(occurrence(LUNDI.plusDays(60)), MAINTENANT)).isTrue();
        }

        @Test
        @DisplayName("finit au plus tôt le jour de sa date d'effet")
        void fin() {
            assertThatThrownBy(() -> new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(), LUNDI.plusDays(2),
                    Optional.of(LUNDI.plusDays(1)))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au plus tôt");
            assertThat(new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(), LUNDI, Optional.of(LUNDI))
                    .estTemporaire()).isTrue();
        }

        @Test
        @DisplayName("se rend de celui qui a reçu à celui qui revient, sans terme")
        void retour() {
            PerimetreDuTransfert retour = temporaire().retour(LUNDI.plusDays(6));
            assertThat(retour.sortant()).isEqualTo("inf.b");
            assertThat(retour.entrant()).isEqualTo("inf.a");
            assertThat(retour.dateDEffet()).isEqualTo(LUNDI.plusDays(6));
            assertThat(retour.estTemporaire()).isFalse();
        }

        private static TransfertDeCharge transfert(PerimetreDuTransfert perimetre, Optional<UUID> retourDe) {
            ElementDeCharge passe = new ElementDeCharge(NatureDeCharge.TACHE, new UUID(7, 1), Optional.empty(),
                    "Pansement", Optional.empty());
            ElementDeCharge reste = new ElementDeCharge(NatureDeCharge.TACHE, new UUID(7, 2), Optional.empty(),
                    "Appel", Optional.of("Hors de vos équipes"));
            ElementDeCharge visite = new ElementDeCharge(NatureDeCharge.OCCURRENCE, new UUID(7, 3), Optional.empty(),
                    "Visite", Optional.empty());
            return new TransfertDeCharge(new UUID(6, 1), ICI, perimetre, ABSENCE, Optional.empty(),
                    new Geste("pilote", MAINTENANT), List.of(passe, reste, visite), retourDe);
        }

        @Test
        @DisplayName("rend ce qu'il a fait passer d'un autre module, et cela seulement : les occurrences restent")
        void aRendre() {
            assertThat(transfert(temporaire(), Optional.empty()).aRendre()).containsExactly(new UUID(7, 1));
            assertThat(transfert(temporaire(), null).retourDe()).isEmpty();
        }

        @Test
        @DisplayName("seul un transfert temporaire se rend, et un retour ne se rend pas")
        void seulLeTemporaire() {
            PerimetreDuTransfert sansTerme = new PerimetreDuTransfert("inf.a", "inf.b", Optional.empty(), LUNDI);
            assertThatThrownBy(() -> transfert(sansTerme, Optional.empty()).aRendre())
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("temporaire");
            assertThatThrownBy(() -> transfert(temporaire(), Optional.of(new UUID(6, 9))).aRendre())
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
