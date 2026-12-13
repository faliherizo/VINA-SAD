package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerSuspendu;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * L'activation d'une invitation réémise pour un usager qui a déjà son compte (US-645, ADR-0244) : le « mot de passe
 * oublié ». Aucun compte ne s'ouvre; celui de la fiche garde son identifiant, son second facteur et ses consentements, et
 * reçoit le mot de passe que la personne vient de choisir. Le verrouillage par essais faux tombe avec l'ancien.
 *
 * <p>Le second facteur reste imposé s'il l'était, ou le devient si l'établissement ou l'origine de l'invitation
 * l'impose : une réémission ne l'allège jamais. Un compte suspendu ne se reprend pas : sa suspension se lève par sa
 * cause.
 */
public class ReprendreLeCompteParLInvitation {

    private final Sources sources;
    private final PolitiqueDesMotsDePasse politique;
    private final Clock horloge;

    /** Ce que la reprise lit et écrit. */
    public record Sources(DepotComptes comptes, DepotInvitationsAuPortailDeLUsager invitations,
                          DepotSecondsFacteurs facteurs) {
    }

    /** Le second facteur du compte repris : imposé ou non, et déjà inscrit ou non. */
    public record Reprise(boolean secondFacteurImpose, boolean secondFacteurInscrit) {
    }

    public ReprendreLeCompteParLInvitation(Sources sources, PolitiqueDesMotsDePasse politique, Clock horloge) {
        this.sources = sources;
        this.politique = politique;
        this.horloge = horloge;
    }

    /** Le compte que cette fiche a déjà dans l'établissement de l'invitation, actif ou non. */
    public Optional<CompteUtilisateur> compteDeLaFiche(InvitationAuPortailDeLUsager invitation) {
        return AccesAuPortail.compteDeLaFiche(sources.comptes(),
                ContexteAutorisation.systeme(invitation.etablissement()), invitation.usager());
    }

    /**
     * Remplace le mot de passe du compte nommé par ce contexte et consomme l'invitation.
     *
     * @param titulaire     le compte repris, auteur de l'acte
     * @param imposeParLesRegles le second facteur imposé par l'établissement ou par l'origine de l'invitation
     */
    @Journalise(ActeJournalise.REPRENDRE_LE_COMPTE_PAR_LA_REEMISSION)
    public Reprise reprendre(ContexteAutorisation titulaire, IdentifiantUsager usager,
                             OuvrirLeCompteInvite.Ouverture ouverture, boolean imposeParLesRegles) {
        InvitationAuPortailDeLUsager invitation = ouverture.invitation();
        CompteUtilisateur compte = sources.comptes().parIdentifiantDeConnexion(titulaire.identifiantUtilisateur())
                .filter(CompteUtilisateur::estActif)
                .filter(trouve -> usager.toString().equals(trouve.identifiantMetier()))
                .orElseThrow(CompteDUsagerSuspendu::new);
        String empreinte = politique.empreinteAcceptable(invitation.etablissement(), ouverture.motDePasse());
        boolean impose = imposeParLesRegles || sources.invitations().ayantOuvertLeCompte(compte.identifiant())
                .map(precedente -> precedente.activation().secondFacteurImpose()).orElse(false);
        Instant maintenant = horloge.instant();
        compte.changerLeMotDePasse(empreinte, maintenant);
        sources.comptes().enregistrer(compte);
        invitation.consommerPourLeCompteRepris(maintenant, compte.identifiant(), impose);
        sources.invitations().enregistrer(invitation);
        boolean inscrit = sources.facteurs().parCompte(compte.identifiant()).filter(SecondFacteur::estActif).isPresent();
        return new Reprise(impose, inscrit);
    }
}
