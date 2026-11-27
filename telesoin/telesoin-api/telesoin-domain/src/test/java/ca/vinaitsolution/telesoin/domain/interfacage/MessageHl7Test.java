package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le codage ER7 de HL7 v2 (critères 19.3, 19.4 et 19.6, ADR-0063) : lire, valider, accuser. */
@DisplayName("Messages HL7 v2 : analyse, en-tête et accusé")
class MessageHl7Test {

    static final String ADT = "MSH|^~\\&|DCI_CHU|CHU-QC|TELESOIN|CN|20261124083000-0500||ADT^A01^ADT_A01|MSG0001|P|2.5.1\r"
            + "EVN|A01|20261124083000\r"
            + "PID|1||123456^^^NAM^JHN~R-77^^^DCI_CHU^MR||Tremblay^Jeanne||19400101|F\r"
            + "PV1|1|I|7E^701^1||||||||||||||||CH\r";
    static final ZoneId QUEBEC = ZoneId.of("America/Toronto");

    private static RefusHl7 refus(Runnable action) {
        try {
            action.run();
        } catch (RefusHl7 refus) {
            return refus;
        }
        throw new AssertionError("Un refus était attendu.");
    }

    @Test
    @DisplayName("lit segments, champs, composants et répétitions selon les délimiteurs déclarés")
    void analyse() {
        MessageHl7 message = MessageHl7.analyser(ADT.replace("\r", "\r\n") + "\n\n");
        assertThat(message.segments()).extracting(SegmentHl7::nom).containsExactly("MSH", "EVN", "PID", "PV1");
        SegmentHl7 pid = message.exiger("PID");
        assertThat(pid.champ(5)).isEqualTo("Tremblay");
        assertThat(pid.composant(5, 2)).isEqualTo("Jeanne");
        assertThat(pid.composant(5, 9)).isEmpty();
        assertThat(pid.composant(99, 1)).isEmpty();
        assertThat(pid.repetitions(3)).hasSize(2);
        assertThat(pid.composantDe(pid.repetitions(3).get(1), 4)).isEqualTo("DCI_CHU");
        assertThat(pid.composantDe("x", 0)).isEmpty();
        assertThat(pid.brut(0)).isEmpty();
        SegmentHl7 msh = message.premier("MSH").orElseThrow();
        assertThat(msh.brut(1)).isEqualTo("|");
        assertThat(msh.brut(2)).isEqualTo("^~\\&");
        assertThat(msh.champ(3)).isEqualTo("DCI_CHU");
        assertThat(message.premier("OBX")).isEmpty();
        assertThat(refus(() -> message.exiger("OBX")).accuse()).isEqualTo(CodeDAccuse.AE);
    }

    @Test
    @DisplayName("délimiteurs propres à l'émetteur, sous-composants et échappements")
    void delimiteursEtEchappements() {
        MessageHl7 message = MessageHl7.analyser(
                "MSH#*@!$#A#B#C#D#20261124#*#ADT*A08#7#P#2.3\rNTE#1##Ligne !F! un !S! deux !T! !R! !E! !.br!fin$sous#\r");
        assertThat(message.delimiteurs()).isEqualTo(new Delimiteurs('#', '*', '@', '!', '$'));
        SegmentHl7 nte = message.exiger("NTE");
        assertThat(nte.champ(3)).isEqualTo("Ligne # un * deux $ @ ! \nfin");
        assertThat(message.entete().typeEtEvenement()).isEqualTo("ADT^A08");
        Delimiteurs normaux = Delimiteurs.NORMAUX;
        assertThat(normaux.encodage()).isEqualTo("^~\\&");
        assertThat(normaux.echapper("a|b^c&d~e\\f\rg\nh")).isEqualTo("a\\F\\b\\S\\c\\T\\d\\R\\e\\E\\f g\\.br\\h");
        assertThat(normaux.dechapper(normaux.echapper("a|b^c&d~e\\f\nh"))).isEqualTo("a|b^c&d~e\\f\nh");
        assertThat(normaux.dechapper("sans")).isEqualTo("sans");
    }

    @Test
    @DisplayName("ADR-0152 : le déséchappement se fait en un passage — un caractère rendu n'est jamais relu")
    void dechappementEnUnPassage() {
        Delimiteurs normaux = Delimiteurs.NORMAUX;
        assertThat(normaux.dechapper("\\E\\F\\E\\")).as("constat 1 du banc HL7").isEqualTo("\\F\\");
        for (String litteral : List.of("\\F\\", "\\S\\", "\\T\\", "\\R\\", "\\.br\\", "\\E\\", "a\\E\\b", "\\\\")) {
            assertThat(normaux.dechapper(normaux.echapper(litteral))).as(litteral).isEqualTo(litteral);
        }
        assertThat(normaux.dechapper("\\F\\\\S\\\\T\\\\R\\\\E\\\\.br\\")).isEqualTo("|^&~\\\n");
        assertThat(normaux.dechapper("gras \\H\\vrai\\N\\ fin")).as("séquence inconnue gardée")
                .isEqualTo("gras \\H\\vrai\\N\\ fin");
        assertThat(normaux.dechapper("a\\ b\\F\\c")).as("échappement isolé, puis séquence valide")
                .isEqualTo("a\\ b|c");
        assertThat(normaux.dechapper("fin ouverte \\F")).isEqualTo("fin ouverte \\F");
        assertThat(normaux.dechapper("\\")).isEqualTo("\\");
    }

    @Test
    @DisplayName("ADR-0152 : MSH-10 se lit même d'un en-tête refusé; absent ou trop long, il n'y en a pas")
    void identifiantDeControle() {
        assertThat(MessageHl7.analyser("MSH|^~\\&|DCI||||||ADT^A01| M-22 |P|2.2\r").identifiantDeControle())
                .contains("M-22");
        assertThat(MessageHl7.analyser("MSH|^~\\&|DCI||||||ADT^A01||P|2.5\r").identifiantDeControle()).isEmpty();
        assertThat(MessageHl7.analyser("MSH|^~\\&|DCI\r").identifiantDeControle()).isEmpty();
        assertThat(MessageHl7.analyser("MSH|^~\\&|DCI||||||ADT^A01|" + "9".repeat(199) + "|P|2.2\r")
                .identifiantDeControle()).hasValueSatisfying(identifiant -> assertThat(identifiant).hasSize(199));
        assertThat(MessageHl7.analyser("MSH|^~\\&|DCI||||||ADT^A01|" + "9".repeat(200) + "|P|2.2\r")
                .identifiantDeControle()).isEmpty();
    }

    @Test
    @DisplayName("rejette (AR) un message vide, sans MSH, mal encodé ou aux segments mal formés")
    void rejets() {
        assertThat(refus(() -> MessageHl7.analyser(null)).code()).isEqualTo(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS);
        assertThat(refus(() -> MessageHl7.analyser(" \r ")).accuse()).isEqualTo(CodeDAccuse.AR);
        assertThat(refus(() -> MessageHl7.analyser("PID|1\r")).segment()).isEqualTo("MSH");
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~")).code()).isEqualTo(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~|AB")).code()).isEqualTo(CodeDErreurHl7.TYPE_DE_DONNEE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&")).code()).isEqualTo(CodeDErreurHl7.TYPE_DE_DONNEE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^^\\&|A")).code()).isEqualTo(CodeDErreurHl7.TYPE_DE_DONNEE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~|&|A")).code()).isEqualTo(CodeDErreurHl7.TYPE_DE_DONNEE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A\rpid|1")).segment()).isEqualTo("pid");
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A\rPIDX|1")).getMessage()).contains("segment 2");
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A\rPI")).segment()).isEqualTo("PI");
        assertThat(MessageHl7.analyser("MSH|^~\\&|A\rZZZ").premier("ZZZ").orElseThrow().champ(1)).isEmpty();
    }

    @Test
    @DisplayName("l'en-tête exige source, type, identifiant et une version 2.3 ou plus")
    void entete() {
        EnTeteHl7 entete = MessageHl7.analyser(ADT).entete();
        assertThat(entete).isEqualTo(new EnTeteHl7("DCI_CHU", "CHU-QC", "TELESOIN", "CN", "20261124083000-0500",
                "ADT", "A01", "MSG0001", "P", "2.5.1"));
        assertThat(MessageHl7.analyser("MSH|^~\\&|A||||||ACK|1||2.4").entete().typeEtEvenement()).isEqualTo("ACK");
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|||||||ADT^A01|1|P|2.5").entete()).code())
                .isEqualTo(CodeDErreurHl7.CHAMP_REQUIS_ABSENT);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A||||||ADT^A01|" + "x".repeat(200) + "|P|2.5")
                .entete()).code()).isEqualTo(CodeDErreurHl7.TYPE_DE_DONNEE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A||||||ADT^A01|1|P|2.2").entete()).code())
                .isEqualTo(CodeDErreurHl7.VERSION_NON_PRISE_EN_CHARGE);
        assertThat(refus(() -> MessageHl7.analyser("MSH|^~\\&|A||||||ADT^A01|1|P|3.0").entete()).accuse())
                .isEqualTo(CodeDAccuse.AR);
        assertThat(MessageHl7.analyser("MSH|^~\\&|A||||||ADT^A01|1|P|2.10").entete().version()).isEqualTo("2.10");
    }

    @Test
    @DisplayName("horodatages : précisions, décalage, fuseau de l'établissement, forme invalide")
    void horodatages() {
        assertThat(HorodatageHl7.lire("20261124083000-0500", QUEBEC, "EVN"))
                .contains(Instant.parse("2026-11-24T13:30:00Z"));
        assertThat(HorodatageHl7.lire("202611240830", QUEBEC, "EVN")).contains(Instant.parse("2026-11-24T13:30:00Z"));
        assertThat(HorodatageHl7.lire("20261124", QUEBEC, "EVN")).contains(Instant.parse("2026-11-24T05:00:00Z"));
        assertThat(HorodatageHl7.lire("2026", QUEBEC, "EVN")).contains(Instant.parse("2026-01-01T05:00:00Z"));
        assertThat(HorodatageHl7.lire("20261124083000.123+0000", QUEBEC, "EVN"))
                .contains(Instant.parse("2026-11-24T08:30:00Z"));
        assertThat(HorodatageHl7.lire(" ", QUEBEC, "EVN")).isEmpty();
        assertThat(HorodatageHl7.lire(null, QUEBEC, "EVN")).isEmpty();
        assertThat(refus(() -> HorodatageHl7.lire("hier", QUEBEC, "PV1")).segment()).isEqualTo("PV1");
        assertThat(refus(() -> HorodatageHl7.lire("20261399", QUEBEC, "PV1")).accuse()).isEqualTo(CodeDAccuse.AE);
        assertThat(HorodatageHl7.ecrire(Instant.parse("2026-11-24T13:30:00Z"), QUEBEC)).isEqualTo("20261124083000-0500");
    }

    @Test
    @DisplayName("accusés AA, AE avec ERR, et AR d'un message illisible")
    void accuses() {
        AccuseHl7 accuse = new AccuseHl7("TELESOIN", "ACK-1", Instant.parse("2026-11-24T13:30:00Z"), QUEBEC);
        EnTeteHl7 entete = MessageHl7.analyser(ADT).entete();
        assertThat(accuse.accuser(Optional.of(entete), CodeDAccuse.AA, Optional.empty())).isEqualTo(
                "MSH|^~\\&|TELESOIN|CN|DCI_CHU|CHU-QC|20261124083000-0500||ACK^A01^ACK|ACK-1|P|2.5.1\rMSA|AA|MSG0001|\r");
        String ae = accuse.accuser(Optional.of(entete), CodeDAccuse.AE, Optional.of(RefusHl7.erreur(
                CodeDErreurHl7.IDENTIFIANT_INCONNU, "PID", "Usager inconnu | à rapprocher")));
        assertThat(ae).contains("MSA|AE|MSG0001|Usager inconnu \\F\\ à rapprocher\r")
                .endsWith("ERR|PID^1^^204&Unknown key identifier||204^Unknown key identifier^HL70357|E||||"
                        + "Usager inconnu \\F\\ à rapprocher\r");
        String ar = accuse.accuser(Optional.empty(), CodeDAccuse.AR,
                Optional.of(RefusHl7.rejet(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, "", "Illisible")));
        assertThat(ar).startsWith("MSH|^~\\&|TELESOIN||||20261124083000-0500||ACK^^ACK|ACK-1|P|2.5\rMSA|AR||Illisible");
        EnTeteHl7 sansMode = new EnTeteHl7("A", "", "", "", "", "ADT", "A08", "9", "", "2.3");
        assertThat(accuse.accuser(Optional.of(sansMode), CodeDAccuse.AA, Optional.empty())).contains("|ACK-1|P|2.3");
    }

    @Test
    @DisplayName("un refus ne s'accuse jamais AA et porte un segment, au besoin vide")
    void refusHl7() {
        assertThatThrownBy(() -> new RefusHl7(CodeDAccuse.AA, CodeDErreurHl7.ERREUR_INTERNE, "", "x"))
                .isInstanceOf(IllegalArgumentException.class);
        RefusHl7 refus = new RefusHl7(CodeDAccuse.AE, CodeDErreurHl7.ERREUR_INTERNE, null, "x");
        assertThat(refus.segment()).isEmpty();
        assertThat(CodeDErreurHl7.ERREUR_INTERNE.code()).isEqualTo("207");
        assertThat(CodeDErreurHl7.TYPE_DE_MESSAGE_NON_PRIS_EN_CHARGE.libelle()).isEqualTo("Unsupported message type");
    }

    @Test
    @DisplayName("ADR-0152 : le rejet d'un en-tête refusé reprend en MSA-2 l'identifiant de contrôle lu, échappé")
    void rejetDEnTeteCorrele() {
        AccuseHl7 accuse = new AccuseHl7("TELESOIN", "ACK-2", Instant.parse("2026-11-24T13:31:00Z"),
                ZoneId.of("America/Toronto"));
        RefusHl7 version = RefusHl7.rejet(CodeDErreurHl7.VERSION_NON_PRISE_EN_CHARGE, "MSH", "Version 2.2.");
        assertThat(accuse.accuser(Optional.empty(), Optional.of("M|7"), CodeDAccuse.AR, Optional.of(version)))
                .contains("\rMSA|AR|M\\F\\7|Version 2.2.\r");
        assertThat(accuse.accuser(Optional.empty(), Optional.empty(), CodeDAccuse.AR, Optional.of(version)))
                .contains("\rMSA|AR||Version 2.2.\r");
    }
}
