package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;

/**
 * Garde commune aux règles qui décident sur un attribut de référentiel (ADR-0004, FONC-T03).
 *
 * <p>Une donnée du dossier référence sa valeur par identifiant; la règle reçoit la valeur lue pour
 * en consulter les attributs. Si l'appelant se trompait de valeur, la règle déciderait sur les
 * attributs d'une autre — par exemple exiger un prescripteur pour une ligne déclarée par l'usager —
 * sans que rien ne le signale. D'où ce contrôle, une erreur de programmation et non de saisie.
 */
final class ValeurLue {

    private ValeurLue() {
    }

    static ValeurDeReferentiel exiger(ValeurDeReferentiel lue, IdentifiantValeur referencee) {
        if (lue == null || !lue.id().equals(referencee)) {
            throw new IllegalArgumentException(
                    "La valeur de référentiel lue n'est pas celle que la donnée référence.");
        }
        return lue;
    }
}
