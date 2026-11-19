package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Ancre de la chaîne du journal après épuration (ADR-0013, ADR-0036) : le rang et l'empreinte de la
 * dernière entrée retirée. La vérification repart d'elle au lieu de l'origine.
 */
public interface RegistreDesAncres {

    /** La plus récente ancre de l'établissement; l'origine si son journal n'a jamais été épuré. */
    TeteDeChaine ancre(IdentifiantEtablissement etablissement);
}
