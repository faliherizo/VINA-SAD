package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Function;

/**
 * Catégories et criticités des allergies, tirées des référentiels de l'établissement (FONC-T03) :
 * chargées une fois pour un volet, non une fois par ligne. Une valeur désactivée depuis reste
 * résolue — une allergie consignée hier se relit avec le libellé qu'elle avait.
 */
record ListesDesAllergies(Function<IdentifiantValeur, ValeurDeReferentiel> categories,
                          Function<IdentifiantValeur, ValeurDeReferentiel> criticites) {

    static ListesDesAllergies de(ConsulterLesReferentiels referentiels, IdentifiantEtablissement etablissement) {
        return new ListesDesAllergies(
                referentiels.resolveur(etablissement, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE),
                referentiels.resolveur(etablissement, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE));
    }

    ValeurDeReferentiel categorie(AllergieOuIntolerance allergie) {
        return categories.apply(allergie.categorie());
    }

    ValeurDeReferentiel criticite(AllergieOuIntolerance allergie) {
        return criticites.apply(allergie.criticite());
    }

    int gravite(AllergieOuIntolerance allergie) {
        return AllergieOuIntolerance.gravite(criticite(allergie));
    }

    /**
     * La plus grave d'abord, par le rang de sa criticité : c'est l'information dont l'omission coûte
     * le plus cher, et une liste alphabétique la noierait entre deux intolérances. Une criticité
     * ajoutée par l'établissement se range selon le rang qu'il lui donne.
     */
    Comparator<AllergieOuIntolerance> laPlusGraveDAbord() {
        return Comparator.comparingInt(this::gravite).reversed()
                .thenComparing(AllergieOuIntolerance::substance);
    }

    /** « Pénicilline — potentiellement fatale » : la forme des copies textuelles du dossier. */
    String substanceEtCriticite(AllergieOuIntolerance allergie) {
        return "%s — %s".formatted(allergie.substance(),
                criticite(allergie).libelles().francais().toLowerCase(Locale.FRENCH));
    }
}
