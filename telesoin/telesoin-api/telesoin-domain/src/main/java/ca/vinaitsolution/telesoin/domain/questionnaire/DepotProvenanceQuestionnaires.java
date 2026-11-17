package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;

/**
 * Provenance des questionnaires d'un établissement.
 *
 * <p>L'absence d'entrée signifie « rien n'a été déclaré », et non « libre de droits » : c'est la
 * distinction que porte {@link Licence#A_ETABLIR}, et la confondre reviendrait à traiter l'ignorance
 * comme une autorisation.
 */
public interface DepotProvenanceQuestionnaires {

    void enregistrer(ProvenanceQuestionnaire provenance);

    Optional<ProvenanceQuestionnaire> provenanceDe(ContexteAutorisation contexte, String code);

    List<ProvenanceQuestionnaire> toutes(ContexteAutorisation contexte);
}
