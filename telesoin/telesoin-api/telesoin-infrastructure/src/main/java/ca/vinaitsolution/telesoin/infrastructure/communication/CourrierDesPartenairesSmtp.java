package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Invitation au portail partenaire par le relais SMTP de l'établissement (critère 8.6, ADR-0059). Sujet et corps
 * fixes : rien de la demande, de l'usager ni du mandat — le domaine ne fournit que {@link InvitationAuPortail#MESSAGE}.
 * Sans relais configuré, rien n'est tenté.
 */
public class CourrierDesPartenairesSmtp implements CourrierDesPartenaires {

    static final String SUJET = "Portail partenaire — du nouveau vous attend";
    private static final Logger JOURNAL = LoggerFactory.getLogger(CourrierDesPartenairesSmtp.class);

    private final JavaMailSender expediteur;
    private final String adresseDExpedition;

    public CourrierDesPartenairesSmtp(JavaMailSender expediteur, String adresseDExpedition) {
        this.expediteur = expediteur;
        this.adresseDExpedition = adresseDExpedition;
    }

    @Override
    public boolean estDisponible() {
        return expediteur != null && adresseDExpedition != null && !adresseDExpedition.isBlank();
    }

    @Override
    public boolean inviter(InvitationAuPortail invitation) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(adresseDExpedition);
        message.setTo(invitation.destinataire());
        message.setSubject(SUJET);
        message.setText(InvitationAuPortail.MESSAGE
                + "\n\nOuvrez votre portail partenaire pour en prendre connaissance."
                + "\n\nCe message est automatique ; il ne se répond pas.");
        try {
            expediteur.send(message);
            return true;
        } catch (MailException echec) {
            // Le journal technique ne reçoit que la nature de l'échec : le texte du relais cite l'adresse (ADR-0031).
            JOURNAL.warn("Invitation non remise au partenaire {} : {}", invitation.partenaire(),
                    echec.getClass().getSimpleName());
            return false;
        }
    }
}
