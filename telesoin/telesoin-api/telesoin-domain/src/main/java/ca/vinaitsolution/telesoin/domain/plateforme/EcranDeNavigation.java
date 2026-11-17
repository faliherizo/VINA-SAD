package ca.vinaitsolution.telesoin.domain.plateforme;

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
 * @param chemin route web (commençant par « / ») ou clé d'onglet mobile
 * @param roles  rôles qui l'ouvrent; jamais vide — un écran que personne n'ouvre est une erreur
 */
public record EcranDeNavigation(Surface surface, String chemin, CleDeModule module, Set<Role> roles) {

    public EcranDeNavigation {
        if (surface == null || module == null) {
            throw new EcranInvalide("Un écran porte une surface et un module.");
        }
        if (chemin == null || chemin.isBlank()) {
            throw new EcranInvalide("Un écran porte un chemin.");
        }
        if (surface == Surface.WEB && !chemin.startsWith("/")) {
            throw new EcranInvalide("Le chemin web « %s » doit commencer par « / ».".formatted(chemin));
        }
        if (roles == null || roles.isEmpty()) {
            throw new EcranInvalide("L'écran « %s » doit s'ouvrir à au moins un rôle.".formatted(chemin));
        }
        roles = EnumSet.copyOf(roles);
    }

    public static EcranDeNavigation web(String chemin, String module, Role... roles) {
        return new EcranDeNavigation(Surface.WEB, chemin, new CleDeModule(module), Set.of(roles));
    }

    public static EcranDeNavigation mobile(String onglet, String module, Role... roles) {
        return new EcranDeNavigation(Surface.MOBILE, onglet, new CleDeModule(module), Set.of(roles));
    }

    public boolean estOuvertA(Set<Role> rolesDeLaPersonne) {
        return rolesDeLaPersonne.stream().anyMatch(roles::contains);
    }
}
