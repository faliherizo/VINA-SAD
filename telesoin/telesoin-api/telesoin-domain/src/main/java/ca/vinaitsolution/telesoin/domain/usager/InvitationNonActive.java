package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une invitation échue, révoquée ou déjà utilisée ne se révoque plus (US-642, ADR-0244). */
public class InvitationNonActive extends RegleMetierViolee {

    public InvitationNonActive() {
        super("refus.domaine.usager.invitation-non-active",
                "Cette invitation au portail n'est plus active : elle est échue, révoquée ou déjà utilisée.");
    }
}
