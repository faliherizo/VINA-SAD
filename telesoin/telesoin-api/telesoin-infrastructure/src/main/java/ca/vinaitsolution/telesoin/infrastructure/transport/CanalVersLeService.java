package ca.vinaitsolution.telesoin.infrastructure.transport;

import java.io.IOException;
import java.net.Socket;
import java.time.Duration;

/**
 * Comment un adaptateur ouvre sa connexion TCP vers un service interne : en clair (poste de développement), ou en TLS
 * vérifié (Devis 16.9, ADR-0131). Le protocole applicatif qui suit ne change pas; seul le canal change, et c'est une
 * donnée de configuration.
 */
@FunctionalInterface
public interface CanalVersLeService {

    /**
     * Ouvre la connexion, prête à l'échange : en TLS, la poignée de main est faite et le certificat vérifié, nom
     * compris. Un service injoignable ou un certificat refusé lèvent une {@link IOException}.
     */
    Socket ouvrir(String hote, int port, Duration delaiDeConnexion) throws IOException;
}
