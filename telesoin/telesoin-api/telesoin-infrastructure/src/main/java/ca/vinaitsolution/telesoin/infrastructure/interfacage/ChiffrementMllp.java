package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.net.ServerSocketFactory;
import javax.net.SocketFactory;
import javax.net.ssl.KeyManager;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

/**
 * Le chiffrement TLS 1.3 des échanges MLLP (critères 19.3 et 19.10, ADR-0152) : à l'écoute, le certificat du serveur
 * et, en mode mutuel, le magasin de confiance qui dit quels clients sont admis — un client sans certificat reconnu est
 * refusé à la poignée de main; à l'émission, le certificat client présenté au destinataire et la confiance qui
 * authentifie celui-ci. Un mode mutuel demandé sans ses magasins refuse le démarrage : une écoute qu'on croit
 * restreinte ne s'ouvre pas à tous.
 */
public final class ChiffrementMllp {

    private static final String PROTOCOLE = "TLSv1.3";

    private ChiffrementMllp() {
    }

    /** Un magasin PKCS #12 et son mot de passe; un chemin vide dit qu'il n'est pas déclaré. */
    public record Magasin(String chemin, String motDePasse) {

        /** Aucun magasin. */
        public static final Magasin AUCUN = new Magasin("", "");

        public Magasin {
            chemin = chemin == null ? "" : chemin.strip();
            motDePasse = motDePasse == null ? "" : motDePasse;
        }

        public boolean estDeclare() {
            return !chemin.isEmpty();
        }
    }

    /**
     * Les magasins d'un échange : le certificat présenté (le serveur à l'écoute, le client à l'émission), la confiance
     * qui authentifie le pair, et si le TLS mutuel est exigé.
     */
    public record Reglage(Magasin certificat, Magasin confiance, boolean estMutuel) {

        /** Sans magasin ni mode mutuel : le comportement d'avant, chiffrement sans authentification du client. */
        public static final Reglage AUCUN = new Reglage(Magasin.AUCUN, Magasin.AUCUN, false);

        public Reglage {
            certificat = certificat == null ? Magasin.AUCUN : certificat;
            confiance = confiance == null ? Magasin.AUCUN : confiance;
        }
    }

    /**
     * Les sockets d'écoute : en clair sans certificat de serveur, chiffrées avec lui, et exigeant un certificat client
     * reconnu par le magasin de confiance en mode mutuel.
     *
     * @throws IllegalStateException si le mode mutuel est demandé sans certificat de serveur ou sans magasin de
     *                               confiance, ou si un magasin est illisible
     */
    public static ServerSocketFactory ecoute(Reglage reglage) {
        if (reglage.estMutuel() && !reglage.certificat().estDeclare()) {
            throw new IllegalStateException("TLS mutuel demandé pour l'écoute HL7 sans magasin de clés (certificat du "
                    + "serveur) : déclarez telesoin.interfaces.hl7.tls.magasin.");
        }
        if (reglage.estMutuel() && !reglage.confiance().estDeclare()) {
            throw new IllegalStateException("TLS mutuel demandé pour l'écoute HL7 sans magasin de confiance : déclarez "
                    + "telesoin.interfaces.hl7.tls.confiance, qui nomme les clients admis.");
        }
        if (!reglage.certificat().estDeclare()) {
            return ServerSocketFactory.getDefault();
        }
        SSLServerSocketFactory chiffrees = contexte(reglage).getServerSocketFactory();
        return reglage.estMutuel() ? new CertificatClientExige(chiffrees) : chiffrees;
    }

    /**
     * Les sockets d'émission vers un destinataire : en clair sans TLS; en TLS avec la confiance de la JVM si aucun
     * magasin n'est déclaré; sinon avec le certificat client et la confiance déclarés. Le mode mutuel implique le TLS.
     *
     * @param destination le nom du réglage, pour dire lequel corriger
     * @throws IllegalStateException si le mode mutuel est demandé sans certificat client ou sans magasin de confiance,
     *                               ou si un magasin est illisible
     */
    public static SocketFactory emission(String destination, boolean tls, Reglage reglage) {
        if (reglage.estMutuel() && !(reglage.certificat().estDeclare() && reglage.confiance().estDeclare())) {
            throw new IllegalStateException("TLS mutuel demandé vers " + destination + " sans certificat client ou "
                    + "sans magasin de confiance : déclarez telesoin.interfaces." + destination + ".certificat et "
                    + "telesoin.interfaces." + destination + ".confiance.");
        }
        if (!tls && !reglage.estMutuel()) {
            return SocketFactory.getDefault();
        }
        if (!reglage.certificat().estDeclare() && !reglage.confiance().estDeclare()) {
            return SSLSocketFactory.getDefault();
        }
        return contexte(reglage).getSocketFactory();
    }

    private static SSLContext contexte(Reglage reglage) {
        try {
            SSLContext contexte = SSLContext.getInstance(PROTOCOLE);
            contexte.init(cles(reglage.certificat()), confiance(reglage.confiance()), null);
            return contexte;
        } catch (GeneralSecurityException inutilisable) {
            throw new IllegalStateException("Contexte TLS des interfaces impossible à établir (clé du magasin "
                    + "illisible, ou TLS 1.3 indisponible dans cette JVM).", inutilisable);
        }
    }

    private static KeyManager[] cles(Magasin magasin) throws GeneralSecurityException {
        if (!magasin.estDeclare()) {
            return new KeyManager[0];
        }
        KeyManagerFactory gestion = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        gestion.init(charger(magasin), magasin.motDePasse().toCharArray());
        return gestion.getKeyManagers();
    }

    private static TrustManager[] confiance(Magasin magasin) throws GeneralSecurityException {
        if (!magasin.estDeclare()) {
            // Convention de SSLContext.init : sans gestionnaire fourni, la confiance de la JVM s'applique.
            return null;
        }
        TrustManagerFactory confiance = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        confiance.init(charger(magasin));
        return confiance.getTrustManagers();
    }

    private static KeyStore charger(Magasin magasin) {
        try (InputStream lu = Files.newInputStream(Path.of(magasin.chemin()))) {
            KeyStore cles = KeyStore.getInstance("PKCS12");
            cles.load(lu, magasin.motDePasse().toCharArray());
            return cles;
        } catch (IOException | GeneralSecurityException illisible) {
            throw new IllegalStateException("Magasin « " + Path.of(magasin.chemin()).getFileName() + " » des "
                    + "interfaces illisible ou invalide (fichier, mot de passe ou format PKCS #12).", illisible);
        }
    }

    /** Une écoute chiffrée qui exige de chaque client un certificat reconnu par la confiance déclarée. */
    private static final class CertificatClientExige extends ServerSocketFactory {

        private final SSLServerSocketFactory chiffrees;

        CertificatClientExige(SSLServerSocketFactory chiffrees) {
            this.chiffrees = chiffrees;
        }

        @Override
        public ServerSocket createServerSocket() throws IOException {
            return exiger(chiffrees.createServerSocket());
        }

        @Override
        public ServerSocket createServerSocket(int port) throws IOException {
            return exiger(chiffrees.createServerSocket(port));
        }

        @Override
        public ServerSocket createServerSocket(int port, int attente) throws IOException {
            return exiger(chiffrees.createServerSocket(port, attente));
        }

        @Override
        public ServerSocket createServerSocket(int port, int attente, InetAddress adresse) throws IOException {
            return exiger(chiffrees.createServerSocket(port, attente, adresse));
        }

        private static ServerSocket exiger(ServerSocket socket) {
            ((SSLServerSocket) socket).setNeedClientAuth(true);
            return socket;
        }
    }
}
