package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Contrat de {@link DialecteSql}, exécuté contre chaque implantation sur son SGBD réel (ADR-0213) : PostgreSQL,
 * SQL Server et Oracle (ADR-0260), dans le module d'assemblage. Une interface, pour que l'essai qui hérite déjà d'un socle de conteneur
 * puisse la signer en plus.
 */
public interface ContratDuDialecteSql {

    /** Relit la valeur liée, convertie dans le type UUID natif du SGBD. */
    SqlParSgbd RELIRE_UN_UUID = SqlParSgbd.selon("relire un UUID", Map.of(
            Sgbd.POSTGRESQL, "select cast(? as uuid) as id",
            Sgbd.SQL_SERVER, "select cast(? as uniqueidentifier) as id",
            Sgbd.ORACLE, "select cast(? as raw(16)) as id from dual"));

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

    @Test
    @DisplayName("contrat : un UUID facultatif lié par nom sous typeUuid revient identique, nul compris (US-609-g)")
    default void uuidFacultatifLieParNom() {
        NamedParameterJdbcTemplate nomme = new NamedParameterJdbcTemplate(jdbc());
        String relire = dialecte().instruction(RELIRE_UN_UUID).replace("?", ":id");
        UUID valeur = UUID.randomUUID();

        UUID relu = nomme.query(relire,
                new MapSqlParameterSource().addValue("id", dialecte().versBase(valeur), dialecte().typeUuid()),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : null);
        UUID nul = nomme.query(relire, new MapSqlParameterSource().addValue("id", null, dialecte().typeUuid()),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : UUID.randomUUID());

        assertThat(relu).isEqualTo(valeur);
        assertThat(nul).isNull();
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
    @DisplayName("contrat : une page par position lie ses bornes dans l'ordre que donne le dialecte (US-609-f)")
    default void paginerParPosition() {
        String sql = CINQ_LIGNES + "order by n " + dialecte().paginerParPosition();

        assertThat(jdbc().queryForList(sql, Integer.class, dialecte().bornesDePage(2, 1).toArray()))
                .containsExactly(2, 3);
        assertThat(jdbc().queryForList(sql, Integer.class, dialecte().bornesDePage(3, 4).toArray()))
                .containsExactly(5);
    }

    @Test
    @DisplayName("contrat : le dictionnaire des tables du schéma courant rend types, nullabilité et descriptions")
    default void dictionnaireDesTables() {
        List<Map<String, Object>> colonnes = jdbc().queryForList(dialecte().tablesDuSchemaCourant());

        assertThat(colonnes).anySatisfy(colonne -> {
            assertThat(colonne.get("objet")).isEqualTo("compteur_de_debit");
            assertThat(colonne.get("colonne")).isEqualTo("cle");
            assertThat(colonne.get("nullable")).isEqualTo("NO");
            assertThat((String) colonne.get("description_objet")).contains("Quotas de requêtes");
            assertThat((String) colonne.get("description_colonne")).isNotBlank();
        });
        assertThat(colonnes).anySatisfy(colonne ->
                assertThat((String) colonne.get("objet")).isEqualToIgnoringCase("databasechangelog"));
        assertThat(colonnes).allSatisfy(colonne -> assertThat(colonne.get("type")).isNotNull());
    }

    @Test
    @DisplayName("contrat : un mot de passe faux est un refus des identifiants, pas une panne")
    default void refusDesIdentifiants() {
        String adresse = jdbc().execute((ConnectionCallback<String>) c -> c.getMetaData().getURL());

        Throwable echec = catchThrowable(() -> DriverManager.getConnection(adresse, "compte_inconnu_du_contrat",
                "Mot_de_passe_faux_2026"));

        assertThat(echec).isInstanceOf(SQLException.class);
        SQLException refus = (SQLException) echec;
        assertThat(dialecte().refusDAuthentification(refus)).as(refus.getSQLState() + " " + refus.getErrorCode())
                .isTrue();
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

    /** L'attente au-delà de laquelle l'écriture concurrente est tenue pour bloquée par la photographie. */
    int SECONDES_D_ECRITURE_AU_PLUS = 20;

    @Test
    @DisplayName("contrat : la photographie voit la base de son début, et ne fait attendre aucune écriture concurrente "
            + "(ADR-0258)")
    default void photographieSansVerrou() throws Exception {
        String table = "essai_photographie_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc().execute("create table " + table + " (cle int primary key, valeur int not null)");
        DataSource source = jdbc().getDataSource();
        ExecutorService ecrivain = Executors.newSingleThreadExecutor();
        try (Connection photographie = source.getConnection()) {
            jdbc().update("insert into " + table + " (cle, valeur) values (1, 10)");
            photographie.setTransactionIsolation(dialecte().isolationDeLaPhotographie());
            photographie.setAutoCommit(false);
            int avant = valeur(photographie, table);
            Future<Integer> ecriture = ecrivain.submit(() -> new JdbcTemplate(source)
                    .update("update " + table + " set valeur = 20 where cle = 1"));

            // Une lecture répétable de SQL Server retient le verrou de la ligne lue : l'écriture attendrait ici.
            int ecrites = ecriture.get(SECONDES_D_ECRITURE_AU_PLUS, TimeUnit.SECONDS);
            int pendant = valeur(photographie, table);
            photographie.commit();

            assertThat(avant).isEqualTo(10);
            assertThat(ecrites).isEqualTo(1);
            assertThat(pendant).as("la photographie ne voit pas l'écriture validée après son début").isEqualTo(10);
            assertThat(jdbc().queryForObject("select valeur from " + table, Integer.class)).isEqualTo(20);
        } finally {
            ecrivain.shutdownNow();
            jdbc().execute("drop table " + table);
        }
    }

    private static int valeur(Connection connexion, String table) throws SQLException {
        try (Statement lecture = connexion.createStatement();
             ResultSet ligne = lecture.executeQuery("select valeur from " + table + " where cle = 1")) {
            ligne.next();
            return ligne.getInt(1);
        }
    }
}
