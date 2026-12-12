package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * US-621 (ADR-0232, Liquibase 331) — la contrainte de nature des changements de situation admet, sur SQL Server comme
 * sur PostgreSQL (330), chaque nature du domaine : le congé temporaire (A21) et son retour (A22) compris.
 * {@code PariteDuSchemaSurLesDeuxSgbdTest} ne compare pas les contraintes de vérification; cette garde-ci s'en charge
 * pour celle-ci.
 */
@DisplayName("Natures de situation admises par SQL Server (US-621, Liquibase 331)")
class NaturesDeSituationSurSqlServerTest extends SurSqlServerReel {

    @Test
    @DisplayName("ck_changement_de_situation_nature nomme chaque nature du domaine")
    void chaqueNatureEstAdmise() {
        String definition = new JdbcTemplate(source()).queryForObject("select definition from sys.check_constraints "
                + "where name = 'ck_changement_de_situation_nature'", String.class);
        assertThat(definition).contains(Arrays.stream(NatureDeSituation.values()).map(nature -> "'" + nature.name()
                + "'").toList());
    }
}
