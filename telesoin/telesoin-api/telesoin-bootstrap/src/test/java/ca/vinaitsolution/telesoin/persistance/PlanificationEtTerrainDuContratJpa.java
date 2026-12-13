package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Ce dont les contrats du lot h-5 (planification, routes et terrain; US-609-h5, ADR-0229) ont besoin autour des dépôts
 * essayés, en plus de ce qu'apportent les lots précédents : des équipes réelles (une anomalie relevée les cite par clé
 * étrangère) et des écritures lancées ensemble, pour éprouver les gardes d'unicité sous concurrence.
 */
public interface PlanificationEtTerrainDuContratJpa extends HorairesEtAffectationsDuContratJpa {

    /**
     * Fils lancés ensemble : pas plus que les connexions du pool d'essai SQL Server (4), pour que chacun tienne la
     * sienne et que la concurrence se joue dans la base, pas dans l'attente d'une connexion.
     */
    int FILS = 4;

    /** Une équipe active de cet établissement, écrite comme une migration, par le fil de l'essai. */
    default IdentifiantEquipe equipe(IdentifiantEtablissement ici) {
        UUID equipe = UUID.randomUUID();
        jdbcDeLApplication().update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, "
                + "active) values (?, ?, 'UNITE-1', 'Secteur Nord', ?)", dialecte().versBase(equipe), ici.code(),
                Boolean.TRUE);
        return new IdentifiantEquipe(equipe);
    }

    /**
     * Cet appel lancé {@link #FILS} fois ensemble, derrière une barrière de départ, chacun sur son fil : les résultats
     * dans l'ordre des fils. L'exception d'un fil fait échouer l'essai.
     */
    static <T> List<T> ensemble(Callable<T> appel) throws Exception {
        ExecutorService fils = Executors.newFixedThreadPool(FILS);
        try {
            CountDownLatch depart = new CountDownLatch(1);
            List<Future<T>> lances = new ArrayList<>();
            for (int fil = 0; fil < FILS; fil++) {
                lances.add(fils.submit(() -> {
                    depart.await();
                    return appel.call();
                }));
            }
            depart.countDown();
            List<T> resultats = new ArrayList<>();
            for (Future<T> lance : lances) {
                resultats.add(lance.get(2, TimeUnit.MINUTES));
            }
            return resultats;
        } finally {
            fils.shutdownNow();
        }
    }
}
