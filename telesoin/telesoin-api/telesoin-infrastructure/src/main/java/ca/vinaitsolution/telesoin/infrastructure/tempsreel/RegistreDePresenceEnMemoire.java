package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Présence tenue à partir des connexions temps réel elles-mêmes.
 *
 * <p>C'est la seule source honnête : une personne est joignable si, et seulement si, une connexion
 * ouverte la relie au serveur. Toute autre source — un « dernier accès » en base, un battement
 * applicatif — retarde la vérité, et un retard sur la présence se voit immédiatement : on appelle
 * quelqu'un que l'écran annonçait disponible, et cela sonne dans le vide.
 *
 * <p>Le compte des sessions, plutôt qu'un simple drapeau, tient compte du cas ordinaire : la même
 * personne ouvre le dossier dans deux onglets. Fermer l'un ne la rend pas absente. Sans ce compte,
 * refermer un onglet la déclarerait hors ligne alors qu'elle est devant l'autre.
 *
 * <p>Le registre est <strong>en mémoire</strong> et disparaît au redémarrage : c'est correct, une
 * connexion ne survit pas davantage. Il ne se partage pas entre plusieurs instances : il sert quand le
 * courtier est lui-même en mémoire (une instance seule); sinon, {@link RegistreDePresenceEnBase} (ADR-0191).
 */
public class RegistreDePresenceEnMemoire implements RegistreDePresence {

    private final Map<String, Integer> sessionsParUtilisateur = new ConcurrentHashMap<>();

    @EventListener
    public void surConnexion(SessionConnectedEvent evenement) {
        ConnexionTempsReel.utilisateurDe(evenement.getMessage()).ifPresent(utilisateur ->
                sessionsParUtilisateur.merge(utilisateur, 1, Integer::sum));
    }

    @EventListener
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        ConnexionTempsReel.utilisateurDe(evenement.getMessage()).ifPresent(utilisateur ->
                sessionsParUtilisateur.computeIfPresent(utilisateur,
                        (ignore, compte) -> compte <= 1 ? null : compte - 1));
    }

    @Override
    public boolean estEnLigne(String identifiantUtilisateur) {
        return identifiantUtilisateur != null
                && sessionsParUtilisateur.containsKey(identifiantUtilisateur);
    }

    @Override
    public Set<String> enLigne() {
        return Set.copyOf(sessionsParUtilisateur.keySet());
    }
}
