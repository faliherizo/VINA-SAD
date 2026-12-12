package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Signal individuel : « relisez, il s'est passé quelque chose dans ce dossier » (US-633, ADR-0238).
 *
 * <p>Les sujets de diffusion sont par dossier ({@code /topic/usagers/{id}/…}) : seul l'écran ouvert sur ce dossier
 * les entend. L'infirmière sur son accueil, l'usager sur l'accueil de son téléphone n'apprenaient un message ou un
 * appel qu'au relevé suivant — une minute sur le web, trente secondes sur le téléphone. Pour un appel qui sonne, c'est
 * l'appelant qui raccroche avant que rien n'ait sonné.
 *
 * <p><strong>Qui reçoit.</strong> Chaque personne <em>connectée</em> que l'abonnement au dossier admettrait : la même
 * décision que {@code /topic/usagers/{id}/…} ({@link SuivreUnDossierEnDirect}), même établissement, même portée
 * d'équipe, même consentement du proche. Aucune règle propre au signal, donc aucune divergence possible : qui ne peut
 * pas lire le dossier n'en reçoit aucun signal, et un autre établissement jamais.
 *
 * <p><strong>Ce qu'il porte.</strong> La nature de l'événement et le dossier, et pour un appel sa vue — celle que le
 * sujet du dossier diffuse déjà. Jamais le contenu d'un message : le signal fait relire, il ne remplace pas la
 * lecture, qui reste journalisée.
 *
 * <p><strong>Effet de bord, jamais condition.</strong> Un signal perdu (client déconnecté, refus) ne change rien à
 * l'écriture; le relevé périodique des clients demeure le filet.
 */
@Component
public class SignauxPersonnels {

    /** File individuelle des signaux, telle que le client s'y abonne : {@code /user/queue/signaux}. */
    public static final String FILE_DES_SIGNAUX = "/queue/signaux";

    /** Ce qui s'est passé. */
    public enum Nature { MESSAGE, LECTURE, APPEL }

    /** Le signal : sa nature, le dossier, et la vue de l'appel quand c'en est un. */
    public record Signal(Nature nature, String usager, Object appel) {
    }

    private final ConnexionsTempsReel connexions;
    private final FournisseurContexte contextes;
    private final SuivreUnDossierEnDirect suivre;
    private final SimpMessagingTemplate messagerie;

    public SignauxPersonnels(ConnexionsTempsReel connexions, FournisseurContexte contextes,
                             SuivreUnDossierEnDirect suivre, SimpMessagingTemplate messagerie) {
        this.connexions = connexions;
        this.contextes = contextes;
        this.suivre = suivre;
        this.messagerie = messagerie;
    }

    /** Un message vient d'être écrit dans le fil de cet usager. */
    public void messageEcrit(IdentifiantUsager usager) {
        signaler(new Signal(Nature.MESSAGE, usager.toString(), null), usager);
    }

    /** Un message de ce fil vient d'être lu de l'autre côté : accusé de lecture, et comptes à relire. */
    public void messageLu(IdentifiantUsager usager) {
        signaler(new Signal(Nature.LECTURE, usager.toString(), null), usager);
    }

    /** Un appel de ce dossier a changé : ouvert, rejoint, refusé, terminé, annulé. */
    public void appel(IdentifiantUsager usager, Object vueDeLAppel) {
        signaler(new Signal(Nature.APPEL, usager.toString(), vueDeLAppel), usager);
    }

    private void signaler(Signal signal, IdentifiantUsager usager) {
        for (UtilisateurTempsReel personne : connexions.personnesConnectees()) {
            if (peutSuivre(personne, usager)) {
                messagerie.convertAndSendToUser(personne.getName(), FILE_DES_SIGNAUX, signal);
            }
        }
    }

    private boolean peutSuivre(UtilisateurTempsReel personne, IdentifiantUsager usager) {
        try {
            suivre.exigerLAbonnement(contextes.de(personne.utilisateur()), usager);
            return true;
        } catch (AccesRefuse refus) {
            return false;
        }
    }
}
