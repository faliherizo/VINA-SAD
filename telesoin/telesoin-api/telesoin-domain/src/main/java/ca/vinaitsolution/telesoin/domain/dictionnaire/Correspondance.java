package ca.vinaitsolution.telesoin.domain.dictionnaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Le code d'une intervention ou d'un service dans une nomenclature externe (critère 11.4 du Devis,
 * ADR-0034) — I-CLSC, nomenclature locale, ou toute autre que l'établissement ajoute au référentiel des
 * nomenclatures.
 *
 * <p>Une valeur peut avoir plusieurs correspondances, une par nomenclature à un même moment; c'est ce
 * que le seul « code externe » du référentiel ne permettait pas. Une correspondance ne se réécrit pas :
 * elle se ferme à une date, et une autre prend la suite.
 *
 * @param nomenclature valeur du référentiel des nomenclatures externes
 * @param libelle      libellé dans la nomenclature, {@code null} s'il n'est pas utile
 */
public record Correspondance(UUID identifiant, IdentifiantValeur nomenclature, String code, String libelle,
                             PeriodeDeValidite validite, String ajouteePar, Instant ajouteeA) {

    public Correspondance {
        if (identifiant == null || nomenclature == null || validite == null) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.correspondance-porte-identifiant-nomenclature-validite",
                    "Une correspondance porte son identifiant, sa nomenclature et sa validité.");
        }
        if (code == null || code.isBlank() || code.strip().length() > 60) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.code-correspondance-compte-1-60-caracteres",
                    "Le code d'une correspondance compte de 1 à 60 caractères.");
        }
        code = code.strip();
        libelle = libelle == null || libelle.isBlank() ? null : libelle.strip();
        if (libelle != null && libelle.length() > 200) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.libelle-correspondance-depasse-200-caracteres",
                    "Le libellé d'une correspondance ne dépasse pas 200 caractères.");
        }
        if (ajouteePar == null || ajouteePar.isBlank() || ajouteeA == null) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.correspondance-dit-qui-ajoutee-quand",
                    "Une correspondance dit qui l'a ajoutée, et quand.");
        }
    }

    /** La même correspondance, close ce jour-là. */
    Correspondance fermerLe(LocalDate jour) {
        return new Correspondance(identifiant, nomenclature, code, libelle, validite.fermerLe(jour), ajouteePar,
                ajouteeA);
    }
}
