package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-641 — le contrat {@link ContratDuCompteDUsagerHorsEcran} sur SQL Server 2022 réel, l'API entière sous le compte
 * de l'application soumis à la Security Policy, dans l'établissement de la cohorte de démonstration.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Compte d'usager refusé à l'écran des comptes, sur SQL Server (US-641)")
class CompteDUsagerHorsEcranSurSqlServerTest extends SurSqlServerReel implements ContratDuCompteDUsagerHorsEcran {

    @Autowired private MockMvc mvc;

    @DynamicPropertySource
    static void brancher(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissementDeLAdministration() {
        return "SQ-CN";
    }
}
