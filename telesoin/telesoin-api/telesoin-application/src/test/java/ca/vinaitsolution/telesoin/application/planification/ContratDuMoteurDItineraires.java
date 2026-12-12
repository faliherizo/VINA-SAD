package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du moteur d'itinéraires (ADR-0062, ADR-0104) — ses deux ports, {@link MatriceDeDeplacements.Calcul} et
 * {@link TraceDeRoute.Calcul} —, exécuté contre chaque implémentation : le double à vol d'oiseau et OSRM en conteneur
 * sur le réseau routier de Rimouski. Même comportement observable, erreurs comprises (LSP).
 */
public abstract class ContratDuMoteurDItineraires {

    protected static final Coordonnees CLSC = new Coordonnees(48.4489, -68.5230);
    protected static final Coordonnees NAZARETH = new Coordonnees(48.4300, -68.5400);
    protected static final Coordonnees SACRE_COEUR = new Coordonnees(48.4400, -68.5100);
    /** Un moteur d'itinéraires ramène le point au réseau routier : la tolérance de ce rapprochement, en mètres. */
    private static final double RAPPROCHEMENT_METRES = 400;

    protected abstract MatriceDeDeplacements.Calcul matrices();

    protected abstract TraceDeRoute.Calcul traces();

    private static double longueur(List<Coordonnees> points) {
        double metres = 0;
        for (int rang = 1; rang < points.size(); rang++) {
            metres += RoutesEnMemoire.Itineraires.aVolDOiseau(points.get(rang - 1), points.get(rang));
        }
        return metres;
    }

    @Test
    @DisplayName("matrice : carrée, nulle sur la diagonale, au moins la distance à vol d'oiseau ailleurs")
    void matrice() {
        List<Coordonnees> points = List.of(CLSC, NAZARETH, SACRE_COEUR);
        MatriceDeDeplacements matrice = matrices().entre(points);

        assertThat(matrice.taille()).isEqualTo(3);
        for (int de = 0; de < 3; de++) {
            assertThat(matrice.duree(de, de)).isZero();
            for (int vers = 0; vers < 3; vers++) {
                if (de != vers) {
                    assertThat(matrice.duree(de, vers)).isPositive();
                    assertThat(matrice.distance(de, vers)).isGreaterThanOrEqualTo(
                            Math.round(0.95 * RoutesEnMemoire.Itineraires.aVolDOiseau(points.get(de), points.get(vers))));
                }
            }
        }
    }

    /**
     * US-635 (b) : un samedi sans quart, aucune ressource n'ouvre la route — le problème n'a qu'une visite, ou aucune.
     * OSRM refuse une table de moins de deux points (« InvalidQuery »); l'optimisation tombait alors en erreur 500.
     */
    @Test
    @DisplayName("matrice : un seul point, ou aucun, donne la matrice triviale, sans erreur du moteur")
    void matriceTriviale() {
        MatriceDeDeplacements unSeul = matrices().entre(List.of(CLSC));
        assertThat(unSeul.taille()).isEqualTo(1);
        assertThat(unSeul.duree(0, 0)).isZero();
        assertThat(unSeul.distance(0, 0)).isZero();

        assertThat(matrices().entre(List.of()).taille()).isZero();
    }

    @Test
    @DisplayName("tracé : part du premier passage, finit au dernier, passe par chacun, garde les passages demandés")
    void trace() {
        List<Coordonnees> passages = List.of(CLSC, NAZARETH, SACRE_COEUR, CLSC);

        TraceDeRoute trace = traces().par(passages).orElseThrow();

        assertThat(trace.passages()).isEqualTo(passages);
        List<Coordonnees> points = trace.points();
        assertThat(RoutesEnMemoire.Itineraires.aVolDOiseau(points.getFirst(), CLSC)).isLessThan(RAPPROCHEMENT_METRES);
        assertThat(RoutesEnMemoire.Itineraires.aVolDOiseau(points.getLast(), CLSC)).isLessThan(RAPPROCHEMENT_METRES);
        passages.forEach(passage -> assertThat(points.stream()
                .mapToDouble(point -> RoutesEnMemoire.Itineraires.aVolDOiseau(point, passage)).min().orElseThrow())
                .as("le tracé passe par %s", passage).isLessThan(RAPPROCHEMENT_METRES));
        assertThat(longueur(points)).as("un chemin n'est pas plus court que la ligne droite")
                .isGreaterThanOrEqualTo(0.95 * longueur(passages));
    }

    @Test
    @DisplayName("tracé : moins de deux passages est refusé, sans appeler le moteur")
    void refus() {
        assertThatThrownBy(() -> traces().par(List.of(CLSC))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("deux points de passage");
        assertThatThrownBy(() -> traces().par(List.of())).isInstanceOf(RegleMetierViolee.class);
    }
}
