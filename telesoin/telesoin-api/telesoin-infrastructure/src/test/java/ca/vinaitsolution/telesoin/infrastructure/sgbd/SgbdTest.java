package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("SGBD servi : configuration, dialectes et instructions par SGBD (ADR-0213)")
class SgbdTest {

    @Test
    @DisplayName("le nom de configuration est celui de vhp.persistance.sgbd, sans égard à la casse ni aux espaces")
    void nomDeConfiguration() {
        assertThat(Sgbd.depuisLaConfiguration("postgresql")).isEqualTo(Sgbd.POSTGRESQL);
        assertThat(Sgbd.depuisLaConfiguration("  SQLServer ")).isEqualTo(Sgbd.SQL_SERVER);
        assertThat(Sgbd.depuisLaConfiguration("ORACLE")).isEqualTo(Sgbd.ORACLE);
        assertThat(Sgbd.SQL_SERVER.nomDeConfiguration()).isEqualTo("sqlserver");
        assertThat(Sgbd.POSTGRESQL.nomDuProduit()).isEqualTo("PostgreSQL");
        assertThat(Sgbd.SQL_SERVER.nomDuProduit()).isEqualTo("Microsoft SQL Server");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "oracle23", "mysql", "h2"})
    @DisplayName("un SGBD vide ou inconnu arrête le démarrage, en le nommant")
    void inconnu(String valeur) {
        assertThatThrownBy(() -> Sgbd.depuisLaConfiguration(valeur))
                .isInstanceOfSatisfying(SgbdNonPrisEnCharge.class, e -> assertThat(e.sgbd()).isEqualTo(valeur))
                .hasMessageContaining("non pris en charge");
    }

    @Test
    @DisplayName("le catalogue livré rend le dialecte de chaque SGBD pris en charge")
    void catalogueLivre() {
        CatalogueDesDialectes catalogue = CatalogueDesDialectes.livres();

        assertThat(catalogue.pour("postgresql")).isInstanceOf(DialectePostgres.class);
        assertThat(catalogue.pour("sqlserver")).isInstanceOf(DialecteSqlServer.class);
        assertThat(catalogue.pour("oracle")).isInstanceOf(DialecteOracle.class);
        assertThatThrownBy(() -> catalogue.pour("mysql")).isInstanceOf(SgbdNonPrisEnCharge.class);
    }

    @Test
    @DisplayName("un SGBD connu mais sans dialecte au catalogue est refusé; deux dialectes pour un SGBD aussi")
    void catalogueIncomplet() {
        CatalogueDesDialectes postgresSeul = new CatalogueDesDialectes(List.of(new DialectePostgres()));

        assertThatThrownBy(() -> postgresSeul.pour("sqlserver"))
                .isInstanceOfSatisfying(SgbdNonPrisEnCharge.class, e -> assertThat(e.sgbd()).isEqualTo("sqlserver"));
        assertThatThrownBy(() -> new CatalogueDesDialectes(List.of(new DialectePostgres(), new DialectePostgres())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("PostgreSQL");
    }

    @Test
    @DisplayName("une instruction commune vaut pour chaque SGBD")
    void instructionCommune() {
        SqlParSgbd sql = SqlParSgbd.commune("compter", "select count(*) from t");

        for (Sgbd sgbd : Sgbd.values()) {
            assertThat(sql.pour(sgbd)).isEqualTo("select count(*) from t");
        }
        assertThat(sql.nom()).isEqualTo("compter");
    }

    @Test
    @DisplayName("une instruction sans version pour le SGBD servi refuse de s'exécuter, en nommant l'instruction")
    void instructionNonPortee() {
        SqlParSgbd sql = SqlParSgbd.selon("insérer ou incrémenter", Map.of(Sgbd.POSTGRESQL, "insert … on conflict"));

        assertThat(sql.pour(Sgbd.POSTGRESQL)).isEqualTo("insert … on conflict");
        assertThat(new DialectePostgres().instruction(sql)).isEqualTo("insert … on conflict");
        assertThatThrownBy(() -> new DialecteSqlServer().instruction(sql))
                .isInstanceOfSatisfying(SgbdNonPrisEnCharge.class, e -> assertThat(e.sgbd()).isEqualTo("sqlserver"))
                .hasMessageContaining("insérer ou incrémenter").hasMessageContaining("Microsoft SQL Server");
    }

    @Test
    @DisplayName("une instruction sans nom, sans version ou à version vide est refusée à sa déclaration")
    void instructionMalFormee() {
        assertThatThrownBy(() -> SqlParSgbd.selon("vide", Map.of())).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vide");
        assertThatThrownBy(() -> SqlParSgbd.selon("blanche", Map.of(Sgbd.SQL_SERVER, " ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SqlParSgbd.commune("nulle", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SqlParSgbd.commune(" ", "select 1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SqlParSgbd.selon(null, Map.of(Sgbd.POSTGRESQL, "select 1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("PostgreSQL garde le texte « limit … offset … » écrit avant le portage, à l'octet près")
    void bornesPostgres() {
        DialectePostgres postgres = new DialectePostgres();

        assertThat(postgres.limiter(":limite")).isEqualTo("limit :limite");
        assertThat(postgres.limiter("?")).isEqualTo("limit ?");
        assertThat(postgres.limiter("1")).isEqualTo("limit 1");
        assertThat(postgres.paginer(":taille", ":decalage")).isEqualTo("limit :taille offset :decalage");
    }

    @Test
    @DisplayName("SQL Server borne par « offset … rows fetch next … rows only », décalage d'abord")
    void bornesSqlServer() {
        DialecteSqlServer sqlServer = new DialecteSqlServer();

        assertThat(sqlServer.limiter(":limite")).isEqualTo("offset 0 rows fetch next :limite rows only");
        assertThat(sqlServer.limiter("?")).isEqualTo("offset 0 rows fetch next ? rows only");
        assertThat(sqlServer.paginer(":taille", ":decalage"))
                .isEqualTo("offset :decalage rows fetch next :taille rows only");
        assertThat(sqlServer.paginer("20", "0")).isEqualTo("offset 0 rows fetch next 20 rows only");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "1; drop table usager", "1 or 1=1", ":", ":1abc", "-1", "1234567890", "? "})
    @DisplayName("une borne qui n'est ni un paramètre lié ni un entier écrit est refusée, sur chaque dialecte")
    void borneRefusee(String borne) {
        for (DialecteSql dialecte : List.of(new DialectePostgres(), new DialecteSqlServer(), new DialecteOracle())) {
            assertThatThrownBy(() -> dialecte.limiter(borne)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Borne de requête refusée");
            assertThatThrownBy(() -> dialecte.paginer(borne, "0")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> dialecte.paginer("10", borne)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("une page ne se lie pas par « ? » : l'ordre des deux bornes diffère d'un SGBD à l'autre")
    void pageSansPositionnel() {
        for (DialecteSql dialecte : List.of(new DialectePostgres(), new DialecteSqlServer(), new DialecteOracle())) {
            assertThatThrownBy(() -> dialecte.paginer("?", "?")).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("?");
        }
    }

    @Test
    @DisplayName("une page par position lie ses bornes dans l'ordre de ses « ? », propre à chaque SGBD (US-609-f)")
    void pageParPosition() {
        assertThat(new DialectePostgres().paginerParPosition()).isEqualTo("limit ? offset ?");
        assertThat(new DialectePostgres().bornesDePage(11, 20L)).containsExactly(11, 20L);
        assertThat(new DialecteSqlServer().paginerParPosition()).isEqualTo("offset ? rows fetch next ? rows only");
        assertThat(new DialecteSqlServer().bornesDePage(11, 20L)).containsExactly(20L, 11);
    }

    @Test
    @DisplayName("le dictionnaire se lit dans le catalogue de chaque SGBD : tables du schéma courant, vues d'un schéma lié")
    void dictionnaire() {
        DialecteSql postgres = new DialectePostgres();
        DialecteSql sqlServer = new DialecteSqlServer();

        assertThat(postgres.tablesDuSchemaCourant()).contains("cls.relkind in ('r', 'p')", "= current_schema()")
                .doesNotContain("?");
        assertThat(postgres.vuesDuSchema()).contains("cls.relkind in ('v')", "c.table_schema = ?");
        // Deux vues d'information_schema jointes font relire tout le catalogue une fois par table : 14 s d'attente.
        assertThat(postgres.tablesDuSchemaCourant().split("information_schema\\.", -1)).hasSize(2);
        assertThat(sqlServer.tablesDuSchemaCourant()).contains("MS_Description", "'BASE TABLE'", "= schema_name()")
                .doesNotContain("?", "pg_");
        assertThat(sqlServer.vuesDuSchema()).contains("'VIEW'", "c.TABLE_SCHEMA = ?");
    }

    @Test
    @DisplayName("un refus des identifiants se distingue d'une panne, dans la langue de chaque SGBD")
    void refusDAuthentification() {
        DialecteSql postgres = new DialectePostgres();
        DialecteSql sqlServer = new DialecteSqlServer();

        assertThat(postgres.refusDAuthentification(new java.sql.SQLException("refus", "28P01"))).isTrue();
        assertThat(postgres.refusDAuthentification(new java.sql.SQLException("panne", "08001"))).isFalse();
        assertThat(postgres.refusDAuthentification(new java.sql.SQLException("sans état"))).isFalse();
        assertThat(sqlServer.refusDAuthentification(new java.sql.SQLException("Login failed", "S0001", 18456)))
                .isTrue();
        assertThat(sqlServer.refusDAuthentification(new java.sql.SQLException("panne", "08S01", 0))).isFalse();
    }

    @Test
    @DisplayName("la photographie de l'export : lecture répétable sur PostgreSQL, instantané sur SQL Server (ADR-0258)")
    void isolationDeLaPhotographie() {
        assertThat(new DialectePostgres().isolationDeLaPhotographie())
                .isEqualTo(java.sql.Connection.TRANSACTION_REPEATABLE_READ);
        assertThat(new DialecteSqlServer().isolationDeLaPhotographie()).isEqualTo(0x1000);
    }
}
