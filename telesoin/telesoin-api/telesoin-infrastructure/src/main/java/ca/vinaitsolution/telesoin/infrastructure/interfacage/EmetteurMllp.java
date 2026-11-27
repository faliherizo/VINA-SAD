package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.Charset;
import java.time.Duration;
import javax.net.SocketFactory;

/**
 * Émission d'un message HL7 v2 par MLLP (critère 19.10, ADR-0066) : une connexion par message, la trame
 * {@code 0x0B … 0x1C 0x0D}, puis l'accusé lu dans le délai. Le chiffrement vient de la fabrique de sockets (TLS,
 * mutuel au besoin : {@link ChiffrementMllp}); une connexion refusée, un délai dépassé, un accusé tronqué ou démesuré
 * disent que l'envoi a échoué, et le message sera réémis.
 */
public class EmetteurMllp implements EmetteurHl7 {

    /** La taille d'accusé admise par défaut : 1 Mio, bien au-delà d'un ACK, même chargé d'un segment ERR. */
    public static final int ACCUSE_MAXIMAL_PAR_DEFAUT = 1_048_576;

    private final Destination destination;

    /**
     * Où émettre : hôte, port, jeu de caractères, délai, fabrique de sockets (TLS ou non), et la taille au-delà de
     * laquelle un accusé n'est plus lu (ADR-0152) : un destinataire défaillant ne fait pas charger n'importe quoi en
     * mémoire, et un accusé démesuré n'est jamais pris pour une acceptation.
     */
    public record Destination(String hote, int port, Charset encodage, Duration delai, SocketFactory sockets,
                              int accuseMaximal) {

        public Destination {
            if (accuseMaximal < 1) {
                throw new IllegalArgumentException("La taille maximale d'un accusé doit être positive.");
            }
        }
    }

    public EmetteurMllp(Destination destination) {
        this.destination = destination;
    }

    /** Le réglage en vigueur, tel que la configuration l'a lu. */
    public Destination destination() {
        return destination;
    }

    @Override
    public String envoyer(String message) {
        try (Socket connexion = destination.sockets().createSocket()) {
            int delai = (int) destination.delai().toMillis();
            connexion.connect(new InetSocketAddress(destination.hote(), destination.port()), delai);
            connexion.setSoTimeout(delai);
            OutputStream sortie = connexion.getOutputStream();
            sortie.write(EcouteurMllp.DEBUT);
            sortie.write(message.getBytes(destination.encodage()));
            sortie.write(new byte[] {EcouteurMllp.FIN, EcouteurMllp.RETOUR});
            sortie.flush();
            return lire(connexion.getInputStream());
        } catch (IOException injoignable) {
            throw new IllegalStateException("Le destinataire HL7 " + destination.hote() + " ne répond pas ("
                    + injoignable.getClass().getSimpleName() + ").", injoignable);
        }
    }

    private String lire(InputStream entree) throws IOException {
        int octet = entree.read();
        while (octet != EcouteurMllp.DEBUT) {
            if (octet < 0) {
                throw new IOException("connexion close avant l'accusé");
            }
            octet = entree.read();
        }
        ByteArrayOutputStream accuse = new ByteArrayOutputStream();
        while ((octet = entree.read()) != EcouteurMllp.FIN) {
            if (octet < 0) {
                throw new IOException("accusé tronqué");
            }
            if (accuse.size() >= destination.accuseMaximal()) {
                throw new IllegalStateException("L'accusé de " + destination.hote() + " dépasse "
                        + destination.accuseMaximal() + " octets : l'envoi est tenu pour échoué.");
            }
            accuse.write(octet);
        }
        return accuse.toString(destination.encodage());
    }
}
