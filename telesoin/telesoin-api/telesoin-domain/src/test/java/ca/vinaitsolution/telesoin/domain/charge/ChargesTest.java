package ca.vinaitsolution.telesoin.domain.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critères 5.9 et 5.10 (ADR-0045) : charge de travail planifiée et réalisée, charge de cas rapportée à la cible. */
@DisplayName("Charges de travail et de cas (critères 5.9, 5.10)")
class ChargesTest {

    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final IdentifiantValeur VISITE = new IdentifiantValeur(new UUID(3, 1));
    private static final IdentifiantValeur COORDINATION = new IdentifiantValeur(new UUID(3, 2));
    private static final LocalDate LUNDI = LocalDate.of(2027, 3, 1);

    private static ActiviteDeTravail activite(IdentifiantEquipe equipe, IdentifiantValeur mode, int prevues,
                                              boolean annulee, Set<String> intervenants, Integer realisees) {
        return new ActiviteDeTravail(UUID.randomUUID(), equipe, Optional.of(new IdentifiantUsager(new UUID(1, 1))),
                mode, LUNDI, Duration.ofMinutes(prevues), annulee, intervenants,
                Optional.ofNullable(realisees).map(Duration::ofMinutes));
    }

    @Nested
    @DisplayName("charge de travail (5.9)")
    class Travail {

        @Test
        @DisplayName("l'équipe compte chaque activité une fois; chaque intervenant, celles où il est assigné")
        void calcul() {
            List<ActiviteDeTravail> activites = List.of(
                    activite(SAD, VISITE, 60, false, Set.of("inf.a"), 50),
                    activite(SAD, VISITE, 60, false, Set.of("inf.a", "inf.b"), 60),
                    activite(SAD, COORDINATION, 30, false, Set.of(), null),
                    activite(SAD, VISITE, 45, true, Set.of("inf.b"), null),
                    activite(SAD, VISITE, 40, true, Set.of("inf.b"), 20),
                    activite(NUIT, VISITE, 90, false, Set.of("inf.a", "renfort"), 90));

            ChargeDeTravail charge = ChargeDeTravail.calculer(activites, SAD, Set.of("inf.a", "inf.b", "inf.c"),
                    Set.of());

            assertThat(charge.equipe()).isEqualTo(new Heures(150, 130, 4));
            assertThat(charge.nonAssignees()).isEqualTo(new Heures(30, 0, 1));
            assertThat(charge.parIntervenant()).containsOnlyKeys("inf.a", "inf.b", "inf.c");
            assertThat(charge.parIntervenant().get("inf.a")).isEqualTo(new Heures(210, 200, 3));
            assertThat(charge.parIntervenant().get("inf.b")).isEqualTo(new Heures(60, 80, 2));
            assertThat(charge.parIntervenant().get("inf.c")).isEqualTo(Heures.AUCUNE);
            assertThat(charge.parMode()).containsEntry(VISITE, new Heures(120, 130, 3))
                    .containsEntry(COORDINATION, new Heures(30, 0, 1));
        }

        @Test
        @DisplayName("un intervenant d'une autre équipe venu prêter main-forte a sa ligne")
        void renfort() {
            ChargeDeTravail charge = ChargeDeTravail.calculer(List.of(activite(SAD, VISITE, 60, false,
                    Set.of("renfort"), null)), SAD, Set.of("inf.a"), Set.of());

            assertThat(charge.parIntervenant()).containsOnlyKeys("inf.a", "renfort");
        }

        @Test
        @DisplayName("les heures directes sont celles des modes directs, planifiées comme réalisées")
        void directes() {
            List<ActiviteDeTravail> activites = List.of(
                    activite(SAD, VISITE, 60, false, Set.of("inf.a"), 50),
                    activite(SAD, COORDINATION, 30, false, Set.of("inf.a"), 30),
                    activite(SAD, VISITE, 45, false, Set.of(), null));

            ChargeDeTravail charge = ChargeDeTravail.calculer(activites, SAD, Set.of("inf.a"), Set.of(VISITE));

            assertThat(charge.equipe()).isEqualTo(new Heures(135, 80, 3, 105, 50));
            assertThat(charge.nonAssignees()).isEqualTo(new Heures(45, 0, 1, 45, 0));
            assertThat(charge.parIntervenant().get("inf.a")).isEqualTo(new Heures(90, 80, 2, 60, 50));
            assertThat(charge.parMode()).containsEntry(VISITE, new Heures(105, 50, 2, 105, 50))
                    .containsEntry(COORDINATION, new Heures(30, 30, 1, 0, 0));
        }

        @Test
        @DisplayName("écart et taux de réalisation")
        void heures() {
            assertThat(new Heures(120, 90, 2).ecartEnMinutes()).isEqualTo(-30);
            assertThat(new Heures(120, 90, 2).tauxDeRealisation()).isEqualTo(75);
            assertThat(new Heures(0, 30, 1).tauxDeRealisation()).isEqualTo(-1);
        }

        @Test
        @DisplayName("une activité porte son occurrence, son équipe, son mode, son jour et sa durée")
        void activiteComplete() {
            UUID occurrence = UUID.randomUUID();
            Duration heure = Duration.ofHours(1);
            assertThatThrownBy(() -> new ActiviteDeTravail(null, SAD, null, VISITE, LUNDI, heure, false, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActiviteDeTravail(occurrence, null, null, VISITE, LUNDI, heure, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActiviteDeTravail(occurrence, SAD, null, null, LUNDI, heure, false, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActiviteDeTravail(occurrence, SAD, null, VISITE, null, heure, false, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActiviteDeTravail(occurrence, SAD, null, VISITE, LUNDI, null, false, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            ActiviteDeTravail vide = new ActiviteDeTravail(occurrence, SAD, null, VISITE, LUNDI, heure, false, null, null);
            assertThat(vide.usager()).isEmpty();
            assertThat(vide.intervenants()).isEmpty();
            assertThat(vide.realisee()).isEmpty();
            assertThat(vide.estAssignee()).isFalse();
            assertThat(vide.compte()).isTrue();
        }
    }

    @Nested
    @DisplayName("charge de cas (5.10)")
    class Cas {

        @Test
        @DisplayName("au-delà de la cible, un dépassement; en deçà, des places libres; sans cible, ni l'un ni l'autre")
        void intervenant() {
            ChargeDeLIntervenant chargee = new ChargeDeLIntervenant("inf.a", 32, 25);
            ChargeDeLIntervenant legere = new ChargeDeLIntervenant("inf.b", 10, 25);
            ChargeDeLIntervenant sansCible = new ChargeDeLIntervenant("inf.c", 12, 0);

            assertThat(chargee.depassement()).isEqualTo(7);
            assertThat(chargee.placesLibres()).isZero();
            assertThat(chargee.pourcentage()).isEqualTo(128);
            assertThat(legere.depassement()).isZero();
            assertThat(legere.placesLibres()).isEqualTo(15);
            assertThat(legere.pourcentage()).isEqualTo(40);
            assertThat(sansCible.aUneCible()).isFalse();
            assertThat(sansCible.depassement()).isZero();
            assertThat(sansCible.placesLibres()).isZero();
            assertThat(sansCible.pourcentage()).isEqualTo(-1);
        }

        @Test
        @DisplayName("une charge d'intervenant nomme son intervenant et ne compte rien de négatif")
        void intervenantValide() {
            assertThatThrownBy(() -> new ChargeDeLIntervenant(null, 1, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDeLIntervenant(" ", 1, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDeLIntervenant("inf.a", -1, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDeLIntervenant("inf.a", 1, -1)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un lieu compte ses usagers sans intervenant et son dépassement de capacité")
        void lieu() {
            ChargeDuLieu gaspe = new ChargeDuLieu("GASPE", 120, 100, 75, true);
            ChargeDuLieu sansCible = new ChargeDuLieu("BAIE", 40, 50, 0, false);

            assertThat(gaspe.sansIntervenant()).isEqualTo(20);
            assertThat(gaspe.depassement()).isEqualTo(25);
            assertThat(new ChargeDuLieu("GASPE", 10, 5, 75, false).depassement()).isZero();
            assertThat(sansCible.sansIntervenant()).isZero();
            assertThat(sansCible.depassement()).isZero();
        }

        @Test
        @DisplayName("une charge de lieu nomme son lieu et ne compte rien de négatif")
        void lieuValide() {
            assertThatThrownBy(() -> new ChargeDuLieu(null, 1, 1, 1, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuLieu("", 1, 1, 1, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuLieu("A", -1, 1, 1, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuLieu("A", 1, -1, 1, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuLieu("A", 1, 1, -1, false)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
