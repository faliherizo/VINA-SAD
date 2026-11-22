package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesAzureKeyVault;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesIndisponible;
import com.azure.core.credential.BasicAuthenticationCredential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Choix du service de clés (ADR-0060) : aucun coffre, coffre réel ou bac à sable. Les clients se construisent sans
 * joindre le coffre; le comportement contre le coffre est éprouvé par le contrat du port, sur l'émulateur.
 */
@DisplayName("Choix du service de clés (ADR-0060)")
class ConfigurationDesClesTest {

    private final ConfigurationDesCles configuration = new ConfigurationDesCles();

    @Test
    @DisplayName("sans coffre, le service se dit indisponible plutôt que de chiffrer par une clé de fortune")
    void sansCoffre() {
        assertThat(configuration.serviceDeCles("", false)).isInstanceOf(ServiceDeClesIndisponible.class);
        assertThat(configuration.serviceDeCles(null, true)).isInstanceOf(ServiceDeClesIndisponible.class);
    }

    @Test
    @DisplayName("un coffre réel ou le bac à sable donnent l'adaptateur Azure Key Vault")
    void avecCoffre() {
        assertThat(configuration.serviceDeCles("https://telesoin-cn.vault.azure.net", false))
                .isInstanceOf(ServiceDeClesAzureKeyVault.class);
        assertThat(configuration.serviceDeCles("https://coffre:8443", true))
                .isInstanceOf(ServiceDeClesAzureKeyVault.class);
    }

    @Test
    @DisplayName("le client de cryptographie d'une version de clé se construit pour le coffre comme pour le bac à sable")
    void cryptographie() {
        BasicAuthenticationCredential identite = new BasicAuthenticationCredential("bac-a-sable", "bac-a-sable");
        String version = "https://coffre:8443/keys/telesoin-sq-cn/0123456789abcdef";
        assertThat(ConfigurationDesCles.cryptographie(version, identite, true)).isNotNull();
        assertThat(ConfigurationDesCles.cryptographie(version, identite, false)).isNotNull();
    }
}
