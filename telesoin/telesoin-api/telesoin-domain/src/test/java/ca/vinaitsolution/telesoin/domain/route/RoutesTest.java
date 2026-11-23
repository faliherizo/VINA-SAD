package ca.vinaitsolution.telesoin.domain.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le domaine des routes (critères 6.1 à 6.7, ADR-0062) : ce que chaque valeur exige, et pourquoi une visite reste. */
@DisplayName("Domaine des routes (ADR-0062)")
class RoutesTest {

    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.5230);
    private static final Instant HUIT = Instant.parse("2026-11-24T13:00:00Z");
    private static final Instant SEIZE = HUIT.plus(Duration.ofHours(8));
    private static final IdentifiantValeur PLAIE = new IdentifiantValeur(UUID.randomUUID());
    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);

    private static ProblemeDeRoutes.Ressource ressource(String compte, Set<IdentifiantValeur> competences) {
        return new ProblemeDeRoutes.Ressource(compte, CLSC, CLSC, HUIT, SEIZE, competences);
    }

    private static ProblemeDeRoutes.Arret arret(Instant debut, Instant fin, Set<IdentifiantValeur> competences,
                                                String verrou) {
        return new ProblemeDeRoutes.Arret(UUID.randomUUID(), CLSC, Duration.ofMinutes(45), debut, fin, competences, 50,
                Optional.ofNullable(verrou));
    }

    @Test
    @DisplayName("coordonnées et adresse normalisée : bornes, casse, espaces, longueur")
    void valeurs() {
        assertThatThrownBy(() -> new Coordonnees(91, 0)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Coordonnees(-91, 0)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Coordonnees(Double.NaN, 0)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Coordonnees(0, 181)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Coordonnees(0, -181)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Coordonnees(0, Double.NaN)).isInstanceOf(RegleMetierViolee.class);
        assertThat(new AdresseNormalisee("  12,   RUE des Érables ").valeur()).isEqualTo("12, rue des érables");
        assertThatThrownBy(() -> new AdresseNormalisee(null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AdresseNormalisee(" ")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new AdresseNormalisee("x".repeat(301))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le problème numérote ses points et refuse doublons et verrous vers un absent")
    void probleme() {
        ProblemeDeRoutes.Arret visite = arret(HUIT, SEIZE, Set.of(), "inf.a");
        ProblemeDeRoutes.Arret libre = arret(HUIT, SEIZE, Set.of(), null);
        ProblemeDeRoutes probleme = new ProblemeDeRoutes(MARDI, List.of(ressource("inf.a", Set.of()),
                ressource("inf.b", Set.of())), List.of(visite));
        assertThat(probleme.points()).hasSize(5);
        assertThat(probleme.rangDuDepart(1)).isEqualTo(2);
        assertThat(probleme.rangDeLArret(0)).isEqualTo(4);
        assertThat(new ProblemeDeRoutes(MARDI, null, null).arrets()).isEmpty();
        assertThatThrownBy(() -> new ProblemeDeRoutes(null, List.of(), List.of())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes(MARDI, List.of(ressource("inf.a", Set.of()),
                ressource("inf.a", Set.of())), List.of())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes(MARDI, List.of(), List.of(libre, libre)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("qu'une fois");
        assertThatThrownBy(() -> new ProblemeDeRoutes(MARDI, List.of(ressource("inf.b", Set.of())), List.of(visite)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("inf.a");
    }

    @Test
    @DisplayName("ressources et arrêts exigent ce qu'il faut pour être routés")
    void invariants() {
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource(null, CLSC, CLSC, HUIT, SEIZE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource(" ", CLSC, CLSC, HUIT, SEIZE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource("a", null, CLSC, HUIT, SEIZE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource("a", CLSC, null, HUIT, SEIZE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource("a", CLSC, CLSC, null, SEIZE, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource("a", CLSC, CLSC, HUIT, null, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Ressource("a", CLSC, CLSC, SEIZE, HUIT, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(new ProblemeDeRoutes.Ressource("a", CLSC, CLSC, HUIT, SEIZE, null).competences()).isEmpty();
        UUID id = UUID.randomUUID();
        Duration duree = Duration.ofMinutes(10);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(null, CLSC, duree, HUIT, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, null, duree, HUIT, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, null, HUIT, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, Duration.ZERO, HUIT, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree.negated(), HUIT, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree, null, SEIZE, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree, HUIT, null, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree, SEIZE, HUIT, null, 1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree, HUIT, SEIZE, null, -1, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ProblemeDeRoutes.Arret(id, CLSC, duree, HUIT, SEIZE, null, 101, null))
                .isInstanceOf(RegleMetierViolee.class);
        ProblemeDeRoutes.Arret libre = new ProblemeDeRoutes.Arret(id, CLSC, duree, HUIT, SEIZE, null, 0, null);
        assertThat(libre.verrou()).isEmpty();
        assertThat(libre.competences()).isEmpty();
    }

    @Test
    @DisplayName("la raison d'une visite restée : compétence, quart ou place; un verrou restreint aux siens")
    void raisons() {
        ProblemeDeRoutes probleme = new ProblemeDeRoutes(MARDI, List.of(ressource("inf.a", Set.of(PLAIE)),
                ressource("inf.b", Set.of())), List.of());
        assertThat(probleme.raison(arret(HUIT, SEIZE, Set.of(new IdentifiantValeur(UUID.randomUUID())), null)))
                .isEqualTo(RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT);
        assertThat(probleme.raison(arret(SEIZE.plusSeconds(60), SEIZE.plusSeconds(3600), Set.of(), null)))
                .isEqualTo(RaisonDeNonAffectation.HORS_DES_QUARTS);
        assertThat(probleme.raison(arret(HUIT.minusSeconds(7200), HUIT.minusSeconds(3600), Set.of(), null)))
                .isEqualTo(RaisonDeNonAffectation.HORS_DES_QUARTS);
        assertThat(probleme.raison(arret(HUIT, SEIZE, Set.of(), null))).isEqualTo(RaisonDeNonAffectation.PLUS_DE_PLACE);
        assertThat(probleme.raison(arret(HUIT, SEIZE, Set.of(PLAIE), "inf.b")))
                .isEqualTo(RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT);
        assertThat(RaisonDeNonAffectation.LIEU_INTROUVABLE.enClair()).contains("localisée");
    }

    @Test
    @DisplayName("matrice carrée de même taille; plan et totaux; version de plan exigeante")
    void matricePlanVersion() {
        MatriceDeDeplacements matrice = new MatriceDeDeplacements(new long[][] {{0, 5}, {6, 0}},
                new long[][] {{0, 50}, {60, 0}});
        assertThat(matrice.taille()).isEqualTo(2);
        assertThat(matrice.duree(1, 0)).isEqualTo(6);
        assertThat(matrice.distance(0, 1)).isEqualTo(50);
        assertThatThrownBy(() -> new MatriceDeDeplacements(null, new long[0][0])).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MatriceDeDeplacements(new long[0][0], null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MatriceDeDeplacements(new long[1][1], new long[2][2]))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MatriceDeDeplacements(new long[][] {{0, 1}, {0}}, new long[][] {{0, 1}, {0, 1}}))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new MatriceDeDeplacements(new long[][] {{0, 1}, {0, 1}}, new long[][] {{0, 1}, {0}}))
                .isInstanceOf(RegleMetierViolee.class);

        PlanDeRoutes.Route route = new PlanDeRoutes.Route("inf.a", List.of(new PlanDeRoutes.Etape(UUID.randomUUID(),
                HUIT, HUIT.plusSeconds(2700), 300, 2000)), 400, 2500);
        assertThat(route.distanceTotale()).isEqualTo(4500);
        assertThat(route.trajetTotal()).isEqualTo(700);
        UUID restee = UUID.randomUUID();
        PlanDeRoutes plan = new PlanDeRoutes(List.of(route),
                List.of(new PlanDeRoutes.NonAffectee(restee, RaisonDeNonAffectation.PLUS_DE_PLACE)));
        assertThat(plan.nonAffectees()).extracting(PlanDeRoutes.NonAffectee::occurrence).containsExactly(restee);

        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        UUID id = UUID.randomUUID();
        VersionDePlan.Origine opti = VersionDePlan.Origine.OPTIMISATION;
        assertThat(new VersionDePlan(id, ici, equipe, MARDI, 1, opti, "pilote", HUIT, "  ", plan).motif()).isNull();
        assertThat(new VersionDePlan(id, ici, equipe, MARDI, 2, VersionDePlan.Origine.REAFFECTATION, "pilote", HUIT,
                " Absence ", plan).motif()).isEqualTo("Absence");
        assertThat(new VersionDePlan(id, ici, equipe, MARDI, 1, opti, "pilote", HUIT, null, plan).motif()).isNull();
        assertThat(VersionDePlan.Origine.RELANCE.enClair()).contains("Relance");
        assertThatThrownBy(() -> new VersionDePlan(null, ici, equipe, MARDI, 1, opti, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, null, equipe, MARDI, 1, opti, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, null, MARDI, 1, opti, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, null, 1, opti, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 1, null, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 1, opti, "p", null, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 1, opti, "p", HUIT, null, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 0, opti, "p", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 1, opti, null, HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new VersionDePlan(id, ici, equipe, MARDI, 1, opti, " ", HUIT, null, plan))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
