package ca.vinaitsolution.telesoin.infrastructure.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — signature personnelle choisie par configuration (ADR-0126)")
class ChoixDeLaSignaturePersonnelleParConfigurationTest {

    @Test
    @DisplayName("par établissement : fournisseur, niveau par défaut ou propre, origine du fournisseur; ailleurs, rien")
    void parEtablissement() {
        var choix = new ChoixDeLaSignaturePersonnelleParConfiguration(Map.of("CN", "vinasign", "AT", "vinasign"),
                NiveauDeSignature.RENFORCE, Map.of("AT", "simple"), Map.of("vinasign", "https://signer.vinasign.ca"));

        var capitale = choix.pour(new IdentifiantEtablissement("CN")).orElseThrow();
        assertThat(capitale.niveau()).isEqualTo(NiveauDeSignature.RENFORCE);
        assertThat(capitale.origine()).isEqualTo("https://signer.vinasign.ca");
        assertThat(choix.pour(new IdentifiantEtablissement("AT")).orElseThrow().niveau()).isEqualTo(NiveauDeSignature.SIMPLE);
        assertThat(choix.pour(new IdentifiantEtablissement("BS"))).isEmpty();
    }

    @Test
    @DisplayName("un fournisseur exigé mais non configuré fait refuser le démarrage")
    void nonConfigure() {
        assertThatThrownBy(() -> new ChoixDeLaSignaturePersonnelleParConfiguration(Map.of("CN", "vinasign"),
                NiveauDeSignature.RENFORCE, Map.of(), Map.of())).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("vinasign");
    }

    @Test
    @DisplayName("US-636 — fournisseur retenu par paramètre : le niveau et l'origine de la configuration; sans origine, "
            + "un refus qui nomme le paramètre")
    void chezUnFournisseurRetenuParParametre() {
        var choix = new ChoixDeLaSignaturePersonnelleParConfiguration(Map.of(), NiveauDeSignature.RENFORCE,
                Map.of("AT", "simple"), Map.of("vinasign", "https://signer.vinasign.ca"));

        var reglage = choix.chez(new IdentifiantEtablissement("AT"), "vinasign");
        assertThat(reglage.niveau()).isEqualTo(NiveauDeSignature.SIMPLE);
        assertThat(reglage.origine()).isEqualTo("https://signer.vinasign.ca");
        assertThat(choix.chez(new IdentifiantEtablissement("CN"), "vinasign").niveau())
                .isEqualTo(NiveauDeSignature.RENFORCE);
        assertThatThrownBy(() -> choix.chez(new IdentifiantEtablissement("CN"), "autre"))
                .isInstanceOf(VoieDeSignatureNonOfferte.class).hasMessageContaining("signaturePersonnelleFournisseur");
    }
}
