package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Simulateur de textos de la démonstration (US-644, bac à sable) : le texto ne part vers <strong>aucun
 * opérateur</strong>. Il arrive, tel qu'un téléphone l'afficherait, dans la boîte de démonstration (Mailpit, surcharge
 * {@code docker-compose.courriel.yml}), adressé à {@code <numéro>@textos.demonstration.invalid} — un domaine réservé
 * qu'aucun relais ne sait joindre. Refusé au démarrage en production : le fournisseur de textos de l'organisme y
 * reste à brancher (⛔ Q-638e).
 */
public class MessagerieDesInvitationsParTextoSimule implements MessagerieDesInvitations {

    /** Domaine réservé (RFC 2606) : même un relais mal configuré n'y livrerait rien. */
    static final String DOMAINE_SIMULE = "@textos.demonstration.invalid";

    private static final Logger JOURNAL = LoggerFactory.getLogger(MessagerieDesInvitationsParTextoSimule.class);

    private final JavaMailSender boiteDeDemonstration;
    private final String expediteur;
    private final RedactionDesInvitations redaction = new RedactionDesInvitations();

    public MessagerieDesInvitationsParTextoSimule(JavaMailSender boiteDeDemonstration, String expediteur) {
        this.boiteDeDemonstration = boiteDeDemonstration;
        this.expediteur = expediteur;
    }

    @Override
    public CanalDeRemise canal() {
        return CanalDeRemise.TEXTO;
    }

    @Override
    public boolean estDisponible() {
        return boiteDeDemonstration != null && expediteur != null && !expediteur.isBlank();
    }

    @Override
    public void remettre(MessageDInvitation message) {
        if (!estDisponible()) {
            throw CanalDeRemiseIndisponible.pour(canal());
        }
        SimpleMailMessage texto = new SimpleMailMessage();
        texto.setFrom(expediteur);
        texto.setTo(message.destinataire().replaceAll("[^0-9+]", "") + DOMAINE_SIMULE);
        texto.setSubject(redaction.texte(message.langue(), "invitation.texto.sujet-simule"));
        texto.setText(redaction.texto(message));
        try {
            boiteDeDemonstration.send(texto);
        } catch (MailException echec) {
            JOURNAL.warn("Texto simulé non remis à la boîte de démonstration : {}", echec.getClass().getSimpleName());
            throw RemiseNonAboutie.pour(canal());
        }
    }
}
