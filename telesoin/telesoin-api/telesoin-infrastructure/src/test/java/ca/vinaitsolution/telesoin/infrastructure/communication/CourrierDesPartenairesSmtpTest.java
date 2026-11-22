package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Invitation au portail partenaire par SMTP (critère 8.6, ADR-0059) : ce que l'adaptateur compose — rien de
 * clinique — et ce qu'il rapporte. Aucun relais n'est joint.
 */
@DisplayName("Courrier des partenaires (critère 8.6)")
class CourrierDesPartenairesSmtpTest {

    private static final UUID ORIENTATION = UUID.randomUUID();

    /** Retient ce qu'on lui demande d'expédier, sans rien joindre. */
    private static final class RelaisEspion extends JavaMailSenderImpl {
        private final List<SimpleMailMessage> expedies = new ArrayList<>();
        private boolean tombeEnPanne;

        @Override
        public void send(SimpleMailMessage... messages) {
            if (tombeEnPanne) {
                throw new MailSendException("relais injoignable pour accueil@eesad.ca");
            }
            expedies.addAll(List.of(messages));
        }
    }

    private static InvitationAuPortail invitation() {
        return new InvitationAuPortail(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                UUID.randomUUID(), "accueil@eesad.ca", Set.of(new InvitationAuPortail.CleDAvis(
                        NatureDAvis.NOUVELLE_DEMANDE, ORIENTATION, Instant.parse("2027-03-10T15:00:00Z"))),
                Instant.parse("2027-03-10T16:00:00Z"), false);
    }

    @Test
    @DisplayName("sujet et corps fixes, vers le courriel de la fiche, sans référence à l'avis")
    void compose() {
        RelaisEspion relais = new RelaisEspion();
        CourrierDesPartenairesSmtp courrier = new CourrierDesPartenairesSmtp(relais, "telesoin@sq-cn.ca");

        assertThat(courrier.inviter(invitation())).isTrue();

        SimpleMailMessage message = relais.expedies.getFirst();
        assertThat(message.getTo()).containsExactly("accueil@eesad.ca");
        assertThat(message.getFrom()).isEqualTo("telesoin@sq-cn.ca");
        assertThat(message.getSubject()).isEqualTo(CourrierDesPartenairesSmtp.SUJET);
        assertThat(message.getText()).startsWith(InvitationAuPortail.MESSAGE)
                .doesNotContain(ORIENTATION.toString()).doesNotContain("demande");
    }

    @Test
    @DisplayName("un relais en panne rapporte l'échec, sans lever")
    void panne() {
        RelaisEspion relais = new RelaisEspion();
        relais.tombeEnPanne = true;
        assertThat(new CourrierDesPartenairesSmtp(relais, "telesoin@sq-cn.ca").inviter(invitation())).isFalse();
    }

    @Test
    @DisplayName("disponible seulement avec un relais et une adresse d'expédition")
    void disponibilite() {
        assertThat(new CourrierDesPartenairesSmtp(new RelaisEspion(), "telesoin@sq-cn.ca").estDisponible()).isTrue();
        assertThat(new CourrierDesPartenairesSmtp(null, "telesoin@sq-cn.ca").estDisponible()).isFalse();
        assertThat(new CourrierDesPartenairesSmtp(new RelaisEspion(), null).estDisponible()).isFalse();
        assertThat(new CourrierDesPartenairesSmtp(new RelaisEspion(), " ").estDisponible()).isFalse();
    }
}
