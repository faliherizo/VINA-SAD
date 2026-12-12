package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Ce que la messagerie annonce après une écriture, quelle que soit la voie de l'écriture (US-633).
 *
 * <p>Seul le point d'entrée STOMP diffusait un message. Or le web et le téléphone écrivent par HTTP : un message de
 * l'usager n'arrivait jamais en direct à l'écran de l'infirmière, même le fil ouvert, et n'y paraissait qu'au
 * rechargement. Les deux voies passent désormais par ici.
 */
@Component
public class AnnoncesDeLaMessagerie {

    private final EchangerDesMessages echangerDesMessages;
    private final DiffuseurTempsReel diffuseur;
    private final SignauxPersonnels signaux;

    public AnnoncesDeLaMessagerie(EchangerDesMessages echangerDesMessages, DiffuseurTempsReel diffuseur,
                                  SignauxPersonnels signaux) {
        this.echangerDesMessages = echangerDesMessages;
        this.diffuseur = diffuseur;
        this.signaux = signaux;
    }

    /**
     * Diffuse au fil du dossier le message enregistré, puis signale l'arrivée aux personnes concernées.
     *
     * <p>Le fil est relu plutôt que le message reconstruit : la vue diffusée est exactement celle que rendra le
     * prochain chargement de page.
     */
    public void messageEnregistre(ContexteAutorisation auteur, IdentifiantUsager usager, UUID identifiant) {
        echangerDesMessages.fil(auteur, usager, Pagination.premiere()).elements().stream()
                .filter(vue -> vue.identifiant().equals(identifiant.toString()))
                .findFirst()
                .ifPresent(vue -> diffuseur.diffuserUnMessage(usager.toString(), vue));
        signaux.messageEcrit(usager);
    }

    /** Une lecture consignée sert d'accusé à son auteur, et fait relire les comptes de l'autre côté. */
    public void lectureConsignee(EchangerDesMessages.LectureConsignee lecture) {
        signaux.messageLu(lecture.usager());
    }
}
