package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/**
 * L'invitation n'existe pas pour cette fiche dans l'établissement (US-642) : la même réponse qu'elle n'existe pas du
 * tout ou qu'elle vise une autre fiche.
 */
public class InvitationIntrouvable extends RessourceIntrouvable {

    public InvitationIntrouvable() {
        super("refus.domaine.usager.invitation-introuvable",
                "Invitation au portail introuvable pour ce dossier.");
    }
}
