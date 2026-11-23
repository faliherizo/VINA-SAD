package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.net.ServerSocketFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le transport MLLP (critère 19.3, ADR-0063) : trames, taille admise, plusieurs messages par connexion, coupures. */
@DisplayName("Écoute MLLP — trames, taille, connexions (ADR-0063)")
class EcouteurMllpTest {

    private static final FluxHl7 FLUX = new FluxHl7("adt-essai", IdentifiantEtablissement.capitaleNationale(),
            Set.of("DCI"));
    private final List<String> recus = new CopyOnWriteArrayList<>();

    private EcouteurMllp ecouteur(int taille) {
        return new EcouteurMllp(FLUX, new EcouteurMllp.Reglage(0, StandardCharsets.ISO_8859_1, taille,
                ServerSocketFactory.getDefault(), (flux, admise) -> "REJET " + admise), (flux, brut) -> {
                    recus.add(brut);
                    return "ACK " + brut.length();
                });
    }

    private static byte[] trame(String contenu) {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        octets.write(0x0B);
        octets.writeBytes(contenu.getBytes(StandardCharsets.ISO_8859_1));
        octets.write(0x1C);
        octets.write(0x0D);
        return octets.toByteArray();
    }

    private static String accuse(InputStream entree) throws IOException {
        assertThat(entree.read()).isEqualTo(0x0B);
        ByteArrayOutputStream lu = new ByteArrayOutputStream();
        for (int octet = entree.read(); octet != 0x1C; octet = entree.read()) {
            lu.write(octet);
        }
        assertThat(entree.read()).isEqualTo(0x0D);
        return lu.toString(StandardCharsets.ISO_8859_1);
    }

    @Test
    @DisplayName("plusieurs messages sur une connexion, dans le jeu de caractères du flux; un 0x1C seul ne clôt pas")
    void plusieursMessages() throws IOException {
        try (EcouteurMllp ouvert = ecouteur(1024).demarrer(); Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
            OutputStream sortie = connexion.getOutputStream();
            sortie.write("bruit".getBytes(StandardCharsets.ISO_8859_1));
            sortie.write(trame("MSH|Hélène"));
            sortie.write(trame("MSH|a\u001Cb"));
            sortie.flush();
            assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK 10");
            assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK 7");
            assertThat(recus).containsExactly("MSH|Hélène", "MSH|a\u001Cb");
        }
    }

    @Test
    @DisplayName("au-delà de la taille admise, le message n'est pas traité : l'émetteur reçoit un rejet")
    void tropVolumineux() throws IOException {
        try (EcouteurMllp ouvert = ecouteur(8).demarrer(); Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
            connexion.getOutputStream().write(trame("MSH|" + "x".repeat(20)));
            connexion.getOutputStream().write(trame("MSH|ok"));
            connexion.getOutputStream().flush();
            assertThat(accuse(connexion.getInputStream())).isEqualTo("REJET 8");
            assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK 6");
            assertThat(recus).containsExactly("MSH|ok");
        }
    }

    @Test
    @DisplayName("une trame interrompue ou une connexion vide ne produisent rien")
    void interruptions() throws IOException {
        EcouteurMllp lecteur = ecouteur(1024);
        assertThat(lecteur.lire(new ByteArrayInputStream(new byte[0]))).isEmpty();
        assertThat(lecteur.lire(new ByteArrayInputStream(new byte[] {0x0B, 'M', 'S', 'H', 0x1C}))).isEmpty();
        try (EcouteurMllp ouvert = lecteur.demarrer()) {
            try (Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
                connexion.getOutputStream().write(new byte[] {0x0B, 'M'});
            }
            try (Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
                connexion.setSoLinger(true, 0);
                connexion.getOutputStream().write(trame("MSH|1"));
                connexion.getOutputStream().flush();
            }
            try (Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
                connexion.getOutputStream().write(trame("MSH|2"));
                assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK 5");
            }
        }
        assertThat(recus).contains("MSH|2");
    }

    @Test
    @DisplayName("une acceptation refusée ou une connexion illisible n'arrêtent pas l'écoute")
    void incidentsDeConnexion() throws Exception {
        java.util.concurrent.atomic.AtomicInteger appels = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.CountDownLatch servie = new java.util.concurrent.CountDownLatch(1);
        ServerSocketFactory capricieuse = new ServerSocketFactory() {
            @Override
            public java.net.ServerSocket createServerSocket() throws IOException {
                return new java.net.ServerSocket() {
                    @Override
                    public Socket accept() throws IOException {
                        int appel = appels.incrementAndGet();
                        if (appel == 1) {
                            throw new IOException("acceptation refusée");
                        }
                        if (appel == 2) {
                            return new Socket() {
                                @Override
                                public InputStream getInputStream() throws IOException {
                                    servie.countDown();
                                    throw new IOException("flux illisible");
                                }
                            };
                        }
                        return super.accept();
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
        try (EcouteurMllp ouvert = new EcouteurMllp(FLUX, new EcouteurMllp.Reglage(0, StandardCharsets.UTF_8, 64,
                capricieuse, (flux, admise) -> "REJET"), (flux, brut) -> "ACK").demarrer()) {
            assertThat(servie.await(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            try (Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
                connexion.getOutputStream().write(trame("MSH|x"));
                assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK");
            }
        }
        assertThat(appels.get()).isGreaterThanOrEqualTo(3);
    }

    @Test
    @DisplayName("la fermeture coupe les connexions ouvertes; fermer un écouteur jamais ouvert ne fait rien")
    void fermeture() throws IOException {
        ecouteur(1024).close();
        EcouteurMllp ouvert = ecouteur(1024).demarrer();
        try (Socket connexion = new Socket("127.0.0.1", ouvert.port())) {
            connexion.getOutputStream().write(trame("MSH|1"));
            assertThat(accuse(connexion.getInputStream())).isEqualTo("ACK 5");
            ouvert.close();
            assertThat(connexion.getInputStream().read()).isEqualTo(-1);
        }
    }
}
