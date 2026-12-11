package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les échecs du flux analytique partagés, sur SQL Server réel (critère 11.3, Devis 17.5; ADR-0210, ADR-0224) : le
 * même contrat que sur PostgreSQL, sur la table de la 276, avec les instructions communes d'{@code EchecsDuFluxJdbc}.
 */
@DisplayName("Échecs du flux analytique partagés, sur SQL Server")
class EchecsDuFluxSurSqlServerTest extends SurSqlServerReel implements ContratDesEchecsDuFluxPartages {

    @Test
    @DisplayName("l'instant de l'échec est un datetimeoffset, jamais un datetime2")
    void instantAvecDecalage() {
        List<String> types = jdbc().queryForList("""
                select DATA_TYPE from INFORMATION_SCHEMA.COLUMNS
                 where TABLE_NAME = 'echec_du_flux_analytique' and COLUMN_NAME = 'survenu_a'
                """, String.class);

        assertThat(types).containsExactly("datetimeoffset");
    }
}
