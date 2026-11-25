package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.evaluation.SelUniqueDeDeveloppement;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesAzureKeyVault;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesIndisponible;
import com.azure.core.credential.BasicAuthenticationCredential;
import com.azure.core.credential.TokenCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.security.keyvault.keys.KeyClient;
import com.azure.security.keyvault.keys.KeyClientBuilder;
import com.azure.security.keyvault.keys.KeyServiceVersion;
import com.azure.security.keyvault.keys.cryptography.CryptographyClient;
import com.azure.security.keyvault.keys.cryptography.CryptographyClientBuilder;
import com.azure.security.keyvault.keys.cryptography.CryptographyServiceVersion;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Service de clés et chiffrement au repos (Devis 16.8, 16.10, 22.4; ADR-0060).
 *
 * <p>Sans coffre ({@code telesoin.cles.coffre} vide), le chiffrement est indisponible et le dit; la production exige
 * le coffre au démarrage ({@code TELESOIN_COFFRE_DE_CLES}). Contre un coffre réel, l'identité gérée de la plateforme
 * s'authentifie; contre le bac à sable ({@code telesoin.cles.bac-a-sable=true}), l'émulateur Lowkey Vault accepte
 * une identité factice et n'est pas un domaine *.vault.azure.net. La version d'API est épinglée : un changement de
 * version du coffre est un choix délibéré, éprouvé d'abord sur le bac à sable.
 */
@Configuration
public class ConfigurationDesCles {

    @Bean
    public ServiceDeCles serviceDeCles(@Value("${telesoin.cles.coffre:}") String coffre,
                                       @Value("${telesoin.cles.bac-a-sable:false}") boolean bacASable) {
        if (coffre == null || coffre.isBlank()) {
            return new ServiceDeClesIndisponible();
        }
        TokenCredential identite = bacASable ? new BasicAuthenticationCredential("bac-a-sable", "bac-a-sable")
                : new DefaultAzureCredentialBuilder().build();
        KeyClientBuilder cles = new KeyClientBuilder().vaultUrl(coffre).credential(identite)
                .serviceVersion(KeyServiceVersion.V7_5);
        if (bacASable) {
            cles.disableChallengeResourceVerification();
        }
        KeyClient client = cles.buildClient();
        return new ServiceDeClesAzureKeyVault(client, identifiant -> cryptographie(identifiant, identite, bacASable),
                bacASable ? ServiceDeClesAzureKeyVault.OPERATIONS_DU_BAC_A_SABLE
                        : ServiceDeClesAzureKeyVault.OPERATIONS_DU_COFFRE);
    }

    /** Le client de cryptographie d'une version de clé : les opérations se font au coffre. */
    static CryptographyClient cryptographie(String identifiant, TokenCredential identite, boolean bacASable) {
        CryptographyClientBuilder cryptographie = new CryptographyClientBuilder().keyIdentifier(identifiant)
                .credential(identite).serviceVersion(CryptographyServiceVersion.V7_5);
        if (bacASable) {
            cryptographie.disableChallengeResourceVerification();
        }
        return cryptographie.buildClient();
    }

    @Bean
    public GererLesCles gererLesCles(ServiceDeCles service, RegistreDesCles registre, Clock horloge) {
        return new GererLesCles(service, registre, horloge, UUID::randomUUID);
    }

    /** Le sel de pseudonymisation au coffre, un par établissement (Devis 16.10; ADR-0101). */
    @Bean
    public SelsAuCoffre selsAuCoffre(ServiceDeCles service, DepotSelsEnveloppes depot, GererLesCles cles,
                                     Clock horloge) {
        return new SelsAuCoffre(new SelsAuCoffre.Dependances(service, depot, cles, new SecureRandom()), horloge);
    }

    /**
     * Le sel que lisent les extractions : celui du coffre dès qu'un coffre est configuré, et toujours en production;
     * le sel unique de développement sinon (ADR-0101).
     */
    @Bean
    @Primary
    public SelsDePseudonymisation selsDePseudonymisation(SelsAuCoffre auCoffre,
                                                         @Value("${telesoin.cles.coffre:}") String coffre,
                                                         @Value("${telesoin.evaluation.sel-pseudonymisation:}")
                                                         String selDeDeveloppement, Environment environnement) {
        return choisirLesSels(auCoffre, coffre != null && !coffre.isBlank(), selDeDeveloppement,
                environnement.acceptsProfiles(Profiles.of("prod")));
    }

    /**
     * La variable du sel n'est qu'un repli de développement : en production elle fait refuser le démarrage, car un
     * sel tenu hors du coffre se lit dans l'environnement du conteneur et ne se renouvelle ni ne se détruit.
     */
    static SelsDePseudonymisation choisirLesSels(SelsAuCoffre auCoffre, boolean coffreConfigure,
                                                 String selDeDeveloppement, boolean production) {
        boolean selFourni = selDeDeveloppement != null && !selDeDeveloppement.isBlank();
        if (production && selFourni) {
            throw new IllegalStateException("TELESOIN_SEL_PSEUDONYMISATION n'est admise qu'en développement : en "
                    + "production, le sel de pseudonymisation est au coffre de clés (ADR-0101). Retirez la variable.");
        }
        if (coffreConfigure || production || !selFourni) {
            return auCoffre;
        }
        return new SelUniqueDeDeveloppement(selDeDeveloppement);
    }

    @Bean
    public ChiffrementDesDonnees chiffrementDesDonnees(ServiceDeCles service, GererLesCles cles) {
        return new ChiffrerAuRepos(service, cles, new SecureRandom());
    }
}
