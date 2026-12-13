package ca.vinaitsolution.telesoin.persistance;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Un relais SMTP d'essai qui garde les courriels au lieu de les envoyer : la remise par courriel devient disponible
 * dans le contexte qui l'importe, et l'essai lit ce que l'usager aurait reçu. La rédaction MIME reste celle de
 * l'application; seul l'envoi réseau est retiré. Le relais réel est éprouvé par {@code InvitationsParMailpitTest}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class BoiteDesCourrielsDEssai {

    /** Un courriel reçu : ses destinataires et son texte brut. */
    public record Recu(List<String> destinataires, String texte) {
    }

    /** Les courriels gardés, dans l'ordre d'envoi. */
    public static final class Boite extends JavaMailSenderImpl {

        private final List<Recu> recus = new CopyOnWriteArrayList<>();

        @Override
        public void send(MimeMessage... messages) throws MailException {
            for (MimeMessage message : messages) {
                recus.add(lire(message));
            }
        }

        /** Les notifications en texte simple ne sont pas l'objet de ces essais : rien ne part, rien n'est gardé. */
        @Override
        public void send(org.springframework.mail.SimpleMailMessage... messages) {
            // Aucun envoi réseau depuis un essai.
        }

        /** Les courriels reçus à cette adresse. */
        public List<Recu> pour(String destinataire) {
            return recus.stream().filter(recu -> recu.destinataires().contains(destinataire)).toList();
        }

        private static Recu lire(MimeMessage message) {
            try {
                Address[] adresses = message.getAllRecipients();
                List<String> destinataires = adresses == null ? List.of()
                        : Arrays.stream(adresses).map(Address::toString).toList();
                return new Recu(destinataires, texte(message));
            } catch (MessagingException | IOException illisible) {
                throw new IllegalStateException("courriel d'essai illisible", illisible);
            }
        }

        /* Le message n'est pas encore « sauvé » : son en-tête de type ne dit rien, seul son contenu fait foi. */
        private static String texte(Part partie) throws MessagingException, IOException {
            Object contenu = partie.getContent();
            if (contenu instanceof String texte) {
                return texte;
            }
            if (!(contenu instanceof Multipart multipart)) {
                return "";
            }
            List<String> textes = new ArrayList<>();
            for (int rang = 0; rang < multipart.getCount(); rang++) {
                BodyPart corps = multipart.getBodyPart(rang);
                textes.add(texte(corps));
            }
            return String.join("\n", textes);
        }
    }

    @Bean
    public JavaMailSender boiteDesCourriels() {
        return new Boite();
    }
}
