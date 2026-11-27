package ca.vinaitsolution.telesoin.domain.analytique;

import java.util.List;
import java.util.Optional;

/**
 * Une lecture agrégée d'une vue analytique pour un graphique, vérifiée contre le catalogue (critère 11.3, ADR-0139) :
 * vue, colonne mesurée et colonne regroupée appartiennent au dictionnaire, chaque filtre est admis par la nature de sa
 * colonne et sa valeur déjà interprétée.
 *
 * <p>Seul {@link CatalogueAnalytique#validerGraphique} en construit une : l'adaptateur qui la traduit en SQL ne reçoit
 * que des identifiants de la liste blanche, des fonctions codées et des valeurs à lier.
 *
 * @param mesuree   la colonne numérique mesurée; absente pour le compte des lignes
 * @param regroupee la colonne des groupes; absente pour un indicateur
 */
public record RequeteDeGraphique(VueAnalytique vue, TypeDeGraphique type, AgregatDeMesure agregat,
                                 ColonneAnalytique mesuree, ColonneAnalytique regroupee,
                                 GranulariteDeRegroupement granularite, List<RequeteAnalytique.Filtre> filtres) {

    /** Les groupes qu'un anneau lit au plus pour en calculer les parts; au-delà, il est refusé. */
    public static final int GROUPES_D_UN_ANNEAU_AU_PLUS = 1_000;

    public RequeteDeGraphique {
        filtres = List.copyOf(filtres);
    }

    public Optional<ColonneAnalytique> colonneMesuree() {
        return Optional.ofNullable(mesuree);
    }

    public Optional<ColonneAnalytique> colonneRegroupee() {
        return Optional.ofNullable(regroupee);
    }

    /**
     * Les lignes que l'adaptateur lit au plus : une de plus que ce que le graphique montre, pour savoir s'il en reste;
     * un anneau lit tous ses groupes, jusqu'au plafond, pour que la part « autres » soit exacte.
     */
    public int lignesALire() {
        return switch (type) {
            case INDICATEUR -> 1;
            case ANNEAU -> GROUPES_D_UN_ANNEAU_AU_PLUS + 1;
            case BARRES, LIGNES -> type.pointsAuPlus() + 1;
        };
    }
}
