package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Le pseudonyme des vues analytiques est le même sur PostgreSQL (139) et sur SQL Server (292), sel commun posé
 * (US-609-f, ADR-0227) : même forme — 64 caractères hexadécimaux minuscules —, même valeur, et c'est le SHA-256 des
 * octets UTF-8 de {@code sel|usager|établissement}, l'usager en minuscules. Un établissement au code accentué éprouve
 * l'encodage. Une base migrée d'un SGBD à l'autre, sel repris, garderait donc ses pseudonymes.
 *
 * <p>Le sel de SQL Server est remplacé le temps de l'essai par celui de PostgreSQL, lu sous le propriétaire, puis
 * remis.
 */
@Tag(SurSqlServerReel.MARQUE)
@DisplayName("Pseudonyme analytique identique sur PostgreSQL et SQL Server, sel commun")
class PseudonymeIdentiqueSurLesDeuxSgbdTest extends SurPostgresReel {

    private static JdbcTemplate proprietairePostgres() {
        return new JdbcTemplate(new DriverManagerDataSource(conteneur().getJdbcUrl(), conteneur().getUsername(),
                conteneur().getPassword()));
    }

    private static String sha256(String texte) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(texte.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("même sel, même usager, même établissement : même pseudonyme, celui de la formule")
    void memePseudonyme() throws Exception {
        JdbcTemplate postgres = proprietairePostgres();
        JdbcTemplate sqlServer = new JdbcTemplate(SurSqlServerReel.source());
        String sel = postgres.queryForObject("select sel from secret_de_pseudonymisation", String.class);
        String selDeSqlServer = sqlServer.queryForObject("select sel from secret_de_pseudonymisation", String.class);
        sqlServer.update("update secret_de_pseudonymisation set sel = ?", sel);
        try {
            for (String etablissement : List.of("CISSS-MCQ", "CIUSSS-Évr-ç")) {
                UUID usager = UUID.randomUUID();
                String surPostgres = postgres.queryForObject("select analytique.pseudonyme(cast(? as uuid), ?)",
                        String.class, usager, etablissement);
                String surSqlServer = sqlServer.queryForObject(
                        "select analytique.pseudonyme(cast(? as uniqueidentifier), ?)", String.class,
                        usager.toString(), etablissement);

                assertThat(surPostgres).as(etablissement).matches("[0-9a-f]{64}")
                        .isEqualTo(sha256(sel + "|" + usager + "|" + etablissement));
                assertThat(surSqlServer).as(etablissement).isEqualTo(surPostgres);
            }
            assertThat(postgres.queryForObject("select analytique.pseudonyme(null, 'X')", String.class)).isNull();
            assertThat(sqlServer.queryForObject("select analytique.pseudonyme(null, 'X')", String.class)).isNull();
        } finally {
            sqlServer.update("update secret_de_pseudonymisation set sel = ?", selDeSqlServer);
        }
    }

    @Test
    @DisplayName("le sel tiré à la migration a la même forme sur les deux SGBD : deux UUID en minuscules")
    void memeFormeDeSel() {
        String forme = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

        assertThat(proprietairePostgres().queryForObject("select sel from secret_de_pseudonymisation", String.class))
                .matches(forme + forme);
        assertThat(new JdbcTemplate(SurSqlServerReel.source()).queryForObject(
                "select sel from secret_de_pseudonymisation", String.class)).matches(forme + forme);
    }
}
