package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.Locale;

/**
 * Un filtre posé sur une colonne déclarée d'un rapport (critère 11.2 du Devis, ADR-0034).
 *
 * <p>Il s'applique aux lignes déjà calculées, jamais à la requête : la colonne n'est donc jamais un nom
 * transmis à la base, et la valeur jamais un fragment de SQL. La colonne doit être l'une de celles que le
 * type déclare ({@link #pour(TypeRapport)}) — une liste blanche par construction.
 *
 * @param valeur texte recherché ou nombre comparé, sans espaces superflus
 */
public record FiltreDeColonne(String colonne, OperateurDeFiltre operateur, String valeur) {

    private static final int LONGUEUR_MAXIMALE = 200;

    public FiltreDeColonne {
        if (colonne == null || colonne.isBlank() || operateur == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.filtre-nomme-colonne-comparaison",
                    "Un filtre nomme sa colonne et sa comparaison.");
        }
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.rapport.filtre-attend-valeur",
                    "Le filtre sur « {{colonne}} » attend une valeur.",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)));
        }
        valeur = valeur.strip();
        if (valeur.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.rapport.valeur-filtre-depasse-200-caracteres",
                    "La valeur d'un filtre ne dépasse pas 200 caractères.");
        }
        colonne = colonne.strip();
    }

    /** Ce filtre, vérifié contre les colonnes déclarées de ce type de rapport. */
    FiltreDeColonne pour(TypeRapport type) {
        TypeRapport.ColonneRapport declaree = type.colonnes().get(rangDans(type));
        boolean numerique = estNumerique(declaree);
        if (operateur.estNumerique() && !numerique) {
            throw new RegleMetierViolee("refus.domaine.rapport.colonne-numerique-seuls-contient-egal-appliquent",
                    "La colonne « {{colonne}} » n'est pas numérique : seuls « contient » et « égal » s'y appliquent.",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)));
        }
        if (numerique) {
            nombre(valeur, colonne);
        }
        return this;
    }

    int rangDans(TypeRapport type) {
        for (int rang = 0; rang < type.colonnes().size(); rang++) {
            if (type.colonnes().get(rang).nom().equals(colonne)) {
                return rang;
            }
        }
        throw new RegleMetierViolee("refus.domaine.rapport.rapport-colonne",
                "Le rapport « {{type}} » n'a pas de colonne « {{colonne}} ».",
                ParametreDeRefus.texte("type", String.valueOf(type.code())),
                ParametreDeRefus.texte("colonne", String.valueOf(colonne)));
    }

    /**
     * Vrai si cette cellule satisfait le filtre. Sur une colonne numérique, « contient » et « égal »
     * comparent des nombres — « 4 » égale « 4.0 » —, et une cellule vide n'est retenue par aucun filtre.
     */
    boolean retient(String cellule, boolean colonneNumerique) {
        String lue = cellule == null ? "" : cellule;
        if (colonneNumerique) {
            BigDecimal nombre = nombreOuNull(lue);
            if (nombre == null) {
                return false;
            }
            int comparaison = nombre.compareTo(nombre(valeur, colonne));
            return switch (operateur) {
                case AU_MOINS -> comparaison >= 0;
                case AU_PLUS -> comparaison <= 0;
                case CONTIENT, EGAL -> comparaison == 0;
            };
        }
        String sansCasse = lue.toLowerCase(Locale.CANADA_FRENCH);
        String cherche = valeur.toLowerCase(Locale.CANADA_FRENCH);
        return operateur == OperateurDeFiltre.CONTIENT ? sansCasse.contains(cherche) : sansCasse.equals(cherche);
    }

    static boolean estNumerique(TypeRapport.ColonneRapport colonne) {
        return "entier".equals(colonne.type()) || "décimal".equals(colonne.type());
    }

    static BigDecimal nombreOuNull(String texte) {
        try {
            return new BigDecimal(texte.strip());
        } catch (NumberFormatException pasUnNombre) {
            return null;
        }
    }

    private static BigDecimal nombre(String texte, String colonne) {
        BigDecimal nombre = nombreOuNull(texte);
        if (nombre == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.colonne-numerique-nombre",
                    "La colonne « {{colonne}} » est numérique : « {{texte}} » n'est pas un nombre.",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)),
                    ParametreDeRefus.texte("texte", String.valueOf(texte)));
        }
        return nombre;
    }
}
