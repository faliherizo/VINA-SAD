package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.2 (ADR-0073) : la route modifiée à la main, ses heures recalculées, rien de perdu. */
@DisplayName("Modification d'une route à la main (critère 6.2)")
class ModificationDeRouteTest {

    private static final Instant HUIT_HEURES = Instant.parse("2026-11-24T13:00:00Z");
    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.523);
    private static final IdentifiantValeur PERMIS = new IdentifiantValeur(new UUID(9, 1));
    private static final long DIX_MINUTES = 600;

    private static UUID visite(int rang) {
        return new UUID(62, rang);
    }

    private static Instant a(int minutesApresHuitHeures) {
        return HUIT_HEURES.plus(Duration.ofMinutes(minutesApresHuitHeures));
    }

    private static ProblemeDeRoutes.Arret arret(int rang, int debut, int fin, IdentifiantValeur... requises) {
        return new ProblemeDeRoutes.Arret(visite(rang), new Coordonnees(48.43, -68.54), Duration.ofMinutes(30), a(debut),
                a(fin), Set.of(requises), 50, Optional.empty());
    }

    /** inf.a de 8 h à 16 h, avec le permis; inf.b de 8 h à 10 h; quatre visites, la quatrième exige le permis. */
    private static ProblemeDeRoutes probleme() {
        return new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), List.of(
                new ProblemeDeRoutes.Ressource("inf.a", CLSC, CLSC, a(0), a(480), Set.of(PERMIS)),
                new ProblemeDeRoutes.Ressource("inf.b", CLSC, CLSC, a(0), a(120), Set.of())),
                List.of(arret(1, 60, 180), arret(2, 0, 480), arret(3, 0, 20), arret(4, 0, 480, PERMIS)));
    }

    private static MatriceDeDeplacements matrice() {
        int taille = 8;
        long[][] durees = new long[taille][taille];
        long[][] distances = new long[taille][taille];
        for (long[] ligne : durees) {
            Arrays.fill(ligne, DIX_MINUTES);
        }
        for (long[] ligne : distances) {
            Arrays.fill(ligne, 2_000);
        }
        return new MatriceDeDeplacements(durees, distances);
    }

    private static PlanDeRoutes.Route route(String intervenant, int... visites) {
        return ModificationDeRoute.recalculer(probleme(), matrice(), intervenant,
                Arrays.stream(visites).mapToObj(ModificationDeRouteTest::visite).toList());
    }

    @Test
    @DisplayName("les heures se recalculent : trajet, attente de la fenêtre, durée; le retour au départ compte")
    void recalculer() {
        PlanDeRoutes.Route route = route("inf.a", 2, 1);
        assertThat(route.etapes()).extracting(PlanDeRoutes.Etape::occurrence, PlanDeRoutes.Etape::arrivee,
                PlanDeRoutes.Etape::depart).containsExactly(
                org.assertj.core.groups.Tuple.tuple(visite(2), a(10), a(40)),
                org.assertj.core.groups.Tuple.tuple(visite(1), a(60), a(90)));
        assertThat(route.etapes().getFirst().trajetSecondes()).isEqualTo(DIX_MINUTES);
        assertThat(route.etapes().getFirst().distanceMetres()).isEqualTo(2_000);
        assertThat(route.retourSecondes()).isEqualTo(DIX_MINUTES);
        assertThat(route.retourMetres()).isEqualTo(2_000);
    }

    @Test
    @DisplayName("une visite amenée d'une autre route ou des non affectées l'y quitte; la route cédante se recalcule")
    void modifier() {
        PlanDeRoutes plan = new PlanDeRoutes(List.of(route("inf.a", 2, 4), route("inf.b", 3, 1)),
                List.of(new PlanDeRoutes.NonAffectee(visite(9), RaisonDeNonAffectation.PLUS_DE_PLACE)));

        PlanDeRoutes modifie = ModificationDeRoute.modifier(plan, probleme(), matrice(), "inf.a",
                List.of(visite(4), visite(2), visite(1)));

        assertThat(modifie.routes()).extracting(PlanDeRoutes.Route::intervenant).containsExactly("inf.a", "inf.b");
        assertThat(modifie.routes().getFirst().etapes()).extracting(PlanDeRoutes.Etape::occurrence)
                .containsExactly(visite(4), visite(2), visite(1));
        assertThat(modifie.routes().get(1).etapes()).extracting(PlanDeRoutes.Etape::occurrence)
                .containsExactly(visite(3));
        assertThat(modifie.nonAffectees()).extracting(PlanDeRoutes.NonAffectee::occurrence).containsExactly(visite(9));
    }

    @Test
    @DisplayName("une route vidée disparaît; une route intacte reste telle quelle; un intervenant sans route en reçoit une")
    void routesTouchees() {
        PlanDeRoutes.Route intacte = route("inf.a", 2);
        PlanDeRoutes plan = new PlanDeRoutes(List.of(intacte, route("inf.b", 3)),
                List.of(new PlanDeRoutes.NonAffectee(visite(1), RaisonDeNonAffectation.PLUS_DE_PLACE)));

        PlanDeRoutes modifie = ModificationDeRoute.modifier(new PlanDeRoutes(List.of(intacte), plan.nonAffectees()),
                probleme(), matrice(), "inf.b", List.of(visite(3)));
        assertThat(modifie.routes()).extracting(PlanDeRoutes.Route::intervenant).containsExactly("inf.b", "inf.a");
        assertThat(modifie.routes().get(1)).isSameAs(intacte);

        PlanDeRoutes videe = ModificationDeRoute.modifier(plan, probleme(), matrice(), "inf.a",
                List.of(visite(3), visite(2), visite(1)));
        assertThat(videe.routes()).extracting(PlanDeRoutes.Route::intervenant).containsExactly("inf.a");
        assertThat(videe.nonAffectees()).isEmpty();
    }

    @Test
    @DisplayName("refuse un ordre vide ou répété, un retrait sans destination, une fenêtre, un quart ou une compétence")
    void refus() {
        PlanDeRoutes plan = new PlanDeRoutes(List.of(route("inf.a", 2, 1)), List.of());
        ProblemeDeRoutes probleme = probleme();
        MatriceDeDeplacements matrice = matrice();
        assertThatThrownBy(() -> ModificationDeRoute.modifier(plan, probleme, matrice, "inf.a", null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("chacune une fois");
        assertThatThrownBy(() -> ModificationDeRoute.modifier(plan, probleme, matrice, "inf.a", List.of()))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ModificationDeRoute.modifier(plan, probleme, matrice, "inf.a",
                List.of(visite(2), visite(2)))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ModificationDeRoute.modifier(plan, probleme, matrice, "inf.a", List.of(visite(2))))
                .hasMessageContaining("qu'en entrant dans une autre");
        assertThatThrownBy(() -> ModificationDeRoute.modifier(plan, probleme, matrice, "inf.a",
                List.of(visite(2), visite(1), visite(3)))).hasMessageContaining("après sa fenêtre");
        assertThatThrownBy(() -> route("inf.b", 1, 2)).hasMessageContaining("dépasserait son quart");
        assertThatThrownBy(() -> route("inf.b", 4)).hasMessageContaining("compétences");
        assertThatThrownBy(() -> route("inf.z", 2)).hasMessageContaining("ne travaille pas ce jour-là");
        assertThatThrownBy(() -> route("inf.a", 7)).hasMessageContaining("relancez l'optimisation");
    }
}
