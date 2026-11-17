package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi.ResultatEnvoi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Les deux passerelles d'envoi.
 *
 * <p>Aucun serveur de courriel n'est joint : un essai qui en joindrait un mesurerait la
 * disponibilité d'un relais, non la justesse de cet adaptateur. Ce qui est éprouvé est ce dont
 * l'adaptateur répond seul — ce qu'il compose, ce qu'il refuse, et ce qu'il rapporte.
 */
@DisplayName("Passerelles d'envoi")
class PasserellesDEnvoiTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T17:00:00Z");

    private static EnvoiNotification envoi(String destinataire) {
        return new EnvoiNotification(UUID.randomUUID(), USAGER,
                IdentifiantEtablissement.capitaleNationale(), CanalCommunication.COURRIEL,
                destinataire, "Votre mesure n'a pas encore été reçue.", false, MAINTENANT, false);
    }

    /** Retient ce qu'on lui demande d'expédier, sans rien joindre. */
    private static final class RelaisEspion extends JavaMailSenderImpl {

        private final List<SimpleMailMessage> expedies = new ArrayList<>();
        private boolean tombeEnPanne;

        @Override
        public void send(SimpleMailMessage... messages) {
            if (tombeEnPanne) {
                throw new MailSendException("relais injoignable");
            }
            expedies.addAll(List.of(messages));
        }
    }

    @Test
    @DisplayName("le journal seul se déclare indisponible, et rapporte un échec")
    void journalSeul() {
        /*
         * Les deux comptent. Indisponible, l'absence de relais se dit une fois avant la série
         * plutôt qu'en quatre cents échecs identiques. Et l'échec rapporté corrige le défaut
         * d'origine : le drapeau « remis » était posé à vrai d'avance, et la trace affirmait donc
         * que tout arrivait alors que rien ne partait.
         */
        PasserelleJournalSeul passerelle = new PasserelleJournalSeul(CanalCommunication.COURRIEL);

        assertThat(passerelle.estDisponible()).isFalse();
        assertThat(passerelle.canal()).isEqualTo(CanalCommunication.COURRIEL);

        ResultatEnvoi resultat = passerelle.envoyer(envoi("louise@example.ca"));
        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).contains("aucun relais");
    }

    @Test
    @DisplayName("le courriel n'est disponible qu'avec un relais et une adresse d'expédition")
    void disponibiliteDuCourriel() {
        // Sans l'un des deux, l'envoi échouerait au premier message. Le dire avant la série évite
        // de traiter comme une anomalie de terrain ce qui est une configuration incomplète.
        assertThat(new PasserelleCourrielSmtp(null, "telesoin@sq-cn.ca").canal())
                .as("la trace d'envoi dit par quel canal le message est parti")
                .isEqualTo(ca.vinaitsolution.telesoin.domain.communication.CanalCommunication.COURRIEL);
        assertThat(new PasserelleCourrielSmtp(null, "telesoin@sq-cn.ca").estDisponible()).isFalse();
        assertThat(new PasserelleCourrielSmtp(new RelaisEspion(), "  ").estDisponible()).isFalse();
        assertThat(new PasserelleCourrielSmtp(new RelaisEspion(), "telesoin@sq-cn.ca")
                .estDisponible()).isTrue();
    }

    @Test
    @DisplayName("le sujet ne dit rien de la situation : c'est lui qu'on lit sans déverrouiller")
    void sujetMuet() {
        /*
         * Un sujet qui dirait « votre saturation » divulguerait à l'aperçu du téléphone ce que le
         * corps se garde bien d'écrire — et l'aperçu est précisément ce qui s'affiche sur un écran
         * verrouillé, à la vue de qui se trouve dans la pièce.
         */
        RelaisEspion relais = new RelaisEspion();

        new PasserelleCourrielSmtp(relais, "telesoin@sq-cn.ca").envoyer(envoi("louise@example.ca"));

        assertThat(relais.expedies).singleElement().satisfies(message -> {
            assertThat(message.getSubject())
                    .doesNotContain("mesure")
                    .doesNotContain("saturation")
                    .contains("VINA TÉLÉSOIN");
            assertThat(message.getFrom()).isEqualTo("telesoin@sq-cn.ca");
            assertThat(message.getTo()).containsExactly("louise@example.ca");
            assertThat(message.getText())
                    .contains("Votre mesure n'a pas encore été reçue.")
                    .contains("ne se répond pas");
        });
    }

    @Test
    @DisplayName("sans adresse au dossier, l'échec est immédiat et nommé")
    void sansAdresse() {
        /*
         * Laisser le relais le découvrir produirait une exception dont le message parlerait de
         * syntaxe SMTP là où la cause est une fiche d'usager incomplète — et l'exploitation
         * chercherait du côté du serveur de courriel.
         */
        RelaisEspion relais = new RelaisEspion();

        ResultatEnvoi resultat =
                new PasserelleCourrielSmtp(relais, "telesoin@sq-cn.ca").envoyer(envoi("  "));

        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).contains("aucune adresse de courriel au dossier");
        assertThat(relais.expedies).as("rien n'a été tenté").isEmpty();
    }

    @Test
    @DisplayName("une panne du relais est rapportée, non propagée")
    void panneDuRelais() {
        // Un envoi qui échoue n'est pas une faute de l'appelant, et il ne doit pas interrompre la
        // série : sur quatre cents usagers, une adresse invalide ne peut pas bloquer les autres.
        RelaisEspion relais = new RelaisEspion();
        relais.tombeEnPanne = true;

        ResultatEnvoi resultat =
                new PasserelleCourrielSmtp(relais, "telesoin@sq-cn.ca").envoyer(envoi("louise@example.ca"));

        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).contains("relais injoignable");
    }

    @Test
    @DisplayName("un échec sans motif reste explicable")
    void motifDeSecours() {
        // « Cause inconnue » vaut mieux qu'un champ vide : le journal d'exploitation dit alors
        // qu'on ne sait pas, plutôt que de laisser croire à une omission de l'écriture.
        assertThat(ResultatEnvoi.echoue(null).motifDEchec()).isEqualTo("cause inconnue");
        assertThat(ResultatEnvoi.echoue("  ").motifDEchec()).isEqualTo("cause inconnue");
        assertThat(ResultatEnvoi.aboutit().motifDEchec()).isNull();
    }
}
