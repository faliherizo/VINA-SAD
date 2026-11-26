package ca.vinaitsolution.telesoin.infrastructure.journal;

import com.azure.storage.blob.models.BlobContainerProperties;
import com.azure.storage.blob.models.BlobProperties;

/**
 * Ce que le coffre Azure Blob des témoins exige de son stockage avant de rien attester (ADR-0134). Séparée de
 * l'adaptateur parce que la politique verrouillée ne s'éprouve que sur Azure réel : l'émulateur Azurite ne la connaît
 * pas, et l'adaptateur ne s'y essaie qu'avec une exigence d'essai, déclarée dans les seules sources d'essai.
 *
 * <p>Toute implémentation refuse en levant {@link ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable}.
 */
public interface ExigenceDImmuabilite {

    /** Refuse un conteneur qui n'a pas l'immuabilité au niveau de la version. */
    void exigerDuConteneur(BlobContainerProperties conteneur);

    /** Refuse un témoin relu qui ne porte pas une rétention verrouillée assez longue depuis son dépôt. */
    void exigerDuTemoin(BlobProperties temoin);
}
