package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Passerelle par défaut : elle consigne l'intention d'envoi, et n'émet rien.
 *
 * <p>Ce n'est pas un bouchon d'attente mais l'état honnête d'un déploiement sans relais configuré.
 * Le point important est qu'elle <strong>rend un échec</strong>, non une réussite : la trace dira
 * « non remis », et un établissement qui croit notifier ses usagers s'en apercevra en lisant son
 * journal plutôt qu'en recevant l'appel de quelqu'un qui n'a rien reçu depuis trois semaines.
 *
 * <p>C'est la correction du défaut d'origine : le drapeau « remis » était posé à vrai d'avance, et
 * la plateforme affirmait donc que tout arrivait alors que rien ne partait.
 */
public class PasserelleJournalSeul implements PasserelleDEnvoi {

    private static final Logger JOURNAL = LoggerFactory.getLogger(PasserelleJournalSeul.class);

    private final CanalCommunication canal;

    public PasserelleJournalSeul(CanalCommunication canal) {
        this.canal = canal;
    }

    @Override
    public CanalCommunication canal() {
        return canal;
    }

    @Override
    public boolean estDisponible() {
        /*
         * Indisponible, délibérément.
         *
         * Se déclarer disponible ferait tenter quatre cents envois qui échoueraient un par un, et
         * noierait le journal. Indisponible, l'absence de relais se dit une fois, avant la série.
         */
        return false;
    }

    @Override
    public ResultatEnvoi envoyer(EnvoiNotification envoi) {
        // Le corps du message n'est pas journalisé (ADR-0031). Le domaine interdit déjà le clinique
        // sur ce canal, mais le journal technique ne doit pas dépendre de cette garantie lointaine :
        // un texte de rappel paramétré par l'établissement peut nommer une mesure ou un traitement.
        JOURNAL.info("Notification non émise (aucun relais {} configuré) — usager {}",
                canal.libelle(), envoi.usager());
        return ResultatEnvoi.echoue("aucun relais " + canal.libelle() + " configuré");
    }
}
