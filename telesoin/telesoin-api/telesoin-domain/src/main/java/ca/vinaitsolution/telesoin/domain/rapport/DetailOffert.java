package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * L'accès au détail d'un indicateur (critère 11.2 du Devis, ADR-0034 et ADR-0220) : quelles colonnes du rapport
 * désignent une ligne agrégée, ce que montre la liste des éléments qu'elle compte, et sous quel droit elle se lit.
 *
 * <p>Chaque rapport déclare le sien ({@link DetailsDesRapports}) et sa source l'inscrit au {@link CatalogueDesDetails}
 * : un rapport de plus offre son détail par une inscription, sans qu'aucun aiguillage existant ne change.
 *
 * @param dimensions colonnes du rapport dont les valeurs désignent la ligne forée, dans leur ordre
 * @param elements   colonnes, nature et écran des éléments
 * @param droit      le droit de lire les données détaillées, et si sa portée d'équipe s'applique
 */
public record DetailOffert(TypeRapport type, List<String> dimensions, ElementsDuDetail elements,
                           DroitDesDonnees droit) {

    /** Au-delà, la liste se lit mal et la période doit être resserrée. */
    public static final int LIGNES_AU_PLUS = 500;
    private static final int VALEUR_AU_PLUS = 200;

    public DetailOffert {
        if (type == null || elements == null || droit == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.detail-offert-incomplet",
                    "Un détail offert nomme son rapport, ses éléments et le droit de ses données.");
        }
        dimensions = List.copyOf(dimensions);
        List<String> colonnesDuRapport = type.colonnes().stream().map(TypeRapport.ColonneRapport::nom).toList();
        if (dimensions.isEmpty() || !colonnesDuRapport.containsAll(dimensions)) {
            throw new RegleMetierViolee("refus.domaine.rapport.dimensions-hors-du-rapport",
                    "Les dimensions d'un détail sont des colonnes du rapport « {{type}} ».",
                    ParametreDeRefus.texte("type", type.code()));
        }
    }

    /** Les colonnes du détail. */
    public List<TypeRapport.ColonneRapport> colonnes() {
        return elements.colonnes();
    }

    /**
     * La ligne forée, désignée par la valeur de chacune des dimensions — ni plus, ni moins. Une valeur
     * vide est admise (un territoire non rattaché s'affiche vide); une valeur absente ne l'est pas.
     */
    public Map<String, String> ligne(Map<String, String> valeurs) {
        if (valeurs == null || !valeurs.keySet().equals(new HashSet<>(dimensions))) {
            throw new RegleMetierViolee("refus.domaine.rapport.ligne-detail-designe-colonnes",
                    "La ligne d'un détail se désigne par ses colonnes {{dimensions}}.",
                    ParametreDeRefus.texte("dimensions", String.valueOf(dimensions)));
        }
        Map<String, String> ligne = new LinkedHashMap<>();
        for (String dimension : dimensions) {
            String valeur = valeurs.get(dimension) == null ? "" : valeurs.get(dimension).strip();
            if (valeur.length() > VALEUR_AU_PLUS) {
                throw new RegleMetierViolee("refus.domaine.rapport.valeur-depasse-200-caracteres",
                        "La valeur de « {{dimension}} » ne dépasse pas 200 caractères.",
                        ParametreDeRefus.texte("dimension", String.valueOf(dimension)));
            }
            ligne.put(dimension, valeur);
        }
        return ligne;
    }
}
