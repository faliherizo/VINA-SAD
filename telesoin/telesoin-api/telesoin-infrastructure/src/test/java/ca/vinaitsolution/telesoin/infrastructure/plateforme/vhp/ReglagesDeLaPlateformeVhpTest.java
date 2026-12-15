package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Réglages de la plateforme VHP : une erreur d'exploitation se voit, un secret ne se voit pas (US-639)")
class ReglagesDeLaPlateformeVhpTest {

    private static final String UN = "0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01";
    private static final String DEUX = "7a1c9f7e-0b7e-4f19-8f43-5d1a0e2b7c02";
    private static final URI VHP = URI.create("https://plateforme-api.exemple.test");
    private static final AccesPlateformeVhp.ClientDeService CLIENT =
            new AccesPlateformeVhp.ClientDeService("vhp-sad-api", "tres-secret");

    @Test
    @DisplayName("les rattachements se lisent d'une seule valeur, espaces et virgule finale tolérés")
    void rattachements() {
        RattachementsVhp lus = RattachementsVhpParConfiguration.lire(" sq-cn = " + UN + " , SQ-AT=" + DEUX + ",");

        assertThat(lus.parEtablissement()).hasSize(2)
                .containsEntry(new IdentifiantEtablissement("SQ-CN"), new LocataireVhp(UUID.fromString(UN)))
                .containsEntry(new IdentifiantEtablissement("SQ-AT"), new LocataireVhp(UUID.fromString(DEUX)));
        assertThat(RattachementsVhpParConfiguration.lire("")).isEqualTo(RattachementsVhp.AUCUN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SQ-CN", "SQ-CN=pas-un-uuid", "=" + UN, "SQ-CN:" + UN})
    @DisplayName("une entrée illisible est refusée en la nommant, jamais ignorée")
    void rattachementIllisible(String reglage) {
        assertThatIllegalArgumentException().isThrownBy(() -> RattachementsVhpParConfiguration.lire(reglage))
                .withMessageContaining(reglage).withMessageContaining("illisible");
    }

    @Test
    @DisplayName("un établissement rattaché deux fois est refusé : lequel des deux tenants vaudrait ?")
    void rattachementDouble() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> RattachementsVhpParConfiguration.lire("SQ-CN=" + UN + ",sq-cn=" + DEUX))
                .withMessageContaining("deux fois");
    }

    @Test
    @DisplayName("le secret n'apparaît pas quand les réglages s'écrivent")
    void secretMasque() {
        assertThat(new AccesPlateformeVhp(VHP, VHP, "SAD", CLIENT).toString()).contains("vhp-sad-api")
                .doesNotContain("tres-secret");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://plateforme-api:8080", "ftp://vhp.exemple.test", "plateforme-api", "https:/x",
        "http:/x"})
    @DisplayName("une adresse en clair hors de la machine est refusée : le secret y passerait")
    void adresseEnClair(String adresse) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AccesPlateformeVhp(URI.create(adresse), VHP, "SAD", CLIENT))
                .withMessageContaining("HTTPS");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AccesPlateformeVhp(VHP, URI.create(adresse), "SAD", CLIENT));
    }

    @Test
    @DisplayName("la machine elle-même est admise en clair, pour les essais")
    void machineElleMeme() {
        assertThatCode(() -> new AccesPlateformeVhp(URI.create("http://localhost:8080"), VHP, "SAD", CLIENT))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    @DisplayName("module, identifiant et secret sont exigés")
    void exiges(String vide) {
        assertThatIllegalArgumentException().isThrownBy(() -> new AccesPlateformeVhp(VHP, VHP, vide, CLIENT));
        assertThatIllegalArgumentException().isThrownBy(() -> new AccesPlateformeVhp.ClientDeService(vide, "s"));
        assertThatIllegalArgumentException().isThrownBy(() -> new AccesPlateformeVhp.ClientDeService("c", vide));
        assertThatThrownBy(() -> new AccesPlateformeVhp(null, VHP, "SAD", CLIENT))
                .isInstanceOf(NullPointerException.class);
    }
}
