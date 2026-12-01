package ca.vinaitsolution.telesoin.infrastructure.cles;

import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import com.azure.core.exception.HttpResponseException;
import com.azure.core.exception.ResourceNotFoundException;
import com.azure.security.keyvault.keys.KeyClient;
import com.azure.security.keyvault.keys.cryptography.CryptographyClient;
import com.azure.security.keyvault.keys.cryptography.models.KeyWrapAlgorithm;
import com.azure.security.keyvault.keys.models.CreateRsaKeyOptions;
import com.azure.security.keyvault.keys.models.KeyOperation;
import com.azure.security.keyvault.keys.models.KeyVaultKey;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Service de clés sur Azure Key Vault (Devis 16.8, 16.10, 22.4; ADR-0060) : une clé RSA 3072 par établissement,
 * non exportable, qui n'enveloppe et ne désenveloppe que des clés de données (RSA-OAEP-256). La clé ne quitte
 * jamais le coffre; le coffre la sauvegarde et la réplique dans la région (Canada).
 *
 * <p>Éprouvé contre l'émulateur « Lowkey Vault » (bac à sable); le coffre réel, sa région et sa politique de
 * séquestre restent à fixer avec l'organisme (QR-19).
 */
public class ServiceDeClesAzureKeyVault implements ServiceDeCles {

    static final int TAILLE_DE_CLE = 3072;
    private static final KeyWrapAlgorithm ENVELOPPE = KeyWrapAlgorithm.RSA_OAEP_256;
    private static final Logger JOURNAL = LoggerFactory.getLogger(ServiceDeClesAzureKeyVault.class);

    /** Moindre privilège : la clé n'enveloppe et ne désenveloppe que des clés de données. */
    public static final List<KeyOperation> OPERATIONS_DU_COFFRE = List.of(KeyOperation.WRAP_KEY,
            KeyOperation.UNWRAP_KEY);

    /**
     * L'émulateur Lowkey Vault réalise l'enveloppe par un chiffrement et exige donc aussi ces opérations; écart propre
     * au bac à sable, jamais employé contre un coffre réel.
     */
    public static final List<KeyOperation> OPERATIONS_DU_BAC_A_SABLE = List.of(KeyOperation.WRAP_KEY,
            KeyOperation.UNWRAP_KEY, KeyOperation.ENCRYPT, KeyOperation.DECRYPT);

    private final KeyClient cles;
    private final Function<String, CryptographyClient> cryptographie;
    private final List<KeyOperation> operations;

    /**
     * @param cryptographie le client de cryptographie d'une version de clé, par son identifiant : les opérations
     *                      se font au coffre, jamais sur une copie de la clé
     * @param operations    les opérations permises sur chaque clé créée : {@link #OPERATIONS_DU_COFFRE}
     */
    public ServiceDeClesAzureKeyVault(KeyClient cles, Function<String, CryptographyClient> cryptographie,
                                      List<KeyOperation> operations) {
        this.cles = cles;
        this.cryptographie = cryptographie;
        this.operations = List.copyOf(operations);
    }

    /** Le nom de la clé d'un établissement au coffre : lettres, chiffres et traits d'union seulement. */
    static String nomDeLaCle(IdentifiantEtablissement etablissement) {
        return "telesoin-" + etablissement.code().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
    }

    @Override
    public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
        KeyVaultKey courante = courante(etablissement);
        byte[] enveloppee = cryptographie.apply(courante.getId()).wrapKey(ENVELOPPE, cleDeDonnees).getEncryptedKey();
        return new CleEnveloppee(courante.getId(), enveloppee);
    }

    @Override
    public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
        if (!cle.versionDeCle().contains("/keys/" + nomDeLaCle(etablissement) + "/")) {
            throw new RegleMetierViolee("refus.infrastructure.cles.cle-enveloppee-appartient-etablissement",
                    "Cette clé enveloppée n'appartient pas à cet établissement.");
        }
        try {
            return cryptographie.apply(cle.versionDeCle()).unwrapKey(ENVELOPPE, cle.octets()).getKey();
        } catch (ResourceNotFoundException detruite) {
            throw new CleDetruite("La clé de l'établissement %s a été détruite.".formatted(etablissement.code()));
        }
    }

    @Override
    public String pivoter(IdentifiantEtablissement etablissement) {
        return creer(etablissement).getId();
    }

    /**
     * Supprime la clé, puis la purge : sans purge, une clé supprimée se restaure pendant la période de rétention du
     * coffre. Un coffre protégé contre la purge la refuse : la destruction est alors effective au terme de la
     * rétention, et le journal le dit.
     */
    @Override
    public void detruire(IdentifiantEtablissement etablissement) {
        String cleAuCoffre = nomDeLaCle(etablissement);
        try {
            cles.beginDeleteKey(cleAuCoffre).waitForCompletion();
        } catch (ResourceNotFoundException dejaSupprimee) {
            JOURNAL.info("Clé {} déjà supprimée au coffre.", cleAuCoffre);
        }
        try {
            cles.purgeDeletedKey(cleAuCoffre);
        } catch (ResourceNotFoundException dejaPurgee) {
            // Un coffre sans rétention efface la clé dès sa suppression : il n'y a rien à purger.
            JOURNAL.info("Clé {} effacée dès sa suppression : rien à purger.", cleAuCoffre);
        } catch (HttpResponseException protegee) {
            JOURNAL.warn("Clé {} supprimée; purge refusée par le coffre (statut {}) : destruction effective au terme "
                    + "de la rétention.", cleAuCoffre, protegee.getResponse().getStatusCode());
        }
    }

    private KeyVaultKey courante(IdentifiantEtablissement etablissement) {
        try {
            return cles.getKey(nomDeLaCle(etablissement));
        } catch (ResourceNotFoundException absente) {
            return creer(etablissement);
        }
    }

    private KeyVaultKey creer(IdentifiantEtablissement etablissement) {
        return cles.createRsaKey(new CreateRsaKeyOptions(nomDeLaCle(etablissement)).setKeySize(TAILLE_DE_CLE)
                .setKeyOperations(operations.toArray(KeyOperation[]::new)));
    }
}
