package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Contrat de {@link DialecteSql}, exécuté contre chaque implantation sur son SGBD réel (ADR-0213) : PostgreSQL et
 * SQL Server, dans le module d'assemblage. Une interface, pour que l'essai qui hérite déjà d'un socle de conteneur
 * puisse la signer en plus.
 */
public interface ContratDuDialecteSql {

    /** Relit la valeur liée, convertie dans le type UUID natif du SGBD. */
    SqlParSgbd RELIRE_UN_UUID = SqlParSgbd.selon("relire un UUID", Map.of(
            Sgbd.POSTGRESQL, "select cast(? as uuid) as id",
            Sgbd.SQL_SERVER, "select cast(? as uniqueidentifier) as id"));

    DialecteSql dialecte();

    JdbcTemplate jdbc();

    @Test
    @DisplayName("contrat : le dialecte est celui du SGBD auquel la connexion parle")
    default void sgbdDeLaConnexion() {
        String produit = jdbc().execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());

        assertThat(produit).isEqualTo(dialecte().sgbd().nomDuProduit());
    }

    @Test
    @DisplayName("contrat : un UUID lié puis relu dans le type natif du SGBD revient identique")
    default void allerRetourDUnUuid() {
        UUID valeur = UUID.randomUUID();

        UUID relu = jdbc().query(dialecte().instruction(RELIRE_UN_UUID),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : null, dialecte().versBase(valeur));

        assertThat(relu).isEqualTo(valeur);
    }

    @Test
    @DisplayName("contrat : une colonne UUID nulle se relit nulle")
    default void uuidNul() {
        UUID relu = jdbc().query(dialecte().instruction(RELIRE_UN_UUID),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : UUID.randomUUID(),
                dialecte().versBase(null));

        assertThat(relu).isNull();
    }

    /** Cinq lignes, de 1 à 5, sans table : le constructeur de valeurs est commun aux deux SGBD. */
    String CINQ_LIGNES = "select n from (values (1), (2), (3), (4), (5)) as t(n) ";

    @Test
    @DisplayName("contrat : limiter garde les premières lignes d'une requête ordonnée, borne liée ou écrite")
    default void limiter() {
        List<Integer> parPosition = jdbc().queryForList(CINQ_LIGNES + "order by n desc " + dialecte().limiter("?"),
                Integer.class, 2);
        List<Integer> parNom = new NamedParameterJdbcTemplate(jdbc()).queryForList(
                CINQ_LIGNES + "order by n " + dialecte().limiter(":limite"), new MapSqlParameterSource("limite", 3),
                Integer.class);
        List<Integer> ecrite = jdbc().queryForList(CINQ_LIGNES + "order by n " + dialecte().limiter("1"),
                Integer.class);

        assertThat(parPosition).containsExactly(5, 4);
        assertThat(parNom).containsExactly(1, 2, 3);
        assertThat(ecrite).containsExactly(1);
    }

    @Test
    @DisplayName("contrat : paginer rend la page demandée, bornes liées par nom; une page au-delà de la fin est vide")
    default void paginer() {
        NamedParameterJdbcTemplate nommee = new NamedParameterJdbcTemplate(jdbc());
        String sql = CINQ_LIGNES + "order by n " + dialecte().paginer(":taille", ":decalage");

        assertThat(nommee.queryForList(sql, new MapSqlParameterSource("taille", 2).addValue("decalage", 2),
                Integer.class)).containsExactly(3, 4);
        assertThat(nommee.queryForList(sql, new MapSqlParameterSource("taille", 2).addValue("decalage", 4),
                Integer.class)).containsExactly(5);
        assertThat(nommee.queryForList(sql, new MapSqlParameterSource("taille", 2).addValue("decalage", 9),
                Integer.class)).isEmpty();
        assertThat(jdbc().queryForList(CINQ_LIGNES + "order by n desc " + dialecte().paginer("1", "1"),
                Integer.class)).containsExactly(4);
    }

    @Test
    @DisplayName("contrat : limiter vaut aussi dans une sous-requête corrélée (« la plus récente »)")
    default void limiterDansUneSousRequete() {
        Integer plusGrandSousTrois = jdbc().queryForObject("select (select x.n from (values (1), (2), (3), (4)) as "
                + "x(n) where x.n < t.n order by x.n desc " + dialecte().limiter("1") + ") from (values (3)) as t(n)",
                Integer.class);

        assertThat(plusGrandSousTrois).isEqualTo(2);
    }

    @Test
    @DisplayName("contrat : un booléen lié se compare à un booléen lié (« :tous = :oui »), sans littéral")
    default void booleenLie() {
        NamedParameterJdbcTemplate nommee = new NamedParameterJdbcTemplate(jdbc());
        String sql = "select count(*) from (values (1), (2), (3)) as t(n) where (:tous = :oui or t.n = :n)";

        assertThat(nommee.queryForObject(sql, new MapSqlParameterSource("tous", true).addValue("oui", true)
                .addValue("n", 2), Integer.class)).isEqualTo(3);
        assertThat(nommee.queryForObject(sql, new MapSqlParameterSource("tous", false).addValue("oui", true)
                .addValue("n", 2), Integer.class)).isEqualTo(1);
    }
}
