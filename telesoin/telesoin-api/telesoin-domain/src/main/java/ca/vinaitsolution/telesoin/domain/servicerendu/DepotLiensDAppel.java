package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les liens entre occurrences et appels (critère 5.8, ADR-0074), en ajout seul. */
public interface DepotLiensDAppel {

    void lier(LienDAppel lien);

    /** Les liens de l'occurrence, du plus ancien au plus récent. */
    List<LienDAppel> deLOccurrence(ContexteAutorisation contexte, UUID occurrence);
}
