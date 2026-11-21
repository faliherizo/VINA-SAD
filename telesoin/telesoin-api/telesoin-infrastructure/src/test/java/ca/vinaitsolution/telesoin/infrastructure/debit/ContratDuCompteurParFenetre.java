package ca.vinaitsolution.telesoin.infrastructure.debit;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat de {@link CompteurParFenetre}, exécuté contre chaque implantation (ADR-0049) : celle de
 * l'instance ici, la partagée sur PostgreSQL réel dans le module d'assemblage.
 *
 * <p>Une interface plutôt qu'une classe abstraite : l'essai sur PostgreSQL hérite déjà de son socle,
 * et doit pouvoir signer ce contrat en plus.
 */
public interface ContratDuCompteurParFenetre {

    CompteurParFenetre compteur();

    private static String cle() {
        return "essai-" + UUID.randomUUID();
    }

    private static FenetreDeQuota fenetre(Instant debut) {
        return new FenetreDeQuota(debut, debut.plus(Duration.ofMinutes(1)));
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MINUTES);
    }

    @Test
    @DisplayName("contrat : compte 1, 2, 3 pour un même client dans une même fenêtre")
    default void compteDansLaFenetre() {
        String cle = cle();
        FenetreDeQuota fenetre = fenetre(maintenant());

        assertThat(List.of(compteur().incrementer(cle, fenetre), compteur().incrementer(cle, fenetre),
                compteur().incrementer(cle, fenetre))).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("contrat : deux clients, ou deux fenêtres, ne partagent jamais leur compte")
    default void comptesSepares() {
        String cle = cle();
        String autre = cle();
        Instant debut = maintenant();
        compteur().incrementer(cle, fenetre(debut));
        compteur().incrementer(cle, fenetre(debut));

        assertThat(compteur().incrementer(autre, fenetre(debut))).isEqualTo(1);
        assertThat(compteur().incrementer(cle, fenetre(debut.plus(Duration.ofMinutes(1))))).isEqualTo(1);
    }

    @Test
    @DisplayName("contrat : sous des appels concurrents, ni perte ni doublon")
    default void concurrence() throws Exception {
        String cle = cle();
        FenetreDeQuota fenetre = fenetre(maintenant());
        int fils = 8;
        int parFil = 25;
        ExecutorService executeur = Executors.newFixedThreadPool(fils);
        try {
            List<Callable<List<Long>>> taches = new ArrayList<>();
            for (int i = 0; i < fils; i++) {
                taches.add(() -> {
                    List<Long> vus = new ArrayList<>();
                    for (int j = 0; j < parFil; j++) {
                        vus.add(compteur().incrementer(cle, fenetre));
                    }
                    return vus;
                });
            }
            Set<Long> rendus = new TreeSet<>();
            int total = 0;
            for (Future<List<Long>> resultat : executeur.invokeAll(taches)) {
                rendus.addAll(resultat.get());
                total += resultat.get().size();
            }

            assertThat(total).isEqualTo(fils * parFil);
            assertThat(rendus).as("chaque appel a reçu un rang distinct, de 1 au total").hasSize(fils * parFil)
                    .first().isEqualTo(1L);
            assertThat(rendus).last().isEqualTo((long) fils * parFil);
        } finally {
            executeur.shutdownNow();
        }
    }

    @Test
    @DisplayName("contrat : n'oublie que les fenêtres finies à l'instant donné, frontière comprise")
    default void oubli() {
        String close = cle();
        String limite = cle();
        String ouverte = cle();
        Instant avant = maintenant().minus(Duration.ofDays(400));
        compteur().incrementer(close, fenetre(avant.minus(Duration.ofMinutes(5))));
        compteur().incrementer(limite, fenetre(avant.minus(Duration.ofMinutes(1))));
        compteur().incrementer(ouverte, fenetre(avant));

        assertThat(compteur().oublierLesFenetresCloses(avant)).isGreaterThanOrEqualTo(2);

        assertThat(compteur().incrementer(close, fenetre(avant.minus(Duration.ofMinutes(5))))).isEqualTo(1);
        assertThat(compteur().incrementer(limite, fenetre(avant.minus(Duration.ofMinutes(1))))).isEqualTo(1);
        assertThat(compteur().incrementer(ouverte, fenetre(avant))).isEqualTo(2);
    }
}
