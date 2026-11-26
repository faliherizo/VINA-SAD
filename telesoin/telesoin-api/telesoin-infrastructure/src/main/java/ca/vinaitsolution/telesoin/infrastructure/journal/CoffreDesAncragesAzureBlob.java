package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobErrorCode;
import com.azure.storage.blob.models.BlobListDetails;
import com.azure.storage.blob.models.BlobRequestConditions;
import com.azure.storage.blob.models.BlobStorageException;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Coffre des témoins du journal sur Azure Blob Storage (Devis 16.14, ADR-0115, ADR-0134), pendant de
 * {@link CoffreDesAncragesS3} pour la production sur Azure (ADR-0133).
 *
 * <p>Même nommage que sur S3 : le témoin est le <strong>nom</strong> de l'objet,
 * {@code journal/<établissement>/<nature>/<rang>-<empreinte>}. Le dépôt n'écrase jamais (condition
 * {@code If-None-Match: *}); un témoin déjà présent est relu et comparé, non réécrit. Avant tout dépôt, le conteneur
 * doit porter l'immuabilité au niveau de la version, et chaque témoin déposé est relu pour vérifier qu'il porte la
 * rétention verrouillée exigée ({@link ExigenceDImmuabilite}). La relecture liste aussi les versions antérieures : un
 * témoin dont la version courante serait supprimée reste une version retenue, et se relit.
 */
public class CoffreDesAncragesAzureBlob implements CoffreDesAncrages {

    private static final Pattern NOM = Pattern.compile("journal/[^/]+/(TETE|EPURATION)/(\\d{1,19})-([0-9a-f]{16,128})");

    private final BlobContainerClient conteneur;
    private final ExigenceDImmuabilite exigence;

    public CoffreDesAncragesAzureBlob(BlobContainerClient conteneur, ExigenceDImmuabilite exigence) {
        this.conteneur = conteneur;
        this.exigence = exigence;
    }

    @Override
    public boolean estConfigure() {
        return true;
    }

    /**
     * La garde du démarrage : le conteneur répond et porte l'immuabilité au niveau de la version; sinon l'application
     * refuse de démarrer, plutôt que d'annoncer des témoins qu'un administrateur pourrait effacer.
     */
    public void exigerLeConteneur() {
        appeler("lecture des propriétés du conteneur", () -> {
            exigence.exigerDuConteneur(conteneur.getProperties());
            return null;
        });
    }

    @Override
    public void deposer(AncrageDuJournal ancrage) {
        exigerLeConteneur();
        BlobClient objet = conteneur.getBlobClient(nom(ancrage));
        byte[] contenu = contenu(ancrage);
        appeler("dépôt du témoin", () -> {
            if (!deposerSansEcraser(objet, contenu) && !Arrays.equals(objet.downloadContent().toBytes(), contenu)) {
                throw new CoffreDesAncragesInjoignable("Le témoin " + objet.getBlobName()
                        + " existe déjà au coffre avec un autre contenu : il n'est pas réécrit.");
            }
            exigence.exigerDuTemoin(objet.getProperties());
            return null;
        });
    }

    @Override
    public List<AncrageDuJournal> deposes(IdentifiantEtablissement etablissement) {
        ListBlobsOptions options = new ListBlobsOptions().setPrefix(prefixe(etablissement))
                .setDetails(new BlobListDetails().setRetrieveVersions(true));
        return appeler("relecture des témoins", () -> conteneur.listBlobs(options, null).stream()
                .map(objet -> lire(etablissement, objet.getName())).filter(Objects::nonNull).distinct().toList());
    }

    /** Vrai si le témoin a été écrit; faux s'il existait déjà. */
    private static boolean deposerSansEcraser(BlobClient objet, byte[] contenu) {
        try {
            objet.uploadWithResponse(new BlobParallelUploadOptions(BinaryData.fromBytes(contenu))
                    .setRequestConditions(new BlobRequestConditions().setIfNoneMatch("*")), null, null);
            return true;
        } catch (BlobStorageException refus) {
            if (BlobErrorCode.BLOB_ALREADY_EXISTS.equals(refus.getErrorCode())) {
                return false;
            }
            throw refus;
        }
    }

    private static AncrageDuJournal lire(IdentifiantEtablissement etablissement, String nom) {
        Matcher lu = NOM.matcher(nom);
        if (!lu.matches()) {
            return null;
        }
        return new AncrageDuJournal(etablissement, NatureDAncrage.valueOf(lu.group(1)),
                new TeteDeChaine(Long.parseLong(lu.group(2)), new Empreinte(lu.group(3))));
    }

    private static String nom(AncrageDuJournal ancrage) {
        return prefixe(ancrage.etablissement()) + ancrage.nature() + "/" + ancrage.temoin().rang() + "-"
                + ancrage.temoin().empreinte().valeur();
    }

    private static byte[] contenu(AncrageDuJournal ancrage) {
        return "%s %s rang %d empreinte %s%n".formatted(ancrage.etablissement().code(), ancrage.nature(),
                ancrage.temoin().rang(), ancrage.temoin().empreinte().valeur()).getBytes(StandardCharsets.UTF_8);
    }

    private static String prefixe(IdentifiantEtablissement etablissement) {
        return "journal/" + etablissement.code() + "/";
    }

    /** Toute défaillance du stockage — refus, réseau, délai — devient l'erreur du port, sans rien prouver. */
    private static <T> T appeler(String geste, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (CoffreDesAncragesInjoignable refus) {
            throw refus;
        } catch (BlobStorageException refus) {
            throw new CoffreDesAncragesInjoignable("Le coffre des témoins du journal refuse (%s, statut %d)."
                    .formatted(geste, refus.getStatusCode()), refus);
        } catch (RuntimeException echec) {
            throw new CoffreDesAncragesInjoignable("Le coffre des témoins du journal ne répond pas (" + geste + ").",
                    echec);
        }
    }
}
