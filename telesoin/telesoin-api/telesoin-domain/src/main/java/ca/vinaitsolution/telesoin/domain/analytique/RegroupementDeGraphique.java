package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La colonne par laquelle un graphique regroupe ses valeurs, et sa granularité (critère 11.3, ADR-0139). Sans
 * granularité, le regroupement se fait par valeur.
 */
public record RegroupementDeGraphique(String colonne, GranulariteDeRegroupement granularite) {

    public RegroupementDeGraphique {
        if (colonne == null || colonne.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.regroupement-sans-colonne",
                    "Un regroupement nomme sa colonne.");
        }
        colonne = colonne.strip();
        granularite = granularite == null ? GranulariteDeRegroupement.VALEUR : granularite;
    }

    public static RegroupementDeGraphique parValeur(String colonne) {
        return new RegroupementDeGraphique(colonne, GranulariteDeRegroupement.VALEUR);
    }
}
