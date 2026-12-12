package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des plans d'intervention et du ciblage de leurs types, sur PostgreSQL réel (US-609-h2, ADR-0229). */
@DisplayName("Dépôts JPA des plans d'intervention et du ciblage de leurs types sur PostgreSQL : contrat commun aux SGBD")
class DepotsPlansDInterventionJpaSurPostgresTest extends ContratJpaSurPostgres
        implements ContratDesPlansDIntervention {

    @Autowired private DepotPlansDIntervention depotDesPlans;
    @Autowired private DepotCiblagesDesTypesDePlan depotDesCiblages;

    @Override
    public DepotPlansDIntervention depotDesPlans() {
        return depotDesPlans;
    }

    @Override
    public DepotCiblagesDesTypesDePlan depotDesCiblages() {
        return depotDesCiblages;
    }
}
