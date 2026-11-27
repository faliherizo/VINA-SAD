package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le versement d'une note au DCI en MDM, et la lecture de son accusé (critère 19.10, ADR-0066). */
@DisplayName("Versement au DCI : message MDM et accusé")
class VersementAuDciTest {

    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z");
    private static final UUID NOTE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID ANCIENNE = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final NumeroAssuranceMaladie NAM = new NumeroAssuranceMaladie("TREL48531216");

    private static NoteATransmettre note(Optional<UUID> rectifiee) {
        return new NoteATransmettre(NOTE, rectifiee, "VISITE", "Plaie | propre^sèche\nà revoir", 45, "inf.roy",
                LE.minusSeconds(3600), NAM, "Tremblay", "Louise", LocalDate.of(1948, 3, 12));
    }

    @Test
    @DisplayName("une note nouvelle part en MDM^T02 : NAM en PID-3, note échappée en OBX, document authentifié")
    void nouvelle() {
        String mdm = DocumentMdm.composer(note(Optional.empty()), "SQ-CN", LE, TORONTO);
        MessageHl7 lu = MessageHl7.analyser(mdm);
        assertThat(lu.entete().typeEtEvenement()).isEqualTo("MDM^T02");
        assertThat(lu.entete().identifiant()).isEqualTo(NOTE.toString());
        assertThat(lu.exiger("PID").composant(3, 4)).isEqualTo("RAMQ");
        assertThat(lu.exiger("PID").champ(3)).isEqualTo("TREL48531216");
        assertThat(lu.exiger("OBX").champ(5)).isEqualTo("Plaie | propre^sèche\nà revoir");
        assertThat(lu.exiger("TXA").champ(17)).isEqualTo("AU");
        assertThat(lu.exiger("TXA").champ(13)).isEmpty();
        assertThat(lu.exiger("NTE").champ(3)).isEqualTo("Durée : 45 min");
        assertThat(mdm).contains("|20270301100000-0500|");
    }

    @Test
    @DisplayName("une rectification part en MDM^T10 et nomme la note remplacée")
    void rectification() {
        MessageHl7 lu = MessageHl7.analyser(DocumentMdm.composer(note(Optional.of(ANCIENNE)), "SQ-CN", LE, TORONTO));
        assertThat(lu.entete().evenement()).isEqualTo("T10");
        assertThat(lu.exiger("TXA").champ(13)).isEqualTo(ANCIENNE.toString());
    }

    @Test
    @DisplayName("l'accusé du DCI : AA, AE avec ERR-8, AR avec MSA-3, illisible ou inconnu valent un rejet")
    void accuses() {
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AA|X\r"))
                .isEqualTo(new AccuseHl7.Reponse(CodeDAccuse.AA, ""));
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AE|X|Court\rERR|||207|E||||Usager inconnu\r")
                .explication()).isEqualTo("Usager inconnu");
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|AR|X|Version\rERR|||207|E\r"))
                .isEqualTo(new AccuseHl7.Reponse(CodeDAccuse.AR, "Version"));
        assertThat(AccuseHl7.lire("rien").code()).isEqualTo(CodeDAccuse.AR);
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|ZZ|X\r").explication())
                .isEqualTo("Accusé illisible.");
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\r").code()).isEqualTo(CodeDAccuse.AR);
    }

    @Test
    @DisplayName("ADR-0152 : le mode amélioré se lit — CA vaut acceptation, CE et CR un refus expliqué")
    void accusesDuModeAmeliore() {
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|CA|X\r"))
                .isEqualTo(new AccuseHl7.Reponse(CodeDAccuse.AA, ""));
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA|CE|X|File pleine\r"))
                .isEqualTo(new AccuseHl7.Reponse(CodeDAccuse.AE, "File pleine"));
        assertThat(AccuseHl7.lire("MSH|^~\\&|DCI|||||||ACK|1|P|2.5\rMSA| CR |X\rERR|||203|E||||Version refusée\r"))
                .isEqualTo(new AccuseHl7.Reponse(CodeDAccuse.AR, "Version refusée"));
    }

    @Test
    @DisplayName("ADR-0152 : le MDM porte la visite minimale (PV1) que MDM_T02 exige, entre PID et TXA")
    void visiteMinimale() {
        MessageHl7 lu = MessageHl7.analyser(DocumentMdm.composer(note(Optional.empty()), "SQ-CN", LE, TORONTO));
        assertThat(lu.segments()).extracting(SegmentHl7::nom)
                .containsExactly("MSH", "EVN", "PID", "PV1", "TXA", "OBX", "NTE");
        assertThat(lu.exiger("PV1").champ(1)).isEqualTo("1");
        assertThat(lu.exiger("PV1").champ(2)).as("table 0004 : prestation externe").isEqualTo("O");
    }

    @Test
    @DisplayName("une note à transmettre exige son contenu, son auteur et l'identité de l'usager")
    void invariants() {
        assertThat(new NoteATransmettre(NOTE, null, "V", "r", 1, "a", LE, NAM, "T", "L", LocalDate.of(1948, 3, 12))
                .rectifiee()).isEmpty();
        Object[] valide = {NOTE, "V", "r", "a", LE, NAM, "T", "L", LocalDate.of(1948, 3, 12)};
        for (int manque = 0; manque < valide.length; manque++) {
            Object[] champs = valide.clone();
            champs[manque] = null;
            assertThatThrownBy(() -> new NoteATransmettre((UUID) champs[0], Optional.empty(), (String) champs[1],
                    (String) champs[2], 1, (String) champs[3], (Instant) champs[4], (NumeroAssuranceMaladie) champs[5],
                    (String) champs[6], (String) champs[7], (LocalDate) champs[8])).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
