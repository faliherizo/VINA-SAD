package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import java.util.Optional;
import java.util.UUID;

/**
 * Journal des saisies de terrain reçues (ADR-0050), en ajout seul : une saisie s'y inscrit une fois, sous
 * l'identifiant que l'appareil lui a donné.
 */
public interface DepotOperationsDeTerrain {

    /** La saisie déjà reçue de cet intervenant sous cet identifiant client, s'il y en a une. */
    Optional<OperationRecue> recue(Emetteur emetteur, UUID identifiantClient);

    void consigner(OperationRecue recue);
}
