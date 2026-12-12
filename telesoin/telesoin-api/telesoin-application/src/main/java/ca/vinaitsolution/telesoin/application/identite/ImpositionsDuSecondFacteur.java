package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;

/**
 * Port : le second facteur a-t-il été imposé à ce compte à son ouverture (US-643, ADR-0244) ? L'activation d'une
 * invitation au portail le décide — paramètre de l'établissement, ou demande d'accès faite par l'usager lui-même — et
 * la connexion le relit : un usager qui a quitté l'activation avant d'enrôler son facteur y est reconduit.
 */
@FunctionalInterface
public interface ImpositionsDuSecondFacteur {

    /** Aucun compte ne s'est vu imposer le second facteur à son ouverture. */
    ImpositionsDuSecondFacteur AUCUNE = compte -> false;

    boolean imposeA(CompteUtilisateur compte);
}
