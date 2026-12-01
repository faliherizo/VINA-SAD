package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port du suivi infirmier de la médication (addenda 1, Q40; ADR-0176) : en ajout seul — une observation s'inscrit, ne
 * se réécrit ni ne s'efface.
 */
public interface DepotObservationsDeLaMedication {

    /**
     * Inscrit une observation.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si une autre observation a déjà corrigé la
     *                                                                      même
     */
    void consigner(ObservationDeLaMedication observation);

    /** Les observations du dossier de l'usager, dans l'établissement du contexte, dans un ordre quelconque. */
    List<ObservationDeLaMedication> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager);
}
