package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Ce qu'une personne compose pour une tuile de tableau de bord (critère 11.3, ADR-0139) : une vue analytique, un type
 * de graphique, une mesure, au besoin un regroupement, et des filtres.
 *
 * <p>Comme {@link DefinitionDeRapport}, rien n'y est vérifié contre le catalogue : une tuile enregistrée peut survivre
 * à une colonne retirée, et c'est en la rafraîchissant qu'on l'apprend. Sa forme, elle, est contrainte ici : un
 * indicateur ne regroupe pas, les autres types regroupent, un anneau ne montre que des parts qui s'additionnent.
 *
 * @param regroupement absent pour un indicateur, exigé pour les autres types
 */
public record DefinitionDeGraphique(String vue, TypeDeGraphique type, MesureDeGraphique mesure,
                                    RegroupementDeGraphique regroupement, List<DefinitionDeRapport.Filtre> filtres) {

    public DefinitionDeGraphique {
        if (vue == null || vue.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-sans-vue",
                    "Un graphique désigne une vue analytique.");
        }
        vue = vue.strip();
        exigerLaForme(type, mesure, regroupement);
        filtres = filtres == null ? List.of() : List.copyOf(filtres);
        if (filtres.size() > DefinitionDeRapport.FILTRES_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-trop-de-filtres",
                    "Un graphique porte au plus 10 filtres.");
        }
    }

    public Optional<RegroupementDeGraphique> regroupementChoisi() {
        return Optional.ofNullable(regroupement);
    }

    private static void exigerLaForme(TypeDeGraphique type, MesureDeGraphique mesure,
                                      RegroupementDeGraphique regroupement) {
        if (type == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-sans-type",
                    "Choisissez le type de graphique : barres, lignes, anneau ou indicateur.");
        }
        if (mesure == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-sans-mesure",
                    "Choisissez ce que le graphique mesure.");
        }
        if (type.regroupe() && regroupement == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.graphique-sans-regroupement",
                    "Ce type de graphique regroupe ses valeurs par une colonne : choisissez-la.");
        }
        if (!type.regroupe() && regroupement != null) {
            throw new RegleMetierViolee("refus.domaine.analytique.indicateur-regroupe",
                    "Un indicateur montre une seule valeur : retirez le regroupement.");
        }
        if (type == TypeDeGraphique.ANNEAU && !mesure.agregat().seCumule()) {
            throw new RegleMetierViolee("refus.domaine.analytique.anneau-sans-cumul",
                    "Un anneau montre les parts d'un tout : mesurez un compte ou une somme.");
        }
    }
}
