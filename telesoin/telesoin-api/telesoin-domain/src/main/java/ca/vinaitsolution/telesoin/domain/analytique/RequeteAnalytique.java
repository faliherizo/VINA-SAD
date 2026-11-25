package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.util.List;

/**
 * Une lecture d'une vue analytique, vérifiée contre le catalogue (critère 11.3, ADR-0098) : vue et colonnes
 * appartiennent au dictionnaire, chaque filtre a une comparaison admise par la nature de sa colonne et une valeur
 * déjà interprétée.
 *
 * <p>Seul {@link CatalogueAnalytique} en construit une : l'adaptateur qui la traduit en SQL ne reçoit donc que des
 * identifiants de la liste blanche, et des valeurs à lier comme paramètres.
 */
public record RequeteAnalytique(VueAnalytique vue, List<ColonneAnalytique> colonnes, List<Filtre> filtres,
                                boolean compter) {

    /** Nom de la colonne du compte, quand la lecture compte les lignes. */
    public static final String COMPTE = "nombre";

    /** Un filtre vérifié. */
    public record Filtre(ColonneAnalytique colonne, OperateurDeFiltre operateur, ValeurDeFiltre valeur) {
    }

    public RequeteAnalytique {
        colonnes = List.copyOf(colonnes);
        filtres = List.copyOf(filtres);
    }

    /** Les en-têtes du résultat : les colonnes choisies, puis le compte s'il y a lieu. */
    public List<String> entetes() {
        List<String> noms = colonnes.stream().map(ColonneAnalytique::nom).toList();
        if (!compter) {
            return noms;
        }
        return java.util.stream.Stream.concat(noms.stream(), java.util.stream.Stream.of(COMPTE)).toList();
    }
}
