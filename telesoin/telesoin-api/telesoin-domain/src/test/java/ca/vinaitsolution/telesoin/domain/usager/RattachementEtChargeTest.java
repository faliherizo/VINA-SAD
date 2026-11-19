package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critères 1.3, 5.10 et 12.1 — rattachement d'un usager et charge de cas d'un territoire. */
@DisplayName("Rattachement des usagers et charge des territoires")
class RattachementEtChargeTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur SAPA = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur SANTE_PHYSIQUE = new IdentifiantValeur(UUID.randomUUID());

    @Nested
    @DisplayName("Rattachement d'un usager")
    class Rattachement {

        @Test
        @DisplayName("un usager non rattaché n'a ni territoire ni programme : rien n'est inventé")
        void aucun() {
            RattachementDeLUsager aucun = RattachementDeLUsager.aucun(USAGER, GASPESIE);

            assertThat(aucun.territoire()).isEmpty();
            assertThat(aucun.programmes()).isEmpty();
            assertThat(new RattachementDeLUsager(USAGER, GASPESIE, null, null)).isEqualTo(aucun);
            assertThat(aucun.rattache(Optional.of("  "), Set.of()).territoire()).as("un code vide n'en est pas un")
                    .isEmpty();
        }

        @Test
        @DisplayName("seul ce qui est choisi de neuf doit être actif : ce qu'on garde ne se revalide pas")
        void choixNouveaux() {
            RattachementDeLUsager precedent = RattachementDeLUsager.aucun(USAGER, GASPESIE)
                    .rattache(Optional.of("haute-gaspesie"), Set.of(SAPA));

            assertThat(precedent.territoire()).contains("HAUTE-GASPESIE");
            RattachementDeLUsager memes = precedent.rattache(Optional.of("HAUTE-GASPESIE"), Set.of(SAPA, SANTE_PHYSIQUE));
            assertThat(memes.territoireChoisiDepuis(precedent)).isEmpty();
            assertThat(memes.programmesAjoutesDepuis(precedent)).containsExactly(SANTE_PHYSIQUE);
            RattachementDeLUsager demenage = precedent.rattache(Optional.of("cote-de-gaspe"), Set.of());
            assertThat(demenage.territoireChoisiDepuis(precedent)).contains("COTE-DE-GASPE");
            assertThat(demenage.programmesAjoutesDepuis(precedent)).isEmpty();
            assertThat(precedent.rattache(Optional.empty(), Set.of()).territoireChoisiDepuis(precedent)).isEmpty();
        }

        @Test
        @DisplayName("un rattachement nomme toujours son usager et son établissement")
        void exigences() {
            assertThatThrownBy(() -> RattachementDeLUsager.aucun(null, GASPESIE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> RattachementDeLUsager.aucun(USAGER, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Charge d'un territoire")
    class Charge {

        @Test
        @DisplayName("la capacité est la somme, par unité, des intervenants multipliés par la cible qui y vaut")
        void capacite() {
            ChargeDuTerritoire baie = new ChargeDuTerritoire("BAIE-DES-CHALEURS", 130, List.of(
                    new ChargeDuTerritoire.Unite("UNITE-BAIE-1", 3, 22),
                    new ChargeDuTerritoire.Unite("UNITE-BAIE-2", 2, 30)));

            assertThat(baie.intervenants()).isEqualTo(5);
            assertThat(baie.capacite()).isEqualTo(126);
            assertThat(baie.depassement()).isEqualTo(4);
            assertThat(baie.capacitePartielle()).isFalse();
        }

        @Test
        @DisplayName("une unité sans cible ne compte pas, et la capacité se dit partielle")
        void sansCible() {
            ChargeDuTerritoire rocher = new ChargeDuTerritoire("ROCHER-PERCE", 10, List.of(
                    new ChargeDuTerritoire.Unite("UNITE-ROCHER-1", 2, 0),
                    new ChargeDuTerritoire.Unite("UNITE-ROCHER-2", 0, 0),
                    new ChargeDuTerritoire.Unite("UNITE-ROCHER-3", 1, 25)));

            assertThat(rocher.capacite()).isEqualTo(25);
            assertThat(rocher.capacitePartielle()).isTrue();
            assertThat(rocher.depassement()).isZero();
        }

        @Test
        @DisplayName("sans aucune cible, aucun dépassement n'est annoncé")
        void aucuneCible() {
            ChargeDuTerritoire vide = new ChargeDuTerritoire("HAUTE-GASPESIE", 50, null);

            assertThat(vide.unites()).isEmpty();
            assertThat(vide.capacite()).isZero();
            assertThat(vide.depassement()).isZero();
            assertThat(vide.capacitePartielle()).isFalse();
        }

        @Test
        @DisplayName("ni usagers, ni intervenants, ni cible négatifs")
        void negatifs() {
            assertThatThrownBy(() -> new ChargeDuTerritoire("T", -1, List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuTerritoire.Unite("U", -1, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChargeDuTerritoire.Unite("U", 0, -1)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
