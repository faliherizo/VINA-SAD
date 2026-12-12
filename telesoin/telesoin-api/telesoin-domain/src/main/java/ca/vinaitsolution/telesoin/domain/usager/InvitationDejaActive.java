package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une seule invitation de l'usager vaut à la fois (US-642, ADR-0244) : révoquer l'active avant d'en émettre une. */
public class InvitationDejaActive extends RegleMetierViolee {

    public InvitationDejaActive() {
        super("refus.domaine.usager.invitation-deja-active",
                "L'usager a déjà une invitation au portail active : révoquez-la avant d'en émettre une nouvelle.");
    }
}
