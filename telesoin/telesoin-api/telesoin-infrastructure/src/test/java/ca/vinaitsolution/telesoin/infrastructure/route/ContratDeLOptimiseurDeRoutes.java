package ca.vinaitsolution.telesoin.infrastructure.route;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link PlanDeRoutes.Optimiseur} (critères 6.2 et 6.7, ADR-0097, US-651) : une visite faisable se
 * place dans sa fenêtre chez une intervenante compétente; une visite qu'aucune ne peut faire est signalée avec sa
 * raison, jamais perdue; un optimiseur injoignable le dit par une erreur typée. Interface à méthodes par défaut : un
 * même exécuteur joue aussi le contrat du moteur d'itinéraires.
 */
public interface ContratDeLOptimiseurDeRoutes {

    Coordonnees DEPART = new Coordonnees(48.4489, -68.5230);
    Coordonnees VISITE = new Coordonnees(48.4300, -68.5400);
    Instant HUIT_HEURES = Instant.parse("2026-11-24T13:00:00Z");
    IdentifiantValeur INHALOTHERAPIE = new IdentifiantValeur(UUID.fromString("0b7c8f6e-6a51-4c1f-9d6e-2f3a4b5c6d7e"));

    /** L'optimiseur, joignable. */
    PlanDeRoutes.Optimiseur optimiseur();

    /** Le même optimiseur, injoignable. */
    PlanDeRoutes.Optimiseur optimiseurInjoignable();

    /** Le calcul des matrices qui accompagne l'optimiseur. */
    MatriceDeDeplacements.Calcul calculDesMatrices();

    private static ProblemeDeRoutes.Arret visite(Set<IdentifiantValeur> competences) {
        return new ProblemeDeRoutes.Arret(UUID.randomUUID(), VISITE, Duration.ofMinutes(45),
                HUIT_HEURES.plus(Duration.ofHours(1)), HUIT_HEURES.plus(Duration.ofHours(3)), competences, 50,
                Optional.empty());
    }

    private static ProblemeDeRoutes probleme(List<ProblemeDeRoutes.Arret> arrets) {
        return new ProblemeDeRoutes(LocalDate.of(2026, 11, 24), List.of(new ProblemeDeRoutes.Ressource("inf.tremblay",
                DEPART, DEPART, HUIT_HEURES, HUIT_HEURES.plus(Duration.ofHours(8)), Set.of())), arrets);
    }

    @Test
    @DisplayName("contrat : une visite faisable se place dans sa fenêtre; une visite impossible est signalée, non perdue")
    default void placementEtSignalement() {
        ProblemeDeRoutes.Arret faisable = visite(Set.of());
        ProblemeDeRoutes.Arret impossible = visite(Set.of(INHALOTHERAPIE));
        ProblemeDeRoutes probleme = probleme(List.of(faisable, impossible));

        PlanDeRoutes plan = optimiseur().optimiser(probleme, calculDesMatrices().entre(probleme.points()));

        assertThat(plan.nonAffectees()).containsExactly(new PlanDeRoutes.NonAffectee(impossible.occurrence(),
                RaisonDeNonAffectation.AUCUN_INTERVENANT_COMPETENT));
        assertThat(plan.routes()).flatExtracting(PlanDeRoutes.Route::etapes).singleElement().satisfies(etape -> {
            assertThat(etape.occurrence()).isEqualTo(faisable.occurrence());
            assertThat(etape.arrivee()).isBetween(faisable.debut(), faisable.fin());
        });
    }

    @Test
    @DisplayName("contrat : un optimiseur injoignable le dit par une erreur typée")
    default void injoignable() {
        ProblemeDeRoutes probleme = probleme(List.of(visite(Set.of())));
        MatriceDeDeplacements matrice = calculDesMatrices().entre(probleme.points());

        assertThatThrownBy(() -> optimiseurInjoignable().optimiser(probleme, matrice))
                .isInstanceOf(MoteurDeRoutesIndisponible.class);
    }
}
