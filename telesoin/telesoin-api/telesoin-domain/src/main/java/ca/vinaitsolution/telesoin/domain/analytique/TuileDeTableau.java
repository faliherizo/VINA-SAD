package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une tuile d'un tableau de bord (critère 11.3, ADR-0139) : un titre, et le graphique qu'elle rafraîchit.
 *
 * <p>Le titre est aussi le nom accessible du graphique et la légende de son tableau de données : il est exigé.
 */
public record TuileDeTableau(String titre, DefinitionDeGraphique graphique) {

    private static final int TITRE_AU_PLUS = 120;

    public TuileDeTableau {
        if (titre == null || titre.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.tuile-sans-titre",
                    "Chaque tuile porte un titre : il nomme aussi son graphique pour les lecteurs d'écran.");
        }
        titre = titre.strip();
        if (titre.length() > TITRE_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.titre-de-tuile-trop-long",
                    "Le titre d'une tuile ne dépasse pas 120 caractères.");
        }
        if (graphique == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.tuile-sans-graphique",
                    "Chaque tuile porte son graphique.");
        }
    }
}
