package ca.vinaitsolution.telesoin.infrastructure.journal;

import com.azure.storage.blob.models.BlobContainerProperties;
import com.azure.storage.blob.models.BlobProperties;

/**
 * Exigence d'essai, pour l'émulateur Azurite seulement (ADR-0134) : Azurite 3.33 ignore les politiques d'immuabilité
 * (aucune propriété d'immuabilité au conteneur, aucune politique relue sur l'objet). Elle n'existe que dans les sources
 * d'essai : la configuration de l'application ne peut construire que {@link ImmuabiliteVerrouilleeAzure}.
 */
public final class ImmuabiliteNonExigeeAzurite implements ExigenceDImmuabilite {

    @Override
    public void exigerDuConteneur(BlobContainerProperties conteneur) {
        // Rien à exiger d'un émulateur qui ne connaît pas l'immuabilité; ImmuabiliteVerrouilleeAzure le refuse.
    }

    @Override
    public void exigerDuTemoin(BlobProperties temoin) {
        // Idem : la politique relue est éprouvée par CoffreDesAncragesAzureBlobDialogueTest et sur Azure réel (⛔).
    }
}
