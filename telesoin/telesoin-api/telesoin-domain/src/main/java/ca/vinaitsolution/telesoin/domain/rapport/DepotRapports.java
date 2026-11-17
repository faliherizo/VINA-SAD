package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/** Port de production des rapports. Lecture seule, par construction. */
public interface DepotRapports {

    Rapport produire(ContexteAutorisation contexte, TypeRapport type,
                     PortefeuilleRapport portefeuille);
}
