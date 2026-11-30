package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Port : une fonctionnalité est-elle offerte à l'établissement de la personne (US-567, ADR-0167) ? Les cas
 * d'utilisation le lisent sans dépendre de la plateforme qui en décide.
 */
@FunctionalInterface
public interface OffreDesFonctionnalites {

    boolean estOfferte(ContexteAutorisation contexte, CleDeFonctionnalite fonctionnalite);

    /** @throws FonctionnaliteNonOfferte si l'établissement ne l'a pas */
    default void exigerOfferte(ContexteAutorisation contexte, CleDeFonctionnalite fonctionnalite) {
        if (!estOfferte(contexte, fonctionnalite)) {
            throw new FonctionnaliteNonOfferte(fonctionnalite);
        }
    }
}
