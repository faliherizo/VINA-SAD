package ca.vinaitsolution.telesoin.infrastructure.cles;

import static com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultContainerBuilder.lowkeyVault;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.application.evaluation.ContratDesSelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import com.azure.security.keyvault.keys.KeyServiceVersion;
import com.azure.security.keyvault.keys.cryptography.CryptographyServiceVersion;
import com.github.nagyesta.lowkeyvault.http.management.RecoveryLevel;
import com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultClientFactory;
import com.github.nagyesta.lowkeyvault.testcontainers.LowkeyVaultContainer;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le sel de pseudonymisation au coffre, contre le bac à sable du coffre (émulateur Lowkey Vault en conteneur) : même
 * contrat que le repli de développement et le double en mémoire (ADR-0101). Le sel est enveloppé par la clé maîtresse
 * de l'établissement au coffre; une rotation de la clé ne le perd pas, sa destruction le rend illisible.
 */
@DisplayName("Sel de pseudonymisation au coffre, sur le bac à sable Lowkey Vault — contrat du port (ADR-0101)")
class SelsAuCoffreSurLowkeyVaultTest extends ContratDesSelsDePseudonymisation {

    private static final String IMAGE = "nagyesta/lowkey-vault:3.1.31";
    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private static LowkeyVaultContainer coffre;
    private static ServiceDeClesAzureKeyVault service;

    private final RegistreDesClesEnMemoire registre = new RegistreDesClesEnMemoire();
    private final GererLesCles cles = new GererLesCles(service, registre, Clock.systemUTC(), UUID::randomUUID);
    private final SelsAuCoffre sels = new SelsAuCoffre(new SelsAuCoffre.Dependances(service,
            new SelsEnveloppesEnMemoire(), cles, new SecureRandom()), Clock.systemUTC());

    @BeforeAll
    static void demarrer() {
        coffre = lowkeyVault(IMAGE).build();
        // Le coffre met plus d'une minute à démarrer sur un poste chargé : même délai que les autres conteneurs.
        coffre.withStartupTimeout(Duration.ofMinutes(3));
        coffre.start();
        LowkeyVaultClientFactory clients = coffre.getClientFactory();
        String purgeable = coffre.getVaultBaseUrl("telesoin");
        clients.getLowkeyVaultManagementClient().createVault(URI.create(purgeable),
                RecoveryLevel.RECOVERABLE_AND_PURGEABLE, 90);
        service = new ServiceDeClesAzureKeyVault(clients.getKeyClientBuilderFor(URI.create(purgeable))
                .serviceVersion(KeyServiceVersion.V7_5).buildClient(),
                identifiant -> clients.getCryptoClientBuilderFor(URI.create(purgeable)).keyIdentifier(identifiant)
                        .serviceVersion(CryptographyServiceVersion.V7_5).buildClient(),
                ServiceDeClesAzureKeyVault.OPERATIONS_DU_BAC_A_SABLE);
    }

    @AfterAll
    static void arreter() {
        coffre.stop();
    }

    @Override
    protected SelsDePseudonymisation sels() {
        return sels;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-SEL" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("la clé maîtresse pivote : le sel se relit; il se renouvelle; la clé détruite, il est illisible")
    void cycleDeVieAuCoffre() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation exploitation = new ContexteAutorisation("exploitation", ici, Set.of(),
                Set.of(Role.ROLE_TS_SUPER_ADMIN));
        SelDePseudonymisation premier = sels.courant(ici);

        cles.pivoter(exploitation, ici, "Rotation annuelle");
        assertThat(sels.courant(ici)).as("enveloppé par l'ancienne version, toujours lisible").isEqualTo(premier);

        sels.renouveler(exploitation, ici, "Nouvelle phase d'évaluation");
        assertThat(sels.courant(ici).version()).isEqualTo(2);

        cles.effacer(ici, "exploitation");
        assertThatThrownBy(() -> sels.courant(ici)).isInstanceOf(CleDetruite.class);
    }
}
