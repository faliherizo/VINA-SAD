package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDuDialecteSql;
import org.junit.jupiter.api.DisplayName;

/** Le dialecte SQL Server tient le contrat commun sur SQL Server réel (US-609, ADR-0213). */
@DisplayName("Dialecte SQL Server, sur SQL Server")
class DialecteSurSqlServerTest extends SurSqlServerReel implements ContratDuDialecteSql {
}
