package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Une version datée de la règle de signature d'un type de document dans un établissement (critère 4.8
 * du Devis, ADR-0041) — une case de la matrice des signatures de l'établissement, pour une déclinaison du type
 * (type de plan) ou pour tout le type (addenda 1 Q18 et Q25, ADR-0173). Une version ne se modifie jamais :
 * changer la règle, c'est en publier une autre, qui s'applique à compter de sa date.
 *
 * @param declinaison la déclinaison du type à laquelle la règle s'applique, {@link Declinaison#GENERALE} pour tout
 *                    le type
 * @param version     rang de la version pour ce type et cette déclinaison, à partir de 1
 * @param enVigueurLe premier jour, au calendrier de l'établissement, où elle s'applique
 */
public record RegleDeSignature(UUID identifiant, IdentifiantEtablissement etablissement, TypeDeDocument type,
                               Declinaison declinaison, int version, LocalDate enVigueurLe, ExigencesDeSignature exigences,
                               Publication publication) {

    static final int LONGUEUR_DU_MOTIF = 500;

    /** Qui a publié la version, quand, et pourquoi. */
    public record Publication(String par, Instant le, String motif) {

        public Publication {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.signature.regle-publiee-porte-auteur-instant",
                        "Une règle publiée porte son auteur et son instant.");
            }
            if (motif == null || motif.isBlank() || motif.length() > LONGUEUR_DU_MOTIF) {
                throw new RegleMetierViolee("refus.domaine.signature.dites-pourquoi-regle-change-plus-caracteres",
                        "Dites pourquoi la règle change (au plus {{longueurDuMotif}} caractères).",
                        ParametreDeRefus.texte("longueurDuMotif", String.valueOf(LONGUEUR_DU_MOTIF)));
            }
            motif = motif.strip();
        }
    }

    /** Une version pour tout le type de document. */
    public RegleDeSignature(UUID identifiant, IdentifiantEtablissement etablissement, TypeDeDocument type, int version,
                            LocalDate enVigueurLe, ExigencesDeSignature exigences, Publication publication) {
        this(identifiant, etablissement, type, Declinaison.GENERALE, version, enVigueurLe, exigences, publication);
    }

    public RegleDeSignature {
        Objects.requireNonNull(identifiant, "identifiant");
        declinaison = Objects.requireNonNullElse(declinaison, Declinaison.GENERALE);
        Objects.requireNonNull(etablissement, "établissement");
        Objects.requireNonNull(type, "type de document");
        Objects.requireNonNull(exigences, "exigences");
        Objects.requireNonNull(publication, "publication");
        if (version < 1 || enVigueurLe == null) {
            throw new RegleMetierViolee("refus.domaine.signature.regle-porte-rang-partir-1-date-entree",
                    "Une règle porte un rang à partir de 1 et sa date d'entrée en vigueur.");
        }
    }
}
