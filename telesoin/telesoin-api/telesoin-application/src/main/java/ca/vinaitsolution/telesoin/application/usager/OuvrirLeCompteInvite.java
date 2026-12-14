package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantDeConnexionAttribue;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;

/**
 * L'ouverture du compte qu'une invitation vérifiée autorise (US-643, ADR-0244) : la seule voie par laquelle un compte
 * d'usager s'ouvre, et la seule classe admise à accorder le rôle d'usager ({@code OuvertureDesComptesArchitectureTest}).
 *
 * <p>Le compte appartient à l'établissement de l'invitation; son identifiant de connexion est attribué, son mot de passe
 * choisi par la personne, jamais « à changer » : nul autre ne le connaît (18.11). Le compte de l'usager porte l'UUID de
 * sa fiche pour identité métier; celui d'un proche, son identifiant, et le consentement de l'usager que l'invitation
 * promettait naît avec lui (ADR-0028). L'invitation est consommée dans le même geste, journalisé sous le compte ouvert.
 */
public class OuvrirLeCompteInvite {

    private final Sources sources;
    private final PolitiqueDesMotsDePasse politique;
    private final Clock horloge;

    /**
     * Ce que l'ouverture écrit; la représentation qu'une invitation de représentant tient en attente (US-646) se lie au
     * compte ouvert.
     */
    public record Sources(DepotComptes comptes, DepotConsentements consentements,
                          DepotInvitationsAuPortailDeLUsager invitations, DepotRepresentations representations) {
    }

    /** L'invitation vérifiée, le nom affiché, le mot de passe choisi, et si le second facteur est imposé. */
    public record Ouverture(InvitationAuPortailDeLUsager invitation, String nomAffichage, String motDePasse,
                            boolean secondFacteurImpose) {

        /** Masqué : un mot de passe n'apparaît dans aucun journal, aucune trace d'exception. */
        @Override
        public String toString() {
            return "Ouverture[invitation=" + invitation.identifiant() + ", motDePasse=masqué]";
        }
    }

    public OuvrirLeCompteInvite(Sources sources, PolitiqueDesMotsDePasse politique, Clock horloge) {
        this.sources = sources;
        this.politique = politique;
        this.horloge = horloge;
    }

    /** Le rôle du compte qu'ouvre une invitation de cette nature. */
    public static Role roleDe(NatureDInvitation nature) {
        return nature == NatureDInvitation.PROCHE ? Role.ROLE_TS_PROCHE : Role.ROLE_TS_USAGER;
    }

    /**
     * Ouvre le compte nommé par ce contexte, pour la fiche de cet usager.
     *
     * @param compteOuvert l'identifiant attribué, l'établissement et le rôle du compte à ouvrir : l'auteur de l'acte
     */
    @Journalise(ActeJournalise.ACTIVER_LE_COMPTE_DE_L_USAGER)
    public void ouvrir(ContexteAutorisation compteOuvert, IdentifiantUsager usager, Ouverture ouverture) {
        InvitationAuPortailDeLUsager invitation = ouverture.invitation();
        String empreinte = politique.empreinteAcceptable(invitation.etablissement(), ouverture.motDePasse());
        IdentifiantDeConnexionAttribue identifiant =
                new IdentifiantDeConnexionAttribue(compteOuvert.identifiantUtilisateur());
        Instant maintenant = horloge.instant();
        sources.comptes().enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant.valeur(),
                identiteMetier(usager, invitation, identifiant), invitation.etablissement(), ouverture.nomAffichage(),
                Set.of(roleDe(invitation.nature())), empreinte, false), maintenant));
        invitation.proche().ifPresent(proche -> consentir(compteOuvert, invitation, proche,
                new Ouvert(identifiant, maintenant)));
        invitation.consommer(maintenant, identifiant, ouverture.secondFacteurImpose());
        sources.invitations().enregistrer(invitation);
    }

    /** L'usager est reconnu par l'UUID de sa fiche (AccesAuDossier); le proche, par son compte. */
    private static String identiteMetier(IdentifiantUsager usager, InvitationAuPortailDeLUsager invitation,
                                         IdentifiantDeConnexionAttribue identifiant) {
        return invitation.nature() == NatureDInvitation.USAGER ? usager.toString() : identifiant.valeur();
    }

    /** Le compte ouvert, et quand. */
    private record Ouvert(IdentifiantDeConnexionAttribue identifiant, Instant le) {
    }

    /**
     * Le consentement que l'usager a donné à l'invitation, recueilli par qui l'a émise; s'il est de portée
     * « représentation », la représentation qui l'attendait se lie au compte ouvert (US-646).
     */
    private void consentir(ContexteAutorisation compteOuvert, InvitationAuPortailDeLUsager invitation,
                           ProcheInvite proche, Ouvert ouvert) {
        Consentement consentement = Consentement.accorder(invitation.usager(), invitation.etablissement(),
                new Consentement.Beneficiaire(ouvert.identifiant().valeur(), proche.type(), proche.portee()),
                ouvert.le(), invitation.cycle().emisePar());
        sources.consentements().enregistrer(consentement);
        if (proche.portee().representation()) {
            sources.representations().enAttenteDeLInvitation(compteOuvert, invitation.identifiant())
                    .ifPresent(representation -> {
                        representation.lier(ouvert.identifiant().valeur(), consentement.identifiant());
                        sources.representations().enregistrer(representation);
                    });
        }
    }
}
