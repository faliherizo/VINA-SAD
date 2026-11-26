package ca.vinaitsolution.telesoin.infrastructure.transport;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;

/** Connexion TCP sans chiffrement : poste de développement seulement; la production l'interdit (ADR-0131). */
public final class CanalEnClair implements CanalVersLeService {

    @Override
    public Socket ouvrir(String hote, int port, Duration delaiDeConnexion) throws IOException {
        Socket connexion = new Socket();
        try {
            connexion.connect(new InetSocketAddress(hote, port), (int) delaiDeConnexion.toMillis());
            return connexion;
        } catch (IOException injoignable) {
            connexion.close();
            throw injoignable;
        }
    }
}
