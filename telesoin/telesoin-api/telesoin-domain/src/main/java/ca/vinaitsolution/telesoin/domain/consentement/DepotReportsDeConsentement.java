package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/** Les reports de consentement d'une fusion (US-647), cloisonnés par établissement. */
public interface DepotReportsDeConsentement {

    void enregistrer(ReportDeConsentement report);

    /** Les reports qu'une fusion a faits, clos ou non. */
    List<ReportDeConsentement> parCause(ContexteAutorisation contexte, UUID cause);
}
