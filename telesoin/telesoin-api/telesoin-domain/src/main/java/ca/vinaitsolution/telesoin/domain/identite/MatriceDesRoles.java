package ca.vinaitsolution.telesoin.domain.identite;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Critère 18.8 du Devis (ADR-0082) — la matrice des rôles d'un établissement : une ligne par permission,
 * une colonne par rôle, et pour chaque permission celles que la séparation des tâches lui oppose.
 *
 * <p>Les lignes couvrent toutes les permissions composables, même celles qu'aucun rôle n'accorde — c'est
 * précisément ce qu'un examen du moindre privilège doit voir —, et celles que des rôles de départ portent
 * hors du catalogue. Les rôles désactivés restent en colonne, signalés : ils peuvent être réactivés.
 */
public final class MatriceDesRoles {

    static final String MODULE = "Module";
    static final String PERMISSION = "Permission";
    static final String INCOMPATIBLE_AVEC = "Incompatible avec";
    static final String ACCORDEE = "X";

    private final List<RoleDEtablissement> roles;
    private final SortedSet<String> permissions;
    private final SeparationDesTaches separation;

    private MatriceDesRoles(List<RoleDEtablissement> roles, SortedSet<String> permissions,
                            SeparationDesTaches separation) {
        this.roles = roles;
        this.permissions = permissions;
        this.separation = separation;
    }

    public static MatriceDesRoles de(RolesDEtablissement roles, Set<String> composables,
                                     SeparationDesTaches separation) {
        SortedSet<String> permissions = new TreeSet<>(composables);
        roles.roles().forEach(role -> permissions.addAll(role.permissions()));
        return new MatriceDesRoles(roles.roles(), permissions, separation);
    }

    /** L'en-tête : module, permission, un intitulé par rôle, puis les incompatibilités. */
    public List<String> entete() {
        List<String> entete = new ArrayList<>(List.of(MODULE, PERMISSION));
        roles.forEach(role -> entete.add(intitule(role)));
        entete.add(INCOMPATIBLE_AVEC);
        return List.copyOf(entete);
    }

    /** Une ligne par permission, dans l'ordre alphabétique; « X » dans la colonne d'un rôle qui l'accorde. */
    public List<List<String>> lignes() {
        List<List<String>> lignes = new ArrayList<>();
        for (String permission : permissions) {
            List<String> ligne = new ArrayList<>(List.of(module(permission), permission));
            roles.forEach(role -> ligne.add(role.permissions().contains(permission) ? ACCORDEE : ""));
            ligne.add(String.join(" ; ", separation.incompatiblesAvec(permission)));
            lignes.add(List.copyOf(ligne));
        }
        return List.copyOf(lignes);
    }

    private static String intitule(RoleDEtablissement role) {
        String sorte = role.estDeDepart() ? "de départ" : "personnalisé";
        String etat = role.actif() ? "" : ", désactivé";
        return "%s — %s (%s%s)".formatted(role.code(), role.libelle(), sorte, etat);
    }

    /** Le préfixe d'une permission nomme son module (ADR-0007). */
    private static String module(String permission) {
        int point = permission.indexOf('.');
        return point < 0 ? permission : permission.substring(0, point);
    }
}
