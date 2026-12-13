package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import ca.vinaitsolution.telesoin.application.analytique.TentativesDuFlux;
import ca.vinaitsolution.telesoin.infrastructure.analytique.ContratDesEchecsDuFlux;
import ca.vinaitsolution.telesoin.infrastructure.journal.EmpreinteSha256;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.EchecsDuFluxRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les échecs du flux analytique partagés (critère 11.3, Devis 17.5; ADR-0210, ADR-0224) : le contrat de toute
 * implantation, plus ce qui n'appartient qu'au partage, joué sur chaque SGBD réel — un frein commun à deux instances
 * qui ne partagent que la base, et l'instant gardé à la microseconde quel que soit le fuseau.
 */
public interface ContratDesEchecsDuFluxPartages extends ContratDesEchecsDuFlux {

    JdbcTemplate jdbc();

    EchecsDuFluxRepository depotDesEchecs();

    @Override
    default EchecsDuFlux echecs() {
        return new EchecsDuFluxJpa(depotDesEchecs());
    }

    @Test
    @DisplayName("cinq échecs constatés en alternance par deux instances freinent le compte sur l'une et l'autre")
    default void freinCommunADeuxInstances() {
        TentativesDuFlux instanceA = new TentativesDuFlux(echecs(), new EmpreinteSha256(), Clock.systemUTC());
        TentativesDuFlux instanceB = new TentativesDuFlux(echecs(), new EmpreinteSha256(), Clock.systemUTC());
        String compte = "bi_essai_" + UUID.randomUUID().toString().substring(0, 8);

        for (int essai = 0; essai < 5; essai++) {
            (essai % 2 == 0 ? instanceA : instanceB).echec(compte);
        }

        assertThat(instanceA.attente(compte)).hasValueSatisfying(attente ->
                assertThat(attente).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(15)));
        assertThat(instanceB.attente(compte)).isPresent();
        assertThat(jdbc().queryForObject("select count(*) from echec_du_flux_analytique where cle like ?", Long.class,
                "%" + compte + "%")).as("le nom du compte n'est jamais en clair").isZero();

        instanceB.reussite(compte);
        assertThat(instanceA.attente(compte)).as("une réussite sur B rouvre le compte sur A").isEmpty();
    }

    @Test
    @DisplayName("un échec noté dans un autre fuseau se relit au même instant, à la microseconde")
    default void instantExact() {
        String cle = "essai-" + UUID.randomUUID();
        Instant moment = Instant.parse("2001-02-03T10:15:30.123456Z");

        echecs().noter(cle, moment, moment.minusSeconds(1));

        assertThat(echecs().depuis(cle, moment.minusSeconds(1))).containsExactly(moment);
        assertThat(jdbc().queryForObject("select count(*) from echec_du_flux_analytique where cle = ? and survenu_a = ?",
                Long.class, cle, OffsetDateTime.ofInstant(moment, ZoneOffset.ofHours(-5))))
                .as("le décalage est gardé : 05:15:30-05:00 est le même instant").isEqualTo(1);
    }
}
