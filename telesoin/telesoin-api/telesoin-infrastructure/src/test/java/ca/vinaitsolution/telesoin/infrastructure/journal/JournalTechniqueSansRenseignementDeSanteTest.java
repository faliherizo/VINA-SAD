package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleCourrielSmtp;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleJournalSeul;
import ca.vinaitsolution.telesoin.infrastructure.dossierclinique.AnnuaireFhirDossierClinique;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Devis 16.15 (ADR-0031) — ce que les adaptateurs écrivent au journal technique, capturé pendant
 * qu'ils travaillent sur des renseignements réels : ni NAM, ni nom, ni adresse de courriel, ni corps
 * de message n'y paraît, même lorsque le serveur distant les cite dans son message d'erreur.
 *
 * <p>Ce sont les quatre adaptateurs qui manipulent une identité ou un message et écrivent au journal
 * technique; l'essai statique {@code JournauxTechniquesArchitectureTest} interdit qu'un cinquième
 * apparaisse sans revue.
 */
@DisplayName("Journal technique sans renseignement de santé (devis 16.15)")
class JournalTechniqueSansRenseignementDeSanteTest {

    private static final String NAM = "TREL48031212";
    private static final String NOM = "Tremblay";
    private static final String COURRIEL = "louise.tremblay@example.ca";
    private static final String CORPS = "Votre glycémie de 14,2 mmol/L n'a pas été transmise.";
    private static final Pattern MOTIF_DE_NAM = Pattern.compile("[A-Z]{4}\\s?\\d{4}\\s?\\d{4}");

    private final Logger racine = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> capture = new ListAppender<>();

    @BeforeEach
    void capturer() {
        capture.start();
        racine.addAppender(capture);
    }

    @AfterEach
    void relacher() {
        racine.detachAppender(capture);
    }

    /** Ce qu'écrit l'application au niveau de production (INFO et au-delà, {@code application.yml}). */
    private java.util.List<ILoggingEvent> evenements() {
        return capture.list.stream().filter(evenement -> evenement.getLevel().isGreaterOrEqual(Level.INFO)).toList();
    }

    private String journalTechnique() {
        StringBuilder texte = new StringBuilder();
        for (ILoggingEvent evenement : evenements()) {
            texte.append(evenement.getFormattedMessage()).append('\n');
            for (IThrowableProxy cause = evenement.getThrowableProxy(); cause != null; cause = cause.getCause()) {
                texte.append(cause.getMessage()).append('\n');
            }
        }
        return texte.toString();
    }

    private static EnvoiNotification envoi() {
        return new EnvoiNotification(UUID.randomUUID(), IdentifiantUsager.de("11111111-1111-4111-8111-111111111111"),
                IdentifiantEtablissement.capitaleNationale(), CanalCommunication.COURRIEL, COURRIEL, CORPS, false,
                Instant.parse("2027-11-15T17:00:00Z"), false);
    }

    @Test
    @DisplayName("la recherche au dossier clinique ne journalise ni le NAM ni le nom cherchés")
    void dossierClinique() {
        AnnuaireFhirDossierClinique annuaire = new AnnuaireFhirDossierClinique(JsonMapper.builderWithJackson2Defaults().build(),
                "http://127.0.0.1:1");

        annuaire.parNam(new NumeroAssuranceMaladie(NAM));
        annuaire.rechercher(NOM);

        assertThat(evenements()).as("la recherche et l'échec sont bien journalisés").hasSizeGreaterThanOrEqualTo(4);
        assertThat(journalTechnique()).doesNotContain(NAM, NOM).doesNotContainPattern(MOTIF_DE_NAM);
    }

    @Test
    @DisplayName("une notification non émise ne journalise pas le corps du message")
    void notificationSansRelais() {
        new PasserelleJournalSeul(CanalCommunication.COURRIEL).envoyer(envoi());

        assertThat(evenements()).hasSize(1);
        assertThat(journalTechnique()).doesNotContain(CORPS, COURRIEL).contains("11111111-1111-4111-8111-111111111111");
    }

    @Test
    @DisplayName("un courriel refusé ne journalise pas l'adresse que le serveur cite")
    void courrielRefuse() {
        JavaMailSenderImpl relais = new JavaMailSenderImpl() {
            @Override
            public void send(SimpleMailMessage... messages) {
                throw new MailSendException("550 adresse rejetée : " + COURRIEL);
            }
        };

        new PasserelleCourrielSmtp(relais, "telesoin@sq-cn.ca").envoyer(envoi());

        assertThat(evenements()).hasSize(1);
        assertThat(journalTechnique()).doesNotContain(COURRIEL, CORPS).contains("MailSendException");
    }

    @Test
    @DisplayName("le journal de sécurité nomme le compte de connexion, jamais un renseignement de santé")
    void authentifications() {
        JournalDesAuthentificationsAuJournal journal = new JournalDesAuthentificationsAuJournal(
                mock(DepotJournal.class), mock(RegistreDesTentativesInconnues.class), Clock.fixed(Instant.parse("2026-11-19T12:00:00Z"), ZoneOffset.UTC));
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();

        journal.refus(ici, "inf.tremblay", "mot de passe erroné");
        journal.reussite(ici, "inf.tremblay", "session ouverte");
        journal.verrouillage(ici, "inf.tremblay", "mot de passe : seuil d'échecs atteint");
        journal.fermeture(ici, "inf.tremblay", "déconnexion");

        assertThat(evenements()).hasSize(4);
        assertThat(journalTechnique()).doesNotContainPattern(MOTIF_DE_NAM).contains("inf.tremblay");
    }
}
