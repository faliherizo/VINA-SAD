package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.ResoudreLesPermissions;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Traduit l'utilisateur authentifié en {@link ContexteAutorisation} du domaine.
 *
 * <p>Point de passage unique entre le cadre technique et le métier : le domaine ne connaît ni
 * Spring Security, ni requête HTTP, ni en-tête. Le jour où l'authentification changera, seul
 * {@link FiltreIdentite} sera touché ; cette traduction, elle, ne bougera pas.
 */
@Component
public class FournisseurContexte {

    private static final String ATTRIBUT = FournisseurContexte.class.getName() + ".contexte";

    private final ResoudreLesPermissions permissions;

    public FournisseurContexte(ResoudreLesPermissions permissions) {
        this.permissions = permissions;
    }

    /**
     * @param requete conservée à la signature pour les appels existants ; l'identité vient
     *                désormais du contexte de sécurité, jamais directement de la requête
     */
    public ContexteAutorisation depuis(HttpServletRequest requete) {
        return courant();
    }

    public ContexteAutorisation courant() {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();

        if (authentification == null || !authentification.isAuthenticated()
                || !(authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur)) {
            throw new AccesRefuse("refus.infrastructure.securite.aucune-identite-authentifiee-requete",
                    "Aucune identité authentifiée pour cette requête.");
        }
        return resolu(utilisateur);
    }

    /**
     * Contexte d'une identité déjà établie hors d'une requête HTTP — la voie temps réel.
     *
     * <p>Même traduction et même résolution des permissions et de la portée que pour une requête :
     * une même personne doit recevoir la même décision quel que soit le transport. Sans cache, faute
     * de requête où le ranger ; chaque message temps réel relit donc ses permissions, ce qui rend
     * aussi immédiat le retrait d'un rôle.
     */
    public ContexteAutorisation de(UtilisateurTelesoin utilisateur) {
        return permissions.resoudre(utilisateur.versContexteDuDomaine());
    }

    /**
     * Permissions résolues une fois par requête (DYN-04) : un cas d'utilisation, son aspect de
     * journalisation et la garde des modules lisent le même contexte sans relire la base.
     */
    private ContexteAutorisation resolu(UtilisateurTelesoin utilisateur) {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete != null && requete.getAttribute(ATTRIBUT, RequestAttributes.SCOPE_REQUEST)
                instanceof ContexteAutorisation dejaResolu) {
            return dejaResolu;
        }
        ContexteAutorisation contexte = de(utilisateur);
        if (requete != null) {
            requete.setAttribute(ATTRIBUT, contexte, RequestAttributes.SCOPE_REQUEST);
        }
        return contexte;
    }
}
