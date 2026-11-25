package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import java.util.Objects;
import java.util.Optional;

/**
 * La preuve d'une confirmation géolocalisée (critère 7.6, ADR-0103), minimisée : le constat — dans la zone, hors de la
 * zone, ou pourquoi il n'y en a pas — et la distance au lieu de la prestation arrondie à {@value #ARRONDI} m, avec la
 * tolérance appliquée. Les coordonnées relevées servent au calcul et ne sont conservées nulle part : la distance
 * arrondie à un lieu connu ne situe l'intervenant que sur un anneau, jamais en un point.
 *
 * @param distanceMetres présente si et seulement si le constat repose sur une mesure
 */
public record PositionALaConfirmation(ConstatDePosition constat, Optional<Integer> distanceMetres,
                                      int toleranceMetres) implements PreuveDeConfirmation {

    /** Pas de l'arrondi de la distance, en mètres. */
    public static final int ARRONDI = 50;
    /** Tolérance par défaut, en mètres : un paramètre de l'établissement, à valider. */
    public static final int TOLERANCE_PAR_DEFAUT = 250;
    public static final int TOLERANCE_MINIMALE = 25;
    public static final int TOLERANCE_MAXIMALE = 5_000;

    private static final double RAYON_TERRESTRE_METRES = 6_371_008.8;

    public PositionALaConfirmation {
        Objects.requireNonNull(constat, "constat");
        distanceMetres = Objects.requireNonNullElse(distanceMetres, Optional.<Integer>empty());
        if (constat.estMesure() != distanceMetres.isPresent()) {
            throw new RegleMetierViolee("Une distance accompagne un constat mesuré, et lui seul.");
        }
        if (distanceMetres.filter(distance -> distance < 0 || distance % ARRONDI != 0).isPresent()) {
            throw new RegleMetierViolee("La distance conservée est arrondie à %d m.".formatted(ARRONDI));
        }
        exigerLaTolerance(toleranceMetres);
    }

    /** Pourquoi l'appareil n'a pas de position à donner : refus de la permission, ou position introuvable. */
    public static PositionALaConfirmation sansReleve(ConstatDePosition raison, int toleranceMetres) {
        if (raison == null || !raison.estDeLAppareil()) {
            throw new RegleMetierViolee("Sans position, l'appareil dit pourquoi : permission refusée, ou position "
                    + "indisponible.");
        }
        return new PositionALaConfirmation(raison, Optional.empty(), toleranceMetres);
    }

    /**
     * La position relevée comparée au lieu de la prestation : trop imprécise, ou sans lieu localisé, elle ne tranche
     * pas; sinon, dans la zone si la distance ne dépasse pas la tolérance.
     *
     * @param precisionMetres l'incertitude que l'appareil déclare sur sa position
     */
    public static PositionALaConfirmation evaluer(Coordonnees position, double precisionMetres,
                                                  Optional<Coordonnees> lieu, int toleranceMetres) {
        Objects.requireNonNull(position, "position");
        exigerLaTolerance(toleranceMetres);
        if (Double.isNaN(precisionMetres) || precisionMetres < 0) {
            throw new RegleMetierViolee("L'incertitude de la position est un nombre de mètres positif.");
        }
        if (lieu.isEmpty()) {
            return new PositionALaConfirmation(ConstatDePosition.LIEU_NON_LOCALISE, Optional.empty(), toleranceMetres);
        }
        if (precisionMetres > toleranceMetres) {
            return new PositionALaConfirmation(ConstatDePosition.PRECISION_INSUFFISANTE, Optional.empty(),
                    toleranceMetres);
        }
        double distance = distance(position, lieu.get());
        ConstatDePosition constat = distance <= toleranceMetres ? ConstatDePosition.DANS_LA_ZONE
                : ConstatDePosition.HORS_DE_LA_ZONE;
        return new PositionALaConfirmation(constat, Optional.of(arrondir(distance)), toleranceMetres);
    }

    /** Distance orthodromique (formule de haversine), en mètres. */
    static double distance(Coordonnees depart, Coordonnees arrivee) {
        double phi1 = Math.toRadians(depart.latitude());
        double phi2 = Math.toRadians(arrivee.latitude());
        double deltaPhi = phi2 - phi1;
        double deltaLambda = Math.toRadians(arrivee.longitude() - depart.longitude());
        double a = Math.pow(Math.sin(deltaPhi / 2), 2)
                + Math.cos(phi1) * Math.cos(phi2) * Math.pow(Math.sin(deltaLambda / 2), 2);
        return 2 * RAYON_TERRESTRE_METRES * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    static int arrondir(double distance) {
        return (int) Math.round(distance / ARRONDI) * ARRONDI;
    }

    private static void exigerLaTolerance(int toleranceMetres) {
        if (toleranceMetres < TOLERANCE_MINIMALE || toleranceMetres > TOLERANCE_MAXIMALE) {
            throw new RegleMetierViolee("La tolérance de géolocalisation est comprise entre %d et %d m."
                    .formatted(TOLERANCE_MINIMALE, TOLERANCE_MAXIMALE));
        }
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.GEOLOCALISATION;
    }
}
