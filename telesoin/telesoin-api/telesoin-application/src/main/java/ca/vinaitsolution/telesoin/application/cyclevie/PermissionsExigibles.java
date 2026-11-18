package ca.vinaitsolution.telesoin.application.cyclevie;

import java.util.SortedSet;

/**
 * Port des permissions qu'une transition de cycle de vie peut exiger : celles qu'un rôle
 * d'établissement peut porter (DYN-08, DYN-09).
 *
 * <p>Un port plutôt que le catalogue des permissions lui-même : celui-ci appartient au module
 * identité, dont la plateforme ne dépend pas. L'assemblage le branche sur ce catalogue.
 */
@FunctionalInterface
public interface PermissionsExigibles {

    SortedSet<String> lister();
}
