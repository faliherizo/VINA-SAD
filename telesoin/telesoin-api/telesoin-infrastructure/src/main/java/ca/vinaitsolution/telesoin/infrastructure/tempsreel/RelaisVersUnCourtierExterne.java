package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import io.netty.handler.ssl.ClientAuth;
import io.netty.handler.ssl.IdentityCipherSuiteFilter;
import io.netty.handler.ssl.JdkSslContext;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslHandler;
import java.util.Objects;
import java.util.Optional;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompReactorNettyCodec;
import org.springframework.messaging.tcp.reactor.ReactorNettyTcpClient;
import reactor.netty.tcp.TcpClient;

/**
 * Relais STOMP vers un courtier externe partagé par toutes les instances de l'API (ADR-0131) : chaque instance y
 * publie ce qu'elle diffuse et y abonne les connexions qu'elle sert, de sorte qu'un participant connecté à une
 * instance reçoit ce qu'une autre publie.
 *
 * <p>Les files individuelles ({@code /user/queue/...}) suivent : le registre des utilisateurs connectés est diffusé
 * entre instances, et une file dont le destinataire n'est connecté à aucune connexion locale est rediffusée aux
 * autres. Une notification émise par l'instance B parvient ainsi à l'utilisateur connecté à l'instance A.
 *
 * <p>Le lien vers le courtier est chiffré dès qu'une autorité est donnée : TLS 1.2 ou 1.3, certificat vérifié contre
 * l'autorité des liens internes, nom d'hôte compris (Devis 16.9).
 */
public final class RelaisVersUnCourtierExterne implements CourtierDesDiffusions {

    /** Où les instances rediffusent les files dont le destinataire est connecté ailleurs. */
    static final String DESTINATAIRES_DISTANTS = "/topic/telesoin-destinataires-distants";

    /** Où les instances publient, chacune, les utilisateurs qu'elles servent. */
    static final String REGISTRE_DES_UTILISATEURS = "/topic/telesoin-registre-des-utilisateurs";

    private final Acces acces;

    /** Où et comment joindre le courtier. Sans autorité, le lien est en clair — refusé en production. */
    public record Acces(String hote, int port, String utilisateur, String motDePasse,
                        Optional<AutoriteDesLiensInternes> autorite) {

        public Acces {
            if (hote == null || hote.isBlank()) {
                throw new IllegalArgumentException("L'hôte du courtier temps réel est obligatoire.");
            }
            if (port < 1 || port > 65_535) {
                throw new IllegalArgumentException("Le port du courtier temps réel est entre 1 et 65535.");
            }
            Objects.requireNonNull(utilisateur, "utilisateur");
            Objects.requireNonNull(motDePasse, "motDePasse");
            Objects.requireNonNull(autorite, "autorite");
        }

        @Override
        public String toString() {
            return "Acces[hote=" + hote + ", port=" + port + ", utilisateur=" + utilisateur + ", chiffre="
                    + autorite.isPresent() + "]";
        }
    }

    public RelaisVersUnCourtierExterne(Acces acces) {
        this.acces = Objects.requireNonNull(acces, "acces");
    }

    @Override
    public void configurer(MessageBrokerRegistry registre) {
        registre.enableStompBrokerRelay(PREFIXE_DIFFUSION, PREFIXE_FILE)
                .setTcpClient(new ReactorNettyTcpClient<>(this::joindre, new StompReactorNettyCodec()))
                .setSystemLogin(acces.utilisateur())
                .setSystemPasscode(acces.motDePasse())
                .setClientLogin(acces.utilisateur())
                .setClientPasscode(acces.motDePasse())
                .setUserDestinationBroadcast(DESTINATAIRES_DISTANTS)
                .setUserRegistryBroadcast(REGISTRE_DES_UTILISATEURS);
    }

    /** Le client TCP du relais : l'hôte et le port du courtier, et TLS vérifié quand une autorité est donnée. */
    public TcpClient joindre(TcpClient client) {
        TcpClient adresse = client.host(acces.hote()).port(acces.port());
        return acces.autorite()
                .map(autorite -> adresse.secure(tls -> tls.sslContext(contexte(autorite))
                        .handlerConfigurator(RelaisVersUnCourtierExterne::exigerLeNom)))
                .orElse(adresse);
    }

    /** Le contexte TLS client de l'autorité des liens internes, TLS 1.3 et 1.2 seulement. */
    static SslContext contexte(AutoriteDesLiensInternes autorite) {
        return new JdkSslContext(autorite.contexte(), true, null, IdentityCipherSuiteFilter.INSTANCE, null,
                ClientAuth.NONE, AutoriteDesLiensInternes.PROTOCOLES.toArray(String[]::new), false);
    }

    /** Le nom demandé doit être celui du certificat : un courtier usurpé, même signé par l'autorité, est refusé. */
    static void exigerLeNom(SslHandler gestionnaire) {
        SSLEngine moteur = gestionnaire.engine();
        SSLParameters parametres = moteur.getSSLParameters();
        parametres.setEndpointIdentificationAlgorithm(AutoriteDesLiensInternes.VERIFICATION_DU_NOM);
        moteur.setSSLParameters(parametres);
    }
}
