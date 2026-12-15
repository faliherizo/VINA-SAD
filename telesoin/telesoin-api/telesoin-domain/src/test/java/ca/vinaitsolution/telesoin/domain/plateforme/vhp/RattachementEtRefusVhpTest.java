package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Rattachement d'un établissement à un tenant VHP, et ses refus (US-639)")
class RattachementEtRefusVhpTest {

    private static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));

    @Test
    @DisplayName("seul un établissement nommé a un tenant; la correspondance ne change plus une fois lue")
    void correspondance() {
        Map<IdentifiantEtablissement, LocataireVhp> source = new HashMap<>();
        source.put(new IdentifiantEtablissement("SQ-CN"), TENANT);
        RattachementsVhp rattachements = new RattachementsVhp(source);
        source.clear();

        assertThat(rattachements.locataireDe(new IdentifiantEtablissement("SQ-CN"))).contains(TENANT);
        assertThat(rattachements.locataireDe(new IdentifiantEtablissement("SQ-AT"))).isEmpty();
        assertThat(RattachementsVhp.AUCUN.locataireDe(new IdentifiantEtablissement("SQ-CN"))).isEmpty();
    }

    @Test
    @DisplayName("un tenant s'écrit comme la plateforme le désigne, et n'est jamais absent")
    void tenant() {
        assertThat(TENANT).hasToString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01");
        assertThatNullPointerException().isThrownBy(() -> new LocataireVhp(null));
    }

    @Test
    @DisplayName("les deux refus se distinguent par leur code, leur message et ce qu'il reste à faire")
    void refus() {
        assertThat(AccesVhpRefuse.inactif()).hasMessageContaining("n'est pas activé")
                .hasMessageContaining("administration de votre établissement");
        assertThat(AccesVhpRefuse.inactif().estPassager()).isFalse();
        assertThat(AccesVhpRefuse.inactif().code()).isEqualTo("erreur.module-vhp-inactif");
        assertThat(AccesVhpRefuse.inactif().issue()).isEqualTo("module-vhp-inactif");
        assertThat(AccesVhpRefuse.inverifiable()).hasMessageContaining("Réessayez dans quelques minutes");
        assertThat(AccesVhpRefuse.inverifiable().estPassager()).isTrue();
        assertThat(AccesVhpRefuse.inverifiable().code()).isEqualTo("erreur.module-vhp-inverifiable");
    }

    @Test
    @DisplayName("une publication impossible garde sa cause pour le journal")
    void publicationImpossible() {
        IllegalStateException cause = new IllegalStateException("panne");
        assertThat(new PublicationVhpImpossible("refusée", cause)).hasMessage("refusée").hasCause(cause);
        assertThat(new PublicationVhpImpossible("refusée")).hasNoCause();
    }
}
