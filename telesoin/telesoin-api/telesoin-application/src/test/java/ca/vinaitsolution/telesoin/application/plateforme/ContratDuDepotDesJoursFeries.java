package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link DepotJoursFeries} et {@link JoursFeries} (ADR-0192), exécuté contre chaque implémentation :
 * le double en mémoire et l'adaptateur sur PostgreSQL. Un même adaptateur sert l'administration et la lecture par les
 * calendriers; ce qui s'inscrit ou se retire se lit aussitôt par les deux.
 *
 * <p>La liste peut déjà porter d'autres jours (la liste de départ de Liquibase 244) : chaque essai tire une année
 * lointaine qui n'appartient qu'à lui, et ne juge que ses propres jours.
 */
public abstract class ContratDuDepotDesJoursFeries {

    private static final Instant INSCRIT_A = Instant.parse("2026-12-05T15:30:00Z");

    /** L'adaptateur éprouvé, côté administration. */
    protected abstract DepotJoursFeries depot();

    /** Le même adaptateur, côté calendriers. */
    protected abstract JoursFeries lecture();

    private static LocalDate jourLointain(int mois, int jour) {
        return LocalDate.of(ThreadLocalRandom.current().nextInt(2200, 9000), mois, jour);
    }

    private static JourFerie ferie(LocalDate jour, String libelle, String libelleEnAnglais) {
        return new JourFerie(jour, libelle, libelleEnAnglais, new JourFerie.Inscription("exploitant", INSCRIT_A));
    }

    @Test
    @DisplayName("contrat : un jour inscrit se relit tel quel, et les calendriers le voient aussitôt")
    void inscritSeRelit() {
        LocalDate noel = jourLointain(12, 25);
        JourFerie inscrit = ferie(noel, "Noël", "Christmas Day");
        depot().inscrire(inscrit);
        try {
            assertThat(depot().le(noel)).contains(inscrit);
            assertThat(lecture().contient(noel)).isTrue();
            assertThat(lecture().dates()).contains(noel);
        } finally {
            depot().retirer(noel);
        }
    }

    @Test
    @DisplayName("contrat : un libellé anglais absent se relit absent")
    void sansAnglais() {
        LocalDate jour = jourLointain(6, 24);
        depot().inscrire(ferie(jour, "Fête nationale", null));
        try {
            assertThat(depot().le(jour)).hasValueSatisfying(lu -> assertThat(lu.libelleEnAnglais()).isNull());
        } finally {
            depot().retirer(jour);
        }
    }

    @Test
    @DisplayName("contrat : la liste se rend du plus ancien au plus récent")
    void ordonnee() {
        LocalDate premier = jourLointain(1, 1);
        LocalDate second = premier.withMonth(7);
        depot().inscrire(ferie(second, "Fête du Canada", null));
        depot().inscrire(ferie(premier, "Jour de l'An", null));
        try {
            assertThat(depot().tous()).map(JourFerie::jour).containsSubsequence(premier, second)
                    .isSorted();
        } finally {
            depot().retirer(premier);
            depot().retirer(second);
        }
    }

    @Test
    @DisplayName("contrat : un jour retiré disparaît, des calendriers aussi; retirer un jour absent ne change rien")
    void retire() {
        LocalDate jour = jourLointain(9, 1);
        depot().inscrire(ferie(jour, "Fête du Travail", null));
        assertThat(lecture().contient(jour)).isTrue();

        depot().retirer(jour);
        depot().retirer(jour);

        assertThat(depot().le(jour)).isEmpty();
        assertThat(lecture().contient(jour)).isFalse();
        assertThat(depot().tous()).map(JourFerie::jour).doesNotContain(jour);
    }
}
