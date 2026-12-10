package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.util.Collections;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Permissions qu'un rôle d'établissement peut contenir : celles que déclarent les modules, moins
 * celles de l'exploitation de la plateforme (ADR-0007) — aucun rôle d'établissement ne peut
 * inscrire un établissement, activer un module, publier une note de version (ADR-0038) ni traiter les demandes de
 * soutien de la plateforme (ADR-0105).
 */
public final class CatalogueDesPermissions {

    private static final Set<String> RESERVEES_A_L_EXPLOITATION =
            Set.of("plateforme.etablissements.gerer", "plateforme.modules.gerer", "plateforme.notes-de-version.rediger",
                    // ADR-0105 : traiter les demandes de soutien de tous les établissements.
                    "plateforme.billetterie.traiter");

    private final SortedSet<String> composables;

    private CatalogueDesPermissions(SortedSet<String> composables) {
        this.composables = composables;
    }

    public static CatalogueDesPermissions depuis(CatalogueDesModules modules) {
        SortedSet<String> toutes = new TreeSet<>();
        for (DescripteurDeModule module : modules.modules()) {
            toutes.addAll(module.permissions());
        }
        toutes.removeAll(RESERVEES_A_L_EXPLOITATION);
        return new CatalogueDesPermissions(toutes);
    }

    public SortedSet<String> composables() {
        return Collections.unmodifiableSortedSet(composables);
    }

    void exigerComposables(Set<String> permissions) {
        for (String permission : permissions) {
            if (!composables.contains(permission)) {
                throw new RoleInvalide("refus.domaine.identite.permission-existe-attribuable-role-etablissement",
                        "La permission « {{permission}} » n'existe pas ou n'est pas attribuable à un rôle "
                        + "d'établissement.",
                        ParametreDeRefus.texte("permission", String.valueOf(permission)));
            }
        }
    }
}
