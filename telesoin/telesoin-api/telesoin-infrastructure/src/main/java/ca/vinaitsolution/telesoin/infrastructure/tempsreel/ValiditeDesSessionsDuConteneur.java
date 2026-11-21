package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import jakarta.servlet.http.HttpSession;
import java.time.Instant;

/**
 * Validité d'une session tenue en mémoire par le conteneur de servlets.
 *
 * <p>Invalidée (déconnexion, compte refusé par {@code FiltreSessionEnVigueur}), le conteneur refuse
 * toute lecture : c'est le contrat de l'API Servlet. Expirée, elle peut ne pas encore l'avoir été — le
 * conteneur ne les ramasse que périodiquement —, d'où le calcul sur sa dernière requête.
 */
public class ValiditeDesSessionsDuConteneur implements ValiditeDesSessions {

    @Override
    public boolean enCours(HttpSession session, Instant maintenant) {
        try {
            long inactiviteMaximaleEnMs = session.getMaxInactiveInterval() * 1000L;
            return inactiviteMaximaleEnMs <= 0
                    || maintenant.toEpochMilli() - session.getLastAccessedTime() < inactiviteMaximaleEnMs;
        } catch (IllegalStateException invalidee) {
            return false;
        }
    }
}
