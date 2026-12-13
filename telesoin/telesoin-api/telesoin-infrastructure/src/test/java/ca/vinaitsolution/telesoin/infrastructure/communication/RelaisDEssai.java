package ca.vinaitsolution.telesoin.infrastructure.communication;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Un relais SMTP d'essai (US-644) : il retient ce qu'on lui confie, sans rien joindre, et tombe en panne à la
 * demande — avec un message qui cite l'adresse, comme le ferait un vrai relais, pour éprouver qu'elle ne sort pas.
 */
final class RelaisDEssai extends JavaMailSenderImpl {

    final List<MimeMessage> courriels = new ArrayList<>();
    final List<SimpleMailMessage> simples = new ArrayList<>();
    boolean enPanne;

    /** Comme un transport réel, le relais fixe les en-têtes de chaque partie avant de l'expédier. */
    @Override
    public void send(MimeMessage... messages) {
        panne();
        for (MimeMessage message : messages) {
            try {
                message.saveChanges();
            } catch (MessagingException echec) {
                throw new MailSendException("message illisible", echec);
            }
            courriels.add(message);
        }
    }

    @Override
    public void send(SimpleMailMessage... messages) {
        panne();
        simples.addAll(List.of(messages));
    }

    private void panne() {
        if (enPanne) {
            throw new MailSendException("550 rita.tremblay@exemple.invalid : boîte inconnue");
        }
    }

    /** Tout le texte remis : sujet et corps de chaque message, parties brute et HTML comprises. */
    List<String> textes() {
        List<String> textes = new ArrayList<>();
        simples.forEach(message -> textes.add(message.getSubject() + "\n" + message.getText()));
        for (MimeMessage courriel : courriels) {
            try {
                textes.add(courriel.getSubject() + "\n" + ContenuMime.texte(courriel));
            } catch (MessagingException | IOException echec) {
                throw new IllegalStateException(echec);
            }
        }
        return textes;
    }
}
