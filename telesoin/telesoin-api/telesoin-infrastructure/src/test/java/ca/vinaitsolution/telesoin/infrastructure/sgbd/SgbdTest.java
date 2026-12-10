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
        assertThat(Sgbd.SQL_SERVER.nomDeConfiguration()).isEqualTo("sqlserver");
        assertThat(Sgbd.POSTGRESQL.nomDuProduit()).isEqualTo("PostgreSQL");
        assertThat(Sgbd.SQL_SERVER.nomDuProduit()).isEqualTo("Microsoft SQL Server");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "oracle", "mysql", "h2"})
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
        assertThatThrownBy(() -> catalogue.pour("oracle")).isInstanceOf(SgbdNonPrisEnCharge.class);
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
}
