package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une page d'un relevé des horaires (critère 17.6; ADR-0230) : quelques milliers de rendez-vous se lisent par pages
 * bornées, dans un ordre total, sans qu'une page n'en répète ni n'en saute aucun.
 *
 * @param numero le rang de la page, à partir de 0
 * @param taille le nombre de rendez-vous par page
 */
public record PageDeReleve(int numero, int taille) {

    public static final int TAILLE_MAXIMALE = 5000;

    public PageDeReleve {
        if (numero < 0) {
            throw new RegleMetierViolee("refus.domaine.planification.page-releve-positive",
                    "Les pages du relevé se comptent à partir de 0.");
        }
        if (taille < 1 || taille > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.planification.taille-page-releve",
                    "Une page du relevé tient de 1 à {{taille}} rendez-vous.",
                    ParametreDeRefus.texte("taille", String.valueOf(TAILLE_MAXIMALE)));
        }
    }

    /** Le rang du premier rendez-vous de la page dans le relevé entier. */
    public long premier() {
        return (long) numero * taille;
    }

    /** Le nombre de pages qu'il faut pour lire ce total : au moins une, même vide. */
    public long pagesPour(long total) {
        return Math.max(1, (total + taille - 1) / taille);
    }
}
