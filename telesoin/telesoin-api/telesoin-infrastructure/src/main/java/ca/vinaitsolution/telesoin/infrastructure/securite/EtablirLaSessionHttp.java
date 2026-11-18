package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Pose l'identité dans la session HTTP — un seul endroit, pour deux portes d'entrée.
 *
 * <p>Le mot de passe et la fédération aboutissent au même geste : renouveler la session, puis y
 * déposer l'identité. Écrire ce geste deux fois aurait fini par faire diverger les deux portes, et
 * la seconde aurait oublié le renouvellement — c'est-à-dire la protection contre la fixation de
 * session, celle qui ne se voit jamais tant qu'elle manque.
 */
@Component
public class EtablirLaSessionHttp {

    /**
     * Attribut de session portant le compte authentifié mais non encore confirmé.
     *
     * <p>Déclaré ici, et non dans chaque contrôleur : le mot de passe l'écrit, la fédération
     * l'écrit, la seconde étape le lit. Trois copies d'une même chaîne de caractères, et la
     * seconde étape ne trouverait plus rien à l'une des deux portes — sans erreur, sans trace,
     * juste une connexion qui « recommence depuis le début ».
     */
    public static final String COMPTE_EN_ATTENTE = "telesoin.second-facteur.compte";

    /** Marque d'une session dont l'identité a été déposée par une connexion, non par un en-tête. */
    static final String OUVERTE_PAR_CONNEXION = "telesoin.session.ouverte-par-connexion";

    /**
     * Dépôt du contexte de sécurité.
     *
     * <p>Explicite : depuis Spring Security 6, le contexte n'est plus enregistré automatiquement à
     * la fin de la requête. Le poser dans {@code SecurityContextHolder} sans l'enregistrer ici
     * authentifierait la requête courante et aucune autre.
     */
    private final SecurityContextRepository depotDeContexte =
            new HttpSessionSecurityContextRepository();

    /**
     * Renouvelle l'identifiant de session.
     *
     * <p>Un identifiant obtenu avant l'authentification ne doit pas y survivre : sans cela, faire
     * visiter un lien porteur d'un identifiant choisi suffirait à hériter ensuite de la session de
     * sa victime.
     */
    public void renouveler(HttpServletRequest requete) {
        HttpSession ancienne = requete.getSession(false);
        if (ancienne != null) {
            ancienne.invalidate();
        }
        requete.getSession(true);
    }

    public void deposer(HttpServletRequest requete, HttpServletResponse reponse,
                        OuvrirUneSession.SessionOuverte session) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        session.roles().forEach(code -> roles.add(Role.valueOf(code)));

        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin(session.identifiant(),
                new IdentifiantEtablissement(session.etablissement()), roles,
                session.nomAffichage());

        SecurityContext contexte = SecurityContextHolder.createEmptyContext();
        contexte.setAuthentication(new UsernamePasswordAuthenticationToken(utilisateur, null,
                utilisateur.autorites()));
        SecurityContextHolder.setContext(contexte);
        depotDeContexte.saveContext(contexte, requete, reponse);
        requete.getSession(true).setAttribute(OUVERTE_PAR_CONNEXION, Boolean.TRUE);
    }

    /**
     * L'identité de cette session vient-elle d'une connexion — mot de passe ou fédération — et donc
     * d'un compte ?
     *
     * <p>Le contexte rangé en session ne suffit pas à le dire : en développement, la gestion de
     * session de Spring Security y range aussi l'identité des en-têtes, qui ne correspond à aucun
     * compte. La voie temps réel, qui relit le compte à chaque trame, refuserait alors toute identité
     * de développement. Seul ce geste-ci pose la marque.
     */
    public static Optional<UtilisateurTelesoin> identiteOuverteParConnexion(HttpSession session) {
        return session != null && Boolean.TRUE.equals(session.getAttribute(OUVERTE_PAR_CONNEXION))
                ? identiteDeposee(session)
                : Optional.empty();
    }

    /**
     * Relit l'identité déposée dans une session — et elle seule.
     *
     * <p>Le contexte courant de la requête ne convient pas à qui doit savoir <em>d'où</em> vient
     * l'identité. Les gardes qui relisent le compte s'appliquent à l'identité de session.
     */
    public static Optional<UtilisateurTelesoin> identiteDeposee(HttpSession session) {
        if (session == null || !(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                instanceof SecurityContext contexte)) {
            return Optional.empty();
        }
        Authentication authentification = contexte.getAuthentication();
        return authentification != null && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur
                ? Optional.of(utilisateur)
                : Optional.empty();
    }
}
