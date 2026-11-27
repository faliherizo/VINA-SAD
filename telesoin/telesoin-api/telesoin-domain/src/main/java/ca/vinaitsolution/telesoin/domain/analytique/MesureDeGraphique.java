package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * La mesure d'un graphique, telle que saisie (critère 11.3, ADR-0139) : le compte des lignes, ou un agrégat d'une
 * colonne nommée. La colonne n'est vérifiée contre le catalogue qu'à la lecture ({@link CatalogueAnalytique}).
 *
 * @param colonne la colonne mesurée; absente pour le compte
 */
public record MesureDeGraphique(AgregatDeMesure agregat, String colonne) {

    public MesureDeGraphique {
        if (agregat == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-sans-mesure",
                    "Choisissez ce que le graphique mesure.");
        }
        colonne = colonne == null || colonne.isBlank() ? null : colonne.strip();
        if (agregat.porteSurUneColonne() && colonne == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.mesure-sans-colonne",
                    "Cette mesure porte sur une colonne numérique : choisissez-la.");
        }
        if (!agregat.porteSurUneColonne() && colonne != null) {
            throw new RegleMetierViolee("refus.domaine.analytique.compte-sur-une-colonne",
                    "Le compte des lignes ne porte sur aucune colonne : retirez-la.");
        }
    }

    public static MesureDeGraphique compte() {
        return new MesureDeGraphique(AgregatDeMesure.COMPTE, null);
    }

    public Optional<String> colonneMesuree() {
        return Optional.ofNullable(colonne);
    }
}
