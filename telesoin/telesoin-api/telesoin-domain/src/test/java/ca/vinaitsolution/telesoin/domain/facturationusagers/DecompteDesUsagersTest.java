package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Règle de décompte des usagers facturables (US-630, entra-id.md B.2)")
class DecompteDesUsagersTest {

    static final MoisDeFacturation MARS = MoisDeFacturation.de("2027-03");

    static IdentifiantUsager usager(int rang) {
        return new IdentifiantUsager(new UUID(0x630, rang));
    }

    static SuiviDuMois suivi(int episode, int usager, LocalDate debut, LocalDate fin, PeriodeSuspendue... pauses) {
        return new SuiviDuMois(new UUID(0xE, episode), usager(usager), debut, fin, List.of(pauses));
    }

    static UUID episode(int rang) {
        return new UUID(0xE, rang);
    }

    @Nested
    @DisplayName("un suivi lu pour le mois")
    class UnSuivi {

        @Test
        @DisplayName("est ouvert de son premier à son dernier jour")
        void ouvert() {
            SuiviDuMois suivi = suivi(1, 1, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 20));
            assertThat(suivi.estOuvertLe(LocalDate.of(2027, 3, 9))).isFalse();
            assertThat(suivi.estOuvertLe(LocalDate.of(2027, 3, 10))).isTrue();
            assertThat(suivi.estOuvertLe(LocalDate.of(2027, 3, 20))).isTrue();
            assertThat(suivi.estOuvertLe(LocalDate.of(2027, 3, 21))).isFalse();
            assertThat(suivi.commenceDans(MARS)).isTrue();
            assertThat(suivi.finitDans(MARS)).isTrue();
            assertThat(suivi(2, 1, LocalDate.of(2027, 1, 1), null).finitDans(MARS)).isFalse();
        }

        @Test
        @DisplayName("n'a pas de jour actif s'il est suspendu tout le mois")
        void suspenduToutLeMois() {
            SuiviDuMois suspendu = suivi(1, 1, LocalDate.of(2027, 1, 1), null,
                    new PeriodeSuspendue(LocalDate.of(2027, 2, 28), null));
            assertThat(suspendu.aUnJourActifDans(MARS)).isFalse();
            SuiviDuMois reactive = suivi(1, 1, LocalDate.of(2027, 1, 1), null,
                    new PeriodeSuspendue(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)));
            assertThat(reactive.aUnJourActifDans(MARS)).isTrue();
            SuiviDuMois suspenduLeDernierJour = suivi(1, 1, LocalDate.of(2027, 1, 1), null,
                    new PeriodeSuspendue(LocalDate.of(2027, 3, 31), null));
            assertThat(suspenduLeDernierJour.aUnJourActifDans(MARS)).isTrue();
            assertThat(suivi(1, 1, LocalDate.of(2027, 4, 1), null).aUnJourActifDans(MARS)).isFalse();
        }

        @Test
        @DisplayName("refuse une clôture avant le début, une suspension à rebours, un suivi sans usager")
        void refus() {
            assertThatThrownBy(() -> suivi(1, 1, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 9)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuiviDuMois(null, usager(1), LocalDate.MIN, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuiviDuMois(episode(1), null, LocalDate.MIN, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SuiviDuMois(episode(1), usager(1), null, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new SuiviDuMois(episode(1), usager(1), LocalDate.MIN, null, null).suspensions()).isEmpty();
            assertThatThrownBy(() -> new PeriodeSuspendue(LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 1)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PeriodeSuspendue(null, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("compte les actifs au début et à la fin, les nouveaux et les terminés, par usager distinct")
    void effectifs() {
        List<SuiviDuMois> suivis = List.of(
                suivi(1, 1, LocalDate.of(2027, 1, 1), null),
                suivi(2, 2, LocalDate.of(2027, 3, 5), null),
                suivi(3, 3, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 15)),
                suivi(4, 4, LocalDate.of(2027, 3, 2), LocalDate.of(2027, 3, 9)),
                // un usager dont un suivi finit et l'autre commence le même mois n'est ni nouveau ni terminé
                suivi(5, 5, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 10)),
                suivi(6, 5, LocalDate.of(2027, 3, 11), null));

        EffectifsDuMois effectifs = DecompteDesUsagers.du(MARS, suivis, Map.of()).effectifs();

        assertThat(effectifs.actifsAuDebut()).isEqualTo(3);
        assertThat(effectifs.nouveaux()).isEqualTo(2);
        assertThat(effectifs.termines()).isEqualTo(2);
        assertThat(effectifs.actifsALaFin()).isEqualTo(3);
        assertThat(effectifs.facturablesLongTerme()).isEqualTo(5);
        assertThat(effectifs.facturablesCourtTerme()).isZero();
    }

    @Test
    @DisplayName("un suivi clos avant le mois n'est ni actif, ni nouveau, ni terminé, ni facturable")
    void closAvantLeMois() {
        DecompteDesUsagers.Decompte decompte = DecompteDesUsagers.du(MARS,
                List.of(suivi(1, 1, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 2, 20))), Map.of());

        assertThat(decompte.effectifs()).isEqualTo(new EffectifsDuMois(0, 0, 0, 0, 0, 0, 0));
        assertThat(decompte.facturables()).isEmpty();
    }

    @Test
    @DisplayName("un usager compte une fois; suivi en court et en long terme le même mois, il compte en long terme")
    void doublons() {
        List<SuiviDuMois> suivis = List.of(
                suivi(1, 1, LocalDate.of(2027, 3, 1), LocalDate.of(2027, 3, 10)),
                suivi(2, 1, LocalDate.of(2027, 3, 11), null),
                suivi(3, 2, LocalDate.of(2027, 3, 1), null),
                suivi(4, 2, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 27)));
        Map<UUID, TypeDeSuivi> types = Map.of(episode(1), TypeDeSuivi.COURT_TERME, episode(2), TypeDeSuivi.LONG_TERME,
                episode(3), TypeDeSuivi.COURT_TERME);

        DecompteDesUsagers.Decompte decompte = DecompteDesUsagers.du(MARS, suivis, types);

        assertThat(decompte.facturables()).containsExactly(
                new UsagerFacturable(usager(1), TypeDeSuivi.LONG_TERME, false),
                new UsagerFacturable(usager(2), TypeDeSuivi.COURT_TERME, false));
        assertThat(decompte.effectifs().facturablesCourtTerme()).isEqualTo(1);
        assertThat(decompte.effectifs().facturablesLongTerme()).isEqualTo(1);
        assertThat(decompte.effectifs().facturablesDe(TypeDeSuivi.COURT_TERME)).isEqualTo(1);
    }

    @Test
    @DisplayName("un épisode sans type déclaré est long terme")
    void sansDeclaration() {
        assertThat(DecompteDesUsagers.du(MARS, List.of(suivi(1, 1, LocalDate.of(2027, 3, 1), null)), Map.of())
                .facturables()).containsExactly(new UsagerFacturable(usager(1), TypeDeSuivi.LONG_TERME, false));
    }

    @Test
    @DisplayName("un usager suspendu tout le mois n'est pas facturable, mais reste actif")
    void suspendu() {
        DecompteDesUsagers.Decompte decompte = DecompteDesUsagers.du(MARS, List.of(suivi(1, 1,
                LocalDate.of(2027, 1, 1), null, new PeriodeSuspendue(LocalDate.of(2027, 2, 20), null))), Map.of());
        assertThat(decompte.facturables()).isEmpty();
        assertThat(decompte.effectifs().actifsAuDebut()).isEqualTo(1);
    }

    @Test
    @DisplayName("un court terme qui dépasse trois mois devient long terme le mois suivant, et la ligne le dit")
    void bascule() {
        Map<UUID, TypeDeSuivi> types = Map.of(episode(1), TypeDeSuivi.COURT_TERME);
        // commencé le 10 novembre : il dépasse trois mois le 11 février, et bascule à partir de mars.
        SuiviDuMois long_ = suivi(1, 1, LocalDate.of(2026, 11, 10), null);
        assertThat(DecompteDesUsagers.du(MoisDeFacturation.de("2027-02"), List.of(long_), types).facturables())
                .containsExactly(new UsagerFacturable(usager(1), TypeDeSuivi.COURT_TERME, false));
        DecompteDesUsagers.Decompte mars = DecompteDesUsagers.du(MARS, List.of(long_), types);
        assertThat(mars.facturables()).containsExactly(new UsagerFacturable(usager(1), TypeDeSuivi.LONG_TERME, true));
        assertThat(mars.effectifs().basculesEnLongTerme()).isEqualTo(1);
        // commencé le 1er décembre : il dépasse le 2 mars, et reste court terme en mars.
        SuiviDuMois juste = suivi(1, 1, LocalDate.of(2026, 12, 1), null);
        assertThat(DecompteDesUsagers.aDepasseLeCourtTerme(juste, MARS)).isFalse();
    }
}
