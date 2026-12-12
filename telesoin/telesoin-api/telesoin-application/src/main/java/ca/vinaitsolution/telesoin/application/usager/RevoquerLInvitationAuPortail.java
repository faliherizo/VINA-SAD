package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationIntrouvable;
import java.time.Clock;
import java.util.UUID;

/**
 * Révoquer une invitation au portail (US-642, ADR-0244) : son lien et son code cessent de valoir, aussitôt. Une
 * invitation d'une autre fiche, ou d'un autre établissement, est introuvable — la même réponse que l'inexistante.
 */
public class RevoquerLInvitationAuPortail {

    private final DepotInvitationsAuPortailDeLUsager invitations;
    private final Clock horloge;

    public RevoquerLInvitationAuPortail(DepotInvitationsAuPortailDeLUsager invitations, Clock horloge) {
        this.invitations = invitations;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.REVOQUER_L_INVITATION)
    public void revoquer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        AccesAuPortail.exigerLaPermission(contexte);
        InvitationAuPortailDeLUsager invitation = invitations.parIdentifiant(contexte, identifiant)
                .filter(trouvee -> trouvee.usager().equals(usager))
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .orElseThrow(InvitationIntrouvable::new);
        invitation.revoquer(contexte.identifiantUtilisateur(), horloge.instant());
        invitations.enregistrer(invitation);
    }
}
