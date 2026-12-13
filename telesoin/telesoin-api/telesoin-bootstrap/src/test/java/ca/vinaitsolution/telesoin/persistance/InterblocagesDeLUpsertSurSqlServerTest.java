package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.ContratDeLUpsert;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Outil de mesure, et non essai de la chaîne : compte les interblocages (erreur 1205) des upserts du dialecte SQL Server
 * sous concurrence, sur SQL Server réel au classement de la base ({@code French_100_CS_AS_SC_UTF8}) — ADR-0246 et son
 * avenant. Ne tourne que sur demande :
 * <pre>
 * mvn -o -pl telesoin-bootstrap -am -P essais-integration verify -Dtest=InterblocagesDeLUpsertSurSqlServerTest \
 *     -Dsurefire.failIfNoSpecifiedTests=false -Dtelesoin.mesure-interblocages=true \
 *     [-Dtelesoin.mesure-interblocages.tours=1000]
 * </pre>
 *
 * <p>Le contrat ({@code surChaqueCleSousConcurrence}…) passe par le pool, dont l'emprunt désynchronise les fils et rend
 * la course rare : ici, chaque fil garde sa connexion et une barrière les lâche ensemble. La table d'essai est recréée
 * et le cache des plans vidé avant chaque mesure, puis vidée tous les {@value #REMISE} tours : le plan d'un
 * {@code merge} dépend du volume de la table, et celui de la chaîne est compilé sur une table presque vide. Le compte de
 * chaque variante s'écrit sur la sortie; un interblocage ou un tour non conforme fait échouer la mesure.
 */
@EnabledIfSystemProperty(named = "telesoin.mesure-interblocages", matches = "true")
@DisplayName("Mesure des interblocages de l'upsert SQL Server (outil, ADR-0246)")
class InterblocagesDeLUpsertSurSqlServerTest extends SurSqlServerReel {

    private static final int FILS = 8;
    private static final int REMISE = 20;
    private static final int INTERBLOCAGE = 1205;
    private static final String TABLES = "drop table if exists essai_upsert.ligne; "
            + "drop table if exists essai_upsert.compteur; ";

    /** Une variante du contrat : son écriture, et ce qu'un tour conforme doit compter. */
    enum Variante {
        IGNORER(ContratDeLUpsert.IGNORER_SUR_LA_CLE), SUR_CHAQUE_CLE(ContratDeLUpsert.IGNORER_SUR_CHAQUE_CLE),
        REMPLACER(ContratDeLUpsert.REMPLACER), INCREMENTER(ContratDeLUpsert.INCREMENTER);

        private final Upsert upsert;

        Variante(Upsert upsert) {
            this.upsert = upsert;
        }

        boolean conforme(List<Integer> comptes) {
            return switch (this) {
                case REMPLACER -> comptes.stream().allMatch(compte -> compte == 1);
                case INCREMENTER -> new HashSet<>(comptes).equals(
                        IntStream.rangeClosed(1, FILS).boxed().collect(Collectors.toSet()));
                default -> comptes.stream().allMatch(compte -> compte == 0 || compte == 1)
                        && comptes.stream().filter(compte -> compte == 1).count() == 1;
            };
        }
    }

    /** Ce qu'une mesure a vu : interblocages, autres échecs, tours non conformes. */
    record Mesure(int interblocages, int autresEchecs, int nonConformes) {
    }

    @ParameterizedTest(name = "{0}, transaction englobante : {1}")
    @CsvSource({"IGNORER, false", "IGNORER, true", "SUR_CHAQUE_CLE, false", "SUR_CHAQUE_CLE, true",
        "REMPLACER, false", "REMPLACER, true", "INCREMENTER, false", "INCREMENTER, true"})
    void aucunInterblocage(Variante variante, boolean englobante) throws Exception {
        int tours = Integer.getInteger("telesoin.mesure-interblocages.tours", 1000);
        recreerLesTables();

        Mesure mesure = mesurer(variante, englobante, tours);

        System.out.printf("Interblocages de l'upsert : %s, englobante=%s, %d tours -> %s%n", variante, englobante,
                tours, mesure);
        assertThat(mesure).isEqualTo(new Mesure(0, 0, 0));
    }

    private void recreerLesTables() {
        jdbc().execute(TABLES + dialecte().instruction(ContratDeLUpsert.TABLES_D_ESSAI));
        jdbc().execute("dbcc freeproccache with no_infomsgs");
    }

    private Mesure mesurer(Variante variante, boolean englobante, int tours) throws Exception {
        List<Connection> connexions = new ArrayList<>();
        ExecutorService executeur = Executors.newFixedThreadPool(FILS);
        try {
            for (int fil = 0; fil < FILS; fil++) {
                Connection connexion = source().getConnection();
                connexion.setAutoCommit(!englobante);
                connexions.add(connexion);
            }
            Mesure totale = new Mesure(0, 0, 0);
            for (int tour = 0; tour < tours; tour++) {
                if (tour % REMISE == 0) {
                    jdbc().execute("delete from essai_upsert.ligne; delete from essai_upsert.compteur");
                }
                totale = ajouter(totale, unTour(variante, connexions, executeur));
            }
            return totale;
        } finally {
            executeur.shutdownNow();
            for (Connection connexion : connexions) {
                connexion.close();
            }
        }
    }

    private Mesure unTour(Variante variante, List<Connection> connexions, ExecutorService executeur)
            throws Exception {
        String cle = "cle-" + UUID.randomUUID();
        CyclicBarrier depart = new CyclicBarrier(FILS);
        List<Future<Object>> resultats = new ArrayList<>();
        for (Connection connexion : connexions) {
            resultats.add(executeur.submit(() -> {
                depart.await();
                return ecrire(variante, connexion, cle);
            }));
        }
        List<Integer> comptes = new ArrayList<>();
        int interblocages = 0;
        int autres = 0;
        for (Future<Object> resultat : resultats) {
            Object vu = resultat.get(2, TimeUnit.MINUTES);
            if (vu instanceof Integer compte) {
                comptes.add(compte);
            } else if (vu instanceof SQLException echec && echec.getErrorCode() == INTERBLOCAGE) {
                interblocages++;
            } else {
                autres++;
            }
        }
        boolean conforme = comptes.size() == FILS && variante.conforme(comptes) && uneLigne(variante, cle);
        return new Mesure(interblocages, autres, conforme ? 0 : 1);
    }

    /** Le compte de l'écriture, ou l'échec SQL qui l'a interrompue (transaction englobante annulée). */
    private Object ecrire(Variante variante, Connection connexion, String cle) throws SQLException {
        SingleConnectionDataSource seule = new SingleConnectionDataSource(connexion, true);
        try {
            int compte = variante == Variante.INCREMENTER
                    ? new JdbcTemplate(seule).queryForObject(dialecte().upsert(variante.upsert), Integer.class, cle)
                    : new NamedParameterJdbcTemplate(seule).update(dialecte().upsert(variante.upsert),
                            parametres(cle));
            validerSiEnglobante(connexion);
            return compte;
        } catch (DataAccessException echec) {
            if (!connexion.getAutoCommit()) {
                connexion.rollback();
            }
            return echec.getMostSpecificCause() instanceof SQLException sql ? sql : echec;
        }
    }

    private static void validerSiEnglobante(Connection connexion) throws SQLException {
        if (!connexion.getAutoCommit()) {
            connexion.commit();
        }
    }

    private MapSqlParameterSource parametres(String cle) {
        return new MapSqlParameterSource("id", dialecte().versBase(UUID.randomUUID())).addValue("cle", cle)
                .addValue("rang", 1).addValue("libelle", Thread.currentThread().getName(), java.sql.Types.VARCHAR)
                .addValue("actif", true).addValue("le", LocalDateTime.of(2026, 12, 11, 10, 30, 15, 123_456_000));
    }

    private boolean uneLigne(Variante variante, String cle) {
        String table = variante == Variante.INCREMENTER ? "essai_upsert.compteur" : "essai_upsert.ligne";
        return jdbc().queryForObject("select count(*) from " + table + " where cle = ?", Integer.class, cle) == 1;
    }

    private static Mesure ajouter(Mesure totale, Mesure tour) {
        return new Mesure(totale.interblocages() + tour.interblocages(), totale.autresEchecs() + tour.autresEchecs(),
                totale.nonConformes() + tour.nonConformes());
    }
}
