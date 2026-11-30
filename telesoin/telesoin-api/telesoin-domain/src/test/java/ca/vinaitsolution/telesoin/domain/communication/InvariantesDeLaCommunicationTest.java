package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.rappel.Rappel;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que la communication vers l'usager refuse d'être.
 *
 * <p>La règle qui domine ici est celle du canal : un message texte transite par une infrastructure
 * tierce et s'affiche sur un écran verrouillé, à la vue de qui passe. Y mettre du contenu clinique
 * divulguerait un état de santé sans que la personne l'ait décidé. Le refus est porté par la
 * construction, non par la vigilance de l'appelant — une règle qui dépend de la vigilance finit
 * toujours par céder.
 */
@DisplayName("Invariantes de la communication")
class InvariantesDeLaCommunicationTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    @Nested
    @DisplayName("Envoi de notification")
    class Envoi {

        private EnvoiNotification envoi(IdentifiantUsager usager,
                IdentifiantEtablissement etablissement, CanalCommunication canal, Instant emisA,
                boolean clinique) {
            return new EnvoiNotification(UUID.randomUUID(), usager, etablissement, canal,
                    "418 555-0101", "Votre mesure est attendue.", clinique, emisA, false);
        }

        @Test
        @DisplayName("il porte son usager, son établissement, son canal et son horodatage")
        void exigeSesElements() {
            assertThatThrownBy(() -> envoi(null, CIUSSS, CanalCommunication.SMS, T0, false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> envoi(USAGER, null, CanalCommunication.SMS, T0, false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> envoi(USAGER, CIUSSS, null, T0, false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("canal");
            assertThatThrownBy(() -> envoi(USAGER, CIUSSS, CanalCommunication.SMS, null, false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("émission");
        }

        @Test
        @DisplayName("aucun canal externe ne porte de contenu clinique")
        void canalExterneEtContenuClinique() {
            for (CanalCommunication externe : new CanalCommunication[] {
                    CanalCommunication.SMS, CanalCommunication.COURRIEL, CanalCommunication.VOIX}) {
                assertThatThrownBy(() -> envoi(USAGER, CIUSSS, externe, T0, true))
                        .as("canal %s", externe)
                        .isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("contenu clinique");
            }
            assertThat(envoi(USAGER, CIUSSS, CanalCommunication.APPLICATION, T0, true)
                    .contientDuClinique())
                    .as("dans l'application, l'écran est déjà derrière une session")
                    .isTrue();
        }

        @Test
        @DisplayName("un envoi neutre issu d'un rappel ne contient rien de clinique")
        void envoiNeutre() {
            /*
             * C'est la porte de sortie prévue pour les canaux externes : rappeler qu'une mesure est
             * attendue, sans dire laquelle ni pourquoi.
             */
            MesureAttendue occurrence = MesureAttendue.planifier(new PlanificationMesure(
                    USAGER, CIUSSS, Parametre.SATURATION_OXYGENE, T0, Duration.ofHours(2), 1));
            Rappel rappel = Rappel.depuis(occurrence, T0);

            EnvoiNotification neutre = rappel.envoiNeutre(CanalCommunication.SMS, "418 555-0101", T0);

            assertThat(neutre.contientDuClinique()).isFalse();
            assertThat(neutre.usager()).isEqualTo(USAGER);
            assertThat(neutre.etablissement()).isEqualTo(CIUSSS);
            assertThat(neutre.canal()).isEqualTo(CanalCommunication.SMS);
            assertThat(neutre.remis()).isTrue();
            assertThat(neutre.message()).isEqualTo(rappel.message());
        }
    }

    @Nested
    @DisplayName("Jeton d'accès média")
    class Jeton {

        @Test
        @DisplayName("il exige un jeton, une salle, une expiration et un serveur")
        void exigeSesElements() {
            assertThatThrownBy(() -> new JetonAccesMedia(null, "salle", T0, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("  ", "salle", T0, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("j", null, T0, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("j", " ", T0, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("j", "salle", null, "wss://x", true))
                    .as("un jeton sans expiration est un jeton permanent")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("permanent");
            assertThatThrownBy(() -> new JetonAccesMedia("j", "salle", T0, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("j", "salle", T0, "  ", true))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("il cesse d'être valable à l'instant même de son expiration")
        void validite() {
            JetonAccesMedia jeton = new JetonAccesMedia("j", "salle", T0, "wss://x", true);

            assertThat(jeton.estValideA(T0.minusSeconds(1))).isTrue();
            assertThat(jeton.estValideA(T0)).isFalse();
            assertThat(jeton.estValideA(T0.plusSeconds(1))).isFalse();
        }
    }

    @Nested
    @DisplayName("Message")
    class UnMessage {

        private Message message(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                String auteur, Message.RoleAuteur role, String contenu) {
            return new Message(UUID.randomUUID(), usager, etablissement, auteur, role, contenu,
                    T0, null);
        }

        @Test
        @DisplayName("il porte son usager, son établissement, son auteur et le rôle de celui-ci")
        void exigeSesElements() {
            assertThatThrownBy(() -> message(null, CIUSSS, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, "Bonjour"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> message(USAGER, null, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, "Bonjour"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> message(USAGER, CIUSSS, null,
                    Message.RoleAuteur.INTERVENANT, "Bonjour"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("auteur");
            assertThatThrownBy(() -> message(USAGER, CIUSSS, " ",
                    Message.RoleAuteur.INTERVENANT, "Bonjour"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> message(USAGER, CIUSSS, "inf.tremblay", null, "Bonjour"))
                    .as("le rôle de l'auteur change la lecture du message")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rôle");
        }

        @Test
        @DisplayName("un message vide ne s'envoie pas, et un message trop long non plus")
        void contenuBorne() {
            // La borne est celle de la colonne : dépasser produirait une erreur de persistance
            // après que l'expéditeur a vu son message partir.
            assertThatThrownBy(() -> message(USAGER, CIUSSS, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> message(USAGER, CIUSSS, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, "   "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> message(USAGER, CIUSSS, "inf.tremblay",
                    Message.RoleAuteur.INTERVENANT, "M".repeat(4001)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("4000");
            assertThat(message(USAGER, CIUSSS, "inf.tremblay", Message.RoleAuteur.INTERVENANT,
                    "M".repeat(4000)).contenu()).hasSize(4000);
        }
    }
}
