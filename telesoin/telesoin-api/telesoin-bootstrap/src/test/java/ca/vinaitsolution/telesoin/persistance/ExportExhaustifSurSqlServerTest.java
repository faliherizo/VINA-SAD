package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ADR-0258 — l'export de réversibilité, JDBC générique piloté par le catalogue, est exhaustif sur SQL Server réel : voir
 * {@link PreuveDeLExportExhaustif}.
 */
@DisplayName("Export de réversibilité exhaustif sur SQL Server (FONC-S03, FONC-T07; ADR-0258)")
class ExportExhaustifSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private ProducteurDePaquet producteur;
    @Autowired private SchemaDeLaBase schema;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @Test
    @DisplayName("chaque table du catalogue est exportée ou exclue avec son motif; chaque table portant "
            + "l'établissement emporte toutes ses lignes, en CSV comme en JSON Lines")
    void exhaustif() {
        PreuveDeLExportExhaustif.verifier(producteur, schema, jdbc, cloisonnement);
    }
}
