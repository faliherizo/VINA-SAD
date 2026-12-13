package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Le lien d'invitation au portail par le relais SMTP de l'établissement (US-644, ADR-0244) : texte brut et HTML, dans
 * la langue demandée, au courriel de la fiche. <strong>Le code n'y part jamais</strong> : la règle des deux canaux le
 * refuse en amont, et cette passerelle le refuse encore, par défense en profondeur. L'avis de suspension d'un compte
 * par une fusion de dossiers (US-647) y part aussi, avec l'adresse de connexion pour seul lien.
 */
public class MessagerieDesInvitationsParCourriel implements MessagerieDesInvitations {

    private static final Logger JOURNAL = LoggerFactory.getLogger(MessagerieDesInvitationsParCourriel.class);

    private final JavaMailSender relais;
    private final String expediteurDeLaPlateforme;
    private final RedactionDesInvitations redaction = new RedactionDesInvitations();

    public MessagerieDesInvitationsParCourriel(JavaMailSender relais, String expediteurDeLaPlateforme) {
        this.relais = relais;
        this.expediteurDeLaPlateforme = expediteurDeLaPlateforme;
    }

    @Override
    public CanalDeRemise canal() {
        return CanalDeRemise.COURRIEL;
    }

    @Override
    public boolean estDisponible() {
        return relais != null && expediteurDeLaPlateforme != null && !expediteurDeLaPlateforme.isBlank();
    }

    @Override
    public void remettre(MessageDInvitation message) {
        if (!estDisponible()) {
            throw CanalDeRemiseIndisponible.pour(canal());
        }
        if (message.part() == PartDeLInvitation.CODE) {
            throw new IllegalArgumentException("Le code de remise ne part jamais par courriel (ADR-0244).");
        }
        try {
            relais.send(rediger(message));
        } catch (MailException | MessagingException echec) {
            // Le journal technique ne reçoit que la nature de l'échec : le texte du relais cite l'adresse (ADR-0031).
            JOURNAL.warn("Courriel d'invitation non remis : {}", echec.getClass().getSimpleName());
            throw RemiseNonAboutie.pour(canal());
        }
    }

    private MimeMessage rediger(MessageDInvitation message) throws MessagingException {
        MimeMessage courriel = relais.createMimeMessage();
        MimeMessageHelper aide = new MimeMessageHelper(courriel, true, StandardCharsets.UTF_8.name());
        aide.setFrom(message.expediteur().orElse(expediteurDeLaPlateforme));
        aide.setTo(message.destinataire());
        aide.setSubject(redaction.sujet(message));
        aide.setText(redaction.texteBrut(message), redaction.html(message));
        courriel.setHeader("Content-Language", message.langue().etiquette());
        return courriel;
    }
}
