package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.ApplicationListener;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Les connexions temps réel ouvertes de cette instance, et l'identité de chacune.
 *
 * <p>Une diffusion sortante ne porte pas l'identité de son destinataire : le courtier n'y écrit que
 * l'identifiant de la connexion, et recopie les en-têtes du message diffusé — dont, pour un message
 * venu d'un client, le principal de son <em>auteur</em>. Revalider le droit du destinataire
 * ({@link RevalidationDesDiffusions}) exige donc de retrouver son identité à partir de l'identifiant de
 * connexion : c'est ce registre.
 *
 * <p>Inscrite à la trame CONNECT acceptée, retirée à la fermeture de la connexion, quelle qu'en soit
 * la cause. Propre à l'instance, comme le courtier en mémoire qui diffuse : chaque instance ne
 * revalide que les connexions qu'elle sert.
 */
@Component
public class ConnexionsTempsReel implements ApplicationListener<SessionDisconnectEvent> {

    private final Map<String, UtilisateurTempsReel> ouvertes = new ConcurrentHashMap<>();

    void inscrire(String connexion, UtilisateurTempsReel identite) {
        ouvertes.put(connexion, identite);
    }

    /** L'identité d'une connexion ouverte; vide pour une connexion inconnue, à refuser. */
    Optional<UtilisateurTempsReel> de(String connexion) {
        return connexion == null ? Optional.empty() : Optional.ofNullable(ouvertes.get(connexion));
    }

    /**
     * Les personnes connectées à cette instance, une fois chacune quel que soit son nombre de connexions (US-633) :
     * c'est parmi elles que se cherchent les destinataires d'un signal individuel (ADR-0238).
     */
    Collection<UtilisateurTempsReel> personnesConnectees() {
        Map<String, UtilisateurTempsReel> parPersonne = new LinkedHashMap<>();
        ouvertes.values().forEach(identite -> parPersonne.putIfAbsent(identite.getName(), identite));
        return parPersonne.values();
    }

    @Override
    public void onApplicationEvent(@NonNull SessionDisconnectEvent fermeture) {
        ouvertes.remove(fermeture.getSessionId());
    }
}
