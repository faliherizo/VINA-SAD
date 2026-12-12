package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** US-643 — le contrat {@link ContratDeLActivation} sur PostgreSQL réel. */
@AutoConfigureMockMvc
@DisplayName("Activation du compte du portail par HTTP, sur PostgreSQL (US-643)")
class ActivationSurPostgresTest extends SurPostgresReel implements ContratDeLActivation {

    @Autowired private MockMvc mvc;
    @Autowired private CalculTotp calcul;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    private String ici;
    private String ailleurs;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement().code();
        ailleurs = nouvelEtablissement().code();
    }

    @Override
    public MockMvc mvc() {
        return mvc;
    }

    @Override
    public String etablissement() {
        return ici;
    }

    @Override
    public String autreEtablissement() {
        return ailleurs;
    }

    @Override
    public CalculTotp calculTotp() {
        return calcul;
    }

    @Override
    public void faireEchoir(String invitation) {
        Instant passe = Instant.now().minus(Duration.ofHours(1));
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> jdbc.update(
                "update invitation_au_portail_usager set emise_a = ?, echeance = ? where identifiant = ?",
                Timestamp.from(passe.minus(Duration.ofHours(72))), Timestamp.from(passe),
                UUID.fromString(invitation)));
    }
}
