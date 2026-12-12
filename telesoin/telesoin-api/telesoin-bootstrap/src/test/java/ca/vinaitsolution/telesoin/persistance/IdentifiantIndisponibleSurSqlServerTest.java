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
 * US-648 — le contrat {@link ContratDeLIdentifiantIndisponible} sur SQL Server 2022 réel, l'API entière sous le compte
 * de l'application soumis à la Security Policy : la vérification d'unicité traverse le cloisonnement, le refus non.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Identifiant indisponible, le même refus d'un établissement à l'autre, sur SQL Server (US-648)")
class IdentifiantIndisponibleSurSqlServerTest extends SurSqlServerReel implements ContratDeLIdentifiantIndisponible {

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
    public String etablissement() {
        return "SQ-CN";
    }

    @Override
    public String autreEtablissement() {
        return "SQ-AT";
    }
}
