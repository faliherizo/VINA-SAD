package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des ports de la facturation des usagers sur SQL Server réel (US-630, ADR-0250, Liquibase 386 / 387). */
@DisplayName("Facturation des usagers sur SQL Server : contrat commun aux SGBD (US-630)")
class FacturationDesUsagersJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaFacturationDesUsagers {

    @Autowired private DepotGrillesDePrix depotDesGrilles;
    @Autowired private DepotTypesDeSuivi depotDesTypes;
    @Autowired private DepotRelevesClos depotDesReleves;
    @Autowired private DepotAvoirs depotDesAvoirs;
    @Autowired private SuivisDuMois suivisDuMois;

    @Override
    public DepotGrillesDePrix depotDesGrilles() {
        return depotDesGrilles;
    }

    @Override
    public DepotTypesDeSuivi depotDesTypes() {
        return depotDesTypes;
    }

    @Override
    public DepotRelevesClos depotDesReleves() {
        return depotDesReleves;
    }

    @Override
    public DepotAvoirs depotDesAvoirs() {
        return depotDesAvoirs;
    }

    @Override
    public SuivisDuMois suivisDuMois() {
        return suivisDuMois;
    }
}
