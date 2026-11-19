package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Passerelle de courriel, par le relais SMTP de l'établissement.
 *
 * <p>C'est la seule des trois passerelles externes qui ne dépende d'aucun fournisseur : un
 * établissement possède son relais. SMS et téléphonie supposent un contrat avec un opérateur, que
 * l'avis n'arrête pas — mais elles se branchent sur le même port, et rien d'autre ne changera.
 *
 * <p><strong>Le sujet et le corps ne portent rien de clinique</strong>, et ce n'est pas une
 * précaution de rédaction : le domaine refuse à la construction un envoi clinique sur ce canal. Ce
 * qui parvient à la boîte aux lettres est une invitation à ouvrir la plateforme, lisible sur un
 * écran verrouillé sans que cela apprenne quoi que ce soit à qui regarde par-dessus l'épaule.
 */
public class PasserelleCourrielSmtp implements PasserelleDEnvoi {

    private static final Logger JOURNAL = LoggerFactory.getLogger(PasserelleCourrielSmtp.class);

    /**
     * Sujet fixe, sans rien de la situation.
     *
     * <p>Un sujet qui dirait « votre saturation » divulguerait à l'aperçu du téléphone ce que le
     * corps se garde bien d'écrire — et l'aperçu est précisément ce qu'on lit sans déverrouiller.
     */
    private static final String SUJET = "VINA TÉLÉSOIN — un message vous attend";

    private final JavaMailSender expediteur;
    private final String adresseDExpedition;

    public PasserelleCourrielSmtp(JavaMailSender expediteur, String adresseDExpedition) {
        this.expediteur = expediteur;
        this.adresseDExpedition = adresseDExpedition;
    }

    @Override
    public CanalCommunication canal() {
        return CanalCommunication.COURRIEL;
    }

    @Override
    public boolean estDisponible() {
        return expediteur != null && adresseDExpedition != null && !adresseDExpedition.isBlank();
    }

    @Override
    public ResultatEnvoi envoyer(EnvoiNotification envoi) {
        if (envoi.destinataire() == null || envoi.destinataire().isBlank()) {
            /*
             * Sans adresse, l'échec est immédiat et nommé.
             *
             * Laisser le relais le découvrir produirait une exception une seconde plus tard, dont
             * le message parlerait de syntaxe SMTP là où la cause est une fiche d'usager
             * incomplète — et l'exploitation chercherait du côté du serveur de courriel.
             */
            return ResultatEnvoi.echoue("aucune adresse de courriel au dossier");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(adresseDExpedition);
        message.setTo(envoi.destinataire());
        message.setSubject(SUJET);
        message.setText(envoi.message()
                + "\n\nOuvrez l'application VINA TÉLÉSOIN pour en savoir plus."
                + "\n\nCe message est automatique ; il ne se répond pas.");

        try {
            expediteur.send(message);
            return ResultatEnvoi.aboutit();
        } catch (MailException echec) {
            // Le motif va au journal, jamais à l'usager : « adresse rejetée par le serveur » se dit
            // à l'exploitation, pas à une personne de quatre-vingts ans qui n'y peut rien. Le journal
            // technique n'en reçoit que la nature : le texte du serveur de courriel cite l'adresse du
            // destinataire, un renseignement personnel qui n'y a pas sa place (ADR-0031).
            JOURNAL.warn("Courriel non remis à l'usager {} : {}", envoi.usager(), echec.getClass().getSimpleName());
            return ResultatEnvoi.echoue(echec.getMessage());
        }
    }
}
