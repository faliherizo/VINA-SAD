package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port des cibles d'indicateurs de l'établissement (addenda 1, Q33; ADR-0175), en ajout seul : une version se
 * déclare, aucune ne se réécrit ni ne s'efface (sauf la destruction de fin de contrat).
 */
public interface DepotCiblesDIndicateurs {

    void declarer(CibleDIndicateur cible);

    /** Toutes les versions de l'établissement du contexte, dans un ordre quelconque. */
    List<CibleDIndicateur> versions(ContexteAutorisation contexte);
}
