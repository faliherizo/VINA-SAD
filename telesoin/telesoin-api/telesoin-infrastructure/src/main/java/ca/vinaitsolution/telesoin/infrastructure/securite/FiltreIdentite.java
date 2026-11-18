package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Identité de développement, lue depuis des en-têtes.
 *
 * <p><strong>Désactivé par défaut, et il faut comprendre pourquoi.</strong> Ce filtre accepte
 * l'identité — et surtout l'<em>établissement</em> — telle que l'appelant la déclare. Le
 * cloisonnement était donc rigoureux en base et ouvert à la porte : il suffisait de changer un
 * en-tête pour lire les dossiers d'un autre établissement.
 *
 * <p>L'authentification réelle passe désormais par {@code POST /api/session} : le compte porte son
 * établissement, et personne ne le choisit. Ce filtre ne subsiste que pour les essais automatisés
 * et le développement local, sous le drapeau {@code telesoin.securite.entetes-de-developpement},
 * faux partout ailleurs. Un essai vérifie qu'il n'authentifie rien quand le drapeau est baissé.
 *
 * <p>Le filtre ne décide de rien : il authentifie. L'autorisation relève de la configuration de
 * sécurité et, plus profondément, du domaine lui-même.
 *
 * <p><strong>Volontairement pas un bean Spring.</strong> Tout bean de type {@code Filter} est aussi
 * enregistré par Spring Boot directement dans le conteneur de servlets, en amont de la chaîne de
 * sécurité. Le filtre s'exécutait alors une première fois hors chaîne ; {@code OncePerRequestFilter}
 * faisait ensuite sauter son exécution dans la chaîne, et le gestionnaire de contexte de Spring
 * Security écrasait l'authentification par un contexte vide. Résultat : un utilisateur pourtant
 * identifié se voyait répondre 401 au lieu de 403. Il est donc instancié par la configuration de
 * sécurité, et par elle seule.
 */
public class FiltreIdentite extends OncePerRequestFilter {

    /** Le filtre n'authentifie rien tant que ce drapeau est baissé. */
    private final boolean entetesAutorises;

    public FiltreIdentite(boolean entetesAutorises) {
        this.entetesAutorises = entetesAutorises;
    }

    static final String ENTETE_UTILISATEUR = "X-Telesoin-Utilisateur";
    static final String ENTETE_ETABLISSEMENT = "X-Telesoin-Etablissement";
    static final String ENTETE_ROLES = "X-Telesoin-Roles";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete,
                                    @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        // Une session déjà ouverte prime : un utilisateur authentifié par mot de passe ne doit pas
        // pouvoir changer d'identité en ajoutant un en-tête à sa requête.
        boolean dejaAuthentifie = SecurityContextHolder.getContext().getAuthentication() != null
                && SecurityContextHolder.getContext().getAuthentication().isAuthenticated();

        if (entetesAutorises && !dejaAuthentifie) {
            identifier(requete).ifPresent(utilisateur -> {
                var authentification = new UsernamePasswordAuthenticationToken(
                        utilisateur, null, utilisateur.autorites());
                SecurityContextHolder.getContext().setAuthentication(authentification);
            });
        }

        try {
            chaine.doFilter(requete, reponse);
        } finally {
            // Le conteneur réutilise ses fils d'exécution : ne pas nettoyer ferait fuir une
            // identité d'une requête à la suivante.
            SecurityContextHolder.clearContext();
        }
    }

    private java.util.Optional<UtilisateurTelesoin> identifier(HttpServletRequest requete) {
        String utilisateur = requete.getHeader(ENTETE_UTILISATEUR);
        String etablissement = requete.getHeader(ENTETE_ETABLISSEMENT);

        if (estVide(utilisateur)) {
            return java.util.Optional.empty();
        }

        // L'établissement absent ou vide n'est pas testé ici : c'est l'objet valeur du domaine qui
        // dit ce qu'est un établissement bien formé, et le refus passe par le rattrapage
        // ci-dessous. Doubler la règle ici laissait ce rattrapage sans aucun cas pour l'atteindre.
        try {
            return java.util.Optional.of(new UtilisateurTelesoin(utilisateur,
                    new IdentifiantEtablissement(etablissement), rolesDepuis(requete.getHeader(ENTETE_ROLES))));
        } catch (RuntimeException etablissementInvalide) {
            // Une identité mal formée n'authentifie pas : la requête poursuivra en anonyme et sera
            // refusée par la configuration de sécurité.
            return java.util.Optional.empty();
        }
    }

    private Set<Role> rolesDepuis(String entete) {
        if (estVide(entete)) {
            return EnumSet.noneOf(Role.class);
        }
        Set<Role> roles = EnumSet.noneOf(Role.class);
        Arrays.stream(entete.split(","))
                .map(String::trim)
                .filter(valeur -> !valeur.isEmpty())
                .forEach(valeur -> {
                    try {
                        roles.add(Role.valueOf(valeur));
                    } catch (IllegalArgumentException roleInconnu) {
                        // Un rôle inconnu n'accorde rien : refus par défaut, sans erreur bruyante.
                    }
                });
        return roles;
    }

    private boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
