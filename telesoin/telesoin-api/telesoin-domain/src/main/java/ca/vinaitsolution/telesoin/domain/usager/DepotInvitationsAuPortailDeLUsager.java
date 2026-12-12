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

    /**
     * L'invitation dont le jeton a cette empreinte, sans contexte d'autorisation (US-643).
     *
     * <p>Comme {@code DepotComptes.parIdentifiantDeConnexion} : l'activation <em>précède</em> tout contexte, et
     * c'est le jeton qui fait connaître l'établissement. L'empreinte est unique sur toute la plateforme.
     */
    Optional<InvitationAuPortailDeLUsager> parEmpreinteDuJeton(EmpreinteDeSecret jeton);

    /**
     * L'invitation dont l'activation a ouvert ce compte, sans contexte d'autorisation (US-643) : la connexion la relit
     * pour savoir si le second facteur est imposé au compte, avant que son établissement soit connu.
     */
    Optional<InvitationAuPortailDeLUsager> ayantOuvertLeCompte(String identifiantDeConnexion);
}
