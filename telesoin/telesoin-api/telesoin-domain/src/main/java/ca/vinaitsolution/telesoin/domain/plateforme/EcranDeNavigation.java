package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;

/**
 * Un écran que la navigation peut proposer (US-105, DYN-09).
 *
 * <p>Chaque écran appartient à <strong>un</strong> module : c'est ce qui permet de le retirer du
 * menu quand le module n'est pas offert à l'établissement (FONC-T06), au lieu de laisser une entrée
 * qui conduirait à « Fonction non offerte » au premier clic.
 *
 * <p><strong>Permissions</strong> (DYN-09, incrément 2; ADR-0007, ADR-0008). Un écran dont toutes
 * les adresses décident par permission déclare les permissions qui l'ouvrent : un rôle personnalisé
 * qui en porte une le voit alors, sans rôle codé. Les rôles restent la règle des écrans qui n'en
 * déclarent pas, et de qui n'a pas de permissions résolues (l'exploitation) — un test
 * d'architecture vérifie que les modèles des permissions déclarées sont exactement ses rôles, de
 * sorte que les rôles de départ voient le même menu qu'avant.
 *
 * @param chemin      route web (commençant par « / ») ou clé d'onglet mobile
 * @param roles       rôles qui l'ouvrent; jamais vide — un écran que personne n'ouvre est une erreur
 * @param permissions permissions qui l'ouvrent, ou aucune si l'écran décide encore par rôle
 */
public record EcranDeNavigation(Surface surface, String chemin, CleDeModule module, Set<Role> roles,
                                Set<String> permissions) {

    public EcranDeNavigation {
        if (surface == null || module == null) {
            throw new EcranInvalide("refus.domaine.plateforme.ecran-porte-surface-module",
                    "Un écran porte une surface et un module.");
        }
        if (chemin == null || chemin.isBlank()) {
            throw new EcranInvalide("refus.domaine.plateforme.ecran-porte-chemin",
                    "Un écran porte un chemin.");
        }
        if (surface == Surface.WEB && !chemin.startsWith("/")) {
            throw new EcranInvalide("refus.domaine.plateforme.chemin-web-commencer",
                    "Le chemin web « {{chemin}} » doit commencer par « / ».",
                    ParametreDeRefus.texte("chemin", String.valueOf(chemin)));
        }
        if (roles == null || roles.isEmpty()) {
            throw new EcranInvalide("refus.domaine.plateforme.ecran-ouvrir-moins-role",
                    "L'écran « {{chemin}} » doit s'ouvrir à au moins un rôle.",
                    ParametreDeRefus.texte("chemin", String.valueOf(chemin)));
        }
        roles = EnumSet.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    /** Écran qui décide par rôle seulement. */
    public EcranDeNavigation(Surface surface, String chemin, CleDeModule module, Set<Role> roles) {
        this(surface, chemin, module, roles, Set.of());
    }

    public static EcranDeNavigation web(String chemin, String module, Role... roles) {
        return new EcranDeNavigation(Surface.WEB, chemin, new CleDeModule(module), Set.of(roles));
    }

    public static EcranDeNavigation mobile(String onglet, String module, Role... roles) {
        return new EcranDeNavigation(Surface.MOBILE, onglet, new CleDeModule(module), Set.of(roles));
    }

    /** Le même écran, ouvert aussi par ces permissions. */
    public EcranDeNavigation ouvertPar(String... permissionsQuiLOuvrent) {
        return new EcranDeNavigation(surface, chemin, module, roles, Set.of(permissionsQuiLOuvrent));
    }

    public boolean estOuvertA(Set<Role> rolesDeLaPersonne) {
        return rolesDeLaPersonne.stream().anyMatch(roles::contains);
    }

    /**
     * Décision pour une personne : par ses permissions résolues si l'écran en déclare, par ses rôles
     * sinon. Les permissions seules décident alors — c'est ce qui ouvre l'écran à un rôle
     * personnalisé, et le ferme à qui s'est vu retirer la permission.
     */
    public boolean estOuvertA(ContexteAutorisation contexte) {
        if (permissions.isEmpty() || !contexte.permissionsResolues()) {
            return estOuvertA(contexte.roles());
        }
        return permissions.stream().anyMatch(permission -> contexte.possedePermission(permission));
    }
}
