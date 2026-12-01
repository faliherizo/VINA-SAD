package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port de lecture des faits des demandes qui comptent pour les indicateurs d'attente d'un premier service
 * (addenda 1, Q33; ADR-0175). Lecture seule, relue des demandes et de leur historique (ADR-0029).
 */
public interface FaitsDesDemandesEnAttente {

    /**
     * Les demandes reçues avant la fin de la période — et sur le territoire du portefeuille, s'il en nomme un — qui
     * n'ont pas reçu leur premier service avant son début; la priorité et l'inscription en liste y sont lues à la fin
     * de la période.
     */
    List<DemandeEnAttente> faits(ContexteAutorisation contexte, PortefeuilleRapport portefeuille);
}
