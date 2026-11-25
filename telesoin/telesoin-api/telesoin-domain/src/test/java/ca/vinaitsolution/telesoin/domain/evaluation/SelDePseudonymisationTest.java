package ca.vinaitsolution.telesoin.domain.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Sel de pseudonymisation versionné (ADR-0101)")
class SelDePseudonymisationTest {

    private static final String SEL = "un-sel-assez-long-pour-l-essai";
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final CleEnveloppee ENVELOPPE = new CleEnveloppee("v1", new byte[] {1});

    @Test
    @DisplayName("version positive ou nulle, au moins 16 caractères; jamais en clair dans une trace")
    void invariants() {
        assertThatThrownBy(() -> new SelDePseudonymisation(-1, SEL)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelDePseudonymisation(1, "quinze-caracter")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelDePseudonymisation(1, null)).isInstanceOf(RegleMetierViolee.class);
        SelDePseudonymisation sel = new SelDePseudonymisation(0, SEL);
        assertThat(sel.toString()).doesNotContain(SEL).contains("version=0");
    }

    @Test
    @DisplayName("le pseudonyme sous une version est celui de son sel")
    void pseudonymeSousUneVersion() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());

        assertThat(Pseudonyme.sous(usager, new SelDePseudonymisation(3, SEL))).isEqualTo(Pseudonyme.de(usager, SEL));
    }

    @Test
    @DisplayName("un sel enveloppé nomme son établissement, sa version (≥ 1), son auteur et son instant")
    void selEnveloppe() {
        Instant le = Instant.parse("2027-03-01T15:00:00Z");
        assertThat(new SelEnveloppe(ICI, 1, ENVELOPPE, "systeme", le).version()).isOne();
        assertThatThrownBy(() -> new SelEnveloppe(ICI, 0, ENVELOPPE, "systeme", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelEnveloppe(null, 1, ENVELOPPE, "systeme", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelEnveloppe(ICI, 1, null, "systeme", le)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelEnveloppe(ICI, 1, ENVELOPPE, "systeme", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelEnveloppe(ICI, 1, ENVELOPPE, " ", le)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new SelEnveloppe(ICI, 1, ENVELOPPE, null, le)).isInstanceOf(RegleMetierViolee.class);
    }
}
