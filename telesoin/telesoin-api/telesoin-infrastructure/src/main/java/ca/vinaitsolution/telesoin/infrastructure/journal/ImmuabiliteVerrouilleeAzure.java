package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import com.azure.storage.blob.models.BlobContainerProperties;
import com.azure.storage.blob.models.BlobImmutabilityPolicy;
import com.azure.storage.blob.models.BlobImmutabilityPolicyMode;
import com.azure.storage.blob.models.BlobProperties;
import java.time.Duration;

/**
 * Exigence de production du coffre Azure Blob des témoins (Devis 16.14, ADR-0134) : le conteneur porte l'immuabilité
 * au niveau de la version, et chaque témoin relu porte une rétention <strong>verrouillée</strong> qui court au moins
 * {@code verrouMinimal} depuis sa création — l'équivalent, sur Azure, du mode COMPLIANCE de S3.
 *
 * <p>Le témoin hérite la politique par défaut du conteneur, posée par l'exploitation et verrouillée : l'adaptateur n'en
 * pose aucune lui-même, car une politique propre à l'objet naît déverrouillée, donc raccourcissable. La politique du
 * conteneur ne se lit que par le plan de contrôle d'Azure; celle du témoin, elle, se relit sur l'objet même, et c'est
 * elle qui atteste.
 */
public class ImmuabiliteVerrouilleeAzure implements ExigenceDImmuabilite {

    private final Duration verrouMinimal;

    public ImmuabiliteVerrouilleeAzure(Duration verrouMinimal) {
        this.verrouMinimal = verrouMinimal;
    }

    @Override
    public void exigerDuConteneur(BlobContainerProperties conteneur) {
        if (!Boolean.TRUE.equals(conteneur.isImmutableStorageWithVersioningEnabled())) {
            throw new CoffreDesAncragesInjoignable("Le conteneur des témoins du journal doit porter l'immuabilité au "
                    + "niveau de la version, avec une politique par défaut verrouillée (ADR-0134).");
        }
    }

    @Override
    public void exigerDuTemoin(BlobProperties temoin) {
        BlobImmutabilityPolicy politique = temoin.getImmutabilityPolicy();
        boolean verrouille = politique != null && politique.getPolicyMode() == BlobImmutabilityPolicyMode.LOCKED
                && politique.getExpiryTime() != null && temoin.getCreationTime() != null;
        if (!verrouille || politique.getExpiryTime().isBefore(temoin.getCreationTime().plus(verrouMinimal))) {
            throw new CoffreDesAncragesInjoignable("Le témoin déposé ne porte pas une rétention verrouillée d'au moins "
                    + verrouMinimal.toDays() + " jours : le conteneur n'atteste de rien (ADR-0134).");
        }
    }
}
