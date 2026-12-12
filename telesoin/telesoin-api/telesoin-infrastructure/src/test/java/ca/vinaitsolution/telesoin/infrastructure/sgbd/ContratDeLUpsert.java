package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Contrat de {@link DialecteSql#upsert}, exécuté contre chaque dialecte sur son SGBD réel (US-609-e, ADR-0226) :
 * comptes de lignes, valeurs finales et <strong>concurrence</strong> — des écritures simultanées de la même clé ne
 * heurtent jamais la clé unique, et laissent une seule ligne, dans l'état attendu.
 *
 * <p>Les tables d'essai vivent dans un schéma à part ({@code essai_upsert}), hors du schéma de l'application, pour
 * qu'aucun essai qui parcourt les tables de l'application (export, cloisonnement) ne les voie.
 */
public interface ContratDeLUpsert {

    /** Fils simultanés par tour d'un essai de concurrence, chacun sur sa connexion. */
    int FILS = 8;
    /** Tours d'un essai de concurrence, chacun sur une clé neuve. */
    int TOURS = 20;

    SqlParSgbd TABLES_D_ESSAI = SqlParSgbd.selon("tables d'essai de l'upsert", Map.of(
            Sgbd.POSTGRESQL, """
                    create schema if not exists essai_upsert;
                    create table if not exists essai_upsert.ligne (
                        id uuid primary key, cle varchar(40) not null, rang int not null, libelle varchar(100),
                        actif boolean not null, le timestamp not null,
                        constraint uq_essai_upsert_cle unique (cle, rang));
                    create table if not exists essai_upsert.compteur (cle varchar(40) primary key, dernier int not null);
                    """,
            Sgbd.SQL_SERVER, """
                    if schema_id('essai_upsert') is null exec('create schema essai_upsert');
                    if object_id('essai_upsert.ligne') is null create table essai_upsert.ligne (
                        id uniqueidentifier primary key, cle varchar(40) not null, rang int not null,
                        libelle varchar(100), actif bit not null, le datetime2(6) not null,
                        constraint uq_essai_upsert_cle unique (cle, rang));
                    if object_id('essai_upsert.compteur') is null create table essai_upsert.compteur (
                        cle varchar(40) primary key, dernier int not null);
                    """));

    Upsert IGNORER_SUR_LA_CLE = ligne().surLaCle("cle", "rang").neRienFaire();
    Upsert IGNORER_SUR_LA_CONTRAINTE = ligne().surLaContrainte("uq_essai_upsert_cle", "cle", "rang").neRienFaire();
    Upsert IGNORER_SUR_CHAQUE_CLE = ligne().surChaqueCle(List.of("id"), List.of("cle", "rang")).neRienFaire();
    Upsert REMPLACER = ligne().surLaCle("cle", "rang").remplacer("libelle", "actif");
    Upsert INCREMENTER = Upsert.dans("essai_upsert.compteur").colonne("cle", "?").colonne("dernier", "1")
            .surLaCle("cle").incrementer("dernier").renvoyer("dernier");

    private static Upsert.Insertion ligne() {
        return Upsert.dans("essai_upsert.ligne").colonne("id", ":id").colonne("cle", ":cle").colonne("rang", ":rang")
                .colonne("libelle", ":libelle").colonne("actif", ":actif").colonne("le", ":le");
    }

    DialecteSql dialecte();

    JdbcTemplate jdbc();

    /** Crée les tables d'essai; une base dont l'application n'a pas le droit de créer les surcharge. */
    default void creerLesTablesDEssai(String ddl) {
        jdbc().execute(ddl);
    }

    @BeforeEach
    default void tablesDEssai() {
        creerLesTablesDEssai(dialecte().instruction(TABLES_D_ESSAI));
    }

    @Test
    @DisplayName("contrat upsert : ignorer — 1 ligne insérée, puis 0; la première écriture fait foi")
    default void ignorer() {
        String cle = cle();

        assertThat(ecrire(IGNORER_SUR_LA_CLE, UUID.randomUUID(), cle, "premier", true)).isEqualTo(1);
        assertThat(ecrire(IGNORER_SUR_LA_CLE, UUID.randomUUID(), cle, "second", false)).isZero();
        assertThat(ecrire(IGNORER_SUR_LA_CONTRAINTE, UUID.randomUUID(), cle, "troisième", false)).isZero();

        assertThat(libelles(cle)).containsExactly("premier");
        assertThat(jdbc().queryForObject("select count(*) from essai_upsert.ligne where cle = ? and actif = ?",
                Integer.class, cle, true)).isEqualTo(1);
    }

    @Test
    @DisplayName("contrat upsert : sur chaque clé — une ligne présente par l'une quelconque des clés est ignorée")
    default void surChaqueCle() {
        String cle = cle();
        UUID id = UUID.randomUUID();

        assertThat(ecrire(IGNORER_SUR_CHAQUE_CLE, id, cle, "premier", true)).isEqualTo(1);
        assertThat(ecrire(IGNORER_SUR_CHAQUE_CLE, id, cle(), "même identifiant", true)).isZero();
        assertThat(ecrire(IGNORER_SUR_CHAQUE_CLE, UUID.randomUUID(), cle, "même clé", true)).isZero();

        assertThat(libelles(cle)).containsExactly("premier");
    }

    @Test
    @DisplayName("contrat upsert : remplacer — 1 ligne à chaque écriture; les colonnes remplacées seules changent")
    default void remplacer() {
        String cle = cle();
        UUID premier = UUID.randomUUID();

        assertThat(ecrire(REMPLACER, premier, cle, "premier", true)).isEqualTo(1);
        assertThat(ecrire(REMPLACER, UUID.randomUUID(), cle, null, false)).isEqualTo(1);

        assertThat(libelles(cle)).containsExactly((String) null);
        assertThat(jdbc().query("select id, actif from essai_upsert.ligne where cle = ?", (ligne, rang) ->
                List.of(dialecte().lireUuid(ligne, "id"), ligne.getBoolean("actif")), cle))
                .containsExactly(List.of(premier, false));
    }

    @Test
    @DisplayName("contrat upsert : incrémenter et renvoyer — 1, 2, 3")
    default void incrementer() {
        String cle = cle();

        assertThat(List.of(rang(cle), rang(cle), rang(cle))).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("contrat upsert : une clé trop longue pour sa colonne est refusée, jamais confondue avec son préfixe")
    default void cleTropLongue() {
        String cle = cle();
        ecrire(IGNORER_SUR_LA_CLE, UUID.randomUUID(), cle, "premier", true);

        assertThatThrownBy(() -> ecrire(IGNORER_SUR_LA_CLE, UUID.randomUUID(), cle + "x", "plus long", true))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> ecrire(REMPLACER, UUID.randomUUID(), cle + "x", "plus long", false))
                .isInstanceOf(DataAccessException.class);
        assertThat(libelles(cle)).containsExactly("premier");
    }

    @Test
    @DisplayName("contrat upsert : en lot, chaque écriture compte sa ligne (1 insérée ou remplacée, 0 ignorée)")
    default void enLot() {
        String cle = cle();
        NamedParameterJdbcTemplate nommee = new NamedParameterJdbcTemplate(jdbc());
        MapSqlParameterSource[] lot = {parametres(UUID.randomUUID(), cle, 1, "a"),
            parametres(UUID.randomUUID(), cle, 2, "b")};

        assertThat(nommee.batchUpdate(dialecte().upsert(IGNORER_SUR_LA_CLE), lot)).containsExactly(1, 1);
        assertThat(nommee.batchUpdate(dialecte().upsert(IGNORER_SUR_LA_CLE), lot)).containsExactly(0, 0);
        assertThat(nommee.batchUpdate(dialecte().upsert(REMPLACER), lot)).containsExactly(1, 1);
    }

    @Test
    @DisplayName("contrat upsert : ignorer sous concurrence — une seule écriture compte, aucune clé heurtée")
    default void ignorerSousConcurrence() throws Exception {
        Map<String, List<Integer>> parCle = simultanement(cle ->
                ecrire(IGNORER_SUR_LA_CLE, UUID.randomUUID(), cle, "x", true));

        parCle.forEach((cle, comptes) -> {
            assertThat(comptes).hasSize(FILS).containsOnly(0, 1).filteredOn(compte -> compte == 1).hasSize(1);
            assertThat(libelles(cle)).hasSize(1);
        });
    }

    @Test
    @DisplayName("contrat upsert : sur chaque clé sous concurrence — une seule écriture compte, aucune clé heurtée")
    default void surChaqueCleSousConcurrence() throws Exception {
        Map<String, List<Integer>> parCle = simultanement(cle ->
                ecrire(IGNORER_SUR_CHAQUE_CLE, UUID.randomUUID(), cle, "x", true));

        parCle.forEach((cle, comptes) -> {
            assertThat(comptes).hasSize(FILS).containsOnly(0, 1).filteredOn(compte -> compte == 1).hasSize(1);
            assertThat(libelles(cle)).hasSize(1);
        });
    }

    @Test
    @DisplayName("contrat upsert : remplacer sous concurrence — chaque écriture compte 1, une seule ligne reste")
    default void remplacerSousConcurrence() throws Exception {
        Map<String, List<Integer>> parCle = simultanement(cle ->
                ecrire(REMPLACER, UUID.randomUUID(), cle, Thread.currentThread().getName(), true));

        parCle.forEach((cle, comptes) -> {
            assertThat(comptes).hasSize(FILS).containsOnly(1);
            assertThat(libelles(cle)).hasSize(1).doesNotContainNull();
        });
    }

    @Test
    @DisplayName("contrat upsert : incrémenter sous concurrence — chaque appel reçoit un rang distinct, de 1 au total")
    default void incrementerSousConcurrence() throws Exception {
        Map<String, List<Integer>> parCle = simultanement(this::rang);

        parCle.forEach((cle, rangs) -> {
            assertThat(rangs).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, FILS).boxed().toList());
            assertThat(jdbc().queryForObject("select dernier from essai_upsert.compteur where cle = ?", Integer.class,
                    cle)).isEqualTo(FILS);
        });
    }

    private int ecrire(Upsert upsert, UUID id, String cle, String libelle, boolean actif) {
        return new NamedParameterJdbcTemplate(jdbc()).update(dialecte().upsert(upsert),
                parametres(id, cle, 1, libelle).addValue("actif", actif));
    }

    private MapSqlParameterSource parametres(UUID id, String cle, int rang, String libelle) {
        return new MapSqlParameterSource("id", dialecte().versBase(id)).addValue("cle", cle).addValue("rang", rang)
                .addValue("libelle", libelle, java.sql.Types.VARCHAR).addValue("actif", true)
                .addValue("le", LocalDateTime.of(2026, 12, 11, 10, 30, 15, 123_456_000));
    }

    private int rang(String cle) {
        return jdbc().queryForObject(dialecte().upsert(INCREMENTER), Integer.class, cle);
    }

    private List<String> libelles(String cle) {
        return jdbc().queryForList("select libelle from essai_upsert.ligne where cle = ? order by rang", String.class,
                cle);
    }

    /** Quarante caractères : la largeur exacte de la colonne {@code cle}. */
    private static String cle() {
        return "cle-" + UUID.randomUUID();
    }

    /**
     * {@link #TOURS} tours, chacun sur une clé neuve : {@link #FILS} fils lâchés ensemble y écrivent chacun une fois.
     * La course n'existe qu'à la première écriture d'une clé — ensuite la ligne est là —, d'où une clé par tour. Une
     * exception, clé heurtée comprise, fait échouer l'essai.
     */
    private static Map<String, List<Integer>> simultanement(Function<String, Integer> ecriture) throws Exception {
        ExecutorService executeur = Executors.newFixedThreadPool(FILS);
        try {
            Map<String, List<Integer>> parCle = new LinkedHashMap<>();
            for (int tour = 0; tour < TOURS; tour++) {
                String cle = cle();
                CountDownLatch depart = new CountDownLatch(1);
                List<Future<Integer>> resultats = new ArrayList<>();
                for (int fil = 0; fil < FILS; fil++) {
                    resultats.add(executeur.submit(() -> {
                        depart.await();
                        return ecriture.apply(cle);
                    }));
                }
                depart.countDown();
                List<Integer> vus = new ArrayList<>();
                for (Future<Integer> resultat : resultats) {
                    vus.add(resultat.get(60, TimeUnit.SECONDS));
                }
                parCle.put(cle, vus);
            }
            return parCle;
        } finally {
            executeur.shutdownNow();
        }
    }
}
