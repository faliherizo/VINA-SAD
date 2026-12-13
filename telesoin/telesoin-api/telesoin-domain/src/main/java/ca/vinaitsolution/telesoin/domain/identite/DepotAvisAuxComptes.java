package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les avis aux comptes (US-647, ADR-0244), cloisonnés par établissement. */
public interface DepotAvisAuxComptes {

    void enregistrer(AvisAuCompte avis);

    /** Les avis de ce compte dont il n'a pas encore pris connaissance, du plus ancien au plus récent. */
    List<AvisAuCompte> nonLusDe(ContexteAutorisation contexte, String compte);

    Optional<AvisAuCompte> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les avis qu'une décision a fait naître, lus ou non. */
    List<AvisAuCompte> parCause(ContexteAutorisation contexte, UUID cause);
}
