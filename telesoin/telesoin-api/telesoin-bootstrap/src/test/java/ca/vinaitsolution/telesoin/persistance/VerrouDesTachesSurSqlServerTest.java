package ca.vinaitsolution.telesoin.persistance;

import org.junit.jupiter.api.DisplayName;

/**
 * Le verrou des tâches planifiées, sur SQL Server réel (Devis 17.5; ADR-0049, ADR-0224) : le même contrat que sur
 * PostgreSQL, sur la table de la 275 — ShedLock y reconnaît SQL Server et prend l'heure par {@code SYSUTCDATETIME()}.
 */
@DisplayName("Verrou des tâches planifiées, sur SQL Server")
class VerrouDesTachesSurSqlServerTest extends SurSqlServerReel implements ContratDuVerrouDesTaches {
}
