package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DepotMessagesDInterfaceJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsDeFacturationJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.SourcesICLSCJpa;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des requêtes analytiques réécrites en HQL 6 au lot h-12b, sur SQL Server réel (US-609-h12b, ADR-0229,
 * ADR-0259) : journal et bilan des flux d'interface, statistiques à I-CLSC, faits du rapprochement des factures — mêmes
 * valeurs exactes sur les deux SGBD. Les adaptateurs sont essayés tels quels, sans le journal d'utilisation qui les
 * enveloppe en service.
 */
@DisplayName("Requêtes analytiques en HQL 6 sur SQL Server : contrat commun aux SGBD")
class RequetesAnalytiquesEnHqlSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDesRequetesAnalytiquesEnHql {

    @Autowired private DepotMessagesDInterfaceJpa messages;
    @Autowired private SourcesICLSCJpa sources;
    @Autowired private FaitsDeFacturationJpa faits;
    @Autowired private DepotPartenaires partenaires;
    @Autowired private DepotMandats mandats;

    @Override
    public DepotMessagesDInterface depotDesMessages() {
        return messages;
    }

    @Override
    public SourcesICLSC sourcesICLSC() {
        return sources;
    }

    @Override
    public FaitsDeFacturation faitsDeFacturation() {
        return faits;
    }

    @Override
    public ServicesConnus servicesConnus() {
        return faits;
    }

    @Override
    public DepotPartenaires depotDesPartenaires() {
        return partenaires;
    }

    @Override
    public DepotMandats depotDesMandats() {
        return mandats;
    }
}
