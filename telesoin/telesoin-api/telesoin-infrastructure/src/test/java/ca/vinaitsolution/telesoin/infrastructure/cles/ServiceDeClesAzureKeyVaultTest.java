package ca.vinaitsolution.telesoin.infrastructure.cles;

import static com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultContainerBuilder.lowkeyVault;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.cles.ContratDuServiceDeCles;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.azure.security.keyvault.keys.KeyServiceVersion;
import com.azure.security.keyvault.keys.cryptography.CryptographyServiceVersion;
import com.github.nagyesta.lowkeyvault.http.management.RecoveryLevel;
import com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultClientFactory;
import com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultContainer;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Adaptateur Azure Key Vault contre son bac à sable : l'émulateur « Lowkey Vault » en conteneur, qui parle l'API du
 * coffre (création, enveloppe RSA-OAEP-256, versions, suppression et purge). Même contrat que le double en mémoire
 * (ADR-0060). Le coffre réel de l'organisme reste à fixer (QR-19).
 */
@DisplayName("Service de clés Azure Key Vault, sur le bac à sable Lowkey Vault — contrat du port (ADR-0060)")
class ServiceDeClesAzureKeyVaultTest extends ContratDuServiceDeCles {

    private static final String IMAGE = "nagyesta/lowkey-vault:3.1.31";
    private static LowkeyVaultContainer coffre;
    private static ServiceDeClesAzureKeyVault service;
    private static ServiceDeClesAzureKeyVault protege;
    private static final AtomicInteger COMPTEUR = new AtomicInteger();

    @BeforeAll
    static void demarrer() {
        coffre = lowkeyVault(IMAGE).build();
        // Le coffre met plus d'une minute à démarrer sur un poste chargé : même délai que les autres conteneurs.
        coffre.withStartupTimeout(Duration.ofMinutes(3));
        coffre.start();
        LowkeyVaultClientFactory clients = coffre.getClientFactory();
        // Un coffre dont la purge est permise, comme un coffre réel sans protection contre la purge; le coffre par
        // défaut de l'émulateur, lui, refuse la purge, comme un coffre protégé (essai « coffreProtege »).
        String purgeable = coffre.getVaultBaseUrl("telesoin");
        clients.getLowkeyVaultManagementClient().createVault(URI.create(purgeable),
                RecoveryLevel.RECOVERABLE_AND_PURGEABLE, 90);
        service = service(clients, purgeable);
        protege = service(clients, coffre.getDefaultVaultBaseUrl());
    }

    /** Version d'API épinglée, comme en production (ConfigurationDesCles) : l'émulateur s'arrête à la 7.5. */
    private static ServiceDeClesAzureKeyVault service(LowkeyVaultClientFactory clients, String vault) {
        return new ServiceDeClesAzureKeyVault(clients.getKeyClientBuilderFor(URI.create(vault))
                .serviceVersion(KeyServiceVersion.V7_5).buildClient(),
                identifiant -> clients.getCryptoClientBuilderFor(URI.create(vault)).keyIdentifier(identifiant)
                        .serviceVersion(CryptographyServiceVersion.V7_5).buildClient(),
                ServiceDeClesAzureKeyVault.OPERATIONS_DU_BAC_A_SABLE);
    }

    @AfterAll
    static void arreter() {
        coffre.stop();
    }

    @Override
    protected ServiceDeCles service() {
        return service;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-KV" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("le nom de clé au coffre ne garde que lettres, chiffres et traits d'union")
    void nomDeLaCle() {
        assertThat(ServiceDeClesAzureKeyVault.nomDeLaCle(new IdentifiantEtablissement("SQ-CN")))
                .isEqualTo("telesoin-sq-cn");
        assertThat(ServiceDeClesAzureKeyVault.nomDeLaCle(new IdentifiantEtablissement("ab_c.d")))
                .isEqualTo("telesoin-ab-c-d");
    }

    @Test
    @DisplayName("un coffre protégé contre la purge supprime la clé sans la purger : plus rien ne se désenveloppe")
    void coffreProtege() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        var enveloppee = protege.envelopper(ici, new byte[32]);
        protege.detruire(ici);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> protege.desenvelopper(ici, enveloppee))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.cles.CleDetruite.class);
    }

    @Test
    @DisplayName("détruire une clé déjà détruite ne lève pas : la destruction se rejoue sans risque")
    void destructionRejouee() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        service.envelopper(ici, new byte[32]);
        service.detruire(ici);
        service.detruire(ici);
    }
}
