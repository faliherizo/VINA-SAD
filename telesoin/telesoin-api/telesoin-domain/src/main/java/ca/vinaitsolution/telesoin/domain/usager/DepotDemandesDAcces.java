package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de la file des demandes d'accès au portail (US-650, ADR-0244), cloisonnée par établissement. */
public interface DepotDemandesDAcces {

    void enregistrer(DemandeDAccesAuPortail demande);

    Optional<DemandeDAccesAuPortail> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les demandes en attente et non échues à cet instant, les plus anciennes d'abord. */
    Page<DemandeDAccesAuPortail> enAttente(ContexteAutorisation contexte, Instant maintenant, Pagination pagination);

    /** Les demandes en attente que la concordance automatique n'a pas encore examinées. */
    List<DemandeDAccesAuPortail> aExaminer(IdentifiantEtablissement etablissement);

    /** Efface les demandes échues à cet instant, quel que soit leur état; rend le nombre effacé. */
    int epurer(IdentifiantEtablissement etablissement, Instant maintenant);
}
