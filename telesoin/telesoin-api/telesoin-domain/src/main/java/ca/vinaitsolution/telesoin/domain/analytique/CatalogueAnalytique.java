package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.EnumSet;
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

    private static final Set<NatureDeColonne> DATEES = EnumSet.of(NatureDeColonne.DATE, NatureDeColonne.INSTANT);
    private static final Set<NatureDeColonne> ORDONNEES = EnumSet.of(NatureDeColonne.DATE, NatureDeColonne.INSTANT,
            NatureDeColonne.NOMBRE);

    public CatalogueAnalytique {
        vues = vues == null ? List.of() : List.copyOf(vues);
        Set<String> noms = new HashSet<>();
        for (VueAnalytique vue : vues) {
            if (!noms.add(vue.nom())) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-declaree-deux-fois",
                        "La vue « {{nom}} » est déclarée deux fois.",
                        ParametreDeRefus.texte("nom", String.valueOf(vue.nom())));
            }
        }
    }

    public Optional<VueAnalytique> vue(String nom) {
        return vues.stream().filter(vue -> vue.nom().equals(nom)).findFirst();
    }

    public VueAnalytique exigerVue(String nom) {
        return vue(nom).orElseThrow(() -> new RequeteAnalytiqueInvalide("refus.domaine.analytique.vue-analytique-dictionnaire-donnees",
                "Aucune vue analytique « {{nom}} » au dictionnaire de données.",
                ParametreDeRefus.texte("nom", String.valueOf(nom))));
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

    /**
     * La définition d'un graphique, vérifiée contre le catalogue (ADR-0139) : la colonne mesurée est numérique, un
     * découpage du calendrier ne s'applique qu'à une colonne datée, une ligne suit un axe ordonné.
     */
    public RequeteDeGraphique validerGraphique(DefinitionDeGraphique definition) {
        VueAnalytique vue = exigerVue(definition.vue());
        ColonneAnalytique mesuree = definition.mesure().colonneMesuree().map(nom -> numerique(vue, nom)).orElse(null);
        ColonneAnalytique regroupee = definition.regroupementChoisi()
                .map(regroupement -> regroupee(vue, definition.type(), regroupement)).orElse(null);
        GranulariteDeRegroupement granularite = definition.regroupementChoisi()
                .map(RegroupementDeGraphique::granularite).orElse(GranulariteDeRegroupement.VALEUR);
        List<RequeteAnalytique.Filtre> filtres = definition.filtres().stream().map(filtre -> filtre(vue, filtre))
                .toList();
        return new RequeteDeGraphique(vue, definition.type(), definition.mesure().agregat(), mesuree, regroupee,
                granularite, filtres);
    }

    private static ColonneAnalytique numerique(VueAnalytique vue, String nom) {
        ColonneAnalytique colonne = vue.exigerColonne(nom);
        if (colonne.nature() != NatureDeColonne.NOMBRE) {
            throw new RegleMetierViolee("refus.domaine.analytique.mesure-non-numerique",
                    "La colonne « {{colonne}} » n'est pas numérique : comptez ses lignes, ou mesurez une autre colonne.",
                    ParametreDeRefus.texte("colonne", nom));
        }
        return colonne;
    }

    private static ColonneAnalytique regroupee(VueAnalytique vue, TypeDeGraphique type,
                                               RegroupementDeGraphique regroupement) {
        ColonneAnalytique colonne = vue.exigerColonne(regroupement.colonne());
        if (regroupement.granularite().estCalendaire() && !DATEES.contains(colonne.nature())) {
            throw new RegleMetierViolee("refus.domaine.analytique.regroupement-calendaire-non-date",
                    "La colonne « {{colonne}} » n'est pas datée : regroupez-la par valeur.",
                    ParametreDeRefus.texte("colonne", colonne.nom()));
        }
        if (type == TypeDeGraphique.LIGNES && !ORDONNEES.contains(colonne.nature())) {
            throw new RegleMetierViolee("refus.domaine.analytique.lignes-sans-axe-ordonne",
                    "Un graphique en lignes suit un axe ordonné : regroupez par une colonne datée ou numérique.");
        }
        return colonne;
    }

    private static RequeteAnalytique.Filtre filtre(VueAnalytique vue, DefinitionDeRapport.Filtre saisi) {
        ColonneAnalytique colonne = vue.exigerColonne(saisi.colonne());
        if (!colonne.nature().admet(saisi.operateur())) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.comparaison-applique-colonne",
                    "La comparaison « {{operateur}} » ne s'applique pas à la colonne « {{nom}} ».",
                    ParametreDeRefus.texte("operateur", saisi.operateur().name().toLowerCase(java.util.Locale.ROOT)),
                    ParametreDeRefus.texte("nom", String.valueOf(colonne.nom())));
        }
        return new RequeteAnalytique.Filtre(colonne, saisi.operateur(),
                colonne.nature().interpreter(colonne.nom(), saisi.valeur()));
    }
}
