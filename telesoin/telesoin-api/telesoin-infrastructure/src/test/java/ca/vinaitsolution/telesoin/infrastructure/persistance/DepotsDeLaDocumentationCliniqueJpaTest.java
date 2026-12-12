package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Seul un refus d'index unique devient un refus métier (ADR-0229) : une clé étrangère manquante est une erreur de
 * programmation, qui remonte telle quelle. La traduction de l'unicité, elle, est éprouvée sur les deux SGBD par les
 * contrats des gabarits de plan et des plans d'intervention.
 */
@DisplayName("Dépôts JPA de la documentation clinique : un refus autre que l'unicité remonte tel quel")
class DepotsDeLaDocumentationCliniqueJpaTest {

    private static final Instant LE = Instant.parse("2026-12-01T14:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-DOC");
    private static final DataIntegrityViolationException CLE_ETRANGERE =
            new DataIntegrityViolationException("clé étrangère", new SQLException("absente", "23503"));

    @Test
    @DisplayName("un gabarit de plan qui cite un établissement absent remonte le refus d'intégrité")
    void gabaritSansEtablissement() {
        GabaritsDePlanRepository gabarits = mock(GabaritsDePlanRepository.class);
        when(gabarits.saveAndFlush(any())).thenThrow(CLE_ETRANGERE);
        GabaritDePlan gabarit = GabaritDePlan.definir(UUID.randomUUID(), ICI, "pti", new GabaritDePlan.Definition(
                new GabaritDePlan.Presentation(Libelles.francais("PTI"), Optional.empty(), true), List.of(
                        new SectionDuGabarit("besoins", Libelles.francais("Besoins"), NatureDeSection.ELEMENTS, false,
                                List.of(new ChampDuGabarit("echeance", Libelles.francais("Échéance"),
                                        NatureDeChamp.DATE, true)), Optional.empty()))), Optional.empty(),
                new SignatureDeVersion("pilote", LE));

        assertThatThrownBy(() -> new DepotGabaritsDePlanJpa(gabarits, mock(ActivationsDeGabaritsRepository.class))
                .definir(gabarit)).isSameAs(CLE_ETRANGERE);
    }

    @Test
    @DisplayName("une version de plan qui cite un plan absent remonte le refus d'intégrité")
    void versionSansPlan() {
        VersionsDesPlans versions = mock(VersionsDesPlans.class);
        VersionDuPlan version = new VersionDuPlan(1, new VersionDuPlan.Enregistrement(LocalDate.of(2026, 12, 1),
                "inf.roy", LE), Optional.empty(), List.of(new ElementDuPlan(UUID.randomUUID(),
                new ElementDuPlan.Intention("Chute", Optional.empty(), "Marcher", "Exercices"), List.of(),
                new ElementDuPlan.Suivi(Optional.empty(), null, EtatDeLElement.ACTIF, Optional.empty()))));
        PlanDIntervention plan = PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(),
                ICI, new IdentifiantUsager(UUID.randomUUID()), new PlanDIntervention.Designation(
                new IdentifiantValeur(UUID.randomUUID()), "Plan", Optional.empty())), List.of(version));
        doThrow(CLE_ETRANGERE).when(versions).inserer(plan, version);

        assertThatThrownBy(() -> new DepotPlansDInterventionJpa(mock(PlansDInterventionRepository.class), versions,
                mock(VersionsDesPlansRepository.class)).ajouterVersion(plan, version)).isSameAs(CLE_ETRANGERE);
    }
}
