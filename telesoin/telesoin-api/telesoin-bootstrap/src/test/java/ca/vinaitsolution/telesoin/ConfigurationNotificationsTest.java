package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le canal mobile n'est offert que si l'environnement nomme une passerelle (ADR-0095). */
@DisplayName("Configuration des notifications : canal mobile selon l'environnement (ADR-0095)")
class ConfigurationNotificationsTest {

    private static final DepotJetonsDAppareil AUCUN = new DepotJetonsDAppareil() {
        @Override
        public void enregistrer(JetonDAppareil jeton) {
            // Aucun appareil dans cet essai.
        }

        @Override
        public List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur) {
            return List.of();
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String jeton) {
            // Aucun appareil dans cet essai.
        }
    };

    @Test
    @DisplayName("sans adresse, aucun canal mobile; avec une adresse, la passerelle Expo")
    void canalMobile() {
        assertThat(ConfigurationNotifications.canalMobile(null, null, AUCUN)).isEmpty();
        assertThat(ConfigurationNotifications.canalMobile(" ", "jeton", AUCUN)).isEmpty();
        assertThat(ConfigurationNotifications.canalMobile(" https://exp.host ", "", AUCUN))
                .map(CanalDeNotification::canal).contains(Canal.MOBILE);
        assertThat(ConfigurationNotifications.canalMobile("https://exp.host", "secret", AUCUN)).isPresent();
    }

    @Test
    @DisplayName("ADR-0109 : sans adresse, la passerelle des reçus ne répond jamais; avec une adresse, la passerelle Expo")
    void passerelleDesRecus() {
        assertThat(ConfigurationNotifications.passerelleDesRecus("", null, AUCUN).relire(List.of("ticket"))).isEmpty();
        assertThat(ConfigurationNotifications.passerelleDesRecus("https://exp.host", null, AUCUN))
                .isInstanceOf(ca.vinaitsolution.telesoin.infrastructure.notification.CanalExpoPush.class);
    }
}
