package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat des dépôts JPA de la signature électronique, sur SQL Server réel (US-609-h3, ADR-0229). */
@DisplayName("Dépôts JPA de la signature électronique sur SQL Server : contrat commun aux SGBD")
class DepotsDeLaSignatureElectroniqueJpaSurSqlServerTest extends ContratJpaSurSqlServer
        implements ContratDeLaSignatureElectronique {

    @Autowired private DepotReglesDeSignature regles;
    @Autowired private DepotDossiersDeSignature dossiers;
    @Autowired private DepotSceauxDeSignature sceaux;
    @Autowired private DepotSignaturesPersonnelles personnelles;
    @Autowired private DepotEvenementsDeSignature evenements;

    @Override
    public DepotReglesDeSignature depotDesRegles() {
        return regles;
    }

    @Override
    public DepotDossiersDeSignature depotDesDossiers() {
        return dossiers;
    }

    @Override
    public DepotSceauxDeSignature depotDesSceaux() {
        return sceaux;
    }

    @Override
    public DepotSignaturesPersonnelles depotDesSignaturesPersonnelles() {
        return personnelles;
    }

    @Override
    public DepotEvenementsDeSignature depotDesEvenements() {
        return evenements;
    }
}
