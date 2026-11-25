package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.evaluation.SelUniqueDeDeveloppement;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesAzureKeyVault;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesIndisponible;
import com.azure.core.credential.BasicAuthenticationCredential;
import java.security.SecureRandom;
import java.time.Clock;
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

    /** Un sel au coffre sur le double le plus simple : seul le choix de l'implémentation est éprouvé ici. */
    private static final SelsAuCoffre AU_COFFRE = new SelsAuCoffre(new SelsAuCoffre.Dependances(
            new ServiceDeClesIndisponible(), null, null, new SecureRandom()), Clock.systemUTC());

    @Test
    @DisplayName("sel (ADR-0101) : au coffre dès qu'un coffre est configuré, et toujours en production")
    void selAuCoffre() {
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "sel-de-developpement-non-secret", false))
                .isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "", true)).isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, null, true)).isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, " ", false)).isSameAs(AU_COFFRE);
    }

    @Test
    @DisplayName("sel : la variable n'est qu'un repli de développement, refusée en production")
    void selDeDeveloppement() {
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, "sel-de-developpement-non-secret", false))
                .isInstanceOf(SelUniqueDeDeveloppement.class);
        assertThatThrownBy(() -> ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "sel-fourni-par-variable",
                true)).isInstanceOf(IllegalStateException.class).hasMessageContaining("qu'en développement");
    }
}
