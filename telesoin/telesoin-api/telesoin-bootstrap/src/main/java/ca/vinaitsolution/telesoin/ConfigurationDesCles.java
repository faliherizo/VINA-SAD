package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.evaluation.SelUniqueDeDeveloppement;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.infrastructure.cles.ClientOpenBao;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesAzureKeyVault;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesOpenBao;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Service de clés et chiffrement au repos (Devis 16.8, 16.10, 22.4; ADR-0060, ADR-0161).
 *
 * <p>Le fournisseur se choisit par configuration ({@code telesoin.cles.fournisseur}), jamais dans le code métier :
 * {@code azure} (défaut, production sur Azure, ADR-0133) ou {@code openbao} (coffre auto-hébergé, serveur de
 * démonstration OVH). Sans réglage, le chiffrement est indisponible et le dit; lorsque le coffre est obligatoire
 * ({@code telesoin.cles.obligatoire} : le déploiement sur Azure seul le déclare, ADR-0161 note 1), le démarrage est refusé tant que le
 * fournisseur choisi n'a pas toute sa configuration, et le message nomme la propriété qui manque.
 *
 * <p>Azure : contre un coffre réel, l'identité gérée de la plateforme s'authentifie; contre le bac à sable
 * ({@code telesoin.cles.bac-a-sable=true}), l'émulateur Lowkey Vault accepte une identité factice et n'est pas un
 * domaine *.vault.azure.net. La version d'API est épinglée : un changement de version du coffre est un choix
 * délibéré, éprouvé d'abord sur le bac à sable. OpenBao : connexion AppRole, TLS vérifié contre l'autorité déclarée.
 */
@Configuration
@EnableConfigurationProperties(ConfigurationDesCles.ReglagesDesCles.class)
public class ConfigurationDesCles {

    static final String AZURE = "azure";
    static final String OPENBAO = "openbao";
    private static final String QUOI_OPENBAO = "le fournisseur de clés « openbao »";

    /** Les réglages du service de clés : le fournisseur, puis ceux de chaque fournisseur. */
    @ConfigurationProperties(prefix = "telesoin.cles")
    public record ReglagesDesCles(@DefaultValue(AZURE) String fournisseur, @DefaultValue("") String coffre,
                                  @DefaultValue("false") boolean bacASable,
                                  @DefaultValue("false") boolean obligatoire,
                                  @DefaultValue OpenBao openbao) {
    }

    /** Le coffre OpenBao : adresse, autorité TLS (PEM), montages et identité AppRole de l'API. */
    public record OpenBao(@DefaultValue("") String adresse, @DefaultValue("") String autorite,
                          @DefaultValue("transit") String transit, @DefaultValue("approle") String approle,
                          @DefaultValue("") String roleId, @DefaultValue("") String secretId) {

        @Override
        public String toString() {
            return "OpenBao[" + adresse + ", " + transit + ", " + approle + "]";
        }
    }

    /** Un fournisseur de service de clés, par son nom de configuration. On en ajoute un par une entrée. */
    interface Fournisseur {
        ServiceDeCles construire(ReglagesDesCles reglages, Clock horloge);
    }

    private static final Map<String, Fournisseur> FOURNISSEURS = Map.of(
            AZURE, ConfigurationDesCles::azure,
            OPENBAO, ConfigurationDesCles::openBao);

    @Bean
    public ServiceDeCles serviceDeCles(ReglagesDesCles reglages, Clock horloge) {
        String nom = ServicesInternesEnTls.estVide(reglages.fournisseur()) ? AZURE
                : reglages.fournisseur().strip().toLowerCase(Locale.ROOT);
        Fournisseur fournisseur = FOURNISSEURS.get(nom);
        if (fournisseur == null) {
            throw new IllegalStateException(("Démarrage refusé : telesoin.cles.fournisseur (variable "
                    + "TELESOIN_CLES_FOURNISSEUR) vaut « %s »; attendu « azure » ou « openbao ».").formatted(nom));
        }
        return fournisseur.construire(reglages, horloge);
    }

    /** Azure Key Vault (ADR-0060) : sans adresse, indisponible — ou démarrage refusé si le coffre est obligatoire. */
    static ServiceDeCles azure(ReglagesDesCles reglages, Clock horloge) {
        if (ServicesInternesEnTls.estVide(reglages.coffre())) {
            if (reglages.obligatoire()) {
                throw ServicesInternesEnTls.manquant("telesoin.cles.coffre", "TELESOIN_COFFRE_DE_CLES",
                        "le fournisseur de clés « azure »");
            }
            return new ServiceDeClesIndisponible();
        }
        boolean bacASable = reglages.bacASable();
        TokenCredential identite = bacASable ? new BasicAuthenticationCredential("bac-a-sable", "bac-a-sable")
                : new DefaultAzureCredentialBuilder().build();
        KeyClientBuilder cles = new KeyClientBuilder().vaultUrl(reglages.coffre().strip()).credential(identite)
                .serviceVersion(KeyServiceVersion.V7_5);
        if (bacASable) {
            cles.disableChallengeResourceVerification();
        }
        KeyClient client = cles.buildClient();
        return new ServiceDeClesAzureKeyVault(client, identifiant -> cryptographie(identifiant, identite, bacASable),
                bacASable ? ServiceDeClesAzureKeyVault.OPERATIONS_DU_BAC_A_SABLE
                        : ServiceDeClesAzureKeyVault.OPERATIONS_DU_COFFRE);
    }

    /**
     * OpenBao (ADR-0161) : rien de réglé hors production, le service est indisponible; un réglage partiel, ou le
     * coffre obligatoire sans réglage complet, fait refuser le démarrage en nommant ce qui manque.
     */
    static ServiceDeCles openBao(ReglagesDesCles reglages, Clock horloge) {
        OpenBao coffre = reglages.openbao();
        if (!reglages.obligatoire() && ServicesInternesEnTls.tousVides(coffre.adresse(), coffre.autorite(),
                coffre.roleId(), coffre.secretId())) {
            return new ServiceDeClesIndisponible();
        }
        String adresse = ServicesInternesEnTls.exiger(coffre.adresse(), "telesoin.cles.openbao.adresse",
                "TELESOIN_CLES_OPENBAO_ADRESSE", QUOI_OPENBAO);
        String autorite = ServicesInternesEnTls.exiger(coffre.autorite(), "telesoin.cles.openbao.autorite",
                "TELESOIN_CLES_OPENBAO_AUTORITE", QUOI_OPENBAO);
        ClientOpenBao.Reglages identite = new ClientOpenBao.Reglages(
                ServicesInternesEnTls.adresseEnTls(adresse, "telesoin.cles.openbao.adresse", QUOI_OPENBAO),
                ServicesInternesEnTls.exiger(coffre.approle(), "telesoin.cles.openbao.approle",
                        "TELESOIN_CLES_OPENBAO_APPROLE", QUOI_OPENBAO),
                ServicesInternesEnTls.exiger(coffre.roleId(), "telesoin.cles.openbao.role-id",
                        "TELESOIN_CLES_OPENBAO_ROLE_ID", QUOI_OPENBAO),
                ServicesInternesEnTls.exiger(coffre.secretId(), "telesoin.cles.openbao.secret-id",
                        "TELESOIN_CLES_OPENBAO_SECRET_ID", QUOI_OPENBAO));
        String transit = ServicesInternesEnTls.exiger(coffre.transit(), "telesoin.cles.openbao.transit",
                "TELESOIN_CLES_OPENBAO_TRANSIT", QUOI_OPENBAO);
        return new ServiceDeClesOpenBao(new ClientOpenBao(identite, ServicesInternesEnTls.client(autorite), horloge),
                transit);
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
     * Le sel que lisent les extractions : celui du coffre dès qu'un coffre est configuré — quel qu'en soit le
     * fournisseur —, et toujours en production; le sel unique de développement sinon (ADR-0101).
     */
    @Bean
    @Primary
    public SelsDePseudonymisation selsDePseudonymisation(SelsAuCoffre auCoffre, ServiceDeCles service,
                                                         @Value("${telesoin.evaluation.sel-pseudonymisation:}")
                                                         String selDeDeveloppement, Environment environnement) {
        return choisirLesSels(auCoffre, !(service instanceof ServiceDeClesIndisponible), selDeDeveloppement,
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
