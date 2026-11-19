package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Propositions d'épuration, leurs décisions et leurs rapports d'exécution, en ajout seul : la décision
 * et le rapport s'ajoutent à la proposition, qui ne change pas.
 */
public interface DepotEpurations {

    void proposer(PropositionDEpuration proposition);

    /** Inscrit la décision d'une proposition; refusée si elle est déjà décidée. */
    void decider(PropositionDEpuration decidee);

    void consigner(RapportDEpuration rapport);

    /** Les propositions de l'établissement, de la plus récente à la plus ancienne. */
    List<PropositionDEpuration> de(IdentifiantEtablissement etablissement);

    /** Une proposition, si elle relève de cet établissement. */
    Optional<PropositionDEpuration> proposition(IdentifiantEtablissement etablissement, UUID identifiant);

    Optional<RapportDEpuration> rapport(IdentifiantEtablissement etablissement, UUID proposition);
}
