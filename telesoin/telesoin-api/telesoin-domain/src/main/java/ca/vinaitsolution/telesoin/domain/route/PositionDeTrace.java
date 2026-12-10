package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Un point du tracé de la route exécutée (critère 6.6, ADR-0207) : l'instant du relevé et la position, déjà ramenée sur
 * la grille de l'établissement. Rien d'autre n'est gardé — ni l'incertitude, ni la vitesse, ni l'appareil.
 */
public record PositionDeTrace(Instant releveeA, Coordonnees point) {

    public PositionDeTrace {
        if (releveeA == null || point == null) {
            throw new RegleMetierViolee("refus.domaine.route.position-trace-porte-instant-point",
                    "Une position du tracé porte son instant et son point.");
        }
    }
}
