package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.Set;
import java.util.UUID;

/**
 * Critère 18.8 du Devis (ADR-0082) — deux permissions qu'une même personne ne peut détenir ensemble :
 * la séparation des tâches que l'établissement déclare, jamais une règle codée.
 *
 * <p>La paire n'a pas de sens : « A et B » est la même règle que « B et A ». Elle est donc rangée dans
 * l'ordre alphabétique, ce qui donne une seule écriture à comparer et à garder unique en base.
 *
 * @param premiere    la plus petite des deux permissions, dans l'ordre alphabétique
 * @param seconde     l'autre permission
 * @param motif       pourquoi l'établissement les sépare; il est cité dans chaque refus
 * @param declaration qui a déclaré la règle, et quand
 */
public record IncompatibiliteDePermissions(UUID identifiant, IdentifiantEtablissement etablissement, String premiere,
                                           String seconde, String motif, SignatureDeVersion declaration) {

    static final int MOTIF_MAXIMAL = 500;

    public IncompatibiliteDePermissions {
        if (identifiant == null || etablissement == null || declaration == null) {
            throw new RoleInvalide("refus.domaine.identite.incompatibilite-porte-identifiant-etablissement-signature",
                    "Une incompatibilité porte son identifiant, son établissement et sa signature.");
        }
        if (premiere == null || premiere.isBlank() || seconde == null || seconde.isBlank()) {
            throw new RoleInvalide("refus.domaine.identite.incompatibilite-reunit-deux-permissions",
                    "Une incompatibilité réunit deux permissions.");
        }
        if (premiere.equals(seconde)) {
            throw new RoleInvalide("refus.domaine.identite.permission-incompatible-choisissez-deux-differentes",
                    "Une permission n'est pas incompatible avec elle-même : choisissez-en deux différentes.");
        }
        if (motif == null || motif.isBlank() || motif.strip().length() > MOTIF_MAXIMAL) {
            throw new RoleInvalide("refus.domaine.identite.incompatibilite-porte-motif-caracteres",
                    "Une incompatibilité porte un motif de 1 à {{motifMaximal}} caractères.",
                    ParametreDeRefus.nombre("motifMaximal", MOTIF_MAXIMAL));
        }
        if (premiere.compareTo(seconde) > 0) {
            String echange = premiere;
            premiere = seconde;
            seconde = echange;
        }
        motif = motif.strip();
    }

    /**
     * Une règle nouvelle, sur deux permissions que l'établissement peut effectivement composer : une paire
     * qui nommerait une permission inconnue ne protégerait rien.
     */
    public static IncompatibiliteDePermissions declarer(UUID identifiant, IdentifiantEtablissement etablissement,
                                                        Paire paire, SignatureDeVersion declaration,
                                                        CatalogueDesPermissions catalogue) {
        catalogue.exigerComposables(Set.of(paire.une(), paire.autre()));
        return new IncompatibiliteDePermissions(identifiant, etablissement, paire.une(), paire.autre(), paire.motif(),
                declaration);
    }

    /** Les deux permissions demandées, dans l'ordre où on les a choisies, et le motif. */
    public record Paire(String une, String autre, String motif) {
    }

    /** Vrai si l'ensemble contient les deux permissions de la règle. */
    public boolean estReuniePar(Set<String> permissions) {
        return permissions.contains(premiere) && permissions.contains(seconde);
    }

    /** Vrai si l'autre règle sépare la même paire, quels que soient son motif et sa signature. */
    boolean memePaireQue(IncompatibiliteDePermissions autre) {
        return premiere.equals(autre.premiere) && seconde.equals(autre.seconde);
    }

    /** Vrai si la permission est l'une des deux. */
    public boolean concerne(String permission) {
        return premiere.equals(permission) || seconde.equals(permission);
    }

    /** L'autre permission de la paire, pour une permission qu'elle concerne. */
    public String autreQue(String permission) {
        return premiere.equals(permission) ? seconde : premiere;
    }
}
