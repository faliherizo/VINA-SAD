package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les liens entre occurrences et consultations (critère 5.8, ADR-0076), en ajout seul. */
public interface DepotLiensDeConsultation {

    void lier(LienDeConsultation lien);

    /** Les liens de l'occurrence, du plus ancien au plus récent. */
    List<LienDeConsultation> deLOccurrence(ContexteAutorisation contexte, UUID occurrence);
}
