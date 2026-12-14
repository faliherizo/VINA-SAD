package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** L'inaptitude consignée à la fiche (US-646, ADR-0263) : un constat daté et précisé, levé une seule fois. */
@DisplayName("Inaptitude de l'usager")
class InaptitudeDeLUsagerTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 14);
    private static final GesteDuPersonnel GESTE = new GesteDuPersonnel("inf.julie",
            Instant.parse("2026-12-14T15:00:00Z"), AUJOURDHUI);

    private static InaptitudeDeLUsager consignee(LocalDate le, String precision) {
        return InaptitudeDeLUsager.consigner(new UUID(0x646, 1), new InaptitudeDeLUsager.Constat(USAGER, ICI, le,
                precision), GESTE);
    }

    @Test
    @DisplayName("se consigne avec son jour et sa précision épurée, en vigueur")
    void consigne() {
        InaptitudeDeLUsager inaptitude = consignee(AUJOURDHUI, "  Tutelle au majeur, jugement du 2026-11-02 ");

        assertThat(inaptitude.precision()).isEqualTo("Tutelle au majeur, jugement du 2026-11-02");
        assertThat(inaptitude.constateeLe()).isEqualTo(AUJOURDHUI);
        assertThat(inaptitude.estEnVigueur()).isTrue();
        assertThat(inaptitude.levee()).isEmpty();
        assertThat(inaptitude.consignation()).isEqualTo(GESTE);
        assertThat(inaptitude.usager()).isEqualTo(USAGER);
        assertThat(inaptitude.etablissement()).isEqualTo(ICI);
        assertThat(inaptitude.identifiant()).isEqualTo(new UUID(0x646, 1));
    }

    @ParameterizedTest(name = "jour {0}, précision « {1} » : refusée")
    @CsvSource(value = {"NUL, Évaluation", "2026-12-15, Évaluation", "2026-12-01, NUL", "2026-12-01, '  '"},
            nullValues = "NUL")
    @DisplayName("refuse un constat sans jour, à venir ou sans précision")
    void refuse(LocalDate le, String precision) {
        assertThatThrownBy(() -> consignee(le, precision)).isInstanceOf(InaptitudeInvalide.class);
    }

    @Test
    @DisplayName("borne la précision à 500 caractères")
    void borne() {
        assertThat(consignee(AUJOURDHUI, "x".repeat(500)).precision()).hasSize(500);
        assertThatThrownBy(() -> consignee(AUJOURDHUI, "x".repeat(501))).isInstanceOf(InaptitudeInvalide.class);
    }

    @Test
    @DisplayName("se lève une seule fois")
    void leveeUneFois() {
        InaptitudeDeLUsager inaptitude = consignee(AUJOURDHUI.minusDays(3), "Évaluation de l'inaptitude");

        inaptitude.lever(GESTE);

        assertThat(inaptitude.estEnVigueur()).isFalse();
        assertThat(inaptitude.levee()).contains(GESTE);
        assertThatThrownBy(() -> inaptitude.lever(GESTE)).isInstanceOf(AucuneInaptitudeEnVigueur.class);
    }

    @Test
    @DisplayName("se reconstitue levée ou non")
    void reconstitue() {
        InaptitudeDeLUsager.Constat constat = new InaptitudeDeLUsager.Constat(USAGER, ICI, AUJOURDHUI, "Mandat");

        assertThat(InaptitudeDeLUsager.reconstituer(UUID.randomUUID(), constat, GESTE, GESTE).estEnVigueur()).isFalse();
        assertThat(InaptitudeDeLUsager.reconstituer(UUID.randomUUID(), constat, GESTE, null).estEnVigueur()).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = MotifDeSuspension.class, names = "INAPTITUDE", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("la suspension pour un autre motif révoque aussi les invitations des proches")
    void autresMotifs(MotifDeSuspension motif) {
        assertThat(motif.revoqueLesInvitationsDesProches()).isTrue();
    }

    @Test
    @DisplayName("la suspension pour inaptitude garde les invitations des proches : le représentant en reçoit une")
    void inaptitudeGardeLesProches() {
        assertThat(MotifDeSuspension.INAPTITUDE.revoqueLesInvitationsDesProches()).isFalse();
    }
}
