package ca.vinaitsolution.telesoin.domain.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ce que les plans d'un usager visent à un jour donné (critère 4.4, US-614, ADR-0217). */
@DisplayName("Plan en vigueur repris par un formulaire (US-614)")
class PlanEnVigueurTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final LocalDate JOUR = LocalDate.of(2026, 12, 11);
    private static final Instant LUNDI = Instant.parse("2026-12-07T15:00:00Z");
    private static final Instant MERCREDI = Instant.parse("2026-12-09T15:00:00Z");
    private static final Responsable INFIRMIERE = Responsable.intervenant("inf.roy", "Julie Roy");

    private static ElementDuPlan element(String problematique, String objectif, EtatDeLElement etat) {
        ElementDuPlan.Suivi suivi = new ElementDuPlan.Suivi(Optional.empty(),
                new ElementDuPlan.Resultats(Optional.empty(),
                        Optional.ofNullable(etat == EtatDeLElement.ATTEINT ? "Atteint" : null)),
                etat, Optional.ofNullable(etat == EtatDeLElement.CESSE ? "Hospitalisation" : null));
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention(problematique, Optional.empty(),
                objectif, "Visites"), List.of(INFIRMIERE), suivi);
    }

    private static VersionDuPlan version(int numero, LocalDate enVigueurLe, Instant enregistreeA,
                                         ElementDuPlan... elements) {
        return new VersionDuPlan(numero, new VersionDuPlan.Enregistrement(enVigueurLe, "inf.roy", enregistreeA),
                Optional.ofNullable(numero > 1 ? "Révision" : null), List.of(elements));
    }

    private static PlanDIntervention plan(VersionDuPlan... versions) {
        return PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, USAGER,
                new PlanDIntervention.Designation(new IdentifiantValeur(UUID.randomUUID()), "PII", null)),
                List.of(versions));
    }

    @Test
    @DisplayName("les éléments actifs des versions en vigueur, sans doublon, datés du plus récent enregistrement")
    void actifsEnVigueur() {
        PlanDIntervention pii = plan(
                version(1, JOUR.minusDays(30), LUNDI.minusSeconds(86_400 * 30),
                        element("Ancienne problématique", "Ancien objectif", EtatDeLElement.ACTIF)),
                version(2, JOUR.minusDays(4), LUNDI,
                        element("Risque de chute", "Se déplacer sans chute", EtatDeLElement.ACTIF),
                        element("Plaie au talon", "Cicatrisation", EtatDeLElement.ATTEINT),
                        element("Isolement", "Sortir une fois par semaine", EtatDeLElement.CESSE)),
                version(3, JOUR.plusDays(5), MERCREDI.plusSeconds(3600),
                        element("À venir", "Pas encore", EtatDeLElement.ACTIF)));
        PlanDIntervention pti = plan(version(1, JOUR.minusDays(2), MERCREDI,
                element("Risque de chute", "Se déplacer sans chute", EtatDeLElement.ACTIF),
                element("Douleur", "Douleur sous 4 sur 10", EtatDeLElement.ACTIF)));

        PlanEnVigueur lu = PlanEnVigueur.parmi(List.of(pii, pti), JOUR).orElseThrow();

        assertThat(lu.problematiques()).containsExactly("Risque de chute", "Douleur");
        assertThat(lu.objectifs()).containsExactly("Se déplacer sans chute", "Douleur sous 4 sur 10");
        assertThat(lu.arreteA()).isEqualTo(MERCREDI);
    }

    @Test
    @DisplayName("le plus récent enregistrement l'emporte quel que soit l'ordre des plans")
    void ordreDesPlans() {
        PlanDIntervention recent = plan(version(1, JOUR.minusDays(2), MERCREDI,
                element("Douleur", "Douleur sous 4 sur 10", EtatDeLElement.ACTIF)));
        PlanDIntervention ancien = plan(version(1, JOUR.minusDays(4), LUNDI,
                element("Risque de chute", "Se déplacer sans chute", EtatDeLElement.ACTIF)));

        assertThat(PlanEnVigueur.parmi(List.of(recent, ancien), JOUR).orElseThrow().arreteA()).isEqualTo(MERCREDI);
    }

    @Test
    @DisplayName("rien sans plan, sans version en vigueur, ou sans élément actif")
    void rien() {
        PlanDIntervention aVenir = plan(version(1, JOUR.plusDays(1), LUNDI,
                element("Douleur", "Douleur sous 4", EtatDeLElement.ACTIF)));
        PlanDIntervention clos = plan(version(1, JOUR.minusDays(1), LUNDI,
                element("Plaie", "Cicatrisation", EtatDeLElement.ATTEINT)));

        assertThat(PlanEnVigueur.parmi(List.of(), JOUR)).isEmpty();
        assertThat(PlanEnVigueur.parmi(List.of(aVenir, clos), JOUR)).isEmpty();
    }

    @Test
    @DisplayName("un plan en vigueur porte une problématique, un objectif et son instant; ses listes sont figées")
    void invariants() {
        assertThatThrownBy(() -> new PlanEnVigueur(null, List.of("O"), LUNDI)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins une problématique");
        assertThatThrownBy(() -> new PlanEnVigueur(List.of("P"), null, LUNDI)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PlanEnVigueur(List.of("P"), List.of("O"), null))
                .isInstanceOf(RegleMetierViolee.class);
        List<String> modifiable = new java.util.ArrayList<>(List.of("P"));
        PlanEnVigueur lu = new PlanEnVigueur(modifiable, List.of("O"), LUNDI);
        modifiable.add("Q");
        assertThat(lu.problematiques()).containsExactly("P");
    }
}
