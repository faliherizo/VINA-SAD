package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Un type de donnée ou de document du calendrier de conservation (Devis 16.19, ADR-0036, ADR-0091), lu dans le
 * référentiel {@link #REFERENTIEL} de l'établissement.
 *
 * <p>Le code ne lit jamais le code de la valeur (ADR-0004) : l'attribut {@link #ATTRIBUT_OBJET} dit ce
 * que la plateforme épure pour cette catégorie, ou {@link #AUCUN_OBJET} — la catégorie se consigne
 * alors au calendrier, mais aucun traitement de la plateforme ne l'épure. Pour les pièces jointes,
 * l'attribut {@link #ATTRIBUT_CATEGORIE_DE_PIECE} désigne, par son code, la catégorie documentaire visée :
 * une donnée de l'établissement qui en relie deux autres, comme la profession responsable d'un type de plan.
 *
 * @param categorieDePiece code de la catégorie de pièce jointe visée, pour l'objet {@link ObjetConserve#PIECES_JOINTES}
 */
public record CategorieDeConservation(IdentifiantValeur id, String libelle, boolean estActive,
                                      Optional<ObjetConserve> objet, Optional<String> categorieDePiece) {

    /** Référentiel des catégories, administré par l'établissement (module « conservation »). */
    public static final String REFERENTIEL = "categorie-de-conservation";

    /** Attribut « choix » : l'objet épuré, ou {@link #AUCUN_OBJET}. */
    public static final String ATTRIBUT_OBJET = "objetConserve";

    /** Attribut « texte » : le code de la catégorie de pièce jointe que vise une catégorie des pièces jointes. */
    public static final String ATTRIBUT_CATEGORIE_DE_PIECE = "categorieDePieceJointe";

    /** La catégorie ne gouverne aucune épuration de la plateforme. Défaut. */
    public static final String AUCUN_OBJET = "AUCUN";

    public CategorieDeConservation {
        categorieDePiece = categorieDePiece == null ? Optional.empty()
                : categorieDePiece.map(String::strip).filter(code -> !code.isEmpty());
    }

    /** Une catégorie qui ne désigne aucune catégorie de pièce jointe. */
    public CategorieDeConservation(IdentifiantValeur id, String libelle, boolean estActive,
                                   Optional<ObjetConserve> objet) {
        this(id, libelle, estActive, objet, Optional.empty());
    }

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
        return new CategorieDeConservation(valeur.id(), valeur.libelles().francais(), valeur.active(), objet,
                valeur.attribut(ATTRIBUT_CATEGORIE_DE_PIECE));
    }

    /** Vrai si cette catégorie, active, gouverne l'épuration de cet objet. */
    public boolean gouverne(ObjetConserve vise) {
        return estActive && objet.filter(vise::equals).isPresent();
    }

    /** Vrai si cette catégorie, active, gouverne l'épuration des pièces jointes de cette catégorie documentaire. */
    public boolean gouverneLesPieces(String codeDeLaCategorieDePiece) {
        return gouverne(ObjetConserve.PIECES_JOINTES)
                && categorieDePiece.filter(codeDeLaCategorieDePiece::equals).isPresent();
    }
}
