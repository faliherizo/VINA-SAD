package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * US-641 (ADR-0244) — le compte d'un usager ne s'ouvre pas à l'écran des comptes : il s'ouvre par l'activation d'une
 * invitation à usage unique, seule à connaître la fiche à laquelle il se rattache.
 */
public class CompteDUsagerParInvitation extends RegleMetierViolee {

    public CompteDUsagerParInvitation() {
        super("refus.domaine.identite.compte-usager-s-ouvre-par-invitation",
                "Le compte d'un usager ne s'ouvre pas à l'écran des comptes : il s'ouvre par une invitation à usage "
                        + "unique, émise depuis son dossier, qui le rattache à sa fiche.");
    }
}
