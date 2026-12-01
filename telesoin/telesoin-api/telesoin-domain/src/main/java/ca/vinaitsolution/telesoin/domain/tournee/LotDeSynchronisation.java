package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Les saisies qu'un appareil soumet d'un coup au retour du réseau (critère 6.9 du Devis, ADR-0050).
 *
 * <p>Borné : un lot trop gros dépasserait le délai d'une requête sur un réseau faible, et l'appareil le
 * renverrait sans fin. Un même identifiant client n'y figure qu'une fois — deux saisies sous le même
 * identifiant rendraient l'idempotence ambiguë.
 */
public record LotDeSynchronisation(List<OperationDeTerrain> operations) {

    /** Plus grand lot accepté; l'appareil découpe au-delà. */
    public static final int TAILLE_MAXIMALE = 100;

    public LotDeSynchronisation {
        if (operations == null || operations.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.tournee.lot-synchronisation-contient-moins-saisie",
                    "Un lot de synchronisation contient au moins une saisie.");
        }
        if (operations.size() > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.tournee.lot-synchronisation-contient-plus-saisies-decoupez",
                    "Un lot de synchronisation contient au plus {{tailleMaximale}} saisies : découpez-le.",
                    ParametreDeRefus.texte("tailleMaximale", String.valueOf(TAILLE_MAXIMALE)));
        }
        Set<UUID> vus = new HashSet<>();
        for (OperationDeTerrain operation : operations) {
            if (!vus.add(operation.identifiantClient())) {
                throw new RegleMetierViolee("refus.domaine.tournee.identifiant-client-figure-fois-lot",
                        "Un identifiant client ne figure qu'une fois par lot : {{operation}}.",
                        ParametreDeRefus.texte("operation", String.valueOf(operation.identifiantClient())));
            }
        }
        operations = List.copyOf(operations);
    }
}
