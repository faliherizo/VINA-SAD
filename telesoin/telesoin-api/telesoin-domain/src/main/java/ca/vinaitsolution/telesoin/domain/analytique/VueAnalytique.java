package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.nom-vue-analytique-invalide",
                    "Nom de vue analytique invalide : « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        if (description == null || description.isBlank()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-documentee-dictionnaire-donnees",
                    "La vue « {{nom}} » n'est pas documentée au dictionnaire de données.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        description = description.strip();
        colonnes = colonnes == null ? List.of() : List.copyOf(colonnes);
        if (colonnes.isEmpty()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-colonne",
                    "La vue « {{nom}} » n'a aucune colonne.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        Set<String> noms = new HashSet<>();
        for (ColonneAnalytique colonne : colonnes) {
            if (!noms.add(colonne.nom())) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-declare-deux-fois-colonne",
                        "La vue « {{nom}} » déclare deux fois la colonne « {{nom2}} ».",
                        ParametreDeRefus.texte("nom", String.valueOf(nom)),
                        ParametreDeRefus.texte("nom2", String.valueOf(colonne.nom())));
            }
        }
    }

    public Optional<ColonneAnalytique> colonne(String nomDeColonne) {
        return colonnes.stream().filter(colonne -> colonne.nom().equals(nomDeColonne)).findFirst();
    }

    /** La colonne de ce nom, ou un refus : seule une colonne du dictionnaire se lit (liste blanche). */
    public ColonneAnalytique exigerColonne(String nomDeColonne) {
        return colonne(nomDeColonne).orElseThrow(() -> new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-colonne-2",
                "La vue « {{nom}} » n'a pas de colonne « {{nomDeColonne}} ».",
                ParametreDeRefus.texte("nom", String.valueOf(nom)),
                ParametreDeRefus.texte("nomDeColonne", String.valueOf(nomDeColonne))));
    }
}
