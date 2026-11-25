package ca.vinaitsolution.telesoin.domain.analytique;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Les vues analytiques que l'établissement exploite, telles que le dictionnaire de données les décrit (critère 11.3,
 * ADR-0098).
 *
 * <p>C'est la <strong>liste blanche</strong> du constructeur de rapports et du flux OData : une vue ou une colonne
 * hors du catalogue ne se lit pas, et une comparaison que la nature d'une colonne n'admet pas est refusée avant
 * qu'aucune requête parte.
 */
public record CatalogueAnalytique(List<VueAnalytique> vues) {

    public CatalogueAnalytique {
        vues = vues == null ? List.of() : List.copyOf(vues);
        Set<String> noms = new HashSet<>();
        for (VueAnalytique vue : vues) {
            if (!noms.add(vue.nom())) {
                throw new RequeteAnalytiqueInvalide("La vue « %s » est déclarée deux fois.".formatted(vue.nom()));
            }
        }
    }

    public Optional<VueAnalytique> vue(String nom) {
        return vues.stream().filter(vue -> vue.nom().equals(nom)).findFirst();
    }

    public VueAnalytique exigerVue(String nom) {
        return vue(nom).orElseThrow(() -> new RequeteAnalytiqueInvalide(
                "Aucune vue analytique « %s » au dictionnaire de données.".formatted(nom)));
    }

    /** La définition, vérifiée contre le catalogue. */
    public RequeteAnalytique valider(DefinitionDeRapport definition) {
        VueAnalytique vue = exigerVue(definition.vue());
        List<ColonneAnalytique> colonnes = definition.colonnes().stream().map(vue::exigerColonne).toList();
        List<RequeteAnalytique.Filtre> filtres = definition.filtres().stream().map(filtre -> filtre(vue, filtre))
                .toList();
        return new RequeteAnalytique(vue, colonnes, filtres, definition.compter());
    }

    /** Toutes les colonnes d'une vue, sans filtre : ce que le flux OData sert d'un ensemble. */
    public RequeteAnalytique toutes(String nom) {
        VueAnalytique vue = exigerVue(nom);
        return new RequeteAnalytique(vue, vue.colonnes(), List.of(), false);
    }

    private static RequeteAnalytique.Filtre filtre(VueAnalytique vue, DefinitionDeRapport.Filtre saisi) {
        ColonneAnalytique colonne = vue.exigerColonne(saisi.colonne());
        if (!colonne.nature().admet(saisi.operateur())) {
            throw new RequeteAnalytiqueInvalide("La comparaison « %s » ne s'applique pas à la colonne « %s »."
                    .formatted(saisi.operateur().name().toLowerCase(java.util.Locale.ROOT), colonne.nom()));
        }
        return new RequeteAnalytique.Filtre(colonne, saisi.operateur(),
                colonne.nature().interpreter(colonne.nom(), saisi.valeur()));
    }
}
