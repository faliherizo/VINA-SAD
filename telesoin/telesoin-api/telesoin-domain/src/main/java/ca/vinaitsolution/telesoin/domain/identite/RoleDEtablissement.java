package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Un rôle d'un établissement : un nom et un ensemble de permissions (DYN-04).
 *
 * <p>Deux sortes. Un rôle <strong>de départ</strong> reprend un rôle codé ({@code roleDeDepart});
 * ses permissions sont celles du modèle et ne se modifient pas — les changer romprait l'équivalence
 * avec le rôle codé. Un rôle <strong>personnalisé</strong> se compose librement des permissions
 * offertes, et peut être restreint à une portée (FONC-T01).
 *
 * @param roleDeDepart rôle codé repris, ou {@code null} pour un rôle personnalisé
 * @param portee       sur quoi s'exercent ses permissions; l'établissement entier par défaut
 */
public record RoleDEtablissement(IdentifiantRole id, IdentifiantEtablissement etablissement, String code,
                                 String libelle, SortedSet<String> permissions, boolean actif,
                                 Role roleDeDepart, boolean consommeLicence, PorteeDuRole portee) {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{1,39}");

    public RoleDEtablissement {
        if (id == null || etablissement == null) {
            throw new RoleInvalide("refus.domaine.identite.role-porte-identifiant-etablissement",
                    "Un rôle porte son identifiant et son établissement.");
        }
        exigerCode(code);
        if (libelle == null || libelle.isBlank()) {
            throw new RoleInvalide("refus.domaine.identite.role-porte-libelle",
                    "Un rôle porte un libellé.");
        }
        libelle = libelle.strip();
        permissions = Collections.unmodifiableSortedSet(new TreeSet<>(permissions == null ? Set.of() : permissions));
        portee = portee == null ? PorteeDuRole.ETABLISSEMENT : portee;
    }

    /** Un rôle à la portée de l'établissement entier. */
    public RoleDEtablissement(IdentifiantRole id, IdentifiantEtablissement etablissement, String code,
                              String libelle, SortedSet<String> permissions, boolean actif,
                              Role roleDeDepart, boolean consommeLicence) {
        this(id, etablissement, code, libelle, permissions, actif, roleDeDepart, consommeLicence,
                PorteeDuRole.ETABLISSEMENT);
    }

    static void exigerCode(String code) {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RoleInvalide("refus.domaine.identite.code-role-invalide-majuscules-chiffres-soulignement-40",
                    "Code de rôle invalide : « {{code}} » — majuscules, chiffres ou soulignement, 2 à 40 "
                    + "caractères.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    public boolean estDeDepart() {
        return roleDeDepart != null;
    }

    public Optional<Role> depart() {
        return Optional.ofNullable(roleDeDepart);
    }

    public boolean estLimiteALEquipe() {
        return portee == PorteeDuRole.EQUIPE;
    }

    RoleDEtablissement redefinir(String nouveauLibelle, Set<String> nouvellesPermissions) {
        return new RoleDEtablissement(id, etablissement, code, nouveauLibelle, new TreeSet<>(nouvellesPermissions),
                actif, roleDeDepart, consommeLicence, portee);
    }

    RoleDEtablissement activer(boolean etat) {
        return new RoleDEtablissement(id, etablissement, code, libelle, permissions, etat, roleDeDepart,
                consommeLicence, portee);
    }

    RoleDEtablissement porter(PorteeDuRole nouvellePortee) {
        return new RoleDEtablissement(id, etablissement, code, libelle, permissions, actif, roleDeDepart,
                consommeLicence, nouvellePortee);
    }
}
