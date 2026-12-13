package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotMandats;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Contrat des dépôts JPA de la facturation des partenaires, sur SQL Server réel (US-609-h6, ADR-0229) : tarifs,
 * factures et leurs lignes, décisions, services facturés, formats d'import et grilles tarifaires, chaque appel sous la
 * portée de l'établissement qu'il vise.
 */
@DisplayName("Dépôts JPA de la facturation des partenaires sur SQL Server : contrat commun aux SGBD")
class DepotsDeLaFacturationDesPartenairesJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaFacturationDesPartenaires {

    @Autowired private DepotPartenaires depotDesPartenaires;
    @Autowired private DepotMandats depotDesMandats;
    @Autowired private DepotFactures depotDesFactures;
    @Autowired private DepotTarifs depotDesTarifs;
    @Autowired private ServicesFactures servicesFactures;
    @Autowired private DepotFormatsDeFacture depotDesFormats;
    @Autowired private DepotGrillesTarifaires depotDesGrilles;

    @Override
    public DepotPartenaires depotDesPartenaires() {
        return depotDesPartenaires;
    }

    @Override
    public DepotMandats depotDesMandats() {
        return depotDesMandats;
    }

    @Override
    public DepotFactures depotDesFactures() {
        return depotDesFactures;
    }

    @Override
    public DepotTarifs depotDesTarifs() {
        return depotDesTarifs;
    }

    @Override
    public ServicesFactures servicesFactures() {
        return servicesFactures;
    }

    @Override
    public DepotFormatsDeFacture depotDesFormats() {
        return depotDesFormats;
    }

    @Override
    public DepotGrillesTarifaires depotDesGrilles() {
        return depotDesGrilles;
    }
}
