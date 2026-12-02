package ca.vinaitsolution.telesoin.infrastructure.travaux;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** US-586 (Devis 14.8, ADR-0187) — l'avis de travaux par courriel, en français puis en anglais. */
@DisplayName("Avis de travaux par le relais SMTP (US-586)")
class CourrierDesTravauxSmtpTest {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");

    /** Retient ce qu'on lui demande d'expédier, sans rien joindre. */
    private static final class RelaisEspion extends JavaMailSenderImpl {
        private final List<SimpleMailMessage> expedies = new ArrayList<>();
        private boolean tombeEnPanne;

        @Override
        public void send(SimpleMailMessage... messages) {
            if (tombeEnPanne) {
                throw new MailSendException("relais injoignable pour line@sante.quebec");
            }
            expedies.addAll(List.of(messages));
        }
    }

    private static MessageDeTravaux message(NatureDeLAvis nature, String motifEnAnglais) {
        FenetreDeTravaux fenetre = FenetreDeTravaux.annoncer(UUID.randomUUID(), new AnnonceDeTravaux(
                EnvironnementDesTravaux.PRODUCTION, new PlageDeTravaux(Instant.parse("2027-02-16T06:00:00Z"),
                Instant.parse("2027-02-16T08:00:00Z")), PorteeDesTravaux.deTouteLaPlateforme(),
                new AnnonceDeTravaux.Motif("Mise à niveau de PostgreSQL", motifEnAnglais),
                new AnnonceDeTravaux.Regime(false, true)), new FenetreDeTravaux.Signature("exploitant",
                Instant.parse("2027-01-04T15:00:00Z")));
        return new MessageDeTravaux(new MessageDeTravaux.Destinataire("Capitale-Nationale", "Line Arsenault",
                "line@sante.quebec"), nature, fenetre);
    }

    @Test
    @DisplayName("l'annonce cite la fenêtre à l'heure du Québec, en français puis en anglais")
    void annonce() {
        RelaisEspion relais = new RelaisEspion();
        CourrierDesTravauxSmtp courrier = new CourrierDesTravauxSmtp(relais, "telesoin@vina.ca", MONTREAL);

        assertThat(courrier.envoyer(message(NatureDeLAvis.ANNONCE, "PostgreSQL upgrade"))).isTrue();

        SimpleMailMessage envoye = relais.expedies.getFirst();
        assertThat(envoye.getFrom()).isEqualTo("telesoin@vina.ca");
        assertThat(envoye.getTo()).containsExactly("line@sante.quebec");
        assertThat(envoye.getSubject()).isEqualTo("Travaux planifiés sur la plateforme VINA Télésoin — 2027-02-16 01:00");
        assertThat(envoye.getText())
                .contains("Bonjour Line Arsenault", "environnement de production", "Capitale-Nationale",
                        "début : 2027-02-16 01:00", "fin : 2027-02-16 03:00", "motif : Mise à niveau de PostgreSQL",
                        "Ce message est automatique", "— English follows —", "reason: PostgreSQL upgrade",
                        "please do not reply")
                .doesNotContain("{{");
    }

    @Test
    @DisplayName("l'annulation se dit aussi; sans motif anglais, l'anglais cite le motif français")
    void annulation() {
        RelaisEspion relais = new RelaisEspion();
        new CourrierDesTravauxSmtp(relais, "telesoin@vina.ca", MONTREAL)
                .envoyer(message(NatureDeLAvis.ANNULATION, null));
        SimpleMailMessage envoye = relais.expedies.getFirst();
        assertThat(envoye.getSubject()).startsWith("Travaux annulés");
        assertThat(envoye.getText()).contains("sont annulés", "is cancelled",
                "Announced reason: Mise à niveau de PostgreSQL");
    }

    @Test
    @DisplayName("un relais en panne rend faux, sans lever; sans relais ni expéditeur, le courrier est indisponible")
    void panneEtDisponibilite() {
        RelaisEspion relais = new RelaisEspion();
        relais.tombeEnPanne = true;
        assertThat(new CourrierDesTravauxSmtp(relais, "telesoin@vina.ca", MONTREAL)
                .envoyer(message(NatureDeLAvis.ANNONCE, null))).isFalse();
        assertThat(new CourrierDesTravauxSmtp(relais, "telesoin@vina.ca", MONTREAL).estDisponible()).isTrue();
        assertThat(new CourrierDesTravauxSmtp(null, "telesoin@vina.ca", MONTREAL).estDisponible()).isFalse();
        assertThat(new CourrierDesTravauxSmtp(relais, null, MONTREAL).estDisponible()).isFalse();
        assertThat(new CourrierDesTravauxSmtp(relais, " ", MONTREAL).estDisponible()).isFalse();
    }
}
