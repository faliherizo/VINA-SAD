package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Le tracé de la route exécutée (critère 6.6 du Devis, ADR-0207), réduit au nécessaire avant d'être gardé : calcul pur,
 * rien n'est lu ni écrit ici.
 *
 * <p>Chaque position est ramenée au centre de sa case sur une grille au pas de l'établissement : la trace dit par où la
 * tournée est passée, jamais à quelle porte l'intervenant s'est arrêté au mètre près. Deux relevés successifs dans la
 * même case n'en font qu'un, et un relevé plus incertain que la tolérance de géolocalisation est écarté.
 */
public final class TraceExecutee {

    /** Mètres par degré de latitude, à la précision qui suffit à une grille de cinquante mètres. */
    private static final double METRES_PAR_DEGRE = 111_320d;
    /** Précision de la polyligne encodée (1e-5 degré) : la grille s'y arrondit, pour que l'encodage n'y ajoute rien. */
    private static final double CINQ_DECIMALES = 1e5;
    /** Près des pôles, le cosinus s'annule : la case en longitude reste finie. */
    private static final double COSINUS_MINIMAL = 0.01;

    private TraceExecutee() {
    }

    /**
     * Une position telle que l'appareil l'a relevée.
     *
     * @param precisionMetres l'incertitude annoncée par l'appareil, en mètres
     */
    public record Releve(Instant releveeA, double latitude, double longitude, double precisionMetres) {

        public Releve {
            if (releveeA == null) {
                throw new RegleMetierViolee("refus.domaine.route.releve-trace-porte-son-instant",
                        "Une position relevée porte son instant.");
            }
        }

        /** Vrai si l'appareil situe le relevé sur la Terre, avec une incertitude connue et assez fine. */
        boolean estExploitable(int incertitudeMaximaleMetres) {
            return Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180
                    && precisionMetres >= 0 && precisionMetres <= incertitudeMaximaleMetres;
        }
    }

    /**
     * Les relevés gardés : exploitables, dans l'ordre du temps, ramenés sur la grille, sans deux cases successives
     * identiques.
     */
    public static List<PositionDeTrace> minimiser(Collection<Releve> releves, ReglesDeLaTraceExecutee regles) {
        List<PositionDeTrace> gardees = new ArrayList<>();
        releves.stream().filter(releve -> releve.estExploitable(regles.incertitudeMaximaleMetres()))
                .sorted(Comparator.comparing(Releve::releveeA))
                .map(releve -> new PositionDeTrace(releve.releveeA(),
                        surLaGrille(releve.latitude(), releve.longitude(), regles.pasMetres())))
                .forEach(position -> {
                    if (gardees.isEmpty() || !gardees.getLast().point().equals(position.point())) {
                        gardees.add(position);
                    }
                });
        return gardees;
    }

    /** Le centre de la case de la grille au pas donné qui contient ce point. */
    public static Coordonnees surLaGrille(double latitude, double longitude, int pasMetres) {
        double pasLatitude = pasMetres / METRES_PAR_DEGRE;
        double lat = Math.clamp(arrondir(Math.round(latitude / pasLatitude) * pasLatitude), -90d, 90d);
        double pasLongitude = pasMetres / (METRES_PAR_DEGRE * Math.max(Math.cos(Math.toRadians(lat)), COSINUS_MINIMAL));
        double lon = Math.clamp(arrondir(Math.round(longitude / pasLongitude) * pasLongitude), -180d, 180d);
        return new Coordonnees(lat, lon);
    }

    /** Les positions relevées pendant la tournée seulement; aucune sans tournée. */
    public static List<PositionDeTrace> pendant(List<PositionDeTrace> positions, Optional<Intervalle> tournee) {
        return tournee.map(periode -> positions.stream()
                .filter(position -> !position.releveeA().isBefore(periode.debut())
                        && !position.releveeA().isAfter(periode.fin()))
                .toList()).orElse(List.of());
    }

    /** La tournée : du début de la première visite faite à la fin de la dernière; vide sans visite faite. */
    public static Optional<Intervalle> tournee(Collection<Intervalle> visitesFaites) {
        Optional<Instant> debut = visitesFaites.stream().map(Intervalle::debut).min(Comparator.naturalOrder());
        Optional<Instant> fin = visitesFaites.stream().map(Intervalle::fin).max(Comparator.naturalOrder());
        return debut.flatMap(premier -> fin.map(dernier -> new Intervalle(premier, dernier)));
    }

    /** Les positions en polyligne encodée (précision 5), le format que lisent les cartes. */
    public static String encoder(List<PositionDeTrace> positions) {
        return Polyligne.encoder(positions.stream().map(PositionDeTrace::point).toList());
    }

    private static double arrondir(double degres) {
        return Math.round(degres * CINQ_DECIMALES) / CINQ_DECIMALES;
    }
}
