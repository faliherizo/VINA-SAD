package ca.vinaitsolution.telesoin.domain.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le lot TSI1 et ses faits (critère 2.6, ADR-0064). */
@DisplayName("Lot de transmission à I-CLSC (format TSI1)")
class LotICLSCTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant LE = Instant.parse("2027-03-01T05:00:00Z");
    private static final UUID DEMANDE = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private static FaitICLSC fait(String detail) {
        return new FaitICLSC("DEM-EVT:1", FaitICLSC.Nature.STATUT, "ICLSC-77", DEMANDE, LE, "SAD", detail);
    }

    @Test
    @DisplayName("en-tête, une ligne par fait sans séparateur ni fin de ligne intrus, fin avec nombre et empreinte")
    void contenu() {
        LotICLSC lot = new LotICLSC("ICLSC-CN-1", ICI, LE, List.of(fait("En cours|\r\nurgent")));
        String contenu = new String(lot.contenu(), StandardCharsets.UTF_8);
        String ligne = "FA|STATUT|DEM-EVT:1|ICLSC-77|" + DEMANDE + "|2027-03-01T05:00:00Z|SAD|En cours///urgent\n";
        assertThat(contenu).isEqualTo("EN|TSI1|SQ-CN|ICLSC-CN-1|2027-03-01T05:00:00Z|1\n" + ligne + "FIN|1|"
                + LotICLSC.empreinte("SHA-256", ligne) + "\n");
        assertThatThrownBy(() -> LotICLSC.empreinte("SHA-0", "x")).isInstanceOf(IllegalStateException.class);
        assertThat(lot.nomDeFichier()).isEqualTo("ICLSC-CN-1.tsi");
        FaitICLSC sansDetail = new FaitICLSC("K", FaitICLSC.Nature.ASSIGNATION, "I", DEMANDE, LE, null, null);
        assertThat(sansDetail.codeDeService()).isEmpty();
        assertThat(sansDetail.detail()).isEmpty();
    }

    @Test
    @DisplayName("un lot a un numéro valide, un établissement, un instant et de 1 à 5000 faits")
    void invariants() {
        List<FaitICLSC> un = List.of(fait("x"));
        assertThatThrownBy(() -> new LotICLSC(null, ICI, LE, un)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("lot 1", ICI, LE, un)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("L", null, LE, un)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("L", ICI, null, un)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("L", ICI, LE, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("L", ICI, LE, List.of())).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LotICLSC("L", ICI, LE, Collections.nCopies(5001, fait("x"))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("5000");
        for (Object[] manque : new Object[][] {{null, FaitICLSC.Nature.STATUT, "I", DEMANDE, LE},
                {" ", FaitICLSC.Nature.STATUT, "I", DEMANDE, LE}, {"K", null, "I", DEMANDE, LE},
                {"K", FaitICLSC.Nature.STATUT, "I", null, LE}, {"K", FaitICLSC.Nature.STATUT, "I", DEMANDE, null},
                {"K", FaitICLSC.Nature.STATUT, null, DEMANDE, LE}, {"K", FaitICLSC.Nature.STATUT, " ", DEMANDE, LE}}) {
            assertThatThrownBy(() -> new FaitICLSC((String) manque[0], (FaitICLSC.Nature) manque[1],
                    (String) manque[2], (UUID) manque[3], (Instant) manque[4], "", ""))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
