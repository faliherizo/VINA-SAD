package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Le point d'une tuile de tableau de bord dont on ouvre le détail (critère 11.2 du Devis, US-618, ADR-0220) :
 * l'étiquette de son groupe, telle que le graphique l'a rendue.
 *
 * <p>Le détail d'une tuile est la lecture des <strong>lignes de sa vue analytique</strong> qui composent le point :
 * les filtres de la tuile, plus l'égalité au groupe — ou, pour un découpage du calendrier, les bornes du jour, du mois
 * ou de l'année. La vue étant pseudonymisée et cloisonnée par la base, le détail l'est aussi : il ne montre jamais
 * plus que ce que le constructeur de rapports aurait montré à la même personne.
 *
 * @param vide   vrai si le groupe réunit les lignes sans valeur dans la colonne regroupée
 * @param autres vrai pour la part « autres » d'un anneau, qui réunit plusieurs groupes
 */
public record PointAForer(String etiquette, boolean vide, boolean autres) {

    private static final int ETIQUETTE_AU_PLUS = 200;

    public PointAForer {
        etiquette = etiquette == null ? "" : etiquette.strip();
        if (etiquette.length() > ETIQUETTE_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.etiquette-de-point-trop-longue",
                    "L'étiquette d'un point ne dépasse pas 200 caractères.");
        }
    }

    /**
     * La lecture des lignes de la vue qui composent ce point du graphique : toutes les colonnes de la vue, sans compte.
     */
    public RequeteAnalytique detailDans(RequeteDeGraphique graphique) {
        List<RequeteAnalytique.Filtre> filtres = new ArrayList<>(graphique.filtres());
        graphique.colonneRegroupee().ifPresent(colonne -> filtres.addAll(filtresDuGroupe(colonne, graphique)));
        return new RequeteAnalytique(graphique.vue(), graphique.vue().colonnes(), filtres, false);
    }

    private List<RequeteAnalytique.Filtre> filtresDuGroupe(ColonneAnalytique colonne, RequeteDeGraphique graphique) {
        if (autres) {
            throw new RegleMetierViolee("refus.domaine.analytique.part-autres-sans-detail",
                    "La part « autres » réunit plusieurs groupes : ouvrez le détail de l'un d'eux, ou choisissez des "
                            + "barres.");
        }
        if (vide) {
            throw new RegleMetierViolee("refus.domaine.analytique.groupe-sans-valeur-sans-detail",
                    "Le groupe « sans valeur » ne se détaille pas : filtrez la vue au constructeur de rapports.");
        }
        GranulariteDeRegroupement granularite = graphique.granularite();
        if (granularite == GranulariteDeRegroupement.VALEUR && colonne.nature() != NatureDeColonne.INSTANT) {
            return List.of(new RequeteAnalytique.Filtre(colonne, OperateurDeFiltre.EGAL,
                    colonne.nature().interpreter(colonne.nom(), etiquette)));
        }
        if (granularite == GranulariteDeRegroupement.VALEUR) {
            throw new RegleMetierViolee("refus.domaine.analytique.instant-regroupe-par-valeur-sans-detail",
                    "Un groupe d'instants exacts ne se détaille pas : regroupez « {{colonne}} » par jour.",
                    ParametreDeRefus.texte("colonne", colonne.nom()));
        }
        LocalDate debut = jour();
        LocalDate fin = switch (granularite) {
            case MOIS -> debut.plusMonths(1).minusDays(1);
            case ANNEE -> debut.plusYears(1).minusDays(1);
            default -> debut;
        };
        return List.of(new RequeteAnalytique.Filtre(colonne, OperateurDeFiltre.AU_MOINS, new ValeurDeFiltre.Jour(debut)),
                new RequeteAnalytique.Filtre(colonne, OperateurDeFiltre.AU_PLUS, new ValeurDeFiltre.Jour(fin)));
    }

    private LocalDate jour() {
        try {
            return LocalDate.parse(etiquette);
        } catch (DateTimeParseException pasUnJour) {
            throw new RegleMetierViolee("refus.domaine.analytique.etiquette-de-point-non-datee",
                    "Le point « {{etiquette}} » n'est pas un jour AAAA-MM-JJ : rafraîchissez la tuile.",
                    ParametreDeRefus.texte("etiquette", etiquette));
        }
    }
}
