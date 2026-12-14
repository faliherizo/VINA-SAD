package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** L'établissement n'offre pas l'identité numérique citoyenne, ou l'a désactivée (US-649, ADR-0264). */
public class IdentiteNumeriqueNonOfferte extends RegleMetierViolee {

    public IdentiteNumeriqueNonOfferte() {
        super("refus.domaine.identite.identite-numerique-non-offerte",
                "Votre établissement n'offre pas l'identité numérique. Activez votre compte en choisissant un mot de "
                + "passe.");
    }
}
