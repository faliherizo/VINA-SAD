package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-585 — l'entrée de journal d'une assignation nomme ses conflits, sans détail ni motif, dans la longueur permise. */
@DisplayName("Conflits au journal (US-585)")
class ConflitsAuJournalTest {

    private static VueConflit conflit(String intervenant, String gravite) {
        return new VueConflit(intervenant, "CHEVAUCHEMENT", gravite, "Avertissement — Chevauchement",
                "Consigne : chien agressif");
    }

    @Test
    @DisplayName("aucun conflit : aucune précision")
    void sansConflit() {
        assertThat(ConflitsAuJournal.precision("Titre", List.of())).isNull();
    }

    @Test
    @DisplayName("la nature et la gravité, jamais le détail")
    void sansDetail() {
        String precision = ConflitsAuJournal.precision("Titre", List.of(conflit("inf.a", "AVERTISSEMENT")));
        assertThat(precision).isEqualTo("Titre : inf.a CHEVAUCHEMENT (AVERTISSEMENT)").doesNotContain("chien");
    }

    @Test
    @DisplayName("une longue liste est tronquée à la longueur d'une précision, signe de troncature compris")
    void tronquee() {
        List<VueConflit> nombreux = IntStream.range(0, 30).mapToObj(rang -> conflit("intervenant." + rang,
                "BLOCAGE")).toList();
        String precision = ConflitsAuJournal.precision("Titre", nombreux);
        assertThat(precision).hasSize(EntreeJournal.PRECISION_MAXIMALE).endsWith("…");
    }

    @Test
    @DisplayName("le titre dit dérogation dès qu'un conflit bloquant a été levé")
    void titre() {
        assertThat(ConflitsAuJournal.titreDesAcceptes(List.of(conflit("a", "AVERTISSEMENT"))))
                .isEqualTo("Avertissements acceptés");
        assertThat(ConflitsAuJournal.titreDesAcceptes(List.of(conflit("a", "AVERTISSEMENT"), conflit("b", "BLOCAGE"))))
                .isEqualTo("Dérogation, conflits levés");
    }

    @Test
    @DisplayName("un refus en attente de motif se dit aussi au journal")
    void refusEnAttente() {
        AssignationRefusee attente = new AssignationRefusee("m", List.of(conflit("a", "AVERTISSEMENT")), false, false);
        assertThat(attente.precisionAuJournal()).startsWith("En attente de motif : ");
        assertThat(attente.estDerogeable()).isFalse();
    }
}
