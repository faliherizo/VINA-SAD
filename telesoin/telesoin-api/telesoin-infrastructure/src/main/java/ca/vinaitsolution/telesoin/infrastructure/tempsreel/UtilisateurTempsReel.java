package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Principal d'une connexion temps réel : l'utilisateur authentifié à la poignée de main.
 *
 * <p>Son nom est l'identifiant de l'utilisateur, et c'est lui qui route les files individuelles :
 * sans principal nommé ainsi, un refus adressé à son auteur ne trouverait pas de destinataire.
 *
 * <p>Il garde la <strong>session HTTP</strong> qui a ouvert la connexion. Une connexion WebSocket dure
 * des heures, bien au-delà de la requête de poignée de main : sans ce lien, se déconnecter, ou laisser
 * expirer sa session, laissait la voie ouverte (ADR-0022). La session n'est pas copiée : c'est l'objet
 * même du conteneur, qui refuse toute lecture une fois invalidé.
 *
 * @param utilisateur l'identité, son établissement et ses rôles, tels que la session les porte
 * @param session     la session ouverte par connexion — elle désigne alors un compte, relu à chaque
 *                    trame et à chaque diffusion; absente pour une identité d'en-têtes de
 *                    développement, qui ne désigne aucun compte et n'a pas de session à perdre
 */
record UtilisateurTempsReel(UtilisateurTelesoin utilisateur, Optional<HttpSession> session) implements Principal {

    UtilisateurTempsReel {
        Objects.requireNonNull(utilisateur, "Une connexion temps réel porte une identité.");
        Objects.requireNonNull(session, "La session d'une connexion est présente ou explicitement absente.");
    }

    static UtilisateurTempsReel deLaSession(UtilisateurTelesoin utilisateur, HttpSession session) {
        return new UtilisateurTempsReel(utilisateur, Optional.of(session));
    }

    static UtilisateurTempsReel deDeveloppement(UtilisateurTelesoin utilisateur) {
        return new UtilisateurTempsReel(utilisateur, Optional.empty());
    }

    @Override
    public String getName() {
        return utilisateur.identifiant();
    }

    boolean issuDUneSession() {
        return session.isPresent();
    }

    /**
     * La session qui a ouvert la connexion est-elle encore en cours ?
     *
     * <p>Invalidée (déconnexion, compte refusé par {@code FiltreSessionEnVigueur}), le conteneur refuse
     * toute lecture : c'est le contrat de l'API Servlet. Expirée, elle peut ne pas encore l'avoir été
     * — le conteneur ne les ramasse que périodiquement —, d'où le calcul sur sa dernière requête.
     */
    boolean sessionEnCours(Instant maintenant) {
        if (session.isEmpty()) {
            return true;
        }
        try {
            long inactiviteMaximaleEnMs = session.get().getMaxInactiveInterval() * 1000L;
            return inactiviteMaximaleEnMs <= 0
                    || maintenant.toEpochMilli() - session.get().getLastAccessedTime() < inactiviteMaximaleEnMs;
        } catch (IllegalStateException invalidee) {
            return false;
        }
    }

    /**
     * Retrouve l'identité d'une trame, ou refuse.
     *
     * <p>Une trame sans ce principal n'a pas traversé la poignée de main authentifiée : elle n'a
     * aucune identité à faire valoir, et rien ne doit être décidé pour elle.
     */
    static UtilisateurTempsReel de(Principal principal) {
        if (principal instanceof UtilisateurTempsReel utilisateur) {
            return utilisateur;
        }
        throw new AccesRefuse("Connexion temps réel sans identité authentifiée.");
    }
}
