package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Un {@code clamd} simulé sur la boucle locale, pour une seule connexion : il lit la commande et les morceaux
 * {@code INSTREAM} comme le vrai service, retient ce qu'il a reçu, puis répond ce qu'on lui a dicté — ou se tait, ou
 * raccroche. Il éprouve le protocole et les cas d'erreur que le conteneur ClamAV ne sait pas provoquer à la demande.
 */
final class ClamdSimule implements AutoCloseable {

    /** Ce que le service fait une fois le flux reçu. */
    enum Conduite { REPONDRE, SE_TAIRE, RACCROCHER, BAVARDER }

    private final ServerSocket ecoute;
    private final CompletableFuture<Recu> recu = new CompletableFuture<>();

    /** La commande reçue et le contenu réassemblé à partir des morceaux. */
    record Recu(String commande, byte[] contenu, int morceaux) {
    }

    ClamdSimule(Conduite conduite, String reponse) throws IOException {
        ecoute = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> servir(conduite, reponse));
    }

    int port() {
        return ecoute.getLocalPort();
    }

    Recu recu() throws Exception {
        return recu.get(5, TimeUnit.SECONDS);
    }

    private void servir(Conduite conduite, String reponse) {
        try (Socket client = ecoute.accept()) {
            if (conduite == Conduite.RACCROCHER) {
                return;
            }
            DataInputStream entree = new DataInputStream(client.getInputStream());
            recu.complete(lire(entree));
            OutputStream sortie = client.getOutputStream();
            if (conduite == Conduite.SE_TAIRE) {
                Thread.sleep(3_000);
                return;
            }
            if (conduite == Conduite.BAVARDER) {
                sortie.write("x".repeat(AnalyseurClamAv.REPONSE_MAXIMALE + 10).getBytes(StandardCharsets.US_ASCII));
            } else {
                sortie.write((reponse + "\0").getBytes(StandardCharsets.US_ASCII));
            }
            sortie.flush();
        } catch (IOException | InterruptedException fin) {
            recu.completeExceptionally(fin);
        }
    }

    private static Recu lire(DataInputStream entree) throws IOException {
        ByteArrayOutputStream commande = new ByteArrayOutputStream();
        for (int octet = entree.read(); octet > 0; octet = entree.read()) {
            commande.write(octet);
        }
        ByteArrayOutputStream contenu = new ByteArrayOutputStream();
        int morceaux = 0;
        for (int longueur = entree.readInt(); longueur > 0; longueur = entree.readInt()) {
            contenu.write(entree.readNBytes(longueur));
            morceaux++;
        }
        return new Recu(commande.toString(StandardCharsets.US_ASCII), contenu.toByteArray(), morceaux);
    }

    @Override
    public void close() throws IOException {
        ecoute.close();
    }
}
