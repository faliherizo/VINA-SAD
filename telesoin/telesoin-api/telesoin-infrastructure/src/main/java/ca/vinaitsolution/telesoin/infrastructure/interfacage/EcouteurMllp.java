package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.Charset;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import javax.net.ServerSocketFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Écoute un flux HL7 v2 en MLLP (critère 19.3, ADR-0063) : chaque message arrive encadré par {@code 0x0B} et
 * {@code 0x1C 0x0D}, et repart encadré de même avec son accusé. Une connexion par émetteur, un fil virtuel par
 * connexion; le chiffrement TLS vient de la fabrique de sockets. Un message au-delà de la taille admise n'est pas lu :
 * l'émetteur reçoit un rejet, et rien de tronqué n'est traité.
 *
 * <p>Le journal ne nomme que le flux et l'adresse distante : jamais le contenu d'un message, qui nomme des usagers.
 */
public final class EcouteurMllp implements AutoCloseable {

    static final int DEBUT = 0x0B;
    static final int FIN = 0x1C;
    static final int RETOUR = 0x0D;
    private static final Logger JOURNAL = LoggerFactory.getLogger(EcouteurMllp.class);

    private final FluxHl7 flux;
    private final Reglage reglage;
    private final BiFunction<FluxHl7, String, String> recevoir;
    private final Set<Socket> connexions = ConcurrentHashMap.newKeySet();
    private ServerSocket serveur;

    /**
     * Où et comment écouter : le port (0 pour un port libre), le jeu de caractères des messages, la taille maximale
     * d'un message en octets, la fabrique de sockets (TLS ou non) et le rejet à rendre pour un message trop grand.
     */
    public record Reglage(int port, Charset encodage, int tailleMaximale, ServerSocketFactory sockets,
                          BiFunction<FluxHl7, Integer, String> tropVolumineux) {
    }

    public EcouteurMllp(FluxHl7 flux, Reglage reglage, BiFunction<FluxHl7, String, String> recevoir) {
        this.flux = flux;
        this.reglage = reglage;
        this.recevoir = recevoir;
    }

    /** Ouvre le port et accepte les connexions jusqu'à la fermeture. */
    public synchronized EcouteurMllp demarrer() throws IOException {
        serveur = reglage.sockets().createServerSocket();
        serveur.setReuseAddress(true);
        serveur.bind(new InetSocketAddress(reglage.port()));
        Thread.ofVirtual().name("mllp-" + flux.code()).start(this::accepter);
        JOURNAL.info("Flux HL7 « {} » à l'écoute sur le port {}.", flux.code(), serveur.getLocalPort());
        return this;
    }

    /** Le port réellement ouvert. */
    public int port() {
        return serveur.getLocalPort();
    }

    private void accepter() {
        while (!serveur.isClosed()) {
            try {
                Socket connexion = serveur.accept();
                connexions.add(connexion);
                Thread.ofVirtual().name("mllp-" + flux.code() + "-connexion").start(() -> servir(connexion));
            } catch (IOException ferme) {
                if (!serveur.isClosed()) {
                    JOURNAL.warn("Flux HL7 « {} » : connexion refusée ({}).", flux.code(),
                            ferme.getClass().getSimpleName());
                }
            }
        }
    }

    private void servir(Socket connexion) {
        try (connexion; InputStream entree = connexion.getInputStream();
             OutputStream sortie = connexion.getOutputStream()) {
            Optional<Trame> trame = lire(entree);
            while (trame.isPresent()) {
                Trame lue = trame.get();
                String accuse = lue.tropVolumineuse() ? reglage.tropVolumineux().apply(flux, reglage.tailleMaximale())
                        : recevoir.apply(flux, new String(lue.octets(), reglage.encodage()));
                ecrire(sortie, accuse);
                trame = lire(entree);
            }
        } catch (SocketException coupee) {
            JOURNAL.debug("Flux HL7 « {} » : connexion coupée par l'émetteur.", flux.code());
        } catch (IOException echec) {
            JOURNAL.warn("Flux HL7 « {} » : échange interrompu ({}).", flux.code(), echec.getClass().getSimpleName());
        } finally {
            connexions.remove(connexion);
        }
    }

    /** Un message reçu, ou le constat qu'il dépassait la taille admise. */
    record Trame(byte[] octets, boolean tropVolumineuse) {
    }

    /** La prochaine trame, ou rien à la fin de la connexion; ce qui précède le début de trame est ignoré. */
    Optional<Trame> lire(InputStream entree) throws IOException {
        int octet = entree.read();
        while (octet != DEBUT) {
            if (octet < 0) {
                return Optional.empty();
            }
            octet = entree.read();
        }
        ByteArrayOutputStream contenu = new ByteArrayOutputStream();
        boolean tropVolumineuse = false;
        int precedent = -1;
        while ((octet = entree.read()) >= 0) {
            if (precedent == FIN && octet == RETOUR) {
                return Optional.of(new Trame(contenu.toByteArray(), tropVolumineuse));
            }
            if (precedent >= 0 && !tropVolumineuse) {
                contenu.write(precedent);
                tropVolumineuse = contenu.size() > reglage.tailleMaximale();
            }
            precedent = octet;
        }
        return Optional.empty();
    }

    private void ecrire(OutputStream sortie, String accuse) throws IOException {
        sortie.write(DEBUT);
        sortie.write(accuse.getBytes(reglage.encodage()));
        sortie.write(FIN);
        sortie.write(RETOUR);
        sortie.flush();
    }

    @Override
    public synchronized void close() throws IOException {
        if (serveur != null) {
            serveur.close();
        }
        for (Socket connexion : connexions) {
            connexion.close();
        }
    }
}
