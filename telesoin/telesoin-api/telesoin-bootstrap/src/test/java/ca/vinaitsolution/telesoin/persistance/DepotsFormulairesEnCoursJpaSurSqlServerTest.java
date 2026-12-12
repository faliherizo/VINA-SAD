package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DepotRetraitsDeVersionsJpa;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des formulaires en cours, de leurs retraits et corrections, sur SQL Server réel (US-609-h2, ADR-0229). */
@DisplayName("Dépôts JPA des formulaires en cours, de leurs retraits et corrections sur SQL Server : contrat commun aux SGBD")
class DepotsFormulairesEnCoursJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesFormulairesEnCours {

    @Autowired private DepotSaisiesEnCours depotDesSaisiesEnCours;
    @Autowired private DepotRetraitsDeVersionsJpa depotDesRetraitsDeVersions;
    @Autowired private DepotCorrectionsDeFiches depotDesCorrectionsDeFiches;
    @Autowired private LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer;

    @Override
    public DepotSaisiesEnCours depotDesSaisiesEnCours() {
        return depotDesSaisiesEnCours;
    }

    @Override
    public DepotRetraitsDeVersionsJpa depotDesRetraitsDeVersions() {
        return depotDesRetraitsDeVersions;
    }

    @Override
    public DepotCorrectionsDeFiches depotDesCorrectionsDeFiches() {
        return depotDesCorrectionsDeFiches;
    }

    @Override
    public LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer() {
        return lectureDesBrouillonsATerminer;
    }
}
