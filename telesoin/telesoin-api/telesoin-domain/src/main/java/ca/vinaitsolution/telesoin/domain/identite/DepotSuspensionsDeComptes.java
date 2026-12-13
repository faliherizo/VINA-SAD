package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les suspensions de comptes et leur levée (US-647, ADR-0244), cloisonnées par établissement. */
public interface DepotSuspensionsDeComptes {

    void enregistrer(SuspensionDeCompte suspension);

    /** Les suspensions qu'une décision a causées, levées comprises. */
    List<SuspensionDeCompte> parCause(ContexteAutorisation contexte, UUID cause);
}
