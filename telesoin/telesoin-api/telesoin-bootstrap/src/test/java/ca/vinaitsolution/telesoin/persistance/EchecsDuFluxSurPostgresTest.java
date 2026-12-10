package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import ca.vinaitsolution.telesoin.application.analytique.TentativesDuFlux;
import ca.vinaitsolution.telesoin.infrastructure.analytique.ContratDesEchecsDuFlux;
import ca.vinaitsolution.telesoin.infrastructure.journal.EmpreinteSha256;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxJdbc;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les échecs du flux analytique partagés, sur PostgreSQL réel (critère 11.3, Devis 17.5; ADR-0210) : même contrat
 * que ceux de l'instance, et un frein commun à deux instances qui ne partagent que la base.
 */
@DisplayName("Échecs du flux analytique partagés, sur PostgreSQL")
class EchecsDuFluxSurPostgresTest extends SurPostgresReel implements ContratDesEchecsDuFlux {

    @Autowired private JdbcTemplate jdbc;

    @Override
    public EchecsDuFlux echecs() {
        return new EchecsDuFluxJdbc(jdbc);
    }

    @Test
    @DisplayName("cinq échecs constatés en alternance par deux instances freinent le compte sur l'une et l'autre")
    void freinCommunADeuxInstances() {
        TentativesDuFlux instanceA = new TentativesDuFlux(new EchecsDuFluxJdbc(jdbc), new EmpreinteSha256(),
                Clock.systemUTC());
        TentativesDuFlux instanceB = new TentativesDuFlux(new EchecsDuFluxJdbc(jdbc), new EmpreinteSha256(),
                Clock.systemUTC());
        String compte = "bi_essai_" + UUID.randomUUID().toString().substring(0, 8);

        for (int essai = 0; essai < 5; essai++) {
            (essai % 2 == 0 ? instanceA : instanceB).echec(compte);
        }

        assertThat(instanceA.attente(compte)).hasValueSatisfying(attente ->
                assertThat(attente).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(15)));
        assertThat(instanceB.attente(compte)).isPresent();
        assertThat(jdbc.queryForObject("select count(*) from echec_du_flux_analytique where cle like ?", Long.class,
                "%" + compte + "%")).as("le nom du compte n'est jamais en clair").isZero();

        instanceB.reussite(compte);
        assertThat(instanceA.attente(compte)).as("une réussite sur B rouvre le compte sur A").isEmpty();
    }
}
