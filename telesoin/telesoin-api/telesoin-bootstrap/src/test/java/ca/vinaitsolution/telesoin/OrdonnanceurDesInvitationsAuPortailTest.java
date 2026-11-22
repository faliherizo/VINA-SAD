package ca.vinaitsolution.telesoin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.InviterLesPartenaires;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ordonnanceur des invitations : il délègue chaque passage au cas d'utilisation, éprouvé par ses propres essais. */
@DisplayName("Ordonnanceur des invitations au portail partenaire (ADR-0059)")
class OrdonnanceurDesInvitationsAuPortailTest {

    @Test
    @DisplayName("chaque passage invite, qu'il y ait des invitations remises ou non")
    void delegation() {
        InviterLesPartenaires inviter = mock(InviterLesPartenaires.class);
        when(inviter.executer()).thenReturn(2, 0);
        OrdonnanceurDesInvitationsAuPortail ordonnanceur = new OrdonnanceurDesInvitationsAuPortail(inviter);

        ordonnanceur.inviterLesPartenaires();
        ordonnanceur.inviterLesPartenaires();

        verify(inviter, times(2)).executer();
    }
}
