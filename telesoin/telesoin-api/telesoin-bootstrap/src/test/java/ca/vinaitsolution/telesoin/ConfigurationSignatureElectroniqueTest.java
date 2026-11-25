package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.support.TransactionTemplate;

@DisplayName("Devis 4.8 — composition du sceau électronique : fournisseur choisi par configuration (ADR-0093)")
class ConfigurationSignatureElectroniqueTest {

    private final ConfigurationSignatureElectronique configuration = new ConfigurationSignatureElectronique();

    private static String pem() throws Exception {
        KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
        generateur.initialize(2048);
        return "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(
                generateur.generateKeyPair().getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
    }

    @Test
    @DisplayName("sans configuration : la signature authentifiée interne, seule offerte")
    void parDefaut() {
        assertThat(configuration.scellementDesSignatures(configuration.fournisseursDeSignatureElectronique(
                new MockEnvironment(), Clock.systemUTC()), null, new TransactionTemplate())).isNotNull();
        assertThat(ConfigurationSignatureElectronique.vinaSign(Binder.get(new MockEnvironment()), Clock.systemUTC()))
                .isEmpty();
    }

    @Test
    @DisplayName("VinaSign configuré est offert, et un établissement peut le retenir")
    void vinaSignConfigure() throws Exception {
        MockEnvironment environnement = new MockEnvironment()
                .withProperty("telesoin.signature-electronique.vinasign.serveur", "https://vinasign.test")
                .withProperty("telesoin.signature-electronique.vinasign.emetteur", "https://vinasign.test")
                .withProperty("telesoin.signature-electronique.vinasign.client-id", "telesoin")
                .withProperty("telesoin.signature-electronique.vinasign.cle-privee", pem())
                .withProperty("telesoin.signature-electronique.vinasign.kid", "cle-1")
                .withProperty("telesoin.signature-electronique.par-etablissement.CN", "vinasign");

        assertThat(ConfigurationSignatureElectronique.vinaSign(Binder.get(environnement), Clock.systemUTC()))
                .map(ServiceDeSignatureElectronique::fournisseur).contains("vinasign");
        assertThat(configuration.fournisseursDeSignatureElectronique(environnement, Clock.systemUTC())
                .pour(new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement("CN")).fournisseur())
                .isEqualTo("vinasign");
    }

    @Test
    @DisplayName("un fournisseur nommé mais non configuré fait refuser le démarrage")
    void nommeNonConfigure() {
        MockEnvironment environnement = new MockEnvironment()
                .withProperty("telesoin.signature-electronique.fournisseur", "vinasign");
        assertThatThrownBy(() -> configuration.fournisseursDeSignatureElectronique(environnement, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("[vinasign]");
        List<ServiceDeSignatureElectronique> interne = List.of(new SignatureAuthentifieeInterne(Clock.systemUTC()));
        assertThatThrownBy(() -> ConfigurationSignatureElectronique.exigerDesFournisseursOfferts(interne, "interne",
                Map.of("CN", "autre"))).isInstanceOf(IllegalStateException.class).hasMessageContaining("autre");
    }
}
