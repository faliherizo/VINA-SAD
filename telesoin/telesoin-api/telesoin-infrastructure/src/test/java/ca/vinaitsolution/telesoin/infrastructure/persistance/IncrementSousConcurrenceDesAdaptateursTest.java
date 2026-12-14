package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

/**
 * Les compteurs qui créent leur ligne absente en JPQL (ADR-0267) : ce qu'ils décident entre incrément, création et
 * reprise. La concurrence réelle se prouve sur chaque SGBD par les contrats des ports.
 */
@DisplayName("Compteurs en JPQL : incrément, création, reprise après une course perdue; ancre du journal (ADR-0267)")
class IncrementSousConcurrenceDesAdaptateursTest {

    private static final Instant DEBUT = Instant.parse("2026-12-14T10:00:00Z");
    private static final FenetreDeQuota FENETRE = new FenetreDeQuota(DEBUT, DEBUT.plusSeconds(60));

    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);

    IncrementSousConcurrenceDesAdaptateursTest() {
        when(transactions.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    @Nested
    @DisplayName("Compteur de quotas partagé")
    class Debit {

        private final CompteurDeDebitRepository depot = mock(CompteurDeDebitRepository.class);
        private final CompteurParFenetreJpa compteur = new CompteurParFenetreJpa(depot, transactions);

        @Test
        @DisplayName("une fenêtre existante s'incrémente, puis se relit dans la même transaction")
        void existante() {
            when(depot.incrementer("cle", DEBUT)).thenReturn(1);
            when(depot.nombre("cle", DEBUT)).thenReturn(5L);

            assertThat(compteur.incrementer("cle", FENETRE)).isEqualTo(5L);
            verify(depot, never()).ouvrir(any(), any(), any());
        }

        @Test
        @DisplayName("une fenêtre absente s'ouvre à 1; ouverte entre-temps ailleurs, l'incrément se rejoue sur elle")
        void absentePuisCourse() {
            when(depot.incrementer("cle", DEBUT)).thenReturn(0, 0, 1);
            when(depot.ouvrir("cle", DEBUT, FENETRE.fin())).thenReturn(1, 0);
            when(depot.nombre("cle", DEBUT)).thenReturn(2L);

            assertThat(compteur.incrementer("cle", FENETRE)).isEqualTo(1L);
            assertThat(compteur.incrementer("cle", FENETRE)).isEqualTo(2L);
        }

        @Test
        @DisplayName("l'oubli des fenêtres closes passe au dépôt")
        void oubli() {
            when(depot.deleteFenetresCloses(DEBUT)).thenReturn(3);

            assertThat(compteur.oublierLesFenetresCloses(DEBUT)).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Numéros de référence des demandes de soutien")
    class Billets {

        private final CompteurDeBilletsRepository depot = mock(CompteurDeBilletsRepository.class);
        private final ReservationDesNumerosDeBillets reservation =
                new ReservationDesNumerosDeBillets(depot, transactions);

        @Test
        @DisplayName("la première réservation de l'année ouvre son compteur au rang 1, les suivantes l'avancent")
        void premiereEtSuivantes() {
            when(depot.avancer(2026)).thenReturn(0, 1);
            when(depot.ouvrir(2026)).thenReturn(1);
            when(depot.dernier(2026)).thenReturn(2);

            assertThat(reservation.reserver(2026)).isEqualTo(NumeroDeReference.de(2026, 1));
            assertThat(reservation.reserver(2026)).isEqualTo(NumeroDeReference.de(2026, 2));
            verify(depot).ouvrir(2026);
        }

        @Test
        @DisplayName("une année ouverte ailleurs au même instant : la réservation se rejoue et prend le rang suivant")
        void course() {
            when(depot.avancer(2027)).thenReturn(0, 1);
            when(depot.ouvrir(2027)).thenReturn(0);
            when(depot.dernier(2027)).thenReturn(2);

            assertThat(reservation.reserver(2027)).isEqualTo(NumeroDeReference.de(2027, 2));
        }
    }

    @Test
    @DisplayName("une ligne ni incrémentée ni créée après trois essais (effacée à chaque fois) : erreur, sans boucler")
    void sansFin() {
        CompteurDeBilletsRepository depot = mock(CompteurDeBilletsRepository.class);

        assertThatThrownBy(() -> new ReservationDesNumerosDeBillets(depot, transactions).reserver(2028))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("3 essais");
        verify(depot, times(IncrementSousConcurrence.ESSAIS)).ouvrir(2028);
    }

    @Test
    @DisplayName("sans gestionnaire de transactions, refusé à la construction")
    void sansTransactions() {
        assertThatThrownBy(() -> new IncrementSousConcurrence(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("une ancre se pose avec son rang, son empreinte et son compte, et se relit en tête de chaîne")
    void ancre() {
        UUID identifiant = UUID.randomUUID();
        TeteDeChaine tete = new TeteDeChaine(12, new Empreinte("a".repeat(64)));

        AncreDuJournalJpa ancre = AncreDuJournalJpa.de(new AncreDuJournalJpa.Pose(identifiant, "ICI", UUID.randomUUID(),
                DEBUT, DEBUT.plusSeconds(1)), tete, 40);

        assertThat(ancre.getId()).isEqualTo(identifiant);
        assertThat(ancre.isNew()).isTrue();
        assertThat(ancre.versDomaine()).isEqualTo(tete);
    }
}
