package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Un type de donnée ou de document du calendrier de conservation (Devis 16.19, ADR-0036), lu dans le
 * référentiel {@link #REFERENTIEL} de l'établissement.
 *
 * <p>Le code ne lit jamais le code de la valeur (ADR-0004) : l'attribut {@link #ATTRIBUT_OBJET} dit ce
 * que la plateforme épure pour cette catégorie, ou {@link #AUCUN_OBJET} — la catégorie se consigne
 * alors au calendrier, mais aucun traitement de la plateforme ne l'épure.
 */
public record CategorieDeConservation(IdentifiantValeur id, String libelle, boolean estActive,
                                      Optional<ObjetConserve> objet) {

    /** Référentiel des catégories, administré par l'établissement (module « conservation »). */
    public static final String REFERENTIEL = "categorie-de-conservation";

    /** Attribut « choix » : l'objet épuré, ou {@link #AUCUN_OBJET}. */
    public static final String ATTRIBUT_OBJET = "objetConserve";

    /** La catégorie ne gouverne aucune épuration de la plateforme. Défaut. */
    public static final String AUCUN_OBJET = "AUCUN";

    /** Les valeurs de l'attribut {@link #ATTRIBUT_OBJET}, défaut en tête. */
    public static String[] choixDObjet() {
        return Stream.concat(Stream.of(AUCUN_OBJET), Arrays.stream(ObjetConserve.values()).map(Enum::name))
                .toArray(String[]::new);
    }

    /** Lecture d'une valeur du référentiel {@link #REFERENTIEL}, libellé français. */
    public static CategorieDeConservation depuis(ValeurDeReferentiel valeur) {
        Optional<ObjetConserve> objet = valeur.attribut(ATTRIBUT_OBJET)
                .filter(choisi -> !AUCUN_OBJET.equals(choisi))
                .map(ObjetConserve::valueOf);
        return new CategorieDeConservation(valeur.id(), valeur.libelles().francais(), valeur.active(), objet);
    }

    /** Vrai si cette catégorie, active, gouverne l'épuration de cet objet. */
    public boolean gouverne(ObjetConserve vise) {
        return estActive && objet.filter(vise::equals).isPresent();
    }
}
