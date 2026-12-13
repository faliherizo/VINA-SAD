package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleApnsVoip;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleDeSonnerieSimulee;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleFcm;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ThreadPoolExecutor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * US-634 (ADR-0251) : « simulee » ne joint aucun service externe; « reelle » exige chaque réglage et lit les clés
 * depuis des fichiers (montés du coffre); toute autre valeur arrête le démarrage. Les clés sont engendrées ici.
 */
@DisplayName("Configuration de la sonnerie des appels (US-634)")
class ConfigurationSonnerieDesAppelsTest {

    private static final ConfigurationSonnerieDesAppels.ReglagesFcm FCM_VIDE =
            new ConfigurationSonnerieDesAppels.ReglagesFcm("https://fcm.googleapis.com", "");

    private static String pem(KeyPair paire) {
        return "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(paire.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
    }

    private static KeyPair paire(String algorithme) throws Exception {
        KeyPairGenerator generateur = KeyPairGenerator.getInstance(algorithme);
        if ("EC".equals(algorithme)) {
            generateur.initialize(new ECGenParameterSpec("secp256r1"));
        } else {
            generateur.initialize(2048);
        }
        return generateur.generateKeyPair();
    }

    @Test
    @DisplayName("simulée par défaut : un bac à sable par voie")
    void simulee() {
        List<PasserelleDeSonnerie> passerelles = new ConfigurationSonnerieDesAppels().passerellesDeSonnerie("simulee",
                "https://api.push.apple.com", "", "", "", "ca.vinaitsolution.telesoin", "https://fcm.googleapis.com", "",
                Clock.systemUTC());
        assertThat(passerelles).allMatch(PasserelleDeSonnerieSimulee.class::isInstance)
                .extracting(PasserelleDeSonnerie::voie).containsExactly(VoieDeSonnerie.APNS_VOIP, VoieDeSonnerie.FCM);
    }

    @Test
    @DisplayName("réelle : APNs et FCM, clés lues des fichiers")
    void reelle(@TempDir Path dossier) throws Exception {
        Path cle = Files.writeString(dossier.resolve("AuthKey.p8"), pem(paire("EC")));
        Path compte = Files.writeString(dossier.resolve("compte.json"), """
                {"project_id":"vina-essai","client_email":"s@vina-essai.iam.gserviceaccount.com",
                 "token_uri":"https://oauth2.googleapis.com/token","private_key":%s}"""
                .formatted(com.fasterxml.jackson.databind.node.TextNode.valueOf(pem(paire("RSA")))),
                StandardCharsets.UTF_8);

        List<PasserelleDeSonnerie> passerelles = ConfigurationSonnerieDesAppels.passerelles("reelle",
                new ConfigurationSonnerieDesAppels.ReglagesApns("https://api.push.apple.com", "EQUIPE1234",
                        "CLE9876543", cle.toString(), "ca.vinaitsolution.telesoin"),
                new ConfigurationSonnerieDesAppels.ReglagesFcm("https://fcm.googleapis.com", compte.toString()),
                Clock.systemUTC());

        assertThat(passerelles).hasExactlyElementsOfTypes(PasserelleApnsVoip.class, PasserelleFcm.class);
    }

    @Test
    @DisplayName("réelle sans réglage, avec un fichier absent ou un mode inconnu : le démarrage échoue en le disant")
    void refus(@TempDir Path dossier) {
        assertThatThrownBy(() -> ConfigurationSonnerieDesAppels.passerelles("reelle",
                new ConfigurationSonnerieDesAppels.ReglagesApns("https://api.push.apple.com", " ", "c", "f", "p"),
                FCM_VIDE, Clock.systemUTC())).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.sonnerie.apns.equipe");
        assertThatThrownBy(() -> ConfigurationSonnerieDesAppels.passerelles("reelle",
                new ConfigurationSonnerieDesAppels.ReglagesApns("https://api.push.apple.com", "e", "c",
                        dossier.resolve("absente.p8").toString(), "p"), FCM_VIDE, Clock.systemUTC()))
                .isInstanceOf(UncheckedIOException.class).hasMessageContaining("fichier-de-cle");
        assertThatThrownBy(() -> ConfigurationSonnerieDesAppels.passerelles("expo", null, null, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("expo");
        assertThatThrownBy(() -> ConfigurationSonnerieDesAppels.passerelles("reelle",
                new ConfigurationSonnerieDesAppels.ReglagesApns("https://api.push.apple.com", "e", null, "f", "p"),
                FCM_VIDE, Clock.systemUTC())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("l'exécuteur de la sonnerie est borné : deux fils, une file de cinq cents")
    void executeur() {
        ThreadPoolExecutor executeur = new ConfigurationSonnerieDesAppels().executeurDeLaSonnerie();
        try {
            assertThat(executeur.getMaximumPoolSize()).isEqualTo(2);
            assertThat(executeur.getQueue().remainingCapacity()).isEqualTo(500);
        } finally {
            executeur.shutdown();
        }
    }
}
