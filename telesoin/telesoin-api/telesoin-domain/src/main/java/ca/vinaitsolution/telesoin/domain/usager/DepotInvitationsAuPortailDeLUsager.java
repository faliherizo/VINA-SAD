package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de persistance des invitations au portail (US-642, ADR-0244), cloisonné par établissement. */
public interface DepotInvitationsAuPortailDeLUsager {

    void enregistrer(InvitationAuPortailDeLUsager invitation);

    Optional<InvitationAuPortailDeLUsager> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les invitations de cette fiche, de toute nature et de tout état, les plus récentes d'abord. */
    List<InvitationAuPortailDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager);
}
