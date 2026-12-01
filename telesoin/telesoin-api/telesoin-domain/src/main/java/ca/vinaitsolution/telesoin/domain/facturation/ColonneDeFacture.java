package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Où lire un champ (critère 9.1, ADR-0110) : une colonne désignée par son nom dans l'en-tête, ou par sa position à
 * partir de 1 — l'un ou l'autre, jamais les deux.
 */
public record ColonneDeFacture(String nom, Integer position) {

    public static final int NOM_MAXIMUM = 60;
    public static final int POSITION_MAXIMUM = 100;

    public ColonneDeFacture {
        nom = nom == null || nom.isBlank() ? null : TexteDeFormat.exiger(nom, NOM_MAXIMUM, "Le nom d'une colonne");
        if ((nom == null) == (position == null)) {
            throw new RegleMetierViolee("refus.domaine.facturation.colonne-designe-son-nom-sa-position-autre",
                    "Une colonne se désigne par son nom ou par sa position, l'un ou l'autre.");
        }
        if (position != null && (position < 1 || position > POSITION_MAXIMUM)) {
            throw new RegleMetierViolee("refus.domaine.facturation.position-colonne-va-1",
                    "La position d'une colonne va de 1 à {{positionMaximum}}.",
                    ParametreDeRefus.texte("positionMaximum", String.valueOf(POSITION_MAXIMUM)));
        }
    }

    public static ColonneDeFacture nommee(String nom) {
        return new ColonneDeFacture(nom, null);
    }

    public static ColonneDeFacture en(int position) {
        return new ColonneDeFacture(null, position);
    }

    boolean parNom() {
        return nom != null;
    }

    /** Un nom d'en-tête se reconnaît sans égard à la casse ni aux espaces. */
    static String normaliser(String nom) {
        return nom.strip().replace(" ", "").toLowerCase(java.util.Locale.ROOT);
    }
}
