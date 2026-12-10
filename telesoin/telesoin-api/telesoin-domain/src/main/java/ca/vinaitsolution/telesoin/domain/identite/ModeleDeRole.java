package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Rôle de départ, semé dans chaque établissement (ADR-0007) : l'équivalent, en permissions, d'un
 * rôle codé. C'est ce qui rend la migration vers les permissions <em>à comportement constant</em> :
 * une personne qui avait {@code ROLE_TS_INTERVENANT} reçoit exactement les permissions du modèle
 * « Intervenant ».
 *
 * @param consommeLicence remplace {@code Role.consommeUneLicenceDIntervenant()} (§6.5)
 */
public record ModeleDeRole(String code, String libelle, Role roleDeDepart, SortedSet<String> permissions,
                           boolean consommeLicence) {

    public ModeleDeRole {
        RoleDEtablissement.exigerCode(code);
        if (libelle == null || libelle.isBlank() || roleDeDepart == null) {
            throw new RoleInvalide("refus.domaine.identite.modele-role-porte-libelle-role-depart",
                    "Un modèle de rôle porte un libellé et son rôle de départ.");
        }
        permissions = new TreeSet<>(permissions == null ? Set.of() : permissions);
    }

    public static ModeleDeRole de(Role role, String libelle, boolean consommeLicence, String... permissions) {
        return new ModeleDeRole(role.name().replace("ROLE_TS_", ""), libelle, role,
                new TreeSet<>(Set.of(permissions)), consommeLicence);
    }
}
