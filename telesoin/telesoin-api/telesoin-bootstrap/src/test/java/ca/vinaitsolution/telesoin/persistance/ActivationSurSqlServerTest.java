package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-643 — le contrat {@link ContratDeLActivation} sur SQL Server 2022 réel, l'API entière sous le compte de
 * l'application soumis à la Security Policy, entre les deux établissements de la cohorte de démonstration.
 */
@SpringBootTest(properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@AutoConfigureMockMvc
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Activation du compte du portail par HTTP, sur SQL Server (US-643)")
class ActivationSurSqlServerTest extends SurSqlServerReel implements ContratDeLActivation {

    @Autowired private MockMvc mvc;
    @Autowired private CalculTotp calcul;
    @Autowired private JdbcTemplate jdbcDeLApplication;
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
    public CalculTotp calculTotp() {
        return calcul;
    }

    @Override
    public void faireEchoir(String invitation) {
        Instant passe = Instant.now().minus(Duration.ofHours(1));
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbcDeLApplication.update(
                "update invitation_au_portail_usager set emise_a = ?, echeance = ? where identifiant = ?",
                Timestamp.from(passe.minus(Duration.ofHours(72))), Timestamp.from(passe), invitation));
    }
}
