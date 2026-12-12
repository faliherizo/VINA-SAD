package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import java.time.Instant;

/**
 * Une invitation au portail telle que le personnel la voit (US-642) : jamais ses secrets ni leurs empreintes.
 *
 * @param revoqueeA   nul si elle n'a pas été révoquée
 * @param nomDuProche nul pour une invitation de l'usager
 */
public record VueInvitation(String identifiant, NatureDInvitation nature, EtatDeLInvitation etat, Instant emiseA,
                            Instant echeance, String emisePar, Instant revoqueeA, String nomDuProche) {

    static VueInvitation de(InvitationAuPortailDeLUsager invitation, Instant maintenant) {
        InvitationAuPortailDeLUsager.Cycle cycle = invitation.cycle();
        return new VueInvitation(invitation.identifiant().toString(), invitation.nature(),
                invitation.etatA(maintenant), cycle.emiseA(), cycle.echeance(), cycle.emisePar(), cycle.revoqueeA(),
                invitation.proche().map(ProcheInvite::nom).orElse(null));
    }
}
