package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Utilisateur authentifié, tel que Spring Security le manipule.
 *
 * <p>Il porte son établissement autant que ses rôles : dans cette plateforme, l'établissement fait
 * partie de l'identité, il n'est pas un paramètre de requête. Un intervenant de la Capitale-Nationale
 * ne devient jamais, le temps d'un appel, un intervenant de l'Abitibi-Témiscamingue.
 *
 * <p>Les autorités Spring reprennent les rôles du domaine préfixés selon la convention du cadre
 * ({@code ROLE_TS_INTERVENANT} devient l'autorité {@code ROLE_TS_INTERVENANT}), ce qui permet
 * d'écrire {@code hasRole('TS_INTERVENANT')} dans les annotations.
 *
 * <p>Sérialisable et nommé par son seul identifiant (ADR-0049) : la session HTTP partagée entre les
 * instances le conserve en base, et y inscrit le nom du titulaire — l'identifiant de connexion, non la
 * représentation complète de l'enregistrement, qui porterait le nom affiché et les rôles.
 */
public record UtilisateurTelesoin(String identifiant, IdentifiantEtablissement etablissement,
                                  Set<Role> roles, String nomAffichage)
        implements org.springframework.security.core.AuthenticatedPrincipal, java.io.Serializable {

    public UtilisateurTelesoin {
        roles = roles == null || roles.isEmpty() ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
        nomAffichage = nomAffichage == null || nomAffichage.isBlank() ? identifiant : nomAffichage;
    }

    /**
     * Identité de développement, sans nom affiché.
     *
     * <p>Conservée pour le filtre d'en-têtes, qui ne connaît pas le nom : il n'interroge aucun
     * compte. Une session ouverte par mot de passe, elle, porte toujours son nom.
     */
    public UtilisateurTelesoin(String identifiant, IdentifiantEtablissement etablissement,
                               Set<Role> roles) {
        this(identifiant, etablissement, roles, identifiant);
    }

    @Override
    public String getName() {
        return identifiant;
    }

    public Collection<? extends GrantedAuthority> autorites() {
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority(role.name()))
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    /** Traduction vers le contexte du domaine, qui ignore tout de Spring Security. */
    public ContexteAutorisation versContexteDuDomaine() {
        return new ContexteAutorisation(identifiant, etablissement, Set.of(), roles);
    }

    public static List<String> rolesConnus() {
        return java.util.Arrays.stream(Role.values()).map(Role::name).toList();
    }
}
