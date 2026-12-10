package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les rôles d'un établissement (DYN-04) : semés des modèles, complétés de rôles personnalisés.
 *
 * <p>Un rôle ne se supprime pas — il a pu être attribué, et le journal y renvoie —; il se désactive.
 */
public final class RolesDEtablissement {

    private final IdentifiantEtablissement etablissement;
    private final List<RoleDEtablissement> roles;

    private RolesDEtablissement(IdentifiantEtablissement etablissement, Collection<RoleDEtablissement> roles) {
        this.etablissement = etablissement;
        this.roles = roles.stream()
                .sorted(Comparator.comparing(RoleDEtablissement::estDeDepart).reversed()
                        .thenComparing(RoleDEtablissement::code))
                .toList();
    }

    public static RolesDEtablissement de(IdentifiantEtablissement etablissement, Collection<RoleDEtablissement> roles) {
        if (etablissement == null) {
            throw new RoleInvalide("refus.domaine.identite.roles-appartiennent-etablissement",
                    "Les rôles appartiennent à un établissement.");
        }
        return new RolesDEtablissement(etablissement, roles == null ? List.of() : roles);
    }

    /** Rôles de départ, un par modèle, pour un établissement qui n'en a encore aucun. */
    public static RolesDEtablissement semer(IdentifiantEtablissement etablissement, List<ModeleDeRole> modeles,
                                            Supplier<UUID> identifiants) {
        List<RoleDEtablissement> semes = new ArrayList<>();
        for (ModeleDeRole modele : modeles) {
            semes.add(new RoleDEtablissement(new IdentifiantRole(identifiants.get()), etablissement, modele.code(),
                    modele.libelle(), modele.permissions(), true, modele.roleDeDepart(), modele.consommeLicence()));
        }
        return de(etablissement, semes);
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public List<RoleDEtablissement> roles() {
        return roles;
    }

    public RoleDEtablissement role(IdentifiantRole id) {
        return roles.stream().filter(role -> role.id().equals(id)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.identite.aucun-role-etablissement",
                        "Aucun rôle « {{id}} » dans cet établissement.",
                        ParametreDeRefus.texte("id", String.valueOf(id.valeur()))));
    }

    public RolesDEtablissement creer(IdentifiantRole id, String code, String libelle, Set<String> permissions,
                                     CatalogueDesPermissions catalogue) {
        if (roles.stream().anyMatch(role -> role.code().equals(code))) {
            throw new RoleInvalide("refus.domaine.identite.code-role-existe",
                    "Le code de rôle « {{code}} » existe déjà.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        catalogue.exigerComposables(permissions);
        List<RoleDEtablissement> tous = new ArrayList<>(roles);
        tous.add(new RoleDEtablissement(id, etablissement, code, libelle, new TreeSet<>(permissions), true, null, true));
        return new RolesDEtablissement(etablissement, tous);
    }

    /**
     * Redéfinit un rôle. Un rôle de départ se renomme — son libellé est celui de l'établissement (critère
     * 1.2, ADR-0108) —, mais ses permissions restent celles du modèle : le rôle codé qu'il reprend décide
     * encore d'autorisations dans le code, et les changer romprait l'équivalence.
     */
    public RolesDEtablissement modifier(IdentifiantRole id, String libelle, Set<String> permissions,
                                        CatalogueDesPermissions catalogue) {
        RoleDEtablissement courant = role(id);
        if (courant.estDeDepart() && courant.permissions().equals(new TreeSet<>(permissions == null ? Set.of() : permissions))) {
            return remplacer(courant.redefinir(libelle, courant.permissions()));
        }
        exigerPersonnalise(id);
        catalogue.exigerComposables(permissions);
        return remplacer(courant.redefinir(libelle, permissions));
    }

    public RolesDEtablissement desactiver(IdentifiantRole id) {
        return remplacer(exigerPersonnalise(id).activer(false));
    }

    public RolesDEtablissement reactiver(IdentifiantRole id) {
        return remplacer(exigerPersonnalise(id).activer(true));
    }

    /**
     * Permissions d'une personne : celles des rôles de départ qui reprennent ses rôles codés, et
     * celles des rôles personnalisés qui lui sont attribués — rôles actifs seulement.
     */
    public SortedSet<String> permissionsDe(Set<Role> rolesCodes, Set<IdentifiantRole> attribues) {
        SortedSet<String> permissions = new TreeSet<>();
        for (RoleDEtablissement role : roles) {
            boolean detenu = role.depart().map(rolesCodes::contains).orElse(false) || attribues.contains(role.id());
            if (role.actif() && detenu) {
                permissions.addAll(role.permissions());
            }
        }
        return permissions;
    }

    /**
     * Critère 18.8 (ADR-0082) : toutes les permissions que réunissent les rôles d'une personne, rôles
     * désactivés compris — la séparation des tâches vaut pour ce qu'une simple réactivation rendrait.
     */
    public SortedSet<String> permissionsCumulees(Set<Role> rolesCodes, Set<IdentifiantRole> attribues) {
        SortedSet<String> permissions = new TreeSet<>();
        for (RoleDEtablissement role : roles) {
            if (role.depart().map(rolesCodes::contains).orElse(false) || attribues.contains(role.id())) {
                permissions.addAll(role.permissions());
            }
        }
        return permissions;
    }

    /** Restreint un rôle personnalisé à une portée (FONC-T01); un rôle de départ garde la sienne. */
    public RolesDEtablissement porter(IdentifiantRole id, PorteeDuRole portee) {
        if (portee == null) {
            throw new RoleInvalide("refus.domaine.identite.portee-requise",
                    "Une portée est requise.");
        }
        return remplacer(exigerPersonnalise(id).porter(portee));
    }

    /**
     * Permissions qu'une personne ne détient qu'à la portée de ses équipes : celles de ses rôles
     * actifs limités à l'équipe, qu'aucun de ses rôles à la portée de l'établissement ne lui donne
     * déjà. La portée la plus large l'emporte — un rôle restreint ne retire rien à un autre rôle.
     */
    public SortedSet<String> permissionsDEquipe(Set<Role> rolesCodes, Set<IdentifiantRole> attribues) {
        SortedSet<String> dEquipe = new TreeSet<>();
        SortedSet<String> dEtablissement = new TreeSet<>();
        for (RoleDEtablissement role : roles) {
            boolean detenu = role.depart().map(rolesCodes::contains).orElse(false) || attribues.contains(role.id());
            if (role.actif() && detenu) {
                (role.estLimiteALEquipe() ? dEquipe : dEtablissement).addAll(role.permissions());
            }
        }
        dEquipe.removeAll(dEtablissement);
        return dEquipe;
    }

    private RoleDEtablissement exigerPersonnalise(IdentifiantRole id) {
        RoleDEtablissement role = role(id);
        if (role.estDeDepart()) {
            throw new RoleInvalide("refus.domaine.identite.role-depart-renomme-mais-permissions-restent-celles",
                    "« {{libelle}} » est un rôle de départ : il se renomme, mais ses permissions restent "
                    + "celles du modèle tant que des fonctions décident encore par rôle codé. Créez un rôle "
                    + "personnalisé.",
                    ParametreDeRefus.texte("libelle", String.valueOf(role.libelle())));
        }
        return role;
    }

    private RolesDEtablissement remplacer(RoleDEtablissement modifie) {
        List<RoleDEtablissement> tous = new ArrayList<>(roles);
        tous.replaceAll(role -> role.id().equals(modifie.id()) ? modifie : role);
        return new RolesDEtablissement(etablissement, tous);
    }
}
