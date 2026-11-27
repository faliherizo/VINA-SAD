package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.ChiffrementMllp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EmetteurMllp;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import javax.net.ServerSocketFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

/** Écoute MLLP chiffrée, déclaration des flux et supervision des interfaces (ADR-0063). */
@DisplayName("Configuration des interfaces — TLS, flux, supervision (ADR-0063)")
class ConfigurationDesInterfacesTest {

    private static final String MOT_DE_PASSE = "essai-seulement";

    /** Un magasin PKCS #12 autosigné, généré pour l'essai par le keytool du JDK : rien n'est versé au dépôt. */
    private static Path magasin(Path dossier) throws IOException, InterruptedException {
        Path magasin = dossier.resolve("mllp-essai.p12");
        Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "mllp-essai", "-keyalg", "EC", "-groupname", "secp256r1", "-validity", "2",
                "-dname", "CN=mllp-essai.local", "-storetype", "PKCS12", "-keystore", magasin.toString(),
                "-storepass", MOT_DE_PASSE, "-keypass", MOT_DE_PASSE).redirectErrorStream(true).start();
        keytool.getInputStream().readAllBytes();
        assertThat(keytool.waitFor()).as("keytool").isZero();
        return magasin;
    }

    private static MockEnvironment ecouteChiffree(Path magasin) {
        return new MockEnvironment().withProperty("telesoin.interfaces.hl7.tls.magasin", magasin.toString())
                .withProperty("telesoin.interfaces.hl7.tls.mot-de-passe", MOT_DE_PASSE);
    }

    @Test
    @DisplayName("avec un magasin, l'écoute MLLP est chiffrée en TLS 1.3 et rend son accusé")
    void tls(@TempDir Path dossier) throws Exception {
        ServerSocketFactory sockets = ChiffrementMllp.ecoute(
                ConfigurationDesInterfaces.chiffrementDeLEcoute(ecouteChiffree(magasin(dossier))));
        assertThat(sockets).isInstanceOf(SSLServerSocketFactory.class);
        FluxHl7 flux = new FluxHl7("adt-tls", IdentifiantEtablissement.capitaleNationale(), Set.of("DCI"));
        try (EcouteurMllp ecouteur = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 1024,
                sockets, (f, taille) -> "trop"), (f, brut) -> "ACK:" + brut).demarrer()) {
            SSLContext client = SSLContext.getInstance("TLSv1.3");
            client.init(null, new TrustManager[] {new ConfianceDEssai()}, null);
            try (SSLSocket connexion = (SSLSocket) client.getSocketFactory().createSocket("127.0.0.1",
                    ecouteur.port())) {
                connexion.getOutputStream().write("\u000BMSH|essai\u001C\r".getBytes(StandardCharsets.UTF_8));
                connexion.getOutputStream().flush();
                assertThat(lire(connexion.getInputStream())).isEqualTo("ACK:MSH|essai");
                assertThat(connexion.getSession().getProtocol()).isEqualTo("TLSv1.3");
            }
        }
    }

    @Test
    @DisplayName("un magasin illisible, ou le TLS mutuel demandé sans magasin de confiance, empêchent le démarrage")
    void magasinInvalide(@TempDir Path dossier) throws Exception {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThatThrownBy(() -> configuration.ecouteursHl7(false, 1024,
                ecouteChiffree(dossier.resolve("absent.p12")), List.of(), null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("illisible ou invalide");
        Path magasin = magasin(dossier);
        assertThatThrownBy(() -> configuration.ecouteursHl7(false, 1024, ecouteChiffree(magasin)
                .withProperty("telesoin.interfaces.hl7.tls.mutuel", "true"), List.of(), null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.interfaces.hl7.tls.confiance");
    }

    @Test
    @DisplayName("ADR-0152 : l'écoute lit certificat, confiance et mode mutuel; chaque destination, les siens")
    void reglagesDuChiffrement() {
        MockEnvironment proprietes = new MockEnvironment()
                .withProperty("telesoin.interfaces.hl7.tls.magasin", "/s/serveur.p12")
                .withProperty("telesoin.interfaces.hl7.tls.mot-de-passe", "s")
                .withProperty("telesoin.interfaces.hl7.tls.confiance", "/s/clients.p12")
                .withProperty("telesoin.interfaces.hl7.tls.confiance-mot-de-passe", "c")
                .withProperty("telesoin.interfaces.hl7.tls.mutuel", "true")
                .withProperty("telesoin.interfaces.dci.certificat", "/s/client-dci.p12")
                .withProperty("telesoin.interfaces.dci.certificat-mot-de-passe", "d")
                .withProperty("telesoin.interfaces.dci.confiance", "/s/dci.p12");
        assertThat(ConfigurationDesInterfaces.chiffrementDeLEcoute(proprietes)).isEqualTo(new ChiffrementMllp.Reglage(
                new ChiffrementMllp.Magasin("/s/serveur.p12", "s"), new ChiffrementMllp.Magasin("/s/clients.p12", "c"),
                true));
        assertThat(ConfigurationDesInterfaces.chiffrementVers(proprietes, "dci")).isEqualTo(new ChiffrementMllp.Reglage(
                new ChiffrementMllp.Magasin("/s/client-dci.p12", "d"), new ChiffrementMllp.Magasin("/s/dci.p12", ""),
                false));
        assertThat(ConfigurationDesInterfaces.chiffrementVers(proprietes, "index-patient"))
                .isEqualTo(ChiffrementMllp.Reglage.AUCUN);
    }

    @Test
    @DisplayName("l'index patient : sans hôte, aucun; avec un hôte, délai de 10 s par défaut et mode mutuel exigeant")
    void emetteurVersLIndexPatient() {
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThatThrownBy(() -> configuration.emetteurVersLIndexPatient(new MockEnvironment()).envoyer("MSH|x"))
                .isInstanceOf(IndexPatientIndisponible.class).hasMessageContaining("Aucun index patient");
        MockEnvironment avecHote = new MockEnvironment()
                .withProperty("telesoin.interfaces.index-patient.hote", "ipm.local");
        assertThat(((EmetteurMllp) configuration.emetteurVersLIndexPatient(avecHote)).destination().delai())
                .isEqualTo(Duration.ofSeconds(10));
        assertThatThrownBy(() -> configuration.emetteurVersLIndexPatient(avecHote
                .withProperty("telesoin.interfaces.index-patient.mutuel", "true")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("index-patient");
    }

    @Test
    @DisplayName("sans écoute, aucun écouteur; avec un magasin, l'écoute est chiffrée dès la déclaration")
    void ecouteurs(@TempDir Path dossier) throws Exception {
        List<ConfigurationDesInterfaces.DeclarationDeFlux> declarations = List.of(
                new ConfigurationDesInterfaces.DeclarationDeFlux("adt-chu", "cn", 0, List.of("DCI"), null, null));
        ConfigurationDesInterfaces configuration = new ConfigurationDesInterfaces();
        assertThat(configuration.ecouteursHl7(false, 1024, new MockEnvironment(), declarations, null, null, null, null,
                null).isRunning()).isFalse();
        // Un moteur jamais appelé : l'essai ne porte que sur l'ouverture chiffrée des écouteurs.
        ca.vinaitsolution.telesoin.application.interfacage.MoteurHl7 inerte =
                new ca.vinaitsolution.telesoin.application.interfacage.MoteurHl7(null, null, null, null);
        ConfigurationDesInterfaces.EcouteursHl7 chiffres = configuration.ecouteursHl7(true, 1024,
                ecouteChiffree(magasin(dossier)), declarations, inerte, null, null, null, null);
        chiffres.start();
        try {
            assertThat(chiffres.ouverts()).hasSize(1);
        } finally {
            chiffres.stop();
        }
    }

    @Test
    @DisplayName("un flux se déclare avec son jeu de caractères; sans jeu, UTF-8")
    void declarations() {
        ConfigurationDesInterfaces.DeclarationDeFlux latin = new ConfigurationDesInterfaces.DeclarationDeFlux(
                "adt-chu", "cn", 2575, List.of("DCI"), "ISO-8859-1", null);
        assertThat(latin.flux().etablissement().code()).isEqualTo("CN");
        assertThat(latin.jeuDeCaracteres()).isEqualTo(StandardCharsets.ISO_8859_1);
        assertThat(new ConfigurationDesInterfaces.DeclarationDeFlux("a", "cn", 0, List.of("D"), null, "index-patient")
                .jeuDeCaracteres()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(new ConfigurationDesInterfaces.DeclarationDeFlux("a", "cn", 0, List.of("D"), " ", null)
                .jeuDeCaracteres()).isEqualTo(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("la supervision compte messages, indisponibilités et pannes, et décrit une panne sans son message")
    void supervision() {
        SimpleMeterRegistry registre = new SimpleMeterRegistry();
        CompteurDesInterfacesMicrometer compteur = new CompteurDesInterfacesMicrometer(registre);
        compteur.compter("adt-chu", StatutDeMessage.EN_ERREUR);
        compteur.indisponible("adt-chu", new IllegalStateException("base"));
        compteur.panne("adt-chu", new IllegalStateException("enveloppe", new IllegalArgumentException("Louise")));
        assertThat(registre.counter("telesoin.interfaces.messages", "flux", "adt-chu", "statut", "EN_ERREUR").count())
                .isEqualTo(1);
        assertThat(registre.counter("telesoin.interfaces.indisponibilites", "flux", "adt-chu").count()).isEqualTo(1);
        assertThat(registre.counter("telesoin.interfaces.pannes", "flux", "adt-chu").count()).isEqualTo(1);
        String lieu = CompteurDesInterfacesMicrometer.lieu(new IllegalStateException("enveloppe",
                new IllegalArgumentException("Louise Tremblay")));
        assertThat(lieu).startsWith("java.lang.IllegalArgumentException à ").doesNotContain("Louise");
        IllegalStateException sansPile = new IllegalStateException("x");
        sansPile.setStackTrace(new StackTraceElement[0]);
        assertThat(CompteurDesInterfacesMicrometer.lieu(sansPile)).endsWith("à ?");
    }

    @Test
    @DisplayName("une fermeture qui échoue n'empêche pas de fermer les écouteurs suivants")
    void fermetureEnEchec() throws IOException {
        FluxHl7 flux = new FluxHl7("adt-panne", IdentifiantEtablissement.capitaleNationale(), Set.of("DCI"));
        ServerSocketFactory recalcitrante = new ServerSocketFactory() {
            @Override
            public java.net.ServerSocket createServerSocket() throws IOException {
                return new java.net.ServerSocket() {
                    @Override
                    public void close() throws IOException {
                        super.close();
                        throw new IOException("fermeture refusée");
                    }
                };
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port) throws IOException {
                return createServerSocket();
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port, int file) throws IOException {
                return createServerSocket();
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port, int file, java.net.InetAddress adresse)
                    throws IOException {
                return createServerSocket();
            }
        };
        EcouteurMllp premier = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 1024,
                recalcitrante, (f, taille) -> "trop"), (f, brut) -> "ACK");
        // Le second écouteur garde une prise ordinaire, que l'essai retient pour constater sa fermeture : relire son
        // port après coup ne prouverait rien, un autre processus pouvant l'avoir repris entre-temps.
        List<java.net.ServerSocket> prisesDuSecond = new java.util.concurrent.CopyOnWriteArrayList<>();
        ServerSocketFactory observee = new ServerSocketFactory() {
            @Override
            public java.net.ServerSocket createServerSocket() throws IOException {
                java.net.ServerSocket prise = new java.net.ServerSocket();
                prisesDuSecond.add(prise);
                return prise;
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port) throws IOException {
                return createServerSocket();
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port, int file) throws IOException {
                return createServerSocket();
            }

            @Override
            public java.net.ServerSocket createServerSocket(int port, int file, java.net.InetAddress adresse)
                    throws IOException {
                return createServerSocket();
            }
        };
        EcouteurMllp second = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 1024,
                observee, (f, taille) -> "trop"), (f, brut) -> "ACK");
        ConfigurationDesInterfaces.EcouteursHl7 ecouteurs = new ConfigurationDesInterfaces.EcouteursHl7(
                List.of(premier, second));
        ecouteurs.start();
        assertThat(prisesDuSecond).as("le second écouteur a ouvert sa prise").hasSize(1);
        assertThat(prisesDuSecond.getFirst().isBound()).isTrue();
        ecouteurs.stop();
        assertThat(ecouteurs.isRunning()).isFalse();
        assertThat(prisesDuSecond.getFirst().isClosed()).as("fermé malgré l'échec du premier").isTrue();
    }

    @Test
    @DisplayName("les écouteurs s'ouvrent au démarrage et se ferment à l'arrêt; sans écoute, rien ne s'ouvre")
    void cycleDeVie() throws IOException {
        FluxHl7 flux = new FluxHl7("adt-cycle", IdentifiantEtablissement.capitaleNationale(), Set.of("DCI"));
        EcouteurMllp ecouteur = new EcouteurMllp(flux, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 1024,
                ServerSocketFactory.getDefault(), (f, taille) -> "trop"), (f, brut) -> "ACK");
        ConfigurationDesInterfaces.EcouteursHl7 ecouteurs = new ConfigurationDesInterfaces.EcouteursHl7(
                List.of(ecouteur));
        assertThat(ecouteurs.isRunning()).isFalse();
        ecouteurs.start();
        assertThat(ecouteurs.isRunning()).isTrue();
        assertThat(ecouteurs.ouverts()).containsExactly(ecouteur);
        ecouteur.close();
        ecouteurs.stop();
        assertThat(ecouteurs.isRunning()).isFalse();

        try (java.net.ServerSocket deja = new java.net.ServerSocket(0)) {
            EcouteurMllp occupe = new EcouteurMllp(flux, new EcouteurMllp.Reglage(deja.getLocalPort(),
                    StandardCharsets.UTF_8, 1024, new ServerSocketFactory() {
                        @Override
                        public java.net.ServerSocket createServerSocket() throws IOException {
                            return new java.net.ServerSocket() {
                                @Override
                                public void setReuseAddress(boolean active) {
                                    // Sans réutilisation : le port déjà pris refuse la liaison sur tout système.
                                }
                            };
                        }

                        @Override
                        public java.net.ServerSocket createServerSocket(int port) throws IOException {
                            return createServerSocket();
                        }

                        @Override
                        public java.net.ServerSocket createServerSocket(int port, int file) throws IOException {
                            return createServerSocket();
                        }

                        @Override
                        public java.net.ServerSocket createServerSocket(int port, int file,
                                                                        java.net.InetAddress adresse) throws IOException {
                            return createServerSocket();
                        }
                    }, (f, taille) -> "trop"), (f, brut) -> "ACK");
            ConfigurationDesInterfaces.EcouteursHl7 enEchec = new ConfigurationDesInterfaces.EcouteursHl7(
                    List.of(occupe));
            assertThatThrownBy(enEchec::start).isInstanceOf(UncheckedIOException.class)
                    .hasMessageContaining("ne s'ouvre pas");
        }
    }

    private static String lire(InputStream entree) throws IOException {
        assertThat(entree.read()).isEqualTo(0x0B);
        ByteArrayOutputStream lu = new ByteArrayOutputStream();
        for (int octet = entree.read(); octet != 0x1C; octet = entree.read()) {
            lu.write(octet);
        }
        assertThat(entree.read()).isEqualTo(0x0D);
        return lu.toString(StandardCharsets.UTF_8);
    }

    /** Le client d'essai se fie au certificat autosigné : seule l'écoute chiffrée est éprouvée ici. */
    private static final class ConfianceDEssai implements X509TrustManager {
        @Override
        public void checkClientTrusted(X509Certificate[] chaine, String type) {
            // Aucun certificat client n'est présenté.
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chaine, String type) {
            // Certificat autosigné de l'essai.
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }

    @Test
    @DisplayName("ADR-0135 : les échanges d'interface vont aussi au journal d'utilisation, sauf si l'établissement l'éteint")
    void consignerAuJournalDUtilisation() {
        ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement ici =
                ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement.capitaleNationale();
        ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement parametres =
                org.mockito.Mockito.mock(ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement.class);
        ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule interfaces =
                new ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule("interfaces");
        org.mockito.Mockito.when(parametres.enVigueur(ici, "interfaces")).thenReturn(
                new ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule(interfaces,
                        new java.util.TreeMap<>()));
        assertThat(ConfigurationDesInterfaces.consignerAuJournalDUtilisation(parametres, ici)).as("défaut").isTrue();

        org.mockito.Mockito.when(parametres.enVigueur(ici, "interfaces")).thenReturn(
                new ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule(interfaces,
                        new java.util.TreeMap<>(java.util.Map.of(ca.vinaitsolution.telesoin.application.interfacage
                                .EchangesDInterfaceAuJournal.PARAMETRE, "false"))));
        assertThat(ConfigurationDesInterfaces.consignerAuJournalDUtilisation(parametres, ici)).isFalse();
    }
}
