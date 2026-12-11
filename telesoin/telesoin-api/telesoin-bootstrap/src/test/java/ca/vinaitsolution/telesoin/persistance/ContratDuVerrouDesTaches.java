package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationHauteDisponibilite;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Contrat du verrou des tâches planifiées (ShedLock, Devis 17.5; ADR-0049, ADR-0224), joué sur chaque SGBD réel avec
 * le fournisseur tel que {@link ConfigurationHauteDisponibilite} le construit.
 *
 * <p>Un « nœud » est un fournisseur neuf sur la même base : rien ne relie deux nœuds que la table
 * {@code verrou_ordonnanceur}, comme deux instances de l'API.
 */
public interface ContratDuVerrouDesTaches {

    JdbcTemplate jdbc();

    default LockProvider noeud() {
        return new ConfigurationHauteDisponibilite().verrouDesTachesPlanifiees(jdbc());
    }

    private static LockConfiguration tache(String nom, Duration auPlus, Duration auMoins) {
        return new LockConfiguration(Instant.now(), nom, auPlus, auMoins);
    }

    private static String nom() {
        return "essai-" + UUID.randomUUID();
    }

    @Test
    @DisplayName("contrat : un verrou pris par un nœud tient l'autre à l'écart, jusqu'à sa libération")
    default void unSeulNoeudALaFois() {
        LockProvider a = noeud();
        LockProvider b = noeud();
        LockConfiguration tache = tache(nom(), Duration.ofMinutes(1), Duration.ZERO);

        Optional<SimpleLock> deA = a.lock(tache);
        assertThat(deA).isPresent();
        assertThat(b.lock(tache)).as("B ne prend pas le verrou tenu par A").isEmpty();
        assertThat(a.lock(tache)).as("ni A une seconde fois").isEmpty();

        deA.orElseThrow().unlock();
        Optional<SimpleLock> deB = b.lock(tache);
        assertThat(deB).as("libéré par A, le verrou est à B").isPresent();
        deB.orElseThrow().unlock();
    }

    @Test
    @DisplayName("contrat : deux nœuds qui demandent au même instant un verrou neuf, huit fois chacun, l'obtiennent une fois")
    default void concurrence() throws Exception {
        List<LockProvider> noeuds = List.of(noeud(), noeud());
        LockConfiguration tache = tache(nom(), Duration.ofMinutes(1), Duration.ZERO);
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService fils = Executors.newFixedThreadPool(16);
        try {
            List<Future<Boolean>> demandes = new ArrayList<>();
            for (int rang = 0; rang < 16; rang++) {
                LockProvider noeud = noeuds.get(rang % 2);
                Callable<Boolean> demande = () -> {
                    depart.await();
                    return noeud.lock(tache).isPresent();
                };
                demandes.add(fils.submit(demande));
            }
            depart.countDown();
            int obtenus = 0;
            for (Future<Boolean> demande : demandes) {
                obtenus += demande.get(60, TimeUnit.SECONDS) ? 1 : 0;
            }
            assertThat(obtenus).isEqualTo(1);
        } finally {
            fils.shutdownNow();
        }
        assertThat(jdbc().queryForObject("select count(*) from verrou_ordonnanceur where nom = ?", Integer.class,
                tache.getName())).isEqualTo(1);
    }

    @Test
    @DisplayName("contrat : un verrou échu, que son nœud n'a pas rendu, est repris par l'autre")
    default void verrouEchu() throws Exception {
        LockConfiguration courte = tache(nom(), Duration.ofMillis(200), Duration.ZERO);
        assertThat(noeud().lock(courte)).isPresent();

        // Le verrou suit l'horloge de la base, que l'essai ne règle pas : seule une attente réelle le fait échoir.
        Thread.sleep(500);

        Optional<SimpleLock> repris = noeud().lock(tache(courte.getName(), Duration.ofMinutes(1), Duration.ZERO));
        assertThat(repris).isPresent();
        repris.orElseThrow().unlock();
    }

    @Test
    @DisplayName("contrat : rendu avant sa durée minimale, le verrou tient jusqu'à elle")
    default void dureeMinimale() {
        LockConfiguration tache = tache(nom(), Duration.ofMinutes(2), Duration.ofMinutes(1));
        noeud().lock(tache).orElseThrow().unlock();

        assertThat(noeud().lock(tache)).as("la tâche ne repasse pas avant sa durée minimale").isEmpty();
    }

    @Test
    @DisplayName("contrat : la ligne du verrou nomme le nœud qui le tient, et ses instants sont ceux de la base, en UTC")
    default void ligneDuVerrou() {
        LockConfiguration tache = tache(nom(), Duration.ofMinutes(5), Duration.ZERO);
        Instant avant = Instant.now().minusSeconds(60);
        noeud().lock(tache).orElseThrow();

        String par = jdbc().queryForObject("select verrouille_par from verrou_ordonnanceur where nom = ?",
                String.class, tache.getName());
        Long duree = jdbc().queryForObject(
                "select count(*) from verrou_ordonnanceur where nom = ? and verrouille_jusqua > verrouille_a "
                        + "and verrouille_a > ?", Long.class, tache.getName(),
                LocalDateTime.ofInstant(avant, ZoneOffset.UTC));
        assertThat(par).isNotBlank();
        assertThat(duree).as("pris il y a moins d'une minute à l'heure UTC, échu plus tard").isEqualTo(1);
    }
}
