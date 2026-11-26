package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** QBP^Q22 et RSP^K22 (19.9, ADR-0111). */
@DisplayName("Interrogation de l'index patient")
class InterrogationQbpTest {

    private static final InterrogationQbp Q = new InterrogationQbp("Q-1", "CN", new InterrogationQbp.Criteres(
            Optional.empty(), Optional.empty(), " Tremblay ", "Lou^ise", Optional.of(LocalDate.of(1948, 3, 12))));

    private static String reponse(String type, String msa, String qak, String... pids) {
        return "MSH|^~\\&|IPM|RSS|TELESOIN|CN|20270301100000||" + type + "|R1|P|2.5\r" + msa + "\r"
                + (qak.isEmpty() ? "" : qak + "\r") + String.join("", pids);
    }

    @Test
    @DisplayName("QBP^Q22 porte l'identifiant, les critères échappés et la limite")
    void composer() {
        MessageHl7 message = MessageHl7.analyser(Q.composer(Instant.parse("2027-03-01T15:00:00Z"),
                ZoneId.of("America/Toronto")));
        assertThat(message.entete().typeEtEvenement()).isEqualTo("QBP^Q22");
        assertThat(message.exiger("QPD").champ(2)).isEqualTo("Q-1");
        assertThat(message.exiger("QPD").repetitions(3)).containsExactly("@PID.5.1.1^Tremblay",
                "@PID.5.2^Lou\\S\\ise", "@PID.7.1^19480312");
        assertThat(message.exiger("RCP").champ(2)).isEqualTo("20");
    }

    @Test
    @DisplayName("il faut un NAM, un identifiant, ou un nom et un prénom")
    void criteres() {
        assertThatThrownBy(() -> new InterrogationQbp.Criteres(Optional.empty(), Optional.empty(), null, "L",
                Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new InterrogationQbp.Criteres(Optional.empty(), Optional.empty(), "T", null,
                Optional.empty())).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("OK rend les personnes, les illisibles comptées à part; NF n'en rend aucune")
    void lire() {
        InterrogationQbp.Reponse ok = Q.lire(reponse("RSP^K22", "MSA|AA|Q-1", "QAK|Q-1|OK",
                "PID|1||A^^^IPM||Tremblay^Louise\r", "PID|2||B^^^IPM||Tremblay^Lise||pasunedate\r"));
        assertThat(ok.personnes()).hasSize(1);
        assertThat(ok.illisibles()).isEqualTo(1);
        assertThat(Q.lire(reponse("RSP^K22", "MSA|AA|Q-1", "QAK|Q-1|NF")).personnes()).isEmpty();
    }

    @Test
    @DisplayName("un refus, une réponse d'un autre type, pour une autre demande ou sans statut ne se lit pas")
    void refus() {
        assertThatThrownBy(() -> Q.lire(reponse("RSP^K22", "MSA|AE|Q-1|Trop large", ""))).isInstanceOf(
                IndexPatientIndisponible.class).hasMessageContaining("Trop large");
        for (String inattendue : new String[] {reponse("ACK", "MSA|AA|Q-1", "QAK|Q-1|OK"),
                reponse("RSP^K22", "MSA|AA|Q-2", "QAK|Q-1|OK"), reponse("RSP^K22", "MSA|AA|Q-1", "QAK|Q-1|AE"),
                reponse("RSP^K22", "MSA|AA|Q-1", "")}) {
            assertThatThrownBy(() -> Q.lire(inattendue)).isInstanceOf(IndexPatientIndisponible.class)
                    .hasMessageContaining("inattendue");
        }
    }
}
