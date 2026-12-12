package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Statistiques à I-CLSC en HL7 v2.x, et leur fichier de repli (addenda 1, Q6, Q7, Q22, Q23; ADR-0170). */
@DisplayName("Statistiques à I-CLSC en HL7 v2.x (ADR-0170)")
class StatistiquesICLSCTest {

    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z");
    private static final Instant ENVOI = Instant.parse("2027-03-01T15:15:00Z");
    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final UUID SERVICE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final MessageStatistiqueICLSC.Emission EMISSION = new MessageStatistiqueICLSC.Emission(
            GabaritHl7ICLSC.hypotheseParDefaut(), "SQ-CN", ENVOI, QUEBEC);

    private static FaitICLSC fait(FaitICLSC.Nature nature, FaitICLSC.TypeDIntervention type) {
        return new FaitICLSC("SRV-VER:1", nature, "ICLSC-77", SERVICE, LE, "SOINS|INF",
                new FaitICLSC.Prestation(type, "inf.roy", "REALISE", 45));
    }

    @Nested
    @DisplayName("la statistique")
    class Statistique {

        @Test
        @DisplayName("une statistique sans clé, nature, objet, date ou prestation est refusée, à clé")
        void incomplete() {
            FaitICLSC.Prestation prestation = new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.DIRECTE, "i",
                    "REALISE", 0);
            for (Object[] manque : new Object[][] {{null, FaitICLSC.Nature.INTERVENTION, SERVICE, LE, prestation},
                    {" ", FaitICLSC.Nature.INTERVENTION, SERVICE, LE, prestation}, {"K", null, SERVICE, LE, prestation},
                    {"K", FaitICLSC.Nature.INTERVENTION, null, LE, prestation},
                    {"K", FaitICLSC.Nature.INTERVENTION, SERVICE, null, prestation},
                    {"K", FaitICLSC.Nature.INTERVENTION, SERVICE, LE, null}}) {
                assertThatThrownBy(() -> new FaitICLSC((String) manque[0], (FaitICLSC.Nature) manque[1], "I",
                        (UUID) manque[2], (Instant) manque[3], "S", (FaitICLSC.Prestation) manque[4]))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("une prestation");
            }
        }

        @Test
        @DisplayName("l'usager est nommé par son identifiant I-CLSC; le code de service absent devient vide")
        void identifiant() {
            FaitICLSC.Prestation prestation = new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.DIRECTE, "i",
                    "REALISE", 0);
            for (String identifiant : new String[] {null, " "}) {
                assertThatThrownBy(() -> new FaitICLSC("K", FaitICLSC.Nature.INTERVENTION, identifiant, SERVICE, LE,
                        "S", prestation)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("identifiant I-CLSC");
            }
            assertThat(new FaitICLSC("K", FaitICLSC.Nature.CORRECTION, "I", SERVICE, LE, null, prestation)
                    .codeDeService()).isEmpty();
        }

        @Test
        @DisplayName("Q23 : seule une intervention ou sa correction est une statistique — une demande n'en est pas")
        void natures() {
            assertThat(FaitICLSC.Nature.values()).containsExactly(FaitICLSC.Nature.INTERVENTION,
                    FaitICLSC.Nature.CORRECTION);
            assertThat(FaitICLSC.TypeDIntervention.values()).containsExactly(FaitICLSC.TypeDIntervention.DIRECTE,
                    FaitICLSC.TypeDIntervention.INDIRECTE);
        }

        @Test
        @DisplayName("Q23 : la prestation nomme son type, l'intervenant assigné et l'issue; sa durée n'est pas négative")
        void prestation() {
            for (Object[] manque : new Object[][] {{null, "i", "R"}, {FaitICLSC.TypeDIntervention.DIRECTE, null, "R"},
                    {FaitICLSC.TypeDIntervention.DIRECTE, " ", "R"}, {FaitICLSC.TypeDIntervention.DIRECTE, "i", null},
                    {FaitICLSC.TypeDIntervention.DIRECTE, "i", " "}}) {
                assertThatThrownBy(() -> new FaitICLSC.Prestation((FaitICLSC.TypeDIntervention) manque[0],
                        (String) manque[1], (String) manque[2], 10)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("intervenant assigné");
            }
            assertThatThrownBy(() -> new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.INDIRECTE, "i", "R", -1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("négative");
        }

        @Test
        @DisplayName("US-623 (Q19) : le mode de réalisation est porté tel quel, « non précisé » s'il manque")
        void modeDeRealisation() {
            FaitICLSC.TypeDIntervention directe = FaitICLSC.TypeDIntervention.DIRECTE;
            assertThat(new FaitICLSC.Prestation(directe, "i", "R", 5, " VISIO ").modeDeRealisation())
                    .isEqualTo("VISIO");
            assertThat(new FaitICLSC.Prestation(directe, "i", "R", 5).modeDeRealisation())
                    .isEqualTo(FaitICLSC.Prestation.MODE_NON_PRECISE).isEqualTo("NON_PRECISE");
            for (String absent : new String[] {null, "", "  "}) {
                assertThat(new FaitICLSC.Prestation(directe, "i", "R", 5, absent).modeDeRealisation())
                        .isEqualTo(FaitICLSC.Prestation.MODE_NON_PRECISE);
            }
        }
    }

    @Nested
    @DisplayName("le gabarit, hypothèse réglable")
    class Gabarit {

        @Test
        @DisplayName("l'hypothèse par défaut : DFT^P03 en 2.5, vers ICLSC chez MIRTH, autorité ICLSC, segment ZIC")
        void hypothese() {
            GabaritHl7ICLSC gabarit = GabaritHl7ICLSC.hypotheseParDefaut();
            assertThat(gabarit.entete()).isEqualTo(new GabaritHl7ICLSC.Entete("DFT^P03^DFT_P03", "2.5", "ICLSC",
                    "MIRTH"));
            assertThat(gabarit.autorite()).isEqualTo("ICLSC");
            assertThat(gabarit.segmentZ()).isEqualTo("ZIC");
            assertThat(gabarit.declencheur()).isEqualTo("P03");
            assertThat(new GabaritHl7ICLSC(new GabaritHl7ICLSC.Entete("ADT^A08", "2.3.1", "I-CLSC", "CIUSSS.CN"),
                    "RLS_03", "ZST").declencheur()).isEqualTo("A08");
        }

        @Test
        @DisplayName("un réglage qui casserait le message est refusé en le nommant")
        void invalide() {
            for (String[] entete : new String[][] {{null, "2.5", "A", "B"}, {"DFT|P03", "2.5", "A", "B"},
                    {"DFT", "2.5", "A", "B"}, {"DFT^P03", "3.0", "A", "B"}, {"DFT^P03", null, "A", "B"},
                    {"DFT^P03", "2.5", "A^B", "B"}, {"DFT^P03", "2.5", "A", ""}, {"DFT^P03", "2.5", "A", null}}) {
                assertThatThrownBy(() -> new GabaritHl7ICLSC.Entete(entete[0], entete[1], entete[2], entete[3]))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("est invalide");
            }
            GabaritHl7ICLSC.Entete entete = GabaritHl7ICLSC.hypotheseParDefaut().entete();
            assertThatThrownBy(() -> new GabaritHl7ICLSC(null, "ICLSC", "ZIC")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("a un en-tête");
            assertThatThrownBy(() -> new GabaritHl7ICLSC(entete, "IC|LSC", "ZIC"))
                    .hasMessageContaining("« autorite »").hasMessageContaining("« IC|LSC »");
            assertThatThrownBy(() -> new GabaritHl7ICLSC(entete, "ICLSC", "PID"))
                    .hasMessageContaining("« segmentZ »");
            assertThatThrownBy(() -> new GabaritHl7ICLSC(entete, "ICLSC", null)).hasMessageContaining("« null »");
        }
    }

    @Nested
    @DisplayName("le message HL7")
    class Message {

        @Test
        @DisplayName("une intervention directe : en-tête, usager par son seul identifiant I-CLSC, FT1, segment local")
        void intervention() {
            String texte = MessageStatistiqueICLSC.composer(fait(FaitICLSC.Nature.INTERVENTION,
                    FaitICLSC.TypeDIntervention.DIRECTE), EMISSION, "ABC123");
            assertThat(texte).endsWith("\r").doesNotContain("\n");
            MessageHl7 message = MessageHl7.analyser(texte);
            assertThat(message.segments()).extracting(SegmentHl7::nom)
                    .containsExactly("MSH", "EVN", "PID", "PV1", "FT1", "ZIC");
            SegmentHl7 msh = message.exiger("MSH");
            assertThat(List.of(msh.champ(3), msh.champ(4), msh.champ(5), msh.champ(6), msh.champ(7), msh.brut(9),
                    msh.champ(10), msh.champ(11), msh.champ(12))).containsExactly("TELESOIN", "SQ-CN", "ICLSC",
                    "MIRTH", "20270301101500-0500", "DFT^P03^DFT_P03", "ABC123", "P", "2.5");
            assertThat(message.exiger("EVN").brut(1)).isEqualTo("P03");
            assertThat(message.exiger("PID").brut(3)).isEqualTo("ICLSC-77^^^ICLSC^PI");
            assertThat(message.exiger("PV1").brut(2)).isEqualTo("O");
            SegmentHl7 ft1 = message.exiger("FT1");
            assertThat(List.of(ft1.champ(2), ft1.champ(4), ft1.champ(5), ft1.champ(6), ft1.champ(7), ft1.champ(10),
                    ft1.champ(20), ft1.champ(23))).containsExactly("SRV-VER:1", "20270301100000-0500",
                    "20270301101500-0500", "CG", "SOINS|INF", "45", "inf.roy", SERVICE.toString());
            assertThat(message.exiger("ZIC").brut(2) + "|" + message.exiger("ZIC").brut(3) + "|"
                    + message.exiger("ZIC").brut(4) + "|" + message.exiger("ZIC").brut(5))
                    .isEqualTo("DIRECTE|INTERVENTION|REALISE|NON_PRECISE");
        }

        @Test
        @DisplayName("US-623 (Q19) : le segment local porte le mode de réalisation du cadre normatif, échappé")
        void modeDeRealisation() {
            FaitICLSC fait = new FaitICLSC("SRV-VER:2", FaitICLSC.Nature.INTERVENTION, "ICLSC-77", SERVICE, LE, "S",
                    new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.DIRECTE, "inf.roy", "REALISE", 30,
                            "TELE|VISIO"));
            MessageHl7 message = MessageHl7.analyser(MessageStatistiqueICLSC.composer(fait, EMISSION, "M1"));
            assertThat(message.exiger("ZIC").champ(5)).isEqualTo("TELE|VISIO");
            assertThat(message.exiger("ZIC").brut(5)).isEqualTo("TELE\\F\\VISIO");
        }

        @Test
        @DisplayName("une correction indirecte se dit AJ, et le segment local suit le gabarit")
        void correction() {
            MessageStatistiqueICLSC.Emission autre = new MessageStatistiqueICLSC.Emission(new GabaritHl7ICLSC(
                    new GabaritHl7ICLSC.Entete("ADT^A08", "2.3.1", "ICLSC", "MIRTH"), "RLS", "ZST"), "SQ-CN", ENVOI,
                    QUEBEC);
            MessageHl7 message = MessageHl7.analyser(MessageStatistiqueICLSC.composer(fait(FaitICLSC.Nature.CORRECTION,
                    FaitICLSC.TypeDIntervention.INDIRECTE), autre, "C1"));
            assertThat(message.exiger("FT1").champ(6)).isEqualTo("AJ");
            assertThat(message.exiger("PID").brut(3)).isEqualTo("ICLSC-77^^^RLS^PI");
            assertThat(message.exiger("ZST").brut(2)).isEqualTo("INDIRECTE");
            assertThat(message.exiger("ZST").brut(3)).isEqualTo("CORRECTION");
            assertThat(message.exiger("MSH").champ(12)).isEqualTo("2.3.1");
        }

        @Test
        @DisplayName("l'identifiant de contrôle tient en 20 majuscules ou chiffres, comme le veut HL7 v2.5")
        void controle() {
            FaitICLSC fait = fait(FaitICLSC.Nature.INTERVENTION, FaitICLSC.TypeDIntervention.DIRECTE);
            for (String controle : new String[] {null, "", "abc", "A".repeat(21), "A|B"}) {
                assertThatThrownBy(() -> MessageStatistiqueICLSC.composer(fait, EMISSION, controle))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("20 majuscules");
            }
        }
    }

    @Nested
    @DisplayName("le fichier de repli")
    class Repli {

        @Test
        @DisplayName("FHS, BHS, les messages tels quels, BTS avec leur nombre, FTS; le numéro nomme le fichier")
        void fichier() {
            String un = MessageStatistiqueICLSC.composer(fait(FaitICLSC.Nature.INTERVENTION,
                    FaitICLSC.TypeDIntervention.DIRECTE), EMISSION, "M1");
            String deux = MessageStatistiqueICLSC.composer(fait(FaitICLSC.Nature.CORRECTION,
                    FaitICLSC.TypeDIntervention.DIRECTE), EMISSION, "M2");
            LotHl7ICLSC lot = new LotHl7ICLSC("ICLSC-SQ-CN-1", EMISSION, List.of(un, deux));
            assertThat(lot.nomDeFichier()).isEqualTo("ICLSC-SQ-CN-1.hl7");
            String contenu = new String(lot.contenu(), StandardCharsets.UTF_8);
            assertThat(contenu).isEqualTo("FHS|^~\\&|TELESOIN|SQ-CN|ICLSC|MIRTH|20270301101500-0500||"
                    + "ICLSC-SQ-CN-1.hl7||ICLSC-SQ-CN-1\rBHS|^~\\&|TELESOIN|SQ-CN|ICLSC|MIRTH|20270301101500-0500"
                    + "||||ICLSC-SQ-CN-1\r" + un + deux + "BTS|2\rFTS|1\r");
        }

        @Test
        @DisplayName("un lot a un numéro en majuscules, un émetteur et au moins un message")
        void invalide() {
            List<String> un = List.of("MSH|^~\\&|X\r");
            for (String numero : new String[] {null, "lot 1", ""}) {
                assertThatThrownBy(() -> new LotHl7ICLSC(numero, EMISSION, un)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("majuscules");
            }
            assertThatThrownBy(() -> new LotHl7ICLSC("L", null, un)).hasMessageContaining("au moins un message");
            assertThatThrownBy(() -> new LotHl7ICLSC("L", EMISSION, null)).hasMessageContaining("au moins un message");
            assertThatThrownBy(() -> new LotHl7ICLSC("L", EMISSION, List.of()))
                    .hasMessageContaining("au moins un message");
        }
    }
}
