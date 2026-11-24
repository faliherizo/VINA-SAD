package ca.vinaitsolution.telesoin.domain.analytique;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Une vue du schéma {@code analytique} : pseudonymisée, documentée, cloisonnée par la base (critère 11.3,
 * ADR-0079 et ADR-0098).
 */
public record VueAnalytique(String nom, String description, List<ColonneAnalytique> colonnes) {

    public VueAnalytique {
        if (nom == null || !ColonneAnalytique.IDENTIFIANT.matcher(nom).matches()) {
            throw new RequeteAnalytiqueInvalide("Nom de vue analytique invalide : « %s ».".formatted(nom));
        }
        if (description == null || description.isBlank()) {
            throw new RequeteAnalytiqueInvalide(
                    "La vue « %s » n'est pas documentée au dictionnaire de données.".formatted(nom));
        }
        description = description.strip();
        colonnes = colonnes == null ? List.of() : List.copyOf(colonnes);
        if (colonnes.isEmpty()) {
            throw new RequeteAnalytiqueInvalide("La vue « %s » n'a aucune colonne.".formatted(nom));
        }
        Set<String> noms = new HashSet<>();
        for (ColonneAnalytique colonne : colonnes) {
            if (!noms.add(colonne.nom())) {
                throw new RequeteAnalytiqueInvalide(
                        "La vue « %s » déclare deux fois la colonne « %s ».".formatted(nom, colonne.nom()));
            }
        }
    }

    public Optional<ColonneAnalytique> colonne(String nomDeColonne) {
        return colonnes.stream().filter(colonne -> colonne.nom().equals(nomDeColonne)).findFirst();
    }

    /** La colonne de ce nom, ou un refus : seule une colonne du dictionnaire se lit (liste blanche). */
    public ColonneAnalytique exigerColonne(String nomDeColonne) {
        return colonne(nomDeColonne).orElseThrow(() -> new RequeteAnalytiqueInvalide(
                "La vue « %s » n'a pas de colonne « %s ».".formatted(nom, nomDeColonne)));
    }
}
