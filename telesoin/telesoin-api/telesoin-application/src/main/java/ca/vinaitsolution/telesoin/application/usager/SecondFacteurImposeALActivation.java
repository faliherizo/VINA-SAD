package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.ImpositionsDuSecondFacteur;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;

/**
 * Le second facteur imposé à un compte à son ouverture, lu sur l'invitation qui l'a ouvert (US-643, ADR-0244). Seuls
 * les comptes d'usager et de proche s'ouvrent ainsi : les autres ne lisent rien.
 */
public final class SecondFacteurImposeALActivation implements ImpositionsDuSecondFacteur {

    private final DepotInvitationsAuPortailDeLUsager invitations;

    public SecondFacteurImposeALActivation(DepotInvitationsAuPortailDeLUsager invitations) {
        this.invitations = invitations;
    }

    @Override
    public boolean imposeA(CompteUtilisateur compte) {
        if (!compte.roles().contains(Role.ROLE_TS_USAGER) && !compte.roles().contains(Role.ROLE_TS_PROCHE)) {
            return false;
        }
        return invitations.ayantOuvertLeCompte(compte.identifiant())
                .map(invitation -> invitation.activation().secondFacteurImpose()).orElse(false);
    }
}
