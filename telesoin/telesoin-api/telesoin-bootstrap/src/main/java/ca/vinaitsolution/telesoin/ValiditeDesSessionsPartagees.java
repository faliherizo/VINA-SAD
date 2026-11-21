package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.tempsreel.ValiditeDesSessions;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

/**
 * Validité d'une session partagée en base (ADR-0049), relue au magasin à chaque question.
 *
 * <p>La session gardée par une connexion temps réel n'est qu'une copie prise à la poignée de main :
 * une déconnexion traitée par une autre instance efface la session en base sans toucher cette copie.
 * Seule la relecture dit la vérité — une session effacée ou expirée est introuvable.
 */
public class ValiditeDesSessionsPartagees implements ValiditeDesSessions {

    private final SessionRepository<? extends Session> magasin;

    public ValiditeDesSessionsPartagees(SessionRepository<? extends Session> magasin) {
        this.magasin = magasin;
    }

    @Override
    public boolean enCours(HttpSession session, Instant maintenant) {
        Session enBase = magasin.findById(session.getId());
        return enBase != null && !enBase.isExpired();
    }
}
