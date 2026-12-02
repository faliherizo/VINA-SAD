package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import java.time.Instant;
import java.util.List;

/**
 * Ce que les échanges montrent et reçoivent (ADR-0182). Les vues qui répondent à un geste journalisé précisent leur
 * entrée de journal par le fil, le message ou l'appel visés — jamais par le texte.
 */
public final class VuesDesEchanges {

    private VuesDesEchanges() {
    }

    /** La colonne des discussions : chaque fil lisible, le compte de non-lus, et ce que la personne peut ouvrir. */
    public record VueDesDiscussions(List<VueDiscussion> discussions, int nonLus, boolean peutCreerUnGroupe,
                                    boolean peutEcrireADeux) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "discussions : " + discussions.size();
        }
    }

    /** Une discussion de la colonne : groupe d'équipe, groupe transverse ou fil à deux. */
    public record VueDiscussion(String identifiant, String nature, String nom, int nonLus, Instant dernierMessageLe,
                                String dernierAuteur, String apercu, boolean archive, boolean appelEnCours) {
    }

    /** Un fil ouvert : qui y participe, ses messages lisibles, l'appel vivant, ce que la personne peut y faire. */
    public record VueDuFil(String identifiant, String nature, String nom, boolean archive, String moi,
                           List<VueParticipantDEchange> participants, List<VueMessageDEchange> messages, VueAppelDeFil appel,
                           DroitsDansLeFil droits) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "fil " + identifiant;
        }
    }

    /** Ce que la personne peut faire dans le fil. */
    public record DroitsDansLeFil(boolean ecrire, boolean gerer, boolean appeler) {
    }

    /** Une personne du fil, avec le partenaire au nom duquel elle participe s'il y a lieu. */
    public record VueParticipantDEchange(String compte, String nom, String role, String partenaire, boolean actif) {
    }

    /**
     * Un message tel que le lecteur le voit. Supprimé, il garde sa place : ni texte, ni pièces, ni réactions. Son
     * acheminement n'est servi qu'à son auteur.
     */
    public record VueMessageDEchange(String identifiant, String fil, String auteur, String nomAuteur, String texte,
                             Instant envoyeLe, ModificationDuMessage modification, DestinationDuMessage destination,
                             List<VuePieceDEchange> pieces, List<VueReactionDEchange> reactions, VueAcheminementDuMessage acheminement)
            implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "fil " + fil + ", message " + identifiant;
        }
    }

    /** Modifié (versions gardées), ou supprimé par qui et quand. */
    public record ModificationDuMessage(boolean modifie, Instant modifieLe, int versions, boolean supprime, String supprimePar,
                               String nomSupprimePar, Instant supprimeLe) {
    }

    /** À qui va le message, et à quoi il répond. */
    public record DestinationDuMessage(String priveA, String nomPriveA, String repondA) {
    }

    /** Une pièce, sans son contenu, avec le verdict de l'antivirus. */
    public record VuePieceDEchange(String identifiant, String nom, String typeDuContenu, long taille, String analyse) {
    }

    /** Le compte d'une réaction, et si l'une est la mienne. */
    public record VueReactionDEchange(String reaction, int nombre, boolean parMoi) {
    }

    /** Envoyé à N, reçu par R, lu par L. */
    public record VueAcheminementDuMessage(int destinataires, int recus, int lus) {
    }

    /** Un message trouvé par la recherche, dans la seule portée du lecteur. */
    public record VueTrouvaille(String fil, String nomDuFil, String message, String auteur, Instant envoyeLe,
                                String apercu) {
    }

    /** Les personnes à qui écrire ou à inviter : collègues de l'établissement, comptes des partenaires actifs. */
    public record VueAnnuaireDesEchanges(List<VuePersonneDeLAnnuaire> collegues, List<VuePersonneDeLAnnuaire> partenaires) {
    }

    /** Une personne de l'annuaire. */
    public record VuePersonneDeLAnnuaire(String compte, String nom, String partenaire) {
    }

    /** Le fil créé, retrouvé ou recomposé : l'écran y conduit. */
    public record VueFilOuvert(String fil, boolean cree) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "fil " + fil;
        }
    }

    /** Un appel de fil, vu par la personne : son propre état, et s'il lui sonne. */
    public record VueAppelDeFil(String identifiant, String fil, String lancePar, String nomLancePar,
                                boolean avecVideo, String etat, Instant lanceLe, Instant debuteLe, Instant termineLe,
                                long presents, String monEtat, boolean entrant, List<VueInviteDAppelDeFil> invites)
            implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "fil " + fil + ", appel " + identifiant;
        }
    }

    /** Une personne invitée à l'appel, et où elle en est. */
    public record VueInviteDAppelDeFil(String compte, String nom, String etat) {
    }

    /** L'appel et le jeton d'entrée dans sa salle, court, émis après les règles du fil. */
    public record VueAccesAppel(VueAppelDeFil appel, JetonAccesMedia jeton) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return appel.precisionAuJournal();
        }
    }

    /** Le contenu en clair d'une pièce, prêt à télécharger. */
    public record ContenuDePiece(String nomDuFichier, String typeDuContenu, byte[] octets) {
    }

    /** Un fichier reçu avec un message, avant l'antivirus. */
    public record FichierRecu(String nom, byte[] contenu) {
    }

    /** Ce qu'on envoie : le texte, à qui, en réponse à quoi, et les fichiers. */
    public record Envoi(String texte, String priveA, String repondA, List<FichierRecu> fichiers) {
    }
}
