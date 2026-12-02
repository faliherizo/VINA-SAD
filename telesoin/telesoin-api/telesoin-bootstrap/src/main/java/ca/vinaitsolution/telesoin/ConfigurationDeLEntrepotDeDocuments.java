package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.infrastructure.documents.BacASableAzurite;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsAzureBlob;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsS3;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobServiceClientBuilder;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * L'entrepôt des contenus de pièces jointes (critère 3.7; ADR-0061, ADR-0161), choisi par configuration
 * ({@code telesoin.documents.fournisseur}) : {@code azure} (défaut, Azure Blob Storage) ou {@code s3} (stockage objet
 * S3 compatible auto-hébergé, MinIO au serveur de démonstration OVH).
 *
 * <p>Sans réglage, les pièces jointes sont indisponibles et le disent; lorsque l'entrepôt est obligatoire
 * ({@code telesoin.documents.obligatoire} : le déploiement sur Azure seul le déclare, ADR-0161 note 1), le
 * démarrage est refusé tant que le fournisseur choisi n'a pas toute sa configuration, et le message nomme la
 * propriété qui manque. Azure : identité
 * gérée contre un compte réel, émulateur Azurite et sa clé publiée au bac à sable. S3 : compte d'accès dédié au seau,
 * TLS vérifié contre l'autorité déclarée, seau sans versions vérifié au démarrage.
 */
@Configuration
@EnableConfigurationProperties(ConfigurationDeLEntrepotDeDocuments.ReglagesDesDocuments.class)
public class ConfigurationDeLEntrepotDeDocuments {

    static final String AZURE = "azure";
    static final String S3 = "s3";
    private static final String QUOI_S3 = "le fournisseur de documents « s3 »";

    /** Les réglages de l'entrepôt : le fournisseur, puis ceux de chaque fournisseur. */
    @ConfigurationProperties(prefix = "telesoin.documents")
    public record ReglagesDesDocuments(@DefaultValue(AZURE) String fournisseur, @DefaultValue("") String entrepot,
                                       @DefaultValue("false") boolean bacASable,
                                       @DefaultValue("false") boolean obligatoire,
                                       @DefaultValue StockageS3 s3) {
    }

    /** Le stockage S3 compatible : adresse, seau dédié, région, compte d'accès et autorité TLS (PEM). */
    public record StockageS3(@DefaultValue("") String adresse, @DefaultValue("telesoin-documents") String seau,
                             @DefaultValue("ca-central-1") String region, @DefaultValue("") String cle,
                             @DefaultValue("") String secret, @DefaultValue("") String autorite) {

        @Override
        public String toString() {
            return "StockageS3[" + adresse + ", " + seau + ", " + region + "]";
        }
    }

    /** Un fournisseur d'entrepôt, par son nom de configuration. On en ajoute un par une entrée. */
    interface Fournisseur {
        EntrepotDeDocuments construire(ReglagesDesDocuments reglages, Clock horloge);
    }

    private static final Map<String, Fournisseur> FOURNISSEURS = Map.of(
            AZURE, ConfigurationDeLEntrepotDeDocuments::azure,
            S3, ConfigurationDeLEntrepotDeDocuments::s3);

    @Bean
    public EntrepotDeDocuments entrepotDeDocuments(ReglagesDesDocuments reglages, Clock horloge) {
        String nom = ServicesInternesEnTls.estVide(reglages.fournisseur()) ? AZURE
                : reglages.fournisseur().strip().toLowerCase(Locale.ROOT);
        Fournisseur fournisseur = FOURNISSEURS.get(nom);
        if (fournisseur == null) {
            throw new IllegalStateException(("Démarrage refusé : telesoin.documents.fournisseur (variable "
                    + "TELESOIN_DOCUMENTS_FOURNISSEUR) vaut « %s »; attendu « azure » ou « s3 ».").formatted(nom));
        }
        return fournisseur.construire(reglages, horloge);
    }

    /** Azure Blob (ADR-0061) : sans adresse, indisponible — ou démarrage refusé si l'entrepôt est obligatoire. */
    static EntrepotDeDocuments azure(ReglagesDesDocuments reglages, Clock horloge) {
        String entrepot = reglages.entrepot();
        if (ServicesInternesEnTls.estVide(entrepot)) {
            if (reglages.obligatoire()) {
                throw ServicesInternesEnTls.manquant("telesoin.documents.entrepot",
                        "TELESOIN_ENTREPOT_DE_DOCUMENTS", "le fournisseur de documents « azure »");
            }
            return new EntrepotDeDocumentsIndisponible();
        }
        BlobServiceClientBuilder client = new BlobServiceClientBuilder();
        if (reglages.bacASable()) {
            client.connectionString(BacASableAzurite.chaineDeConnexion(entrepot.strip()));
        } else {
            client.endpoint(entrepot.strip()).credential(new DefaultAzureCredentialBuilder().build());
        }
        return new EntrepotDeDocumentsAzureBlob(client.buildClient());
    }

    /**
     * S3 compatible (ADR-0161) : rien de réglé hors production, indisponible; un réglage partiel, ou l'entrepôt
     * obligatoire sans réglage complet, fait refuser le démarrage. Le seau est vérifié aussitôt : absent, refusé ou
     * versionné, l'application ne démarre pas.
     */
    static EntrepotDeDocuments s3(ReglagesDesDocuments reglages, Clock horloge) {
        StockageS3 stockage = reglages.s3();
        if (!reglages.obligatoire() && ServicesInternesEnTls.tousVides(stockage.adresse(), stockage.cle(),
                stockage.secret(), stockage.autorite())) {
            return new EntrepotDeDocumentsIndisponible();
        }
        String adresse = ServicesInternesEnTls.exiger(stockage.adresse(), "telesoin.documents.s3.adresse",
                "TELESOIN_DOCUMENTS_S3_ADRESSE", QUOI_S3);
        String autorite = ServicesInternesEnTls.exiger(stockage.autorite(), "telesoin.documents.s3.autorite",
                "TELESOIN_DOCUMENTS_S3_AUTORITE", QUOI_S3);
        EntrepotDeDocumentsS3.Reglages acces = new EntrepotDeDocumentsS3.Reglages(
                ServicesInternesEnTls.adresseEnTls(adresse, "telesoin.documents.s3.adresse", QUOI_S3),
                ServicesInternesEnTls.exiger(stockage.seau(), "telesoin.documents.s3.seau",
                        "TELESOIN_DOCUMENTS_S3_SEAU", QUOI_S3),
                ServicesInternesEnTls.exiger(stockage.region(), "telesoin.documents.s3.region",
                        "TELESOIN_DOCUMENTS_S3_REGION", QUOI_S3),
                ServicesInternesEnTls.exiger(stockage.cle(), "telesoin.documents.s3.cle",
                        "TELESOIN_DOCUMENTS_S3_CLE", QUOI_S3),
                ServicesInternesEnTls.exiger(stockage.secret(), "telesoin.documents.s3.secret",
                        "TELESOIN_DOCUMENTS_S3_SECRET", QUOI_S3));
        EntrepotDeDocumentsS3 entrepot = new EntrepotDeDocumentsS3(acces, ServicesInternesEnTls.client(autorite),
                horloge);
        entrepot.exigerLeSeau();
        return entrepot;
    }
}
