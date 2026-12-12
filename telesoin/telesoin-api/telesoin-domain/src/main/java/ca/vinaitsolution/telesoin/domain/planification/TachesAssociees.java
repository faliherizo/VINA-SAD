package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;

/**
 * Port de lecture des tâches de suivi encore ouvertes de ces usagers, dans l'établissement du contexte, par échéance
 * croissante (critère 17.6; ADR-0231). Une tâche faite ou annulée n'y est pas : il n'y a plus rien à faire.
 */
public interface TachesAssociees {

    List<TacheAssociee> ouvertesDe(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers);
}
