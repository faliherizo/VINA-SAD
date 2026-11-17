package ca.vinaitsolution.telesoin.domain.partage;

import java.util.EnumSet;
import java.util.Set;

/**
 * Contexte d'autorisation de l'utilisateur courant : établissement, équipes et rôles.
 *
 * <p>Décision d'architecture AD-05, première barrière de cloisonnement. Ce contexte est exigé
 * <em>en paramètre</em> de tout cas d'utilisation touchant des données d'usager : la signature de
 * méthode rend l'oubli inexprimable, plutôt que de compter sur la vigilance en revue de code. Les
 * deux autres barrières sont la sécurité au niveau des lignes en base et les tests d'architecture.
 *
 * <p>Le principe est le refus par défaut : l'absence de rôle n'accorde aucun accès.
 *
 * <p><strong>Permissions</strong> (DYN-04, ADR-0007). Une identité authentifiée porte les
 * permissions de ses rôles d'établissement, résolues à chaque requête. Un contexte construit sans
 * elles — essais, traitements système — a des permissions <em>non résolues</em> : une vérification
 * par permission retombe alors sur les rôles de départ qu'elle cite, ce qui garde le comportement
 * constant pendant la migration des rôles codés vers les permissions.
 *
 * @param permissions permissions résolues, ou {@code null} si elles ne l'ont pas été
 */
public record ContexteAutorisation(
        String identifiantUtilisateur,
        IdentifiantEtablissement etablissement,
        Set<IdentifiantEquipe> equipes,
        Set<Role> roles,
        Set<String> permissions) {

    public ContexteAutorisation {
        if (identifiantUtilisateur == null || identifiantUtilisateur.isBlank()) {
            throw new RegleMetierViolee("L'identifiant de l'utilisateur est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Le contexte d'autorisation doit porter un établissement.");
        }
        equipes = equipes == null ? Set.of() : Set.copyOf(equipes);
        roles = roles == null || roles.isEmpty() ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
        permissions = permissions == null ? null : Set.copyOf(permissions);
    }

    /** Contexte aux permissions non résolues : elles se déduisent des rôles de départ cités. */
    public ContexteAutorisation(String identifiantUtilisateur, IdentifiantEtablissement etablissement,
                                Set<IdentifiantEquipe> equipes, Set<Role> roles) {
        this(identifiantUtilisateur, etablissement, equipes, roles, null);
    }

    /** Le même contexte, avec les permissions résolues de ses rôles d'établissement. */
    public ContexteAutorisation avecPermissions(Set<String> resolues) {
        return new ContexteAutorisation(identifiantUtilisateur, etablissement, equipes, roles,
                resolues == null ? Set.of() : resolues);
    }

    public boolean permissionsResolues() {
        return permissions != null;
    }

    /**
     * Décision par permission (ADR-0007).
     *
     * @param rolesDeDepart rôles codés dont le modèle de rôle contient cette permission; ils ne
     *                      décident que si les permissions n'ont pas été résolues. Un test
     *                      d'architecture vérifie qu'ils correspondent exactement aux modèles.
     */
    public boolean possedePermission(String permission, Role... rolesDeDepart) {
        return permissionsResolues() ? permissions.contains(permission) : possedeUnDes(rolesDeDepart);
    }

    /** Vérifie la permission, ou refuse l'accès. */
    public void exigerPermission(String permission, Role... rolesDeDepart) {
        if (!possedePermission(permission, rolesDeDepart)) {
            throw new AccesRefuse("Permission requise absente : " + permission);
        }
    }

    /**
     * Contexte des traitements automatisés — ingestion des mesures, ordonnanceur des échéances.
     *
     * <p>Il ne porte <strong>aucun rôle</strong> : un traitement système ne peut donc emprunter
     * aucun chemin réservé à un intervenant. Il porte en revanche un établissement, de sorte que même
     * l'ingestion demeure cloisonnée — un appareil de l'Abitibi-Témiscamingue ne peut pas lire
     * l'historique d'un usager de la Capitale-Nationale.
     */
    public static ContexteAutorisation systeme(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("systeme", etablissement, Set.of(), Set.of());
    }

    public boolean possede(Role role) {
        return roles.contains(role);
    }

    public boolean possedeUnDes(Role... rolesAttendus) {
        for (Role role : rolesAttendus) {
            if (roles.contains(role)) {
                return true;
            }
        }
        return false;
    }

    /** Vérifie la présence d'au moins un rôle, ou refuse l'accès. */
    public void exigerUnDes(Role... rolesAttendus) {
        if (!possedeUnDes(rolesAttendus)) {
            throw new AccesRefuse("Rôle requis absent du contexte d'autorisation : "
                    + String.join(", ", java.util.Arrays.stream(rolesAttendus).map(Enum::name).toList()));
        }
    }

    /**
     * Vérifie que la donnée visée appartient à l'établissement du contexte. Toute lecture ou
     * écriture d'un objet portant un établissement passe par ici.
     */
    public void exigerMemeEtablissement(IdentifiantEtablissement etablissementDeLaDonnee) {
        if (!etablissement.equals(etablissementDeLaDonnee)) {
            throw new AccesRefuse("La donnée appartient à un autre établissement que celui du contexte courant.");
        }
    }

    public boolean estMembreDe(IdentifiantEquipe equipe) {
        return equipes.contains(equipe);
    }
}
