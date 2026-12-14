package ca.vinaitsolution.telesoin.infrastructure.communication;

import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Un relais SMTP d'essai (US-644) : il retient ce qu'on lui confie, sans rien joindre, et tombe en panne à la
 * demande — avec un message qui cite l'adresse, comme le ferait un vrai relais, pour éprouver qu'elle ne sort pas.
 */
public final class RelaisDEssai extends JavaMailSenderImpl implements BoiteDEssai {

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

    @Override
    public JavaMailSender relais() {
        return this;
    }

    @Override
    public void tomberEnPanne() {
        enPanne = true;
    }

    @Override
    public List<String> destinataires() {
        List<String> destinataires = new ArrayList<>();
        simples.forEach(message -> destinataires.addAll(List.of(message.getTo())));
        for (MimeMessage courriel : courriels) {
            try {
                Arrays.stream(courriel.getAllRecipients()).map(Address::toString).forEach(destinataires::add);
            } catch (MessagingException echec) {
                throw new IllegalStateException(echec);
            }
        }
        return destinataires;
    }

    /** Tout le texte remis : sujet et corps de chaque message, parties brute et HTML comprises. */
    @Override
    public List<String> textes() {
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
