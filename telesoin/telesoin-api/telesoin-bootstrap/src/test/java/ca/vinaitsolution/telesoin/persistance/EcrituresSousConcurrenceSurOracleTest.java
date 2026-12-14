package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.debit.ContratDuCompteurParFenetre;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurDeDebitRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurParFenetreJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ReservationDesNumerosDeBillets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Les écritures sous concurrence sur Oracle Database 23ai réel (US-609-h13, ADR-0267) : le contrat du compteur de quotas
 * et la réservation des numéros de référence en JPQL, sous des appels concurrents qui se disputent aussi la création de
 * leur ligne — Oracle n'a pas d'{@code on conflict} : Hibernate le rend par une insertion dont il compte le refus de la
 * clé pour zéro ligne, sans annuler la transaction —, et l'amorce de la tête de chaîne du journal, restée un upsert
 * rédigé par le dialecte, sous des premiers actes simultanés.
 */
@DisplayName("Compteurs en JPQL et amorce du journal sur Oracle, concurrence comprise (ADR-0267)")
class EcrituresSousConcurrenceSurOracleTest extends ContratJpaSurOracle implements ContratDuCompteurParFenetre {

    @Autowired private CompteurDeDebitRepository compteurs;
    @Autowired private PlatformTransactionManager transactionsJpa;
    @Autowired private ReservationDesNumerosDeBillets reservation;
    @Autowired private DepotJournal journal;
    @Autowired private ChaineDuJournal chaine;

    @Override
    public CompteurParFenetre compteur() {
        return new CompteurParFenetreJpa(compteurs, transactionsJpa);
    }

    @Test
    @DisplayName("des premiers actes simultanés d'un établissement neuf amorcent une seule tête et se scellent de 1 à N")
    void premiersActesSimultanes() throws Exception {
        IdentifiantEtablissement neuf = etablissementNeuf();
        int actes = 8;
        List<Callable<Void>> premiers = new ArrayList<>();
        for (int i = 0; i < actes; i++) {
            String auteur = "inf.premier." + i;
            premiers.add(() -> {
                journal.consigner(EntreeJournal.de(neuf, auteur, Set.of(Role.ROLE_TS_INTERVENANT),
                        ActeJournalise.CONSULTER_COHORTE, null, Instant.now(), 5, true));
                return null;
            });
        }
        try (ExecutorService executeur = Executors.newFixedThreadPool(actes)) {
            for (Future<Void> fait : executeur.invokeAll(premiers)) {
                fait.get();
            }
        }

        assertThat(sous(neuf, () -> chaine.maillons(neuf, 0, 100))).extracting(MaillonDuJournal::rang)
                .containsExactlyElementsOf(LongStream.rangeClosed(1, actes).boxed().toList());
        assertThat(sous(neuf, () -> chaine.tete(neuf)).rang()).isEqualTo(actes);
    }

    @Test
    @DisplayName("des réservations simultanées d'une année neuve prennent les rangs 1 à N, sans doublon ni trou")
    void reservationsSimultanees() throws Exception {
        int annee = ThreadLocalRandom.current().nextInt(2200, 9999);
        int nombre = 24;
        List<Callable<NumeroDeReference>> reservations = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            reservations.add(() -> reservation.reserver(annee));
        }
        List<NumeroDeReference> obtenus = new ArrayList<>();
        try (ExecutorService executeur = Executors.newFixedThreadPool(4)) {
            for (Future<NumeroDeReference> numero : executeur.invokeAll(reservations)) {
                obtenus.add(numero.get());
            }
        }

        assertThat(obtenus).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, nombre)
                .mapToObj(rang -> NumeroDeReference.de(annee, rang)).toList());
    }
}
