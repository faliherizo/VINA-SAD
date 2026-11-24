package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.util.Collection;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

/**
 * Authentification d'un système partenaire à l'API d'échange externe (ADR-0096).
 *
 * <p>Son titulaire est le compte de service du client, sous la même forme qu'une personne connectée
 * ({@link UtilisateurTelesoin}) : le contexte d'autorisation, la résolution des permissions et la portée de la base
 * (ADR-0090) s'en déduisent sans chemin propre à l'API externe. Ses autorités sont les scopes accordés, préfixés
 * {@code SCOPE_}, et rien d'autre : aucune adresse de la plateforme ne s'ouvre par un rôle depuis l'extérieur.
 */
@SuppressWarnings("java:S2160") // l'égalité du parent porte déjà sur le titulaire et les autorités
public final class AuthentificationDuClientExterne extends AbstractAuthenticationToken {

    private final UtilisateurTelesoin titulaire;
    private final String client;

    public AuthentificationDuClientExterne(UtilisateurTelesoin titulaire, String client,
                                           Collection<? extends GrantedAuthority> scopes) {
        super(scopes);
        this.titulaire = titulaire;
        this.client = client;
        setAuthenticated(true);
    }

    @Override
    public UtilisateurTelesoin getPrincipal() {
        return titulaire;
    }

    /** Le jeton n'est jamais conservé ni rendu : il n'a plus rien à prouver une fois vérifié. */
    @Override
    public Object getCredentials() {
        return "";
    }

    /** L'identifiant du client chez l'émetteur. */
    public String client() {
        return client;
    }
}
