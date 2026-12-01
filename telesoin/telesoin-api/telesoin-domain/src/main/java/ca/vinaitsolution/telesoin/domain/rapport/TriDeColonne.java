package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le tri d'un rapport sur l'une de ses colonnes déclarées (critère 11.2 du Devis, ADR-0034). Comme le
 * filtre, il porte sur les lignes calculées : le nom de colonne ne rejoint jamais la requête.
 */
public record TriDeColonne(String colonne, SensDuTri sens) {

    public TriDeColonne {
        if (colonne == null || colonne.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.rapport.tri-nomme-colonne", "Un tri nomme sa colonne.");
        }
        colonne = colonne.strip();
        sens = sens == null ? SensDuTri.CROISSANT : sens;
    }

    /** Rang de la colonne triée dans ce type de rapport; refusé si le type ne la déclare pas. */
    int rangDans(TypeRapport type) {
        for (int rang = 0; rang < type.colonnes().size(); rang++) {
            if (type.colonnes().get(rang).nom().equals(colonne)) {
                return rang;
            }
        }
        throw new RegleMetierViolee("refus.domaine.rapport.rapport-colonne-trier",
                "Le rapport « {{type}} » n'a pas de colonne « {{colonne}} » à trier.",
                ParametreDeRefus.texte("type", String.valueOf(type.code())),
                ParametreDeRefus.texte("colonne", String.valueOf(colonne)));
    }
}
