package ca.vinaitsolution.telesoin.infrastructure.securite;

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
            throw new AccesRefuse("Aucune identité authentifiée pour cette requête.");
        }
        return utilisateur.versContexteDuDomaine();
    }
}
