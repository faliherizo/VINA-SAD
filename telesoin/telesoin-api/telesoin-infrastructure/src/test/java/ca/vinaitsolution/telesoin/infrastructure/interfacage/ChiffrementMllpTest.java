package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.ChiffrementMllp.Magasin;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.ChiffrementMllp.Reglage;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Key;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import javax.net.ServerSocketFactory;
import javax.net.SocketFactory;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocketFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Le TLS mutuel des échanges MLLP (ADR-0152), éprouvé sur de vraies prises : magasins PKCS #12 autosignés générés par
 * le keytool du JDK pour l'essai, rien n'est versé au dépôt.
 */
@DisplayName("Chiffrement MLLP — TLS mutuel à l'écoute et à l'émission (ADR-0152)")
class ChiffrementMllpTest {

    private static final String MOT_DE_PASSE = "essai-seulement";
    private static final FluxHl7 FLUX = new FluxHl7("adt-mtls", IdentifiantEtablissement.capitaleNationale(),
            Set.of("DCI"));

    @TempDir
    static Path dossier;
    private static Magasin serveur;
    private static Magasin client;
    private static Magasin intrus;
    private static Magasin clientsAdmis;
    private static Magasin serveursReconnus;

    @BeforeAll
    static void magasins() throws Exception {
        serveur = paire("serveur");
        client = paire("client");
        intrus = paire("intrus");
        clientsAdmis = confiance("clients-admis", "client");
        serveursReconnus = confiance("serveurs-reconnus", "serveur");
    }

    private static Magasin paire(String nom) throws Exception {
        Path magasin = dossier.resolve(nom + ".p12");
        keytool("-genkeypair", "-alias", nom, "-keyalg", "EC", "-groupname", "secp256r1", "-validity", "2",
                "-dname", "CN=" + nom + ".essai.local", "-storetype", "PKCS12", "-keystore", magasin.toString(),
                "-storepass", MOT_DE_PASSE, "-keypass", MOT_DE_PASSE);
        keytool("-exportcert", "-rfc", "-alias", nom, "-keystore", magasin.toString(), "-storepass", MOT_DE_PASSE,
                "-file", dossier.resolve(nom + ".pem").toString());
        return new Magasin(magasin.toString(), MOT_DE_PASSE);
    }

    private static Magasin confiance(String nom, String reconnu) throws Exception {
        Path magasin = dossier.resolve(nom + ".p12");
        keytool("-importcert", "-noprompt", "-alias", reconnu, "-file", dossier.resolve(reconnu + ".pem").toString(),
                "-storetype", "PKCS12", "-keystore", magasin.toString(), "-storepass", MOT_DE_PASSE);
        return new Magasin(magasin.toString(), MOT_DE_PASSE);
    }

    private static void keytool(String... arguments) throws Exception {
        List<String> commande = new java.util.ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "keytool").toString()));
        commande.addAll(List.of(arguments));
        Process keytool = new ProcessBuilder(commande).redirectErrorStream(true).start();
        String sortie = new String(keytool.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(keytool.waitFor()).as("keytool : %s", sortie).isZero();
    }

    private static EcouteurMllp ecouteur(ServerSocketFactory sockets) {
        return new EcouteurMllp(FLUX, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 4096, sockets,
                (f, taille) -> "trop"), (f, recu) -> "ACK:" + recu);
    }

    private static EmetteurMllp emetteur(int port, SocketFactory sockets) {
        return new EmetteurMllp(new EmetteurMllp.Destination("127.0.0.1", port, StandardCharsets.UTF_8,
                Duration.ofSeconds(5), sockets, 4096));
    }

    @Test
    @DisplayName("un client au certificat reconnu est servi; un client inconnu ou sans certificat est refusé")
    void mutuel() throws IOException {
        ServerSocketFactory mutuelle = ChiffrementMllp.ecoute(new Reglage(serveur, clientsAdmis, true));
        try (EcouteurMllp ecoute = ecouteur(mutuelle).demarrer()) {
            SocketFactory reconnu = ChiffrementMllp.emission("dci", false, new Reglage(client, serveursReconnus,
                    true));
            assertThat(emetteur(ecoute.port(), reconnu).envoyer("MSH|mutuel")).isEqualTo("ACK:MSH|mutuel");
            SocketFactory inconnu = ChiffrementMllp.emission("dci", true, new Reglage(intrus, serveursReconnus,
                    true));
            assertThatThrownBy(() -> emetteur(ecoute.port(), inconnu).envoyer("MSH|intrus"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("ne répond pas");
            SocketFactory anonyme = ChiffrementMllp.emission("dci", true, new Reglage(Magasin.AUCUN,
                    serveursReconnus, false));
            assertThatThrownBy(() -> emetteur(ecoute.port(), anonyme).envoyer("MSH|anonyme"))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("l'émetteur qui déclare sa confiance refuse un serveur qu'elle ne reconnaît pas")
    void serveurInconnu() throws IOException {
        try (EcouteurMllp ecoute = ecouteur(ChiffrementMllp.ecoute(new Reglage(intrus, Magasin.AUCUN, false)))
                .demarrer()) {
            SocketFactory prudent = ChiffrementMllp.emission("dci", true, new Reglage(Magasin.AUCUN,
                    serveursReconnus, false));
            assertThatThrownBy(() -> emetteur(ecoute.port(), prudent).envoyer("MSH|x"))
                    .isInstanceOf(IllegalStateException.class);
            SocketFactory confianceDeLaJvm = ChiffrementMllp.emission("dci", true, Reglage.AUCUN);
            assertThatThrownBy(() -> emetteur(ecoute.port(), confianceDeLaJvm).envoyer("MSH|x"))
                    .as("un certificat autosigné n'est pas reconnu par la JVM").isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("en mode mutuel, chaque socket d'écoute exige le certificat client")
    void socketsExigeantes() throws IOException {
        ServerSocketFactory mutuelle = ChiffrementMllp.ecoute(new Reglage(serveur, clientsAdmis, true));
        InetAddress boucle = InetAddress.getLoopbackAddress();
        for (ServerSocket socket : List.of(mutuelle.createServerSocket(), mutuelle.createServerSocket(0),
                mutuelle.createServerSocket(0, 5), mutuelle.createServerSocket(0, 5, boucle))) {
            try (socket) {
                assertThat(((SSLServerSocket) socket).getNeedClientAuth()).isTrue();
            }
        }
        ServerSocketFactory simple = ChiffrementMllp.ecoute(new Reglage(serveur, Magasin.AUCUN, false));
        assertThat(simple).isInstanceOf(SSLServerSocketFactory.class);
        try (ServerSocket socket = simple.createServerSocket()) {
            assertThat(((SSLServerSocket) socket).getNeedClientAuth()).as("chiffrée, sans exiger").isFalse();
        }
        assertThat(ChiffrementMllp.ecoute(Reglage.AUCUN)).as("sans magasin : en clair")
                .isNotInstanceOf(SSLServerSocketFactory.class);
    }

    @Test
    @DisplayName("le mode mutuel demandé sans ses magasins refuse le démarrage, en nommant le réglage à corriger")
    void mutuelIncomplet() {
        assertThatThrownBy(() -> ChiffrementMllp.ecoute(new Reglage(Magasin.AUCUN, clientsAdmis, true)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.interfaces.hl7.tls.magasin");
        assertThatThrownBy(() -> ChiffrementMllp.ecoute(new Reglage(serveur, Magasin.AUCUN, true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.interfaces.hl7.tls.confiance");
        assertThatThrownBy(() -> ChiffrementMllp.emission("dci", true, new Reglage(Magasin.AUCUN, serveursReconnus,
                true))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.interfaces.dci.certificat");
        assertThatThrownBy(() -> ChiffrementMllp.emission("index-patient", true, new Reglage(client, Magasin.AUCUN,
                true))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.interfaces.index-patient.confiance");
    }

    @Test
    @DisplayName("à l'émission : en clair sans TLS, confiance de la JVM sans magasin, magasins déclarés sinon")
    void emission() {
        assertThat(ChiffrementMllp.emission("dci", false, Reglage.AUCUN)).isNotInstanceOf(SSLSocketFactory.class);
        assertThat(ChiffrementMllp.emission("dci", true, Reglage.AUCUN)).isInstanceOf(SSLSocketFactory.class);
        assertThat(ChiffrementMllp.emission("dci", true, new Reglage(client, Magasin.AUCUN, false)))
                .isInstanceOf(SSLSocketFactory.class);
    }

    @Test
    @DisplayName("un magasin absent, vide, au mauvais mot de passe ou à la clé illisible empêche le démarrage")
    void magasinInvalide() throws Exception {
        Magasin absent = new Magasin(dossier.resolve("absent.p12").toString(), MOT_DE_PASSE);
        assertThatThrownBy(() -> ChiffrementMllp.ecoute(new Reglage(absent, Magasin.AUCUN, false)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("absent.p12")
                .hasMessageContaining("illisible ou invalide");
        Magasin mauvais = new Magasin(serveur.chemin(), "mauvais");
        assertThatThrownBy(() -> ChiffrementMllp.ecoute(new Reglage(mauvais, Magasin.AUCUN, false)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("mot de passe");
        Magasin vide = new Magasin(Files.write(dossier.resolve("vide.p12"), new byte[0]).toString(), MOT_DE_PASSE);
        assertThatThrownBy(() -> ChiffrementMllp.emission("dci", true, new Reglage(Magasin.AUCUN, vide, false)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("illisible ou invalide");
        assertThatThrownBy(() -> ChiffrementMllp.ecoute(new Reglage(cleAutrementProtegee(), Magasin.AUCUN, false)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Contexte TLS");
    }

    /** Un magasin lisible avec son mot de passe, mais dont la clé en exige un autre : la clé reste illisible. */
    private static Magasin cleAutrementProtegee() throws Exception {
        KeyStore lu = KeyStore.getInstance("PKCS12");
        try (var entree = Files.newInputStream(Path.of(serveur.chemin()))) {
            lu.load(entree, MOT_DE_PASSE.toCharArray());
        }
        Key cle = lu.getKey("serveur", MOT_DE_PASSE.toCharArray());
        Certificate[] chaine = lu.getCertificateChain("serveur");
        KeyStore autre = KeyStore.getInstance("PKCS12");
        autre.load(null, null);
        autre.setKeyEntry("serveur", cle, "autre-secret".toCharArray(), chaine);
        Path chemin = dossier.resolve("cle-autrement-protegee.p12");
        try (OutputStream sortie = Files.newOutputStream(chemin)) {
            autre.store(sortie, MOT_DE_PASSE.toCharArray());
        }
        return new Magasin(chemin.toString(), MOT_DE_PASSE);
    }

    @Test
    @DisplayName("un réglage absent vaut « aucun magasin » : chemin vide, ni certificat ni confiance")
    void reglageAbsent() {
        assertThat(new Magasin(null, null)).isEqualTo(Magasin.AUCUN);
        assertThat(new Magasin("  ", "x").estDeclare()).isFalse();
        assertThat(new Magasin(" /s/a.p12 ", "x").chemin()).isEqualTo("/s/a.p12");
        assertThat(new Reglage(null, null, false)).isEqualTo(Reglage.AUCUN);
    }
}
