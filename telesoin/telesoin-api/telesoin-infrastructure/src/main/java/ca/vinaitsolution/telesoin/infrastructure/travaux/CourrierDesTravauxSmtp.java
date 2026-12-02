package ca.vinaitsolution.telesoin.infrastructure.travaux;

import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Avis de travaux aux contacts des établissements par le relais SMTP de la plateforme (Devis 14.8, ADR-0187). Le
 * message est en français, puis en anglais (critère 1.2); ses textes sont dans {@code i18n/courriels_*.properties}.
 * Il ne cite que la fenêtre, l'établissement et le contact. Sans relais configuré, rien n'est tenté.
 */
public class CourrierDesTravauxSmtp implements CourrierDesTravaux {

    private static final Logger JOURNAL = LoggerFactory.getLogger(CourrierDesTravauxSmtp.class);
    private static final String SEPARATEUR = "\n\n— English follows —\n\n";

    private final JavaMailSender expediteur;
    private final String adresseDExpedition;
    private final ZoneId fuseau;
    private final ResourceBundle francais = lire(Locale.FRENCH);
    private final ResourceBundle anglais = lire(Locale.ENGLISH);

    public CourrierDesTravauxSmtp(JavaMailSender expediteur, String adresseDExpedition, ZoneId fuseau) {
        this.expediteur = expediteur;
        this.adresseDExpedition = adresseDExpedition;
        this.fuseau = fuseau;
    }

    @Override
    public boolean estDisponible() {
        return expediteur != null && adresseDExpedition != null && !adresseDExpedition.isBlank();
    }

    @Override
    public boolean envoyer(MessageDeTravaux message) {
        SimpleMailMessage courriel = new SimpleMailMessage();
        courriel.setFrom(adresseDExpedition);
        courriel.setTo(message.destinataire().courriel());
        courriel.setSubject(rediger(francais, "travaux.sujet." + message.nature().name(), message, Locale.CANADA_FRENCH));
        courriel.setText(corps(francais, message, Locale.CANADA_FRENCH) + SEPARATEUR
                + corps(anglais, message, Locale.CANADA));
        try {
            expediteur.send(courriel);
            return true;
        } catch (MailException echec) {
            // Le journal technique ne reçoit que la nature de l'échec : le texte du relais cite l'adresse (ADR-0031).
            JOURNAL.warn("Avis de travaux {} non remis : {}", message.fenetre().identifiant(),
                    echec.getClass().getSimpleName());
            return false;
        }
    }

    private String corps(ResourceBundle textes, MessageDeTravaux message, Locale langue) {
        return rediger(textes, "travaux.corps." + message.nature().name(), message, langue) + "\n\n"
                + textes.getString("travaux.pied");
    }

    private String rediger(ResourceBundle textes, String cle, MessageDeTravaux message, Locale langue) {
        AnnonceDeTravaux annonce = message.fenetre().annonce();
        String motif = Locale.CANADA.equals(langue) && annonce.motif().enAnglais() != null
                ? annonce.motif().enAnglais() : annonce.motif().enFrancais();
        Map<String, String> parametres = Map.of(
                "nom", message.destinataire().nom(),
                "etablissement", message.destinataire().nomDeLEtablissement(),
                "environnement", textes.getString("travaux.environnement." + annonce.environnement().name()),
                "debut", heure(annonce.plage().debut(), langue),
                "fin", heure(annonce.plage().fin(), langue),
                "motif", motif);
        String texte = textes.getString(cle);
        for (Map.Entry<String, String> parametre : parametres.entrySet()) {
            texte = texte.replace("{{" + parametre.getKey() + "}}", parametre.getValue());
        }
        return texte;
    }

    private String heure(Instant instant, Locale langue) {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", langue).withZone(fuseau).format(instant);
    }

    /**
     * Les textes d'une langue, lus en UTF-8 sans repli sur la langue de la JVM : un fichier absent est une erreur de
     * livraison, qui se dit au démarrage plutôt qu'au premier avis.
     */
    private static ResourceBundle lire(Locale langue) {
        return ResourceBundle.getBundle("i18n/courriels", langue,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }
}
