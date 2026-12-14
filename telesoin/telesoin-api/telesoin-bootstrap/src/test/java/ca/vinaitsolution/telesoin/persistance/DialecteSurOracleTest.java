package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDuDialecteSql;
import org.junit.jupiter.api.DisplayName;

/** Le dialecte Oracle tient le contrat commun sur Oracle Database 23ai réel (US-609-i-1, ADR-0260). */
@DisplayName("Dialecte Oracle, sur Oracle (US-609-i-1)")
class DialecteSurOracleTest extends SurOracleReel implements ContratDuDialecteSql {
}
