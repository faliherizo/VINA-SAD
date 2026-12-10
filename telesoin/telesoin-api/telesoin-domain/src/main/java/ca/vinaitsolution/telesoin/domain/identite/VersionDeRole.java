package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.Collections;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Une version publiée d'un rôle d'établissement (FONC-T05) : ce que le rôle accordait, sur quelle
 * portée et sous quel nom, à partir de sa signature.
 *
 * <p>Immuable et en ajout seul : un rôle modifié en produit une nouvelle, numérotée à la suite. On
 * peut donc répondre, des mois plus tard, à « que permettait ce rôle le jour de cet accès? ».
 *
 * @param numero 1 pour la première version d'un rôle, puis croissant sans trou
 */
public record VersionDeRole(IdentifiantRole role, int numero, String code, String libelle,
                            SortedSet<String> permissions, boolean actif, PorteeDuRole portee,
                            SignatureDeVersion signature) {

    public VersionDeRole {
        if (role == null || signature == null || portee == null) {
            throw new RoleInvalide("refus.domaine.identite.version-role-porte-role-portee-signature",
                    "Une version de rôle porte son rôle, sa portée et sa signature.");
        }
        if (numero < 1) {
            throw new RoleInvalide("refus.domaine.identite.versions-role-numerotent-partir",
                    "Les versions d'un rôle se numérotent à partir de 1.");
        }
        RoleDEtablissement.exigerCode(code);
        if (libelle == null || libelle.isBlank()) {
            throw new RoleInvalide("refus.domaine.identite.version-role-porte-libelle",
                    "Une version de rôle porte un libellé.");
        }
        permissions = Collections.unmodifiableSortedSet(new TreeSet<>(permissions == null ? Set.of() : permissions));
    }

    /** La première version d'un rôle si {@code precedente} est absente, sinon celle qui la suit. */
    public static VersionDeRole publier(RoleDEtablissement role, VersionDeRole precedente,
                                        SignatureDeVersion signature) {
        int numero = precedente == null ? 1 : precedente.numero() + 1;
        return new VersionDeRole(role.id(), numero, role.code(), role.libelle(), role.permissions(), role.actif(),
                role.portee(), signature);
    }

    /** Vrai si cette version décrit exactement le rôle tel qu'il est : rien à publier. */
    public boolean decrit(RoleDEtablissement courant) {
        return role.equals(courant.id()) && code.equals(courant.code()) && libelle.equals(courant.libelle())
                && permissions.equals(courant.permissions()) && actif == courant.actif()
                && portee == courant.portee();
    }
}
