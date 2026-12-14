package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des lectures étroites JPA des demandes et des plans sur Oracle réel (ADR-0229). */
@DisplayName("Lectures étroites JPA des demandes et des plans sur Oracle : contrat commun aux SGBD")
class LecturesEtroitesDesDemandesEtDesPlansJpaSurOracleTest extends ContratJpaSurOracle
        implements ContratDesLecturesEtroitesDesDemandesEtDesPlans {

    @Autowired private DepotDemandes demandes;

    @Override
    public DepotDemandes depotDesDemandes() {
        return demandes;
    }

    @Autowired private AutorisationsDesServices autorisations;

    @Override
    public AutorisationsDesServices autorisationsDesServices() {
        return autorisations;
    }

    @Autowired private RattachementsDeLUsager rattachements;

    @Override
    public RattachementsDeLUsager rattachementsDeLUsager() {
        return rattachements;
    }
}
