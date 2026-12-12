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
     * L'invitation dont le jeton a cette empreinte, sans contexte d'autorisation, <strong>verrouillée en écriture
     * jusqu'à la fin de l'unité de travail qui la lit</strong> (US-643).
     *
     * <p>Comme {@code DepotComptes.parIdentifiantDeConnexion} : l'activation <em>précède</em> tout contexte, et
     * c'est le jeton qui fait connaître l'établissement. L'empreinte est unique sur toute la plateforme.
     *
     * <p>Le verrou fait de l'activation une section critique par invitation : deux activations simultanées du même
     * lien à usage unique s'exécutent l'une après l'autre, et la seconde lit l'invitation déjà consommée (ou l'essai
     * faux déjà compté) par la première. Sans lui, deux comptes s'ouvriraient d'un seul lien, et deux essais faux
     * simultanés n'en compteraient qu'un. À n'appeler que dans l'unité de l'activation, qui écrit puis libère.
     */
    Optional<InvitationAuPortailDeLUsager> verrouilleePourLActivation(EmpreinteDeSecret jeton);

    /**
     * L'invitation dont l'activation a ouvert ce compte, sans contexte d'autorisation (US-643) : la connexion la relit
     * pour savoir si le second facteur est imposé au compte, avant que son établissement soit connu.
     */
    Optional<InvitationAuPortailDeLUsager> ayantOuvertLeCompte(String identifiantDeConnexion);
}
