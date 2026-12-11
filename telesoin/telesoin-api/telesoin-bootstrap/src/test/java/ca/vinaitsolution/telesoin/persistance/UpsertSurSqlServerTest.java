package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDeLUpsert;
import org.junit.jupiter.api.DisplayName;

/**
 * L'upsert du dialecte SQL Server ({@code merge … with (holdlock)}) tient le contrat commun sur SQL Server réel
 * (US-609-e, ADR-0226), concurrence comprise.
 */
@DisplayName("Upsert du dialecte SQL Server, sur SQL Server")
class UpsertSurSqlServerTest extends SurSqlServerReel implements ContratDeLUpsert {
}
