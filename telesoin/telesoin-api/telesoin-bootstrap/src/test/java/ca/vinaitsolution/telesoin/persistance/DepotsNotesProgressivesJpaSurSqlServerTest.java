package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA des notes progressives, de leurs gabarits, retraits et addenda, sur SQL Server réel (US-609-h2, ADR-0229). */
@DisplayName("Dépôts JPA des notes progressives, de leurs gabarits, retraits et addenda sur SQL Server : contrat commun aux SGBD")
class DepotsNotesProgressivesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesNotesProgressives {

    @Autowired private DepotBrouillonsDeNotes depotDesBrouillonsDeNotes;
    @Autowired private DepotGabaritsDeNotes depotDesGabaritsDeNotes;
    @Autowired private DepotRetraitsDeGabarits depotDesRetraitsDeGabarits;
    @Autowired private DepotInterventions depotDesInterventions;
    @Autowired private LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer;

    @Override
    public DepotBrouillonsDeNotes depotDesBrouillonsDeNotes() {
        return depotDesBrouillonsDeNotes;
    }

    @Override
    public DepotGabaritsDeNotes depotDesGabaritsDeNotes() {
        return depotDesGabaritsDeNotes;
    }

    @Override
    public DepotRetraitsDeGabarits depotDesRetraitsDeGabarits() {
        return depotDesRetraitsDeGabarits;
    }

    @Override
    public DepotInterventions depotDesInterventions() {
        return depotDesInterventions;
    }

    @Override
    public LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer() {
        return lectureDesBrouillonsATerminer;
    }
}
