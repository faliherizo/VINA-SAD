package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Grille de prix versionnée (US-630, items 5 à 12)")
class GrilleDePrixTest {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final Instant LE = Instant.parse("2027-01-05T14:00:00Z");

    static PrixDeLItem prix(ItemDuBordereau item, int annee, String cout, Long volume) {
        return new PrixDeLItem(item, annee, Montant.de(cout), volume);
    }

    static GrilleDePrix usagers(List<PrixDeLItem> prix) {
        return new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, prix, 80, LE, "vina");
    }

    @Test
    @DisplayName("donne le prix d'un item pour une année, et rien pour une année non saisie")
    void prixDeLAnnee() {
        GrilleDePrix grille = usagers(List.of(prix(ItemDuBordereau.ITEM_11, 1, "120", 3715L),
                prix(ItemDuBordereau.ITEM_12, 1, "60", 1412L)));
        assertThat(grille.prixDe(ItemDuBordereau.ITEM_11, 1)).map(PrixDeLItem::volume).contains(3715L);
        assertThat(grille.prixDe(ItemDuBordereau.ITEM_11, 2)).isEmpty();
    }

    @Test
    @DisplayName("une saisie ajoute une version; la précédente ne change pas")
    void versionSuivante() {
        GrilleDePrix premiere = usagers(List.of(prix(ItemDuBordereau.ITEM_11, 1, "120", null)));
        GrilleDePrix seconde = premiere.suivante(ModeleDeLicence.UTILISATEURS,
                List.of(prix(ItemDuBordereau.ITEM_5, 1, "72", 72L)), 90, LE.plusSeconds(60), "vina2");
        assertThat(seconde.version()).isEqualTo(2);
        assertThat(seconde.modele()).isEqualTo(ModeleDeLicence.UTILISATEURS);
        assertThat(premiere.prixDe(ItemDuBordereau.ITEM_11, 1)).isPresent();
        assertThat(new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, null, 80, LE, "vina").prix()).isEmpty();
    }

    @Test
    @DisplayName("refuse un item d'un autre modèle : l'un ou l'autre, jamais les deux")
    void unSeulModele() {
        assertThatThrownBy(() -> usagers(List.of(prix(ItemDuBordereau.ITEM_5, 1, "72", null))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle de licence retenu");
    }

    @Test
    @DisplayName("refuse deux prix pour le même item et la même année")
    void doublon() {
        assertThatThrownBy(() -> usagers(List.of(prix(ItemDuBordereau.ITEM_11, 1, "1", null),
                prix(ItemDuBordereau.ITEM_11, 1, "2", null)))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("qu'un prix par année");
    }

    @Test
    @DisplayName("refuse une grille incomplète, une version nulle, un seuil hors bornes")
    void invariantes() {
        assertThatThrownBy(() -> new GrilleDePrix(null, 1, ModeleDeLicence.USAGERS, List.of(), 80, LE, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, null, List.of(), 80, LE, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(), 80, null, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(), 80, LE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(), 80, LE, " "))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 0, ModeleDeLicence.USAGERS, List.of(), 80, LE, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(), 49, LE, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(), 101, LE, "v"))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un prix porte son item, une année de 1 à 20 et un volume positif")
    void unPrix() {
        assertThatThrownBy(() -> new PrixDeLItem(null, 1, Montant.ZERO, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PrixDeLItem(ItemDuBordereau.ITEM_11, 1, null, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PrixDeLItem(ItemDuBordereau.ITEM_11, 0, Montant.ZERO, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PrixDeLItem(ItemDuBordereau.ITEM_11, 21, Montant.ZERO, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PrixDeLItem(ItemDuBordereau.ITEM_11, 1, Montant.ZERO, -1L))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(new PrixDeLItem(ItemDuBordereau.ITEM_11, 20, Montant.ZERO, 0L).annee()).isEqualTo(20);
    }
}
