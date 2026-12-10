package ca.vinaitsolution.telesoin.domain.dictionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
 * <p>Saisie par erreur, elle se <em>retire</em> tant que son premier jour n'est pas passé (US-608, ADR-0211) :
 * elle ne vaut alors aucun jour et ne chevauche plus rien, mais reste lisible, avec qui l'a retirée et quand.
 *
 * @param nomenclature valeur du référentiel des nomenclatures externes
 * @param libelle      libellé dans la nomenclature, {@code null} s'il n'est pas utile
 * @param retrait      qui l'a retirée et quand, {@code null} si elle ne l'est pas
 */
public record Correspondance(UUID identifiant, IdentifiantValeur nomenclature, String code, String libelle,
                             PeriodeDeValidite validite, String ajouteePar, Instant ajouteeA, Retrait retrait) {

    /** Le retrait d'une correspondance saisie par erreur : son auteur et son instant. */
    public record Retrait(String par, Instant a) {

        public Retrait {
            if (par == null || par.isBlank() || a == null) {
                throw new RegleMetierViolee("refus.domaine.dictionnaire.retrait-dit-qui-quand",
                        "Un retrait dit qui a retiré la correspondance, et quand.");
            }
        }
    }

    /** Une correspondance qui n'est pas retirée. */
    public Correspondance(UUID identifiant, IdentifiantValeur nomenclature, String code, String libelle,
                          PeriodeDeValidite validite, String ajouteePar, Instant ajouteeA) {
        this(identifiant, nomenclature, code, libelle, validite, ajouteePar, ajouteeA, null);
    }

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

    public boolean estRetiree() {
        return retrait != null;
    }

    /** Vrai si elle vaut ce jour-là : une correspondance retirée ne vaut aucun jour. */
    public boolean couvre(LocalDate jour) {
        return !estRetiree() && validite.couvre(jour);
    }

    /** Vrai si les deux donnent un code à la même nomenclature un même jour; une retirée ne chevauche rien. */
    boolean chevauche(Correspondance autre) {
        return !estRetiree() && !autre.estRetiree() && nomenclature.equals(autre.nomenclature)
                && validite.chevauche(autre.validite);
    }

    /** La même correspondance, close ce jour-là. */
    Correspondance fermerLe(LocalDate jour) {
        exigerNonRetiree();
        return new Correspondance(identifiant, nomenclature, code, libelle, validite.fermerLe(jour), ajouteePar,
                ajouteeA, null);
    }

    /**
     * La même correspondance, retirée. Seule une correspondance dont le premier jour n'est pas passé se retire :
     * celle qui a déjà valu un jour antérieur a pu être transmise sous ce code, et se ferme.
     */
    Correspondance retirer(LocalDate aujourdHui, Retrait leRetrait) {
        exigerNonRetiree();
        if (validite.du().isBefore(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.correspondance-a-deja-valu-fermez-la",
                    "Le code « {{code}} » vaut depuis le {{du}} : fermez-le plutôt, il a pu être transmis.",
                    ParametreDeRefus.texte("code", code), ParametreDeRefus.texte("du", String.valueOf(validite.du())));
        }
        return new Correspondance(identifiant, nomenclature, code, libelle, validite, ajouteePar, ajouteeA,
                leRetrait);
    }

    private void exigerNonRetiree() {
        if (estRetiree()) {
            throw new RegleMetierViolee("refus.domaine.dictionnaire.correspondance-deja-retiree",
                    "Le code « {{code}} » est déjà retiré.", ParametreDeRefus.texte("code", code));
        }
    }
}
