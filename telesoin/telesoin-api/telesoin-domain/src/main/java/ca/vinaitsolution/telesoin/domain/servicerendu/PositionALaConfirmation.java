package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import java.util.Objects;
import java.util.Optional;

/**
 * La preuve d'une confirmation géolocalisée (critère 7.6, ADR-0103), minimisée : le constat — dans la zone, hors de la
 * zone, ou pourquoi il n'y en a pas — et la distance au lieu de la prestation arrondie au pas de l'établissement, avec
 * la tolérance appliquée. Les coordonnées relevées servent au calcul et ne sont conservées nulle part : la distance
 * arrondie à un lieu connu ne situe l'intervenant que sur un anneau, jamais en un point.
 *
 * @param regles         la tolérance et le pas d'arrondi en vigueur à la confirmation
 * @param distanceMetres présente si et seulement si le constat repose sur une mesure
 */
public record PositionALaConfirmation(ConstatDePosition constat, Optional<Integer> distanceMetres,
                                      ReglesDePosition regles) implements PreuveDeConfirmation {

    private static final double RAYON_TERRESTRE_METRES = 6_371_008.8;

    public PositionALaConfirmation {
        Objects.requireNonNull(constat, "constat");
        Objects.requireNonNull(regles, "regles");
        distanceMetres = Objects.requireNonNullElse(distanceMetres, Optional.<Integer>empty());
        if (constat.estMesure() != distanceMetres.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.distance-accompagne-constat-mesure-lui-seul",
                    "Une distance accompagne un constat mesuré, et lui seul.");
        }
        if (!distanceMetres.map(regles::estArrondie).orElse(true)) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.distance-conservee-arrondie-m",
                    "La distance conservée est arrondie à {{regles}} m.",
                    ParametreDeRefus.texte("regles", String.valueOf(regles.arrondiMetres())));
        }
    }

    /** Pourquoi l'appareil n'a pas de position à donner : refus de la permission, ou position introuvable. */
    public static PositionALaConfirmation sansReleve(ConstatDePosition raison, ReglesDePosition regles) {
        if (raison == null || !raison.estDeLAppareil()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.sans-position-appareil-dit-pourquoi-permission",
                    "Sans position, l'appareil dit pourquoi : permission refusée, ou position "
                    + "indisponible.");
        }
        return new PositionALaConfirmation(raison, Optional.empty(), regles);
    }

    /**
     * La position relevée comparée au lieu de la prestation : trop imprécise, ou sans lieu localisé, elle ne tranche
     * pas; sinon, dans la zone si la distance ne dépasse pas la tolérance.
     *
     * @param precisionMetres l'incertitude que l'appareil déclare sur sa position
     */
    public static PositionALaConfirmation evaluer(Coordonnees position, double precisionMetres,
                                                  Optional<Coordonnees> lieu, ReglesDePosition regles) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(regles, "regles");
        if (Double.isNaN(precisionMetres) || precisionMetres < 0) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.incertitude-position-nombre-metres-positif",
                    "L'incertitude de la position est un nombre de mètres positif.");
        }
        if (lieu.isEmpty()) {
            return new PositionALaConfirmation(ConstatDePosition.LIEU_NON_LOCALISE, Optional.empty(), regles);
        }
        if (precisionMetres > regles.toleranceMetres()) {
            return new PositionALaConfirmation(ConstatDePosition.PRECISION_INSUFFISANTE, Optional.empty(), regles);
        }
        double distance = distance(position, lieu.get());
        ConstatDePosition constat = distance <= regles.toleranceMetres() ? ConstatDePosition.DANS_LA_ZONE
                : ConstatDePosition.HORS_DE_LA_ZONE;
        return new PositionALaConfirmation(constat, Optional.of(regles.arrondir(distance)), regles);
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

    public int toleranceMetres() {
        return regles.toleranceMetres();
    }

    public int arrondiMetres() {
        return regles.arrondiMetres();
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.GEOLOCALISATION;
    }
}
