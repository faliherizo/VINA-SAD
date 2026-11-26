package ca.vinaitsolution.telesoin.infrastructure.transport;

import java.io.IOException;
import java.net.Socket;
import java.time.Duration;
import java.util.Objects;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Connexion TLS 1.2 ou 1.3 vers un service interne, certificat vérifié contre l'autorité des liens internes et nom
 * d'hôte compris (Devis 16.9, ADR-0131).
 *
 * <p>La connexion TCP s'ouvre d'abord avec son délai, puis TLS s'y superpose : la fabrique TLS seule n'offre pas de
 * délai de connexion, et un service muet tiendrait l'appelant indéfiniment. La poignée de main est faite ici, sous le
 * même délai : un certificat refusé se découvre à l'ouverture, jamais au milieu de l'échange.
 */
public final class CanalTls implements CanalVersLeService {

    private final SSLSocketFactory fabrique;
    private final CanalVersLeService transport = new CanalEnClair();

    public CanalTls(AutoriteDesLiensInternes autorite) {
        this.fabrique = Objects.requireNonNull(autorite, "autorite").contexte().getSocketFactory();
    }

    @Override
    public Socket ouvrir(String hote, int port, Duration delaiDeConnexion) throws IOException {
        Socket brute = transport.ouvrir(hote, port, delaiDeConnexion);
        try {
            brute.setSoTimeout((int) delaiDeConnexion.toMillis());
            SSLSocket chiffree = (SSLSocket) fabrique.createSocket(brute, hote, port, true);
            SSLParameters parametres = chiffree.getSSLParameters();
            parametres.setProtocols(AutoriteDesLiensInternes.PROTOCOLES.toArray(String[]::new));
            parametres.setEndpointIdentificationAlgorithm(AutoriteDesLiensInternes.VERIFICATION_DU_NOM);
            chiffree.setSSLParameters(parametres);
            chiffree.startHandshake();
            return chiffree;
        } catch (IOException refusee) {
            brute.close();
            throw refusee;
        }
    }
}
