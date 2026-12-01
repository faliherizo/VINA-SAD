package ca.vinaitsolution.telesoin.infrastructure.documents;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.BlobStorageException;
import com.azure.storage.blob.models.ListBlobsOptions;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Entrepôt des contenus de pièces jointes sur Azure Blob Storage (critère 3.7, ADR-0061) : un conteneur par
 * établissement, un préfixe par usager, un objet par pièce. Les octets sont déjà chiffrés par la clé de
 * l'établissement (ADR-0060) : le stockage, et quiconque y accède, ne voit jamais de contenu en clair.
 *
 * <p>Éprouvé contre l'émulateur Azurite (bac à sable); le compte de stockage réel, sa région (Canada) et sa
 * redondance restent à fixer avec l'organisme (QR-19).
 */
public class EntrepotDeDocumentsAzureBlob implements EntrepotDeDocuments {

    private static final int INTROUVABLE = 404;

    private final BlobServiceClient service;

    public EntrepotDeDocumentsAzureBlob(BlobServiceClient service) {
        this.service = service;
    }

    /** Le conteneur d'un établissement : minuscules, chiffres et traits d'union simples, comme Azure l'exige. */
    static String conteneur(IdentifiantEtablissement etablissement) {
        return ("telesoin-" + etablissement.code().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-"))
                .replaceAll("-+$", "");
    }

    private static String objet(IdentifiantUsager usager, UUID piece) {
        return usager.valeur() + "/" + piece;
    }

    @Override
    public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece, byte[] chiffre) {
        BlobContainerClient conteneur = service.getBlobContainerClient(conteneur(etablissement));
        conteneur.createIfNotExists();
        conteneur.getBlobClient(objet(usager, piece)).upload(BinaryData.fromBytes(chiffre), false);
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        try {
            return service.getBlobContainerClient(conteneur(etablissement)).getBlobClient(objet(usager, piece))
                    .downloadContent().toBytes();
        } catch (BlobStorageException echec) {
            if (echec.getStatusCode() == INTROUVABLE) {
                throw new RessourceIntrouvable("refus.infrastructure.documents.contenu-piece-jointe-introuvable-entrepot",
                        "Contenu de la pièce jointe introuvable à l'entrepôt.");
            }
            throw echec;
        }
    }

    @Override
    public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        BlobContainerClient conteneur = service.getBlobContainerClient(conteneur(etablissement));
        if (!conteneur.exists()) {
            return 0;
        }
        List<BlobItem> siens = conteneur.listBlobs(new ListBlobsOptions().setPrefix(usager.valeur() + "/"), null)
                .stream().toList();
        siens.forEach(objet -> conteneur.getBlobClient(objet.getName()).delete());
        return siens.size();
    }

    @Override
    public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
        BlobContainerClient conteneur = service.getBlobContainerClient(conteneur(etablissement));
        if (!conteneur.exists()) {
            return 0;
        }
        int nombre = (int) conteneur.listBlobs().stream().count();
        conteneur.delete();
        return nombre;
    }

    @Override
    public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager, Set<UUID> pieces) {
        BlobContainerClient conteneur = service.getBlobContainerClient(conteneur(etablissement));
        if (!conteneur.exists()) {
            return 0;
        }
        int effaces = 0;
        for (UUID piece : pieces) {
            if (Boolean.TRUE.equals(conteneur.getBlobClient(objet(usager, piece)).deleteIfExists())) {
                effaces++;
            }
        }
        return effaces;
    }
}
