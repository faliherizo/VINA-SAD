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

/**
 * Passation d'un plan dans un transfert de charge (critère 5.12, ADR-0058) : seuls les éléments actifs que porte
 * l'intervenant qui part changent de responsable, par une nouvelle version motivée; le reste du plan, et son
 * historique, demeurent.
 */
@DisplayName("Passation d'un plan d'intervention (critère 5.12)")
class PassationDuPlanTest {

    private static final IdentifiantValeur PTI = new IdentifiantValeur(UUID.randomUUID());
    private static final TypeDePlan TYPE = new TypeDePlan(PTI, "PTI", true,
            new TypeDePlan.Caracteres(false, false, Optional.empty()));
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant INSTANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final UUID PLAIE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID MOBILITE = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID NUTRITION = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final Responsable SORTANTE = Responsable.intervenant("inf.tremblay", "Julie Tremblay");
    private static final Responsable ENTRANTE = Responsable.intervenant("inf.gagnon", "Marie Gagnon");
    private static final Responsable EQUIPE = Responsable.equipe(UUID.randomUUID(), "Soins infirmiers SAD");
    private static final PlanDIntervention.Auteur COORDONNATRICE = new PlanDIntervention.Auteur("coord.roy", INSTANT);

    private static ElementDuPlan element(UUID cle, List<Responsable> responsables, EtatDeLElement etat) {
        ElementDuPlan.Resultats resultats = new ElementDuPlan.Resultats(Optional.empty(),
                Optional.ofNullable(etat == EtatDeLElement.ATTEINT ? "Plaie refermée" : null));
        return new ElementDuPlan(cle, new ElementDuPlan.Intention("Problématique", Optional.empty(), "Objectif",
                "Moyens"), responsables, new ElementDuPlan.Suivi(Optional.empty(), resultats, etat, Optional.empty()));
    }

    private static PlanDIntervention plan(LocalDate enVigueurLe, ElementDuPlan... elements) {
        return PlanDIntervention.ouvrir(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(),
                        IdentifiantEtablissement.capitaleNationale(), new IdentifiantUsager(UUID.randomUUID()),
                        new PlanDIntervention.Designation(PTI, "PTI de M. Gagnon", null)), TYPE,
                new PlanDIntervention.Contenu(enVigueurLe, null, List.of(elements)), COORDONNATRICE);
    }

    private static PlanDIntervention.Passation passation(String motif, LocalDate dateDEffet) {
        return new PlanDIntervention.Passation("inf.tremblay", ENTRANTE, dateDEffet, motif);
    }

    @Test
    @DisplayName("un élément actif que porte l'intervenante qui part passe à celle qui reçoit; l'équipe reste nommée")
    void elementActif() {
        PlanDIntervention plan = plan(JOUR, element(PLAIE, List.of(SORTANTE, EQUIPE), EtatDeLElement.ACTIF));
        assertThat(plan.estConfieA("inf.tremblay")).isTrue();
        assertThat(plan.estConfieA("inf.gagnon")).isFalse();

        VersionDuPlan version = plan.confier(TYPE, passation("Départ à la retraite", JOUR.plusDays(7)), COORDONNATRICE);

        assertThat(version.numero()).isEqualTo(2);
        assertThat(version.enVigueurLe()).isEqualTo(JOUR.plusDays(7));
        assertThat(version.auteur()).isEqualTo("coord.roy");
        assertThat(version.motif()).contains("Transfert de charge à Marie Gagnon : Départ à la retraite");
        assertThat(version.element(PLAIE).orElseThrow().responsables()).containsExactly(ENTRANTE, EQUIPE);
        assertThat(plan.estConfieA("inf.tremblay")).isFalse();
        assertThat(plan.premiere().element(PLAIE).orElseThrow().responsables()).containsExactly(SORTANTE, EQUIPE);
    }

    @Test
    @DisplayName("un élément atteint garde qui le portait; un élément d'un autre responsable reste tel quel")
    void elementsNonConfies() {
        PlanDIntervention plan = plan(JOUR, element(PLAIE, List.of(SORTANTE), EtatDeLElement.ACTIF),
                element(MOBILITE, List.of(SORTANTE), EtatDeLElement.ATTEINT),
                element(NUTRITION, List.of(EQUIPE), EtatDeLElement.ACTIF));

        VersionDuPlan version = plan.confier(TYPE, passation("Répartition", JOUR), COORDONNATRICE);

        assertThat(version.element(MOBILITE).orElseThrow().responsables()).containsExactly(SORTANTE);
        assertThat(version.element(NUTRITION).orElseThrow().responsables()).containsExactly(EQUIPE);
        assertThat(version.element(PLAIE).orElseThrow().responsables()).containsExactly(ENTRANTE);
        assertThat(element(MOBILITE, List.of(SORTANTE), EtatDeLElement.ATTEINT).estConfieA("inf.tremblay")).isFalse();
    }

    @Test
    @DisplayName("si l'intervenante qui reçoit était déjà nommée, celle qui part se retire simplement")
    void entranteDejaNommee() {
        PlanDIntervention plan = plan(JOUR, element(PLAIE, List.of(SORTANTE, ENTRANTE), EtatDeLElement.ACTIF));
        VersionDuPlan version = plan.confier(TYPE, passation("Répartition", JOUR), COORDONNATRICE);
        assertThat(version.element(PLAIE).orElseThrow().responsables()).containsExactly(ENTRANTE);
    }

    @Test
    @DisplayName("la version ne recule pas devant la date de la version précédente")
    void dateDEffetAnterieure() {
        PlanDIntervention plan = plan(JOUR.plusDays(10), element(PLAIE, List.of(SORTANTE), EtatDeLElement.ACTIF));
        VersionDuPlan version = plan.confier(TYPE, passation("Répartition", JOUR), COORDONNATRICE);
        assertThat(version.enVigueurLe()).isEqualTo(JOUR.plusDays(10));
    }

    @Test
    @DisplayName("un motif trop long pour une version est abrégé, sans refuser la passation")
    void motifAbrege() {
        PlanDIntervention plan = plan(JOUR, element(PLAIE, List.of(SORTANTE), EtatDeLElement.ACTIF));
        VersionDuPlan version = plan.confier(TYPE, passation("x".repeat(600), JOUR), COORDONNATRICE);
        assertThat(version.motif().orElseThrow()).hasSize(PlanDIntervention.MOTIF_DE_VERSION_MAXIMUM).endsWith("…");
    }

    @Test
    @DisplayName("un plan qui ne confie rien à l'intervenante qui part ne reçoit pas de version")
    void rienAConfier() {
        PlanDIntervention plan = plan(JOUR, element(PLAIE, List.of(EQUIPE), EtatDeLElement.ACTIF));
        assertThatThrownBy(() -> plan.confier(TYPE, passation("Répartition", JOUR), COORDONNATRICE))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucun élément actif");
        assertThat(plan.versions()).hasSize(1);
    }

    @Test
    @DisplayName("une passation va d'un intervenant à un autre, avec une date d'effet et un motif")
    void passationIncomplete() {
        assertThatThrownBy(() -> new PlanDIntervention.Passation(null, ENTRANTE, JOUR, "m"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("d'un intervenant à un autre");
        assertThatThrownBy(() -> new PlanDIntervention.Passation(" ", ENTRANTE, JOUR, "m"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PlanDIntervention.Passation("inf.tremblay", null, JOUR, "m"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PlanDIntervention.Passation("inf.tremblay", EQUIPE, JOUR, "m"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PlanDIntervention.Passation("inf.tremblay", ENTRANTE, null, "m"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("date d'effet et un motif");
        assertThatThrownBy(() -> new PlanDIntervention.Passation("inf.tremblay", ENTRANTE, JOUR, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PlanDIntervention.Passation("inf.tremblay", ENTRANTE, JOUR, "  "))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un élément qui n'est pas confié à l'intervenante qui part est rendu tel quel")
    void elementIntact() {
        ElementDuPlan element = element(PLAIE, List.of(EQUIPE), EtatDeLElement.ACTIF);
        assertThat(element.confier("inf.tremblay", ENTRANTE)).isSameAs(element);
    }
}
