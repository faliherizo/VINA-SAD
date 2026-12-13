package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-647 — le contrat {@link ContratDuCompteEtDeLaFusion} sur SQL Server 2022 réel, l'API entière sous le compte de
 * l'application soumis à la Security Policy, entre les deux établissements de la cohorte de démonstration.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Compte de l'usager et fusion de dossiers par HTTP, sur SQL Server (US-647)")
class CompteEtFusionSurSqlServerTest extends SurSqlServerReel implements ContratDuCompteEtDeLaFusion {

    @Autowired private MockMvc mvc;
    @Autowired private DepotDoublonsDUsagers doublons;
    @Autowired private DepotConsentements consentements;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @DynamicPropertySource
    static void brancher(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissement() {
        return "SQ-CN";
    }

    @Override
    public String autreEtablissement() {
        return "SQ-AT";
    }

    @Override
    public DepotDoublonsDUsagers doublons() {
        return doublons;
    }

    @Override
    public DepotConsentements consentements() {
        return consentements;
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnement;
    }
}
