package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'usager a déjà un compte actif dans l'établissement (US-642, ADR-0244) : une invitation en ouvrirait un second.
 * Retrouver l'accès à un compte existant relève de la réémission (US-645).
 */
public class CompteDUsagerDejaOuvert extends RegleMetierViolee {

    public CompteDUsagerDejaOuvert() {
        super("refus.domaine.usager.compte-d-usager-deja-ouvert",
                "L'usager a déjà un compte actif au portail : aucune nouvelle invitation n'est nécessaire.");
    }
}
