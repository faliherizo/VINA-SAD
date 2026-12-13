package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Critère 19.7, US-647 (ADR-0028) — le report d'un consentement au dossier conservé, et son rétablissement. */
@DisplayName("Report des consentements à la fusion (US-647)")
class ReportDeConsentementTest {

    private static final Instant LE = Instant.parse("2026-12-12T15:00:00Z");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager VERSE = new IdentifiantUsager(new UUID(0, 2));
    private static final IdentifiantUsager CONSERVE = new IdentifiantUsager(new UUID(0, 1));
    private static final UUID CAUSE = new UUID(0, 47);

    private static Consentement accorde(IdentifiantUsager dossier, String beneficiaire) {
        return Consentement.accorder(dossier, ICI, new Consentement.Beneficiaire(beneficiaire,
                TypesDeBeneficiaireDEssai.PROCHE_AIDANT, PorteeConsentement.consultationSeule()), LE, "inf.essai");
    }

    private static Consentement revoque(IdentifiantUsager dossier, String beneficiaire) {
        Consentement consentement = accorde(dossier, beneficiaire);
        consentement.revoquer("Retiré par l'usager", LE);
        return consentement;
    }

    @Test
    @DisplayName("accordé au conservé s'il n'y porte aucun consentement actif pour ce bénéficiaire")
    void aAccorder() {
        Consentement duVerse = accorde(VERSE, "helene");

        assertThat(ReportDeConsentement.aAccorderAuConserve(duVerse, List.of(), LE)).isTrue();
        assertThat(ReportDeConsentement.aAccorderAuConserve(duVerse, List.of(accorde(CONSERVE, "marc"),
                revoque(CONSERVE, "helene")), LE)).isTrue();
        assertThat(ReportDeConsentement.aAccorderAuConserve(duVerse, List.of(accorde(CONSERVE, "helene")), LE))
                .as("le consentement déjà actif au conservé prévaut").isFalse();
    }

    @Test
    @DisplayName("rendu au versé seulement si l'usager n'a pas révoqué ce bénéficiaire au conservé")
    void aRetablir() {
        Consentement origine = accorde(VERSE, "helene");

        assertThat(ReportDeConsentement.aRetablir(origine, List.of(accorde(CONSERVE, "helene")), LE)).isTrue();
        assertThat(ReportDeConsentement.aRetablir(origine, List.of(revoque(CONSERVE, "helene")), LE)).isFalse();
        assertThat(ReportDeConsentement.aRetablir(origine, List.of(accorde(CONSERVE, "marc")), LE)).isFalse();
    }

    @Test
    @DisplayName("se clôt une fois : la clore de nouveau garde le premier rétablissement")
    void seClotUneFois() {
        ReportDeConsentement report = new ReportDeConsentement(new UUID(0, 8), ICI, CAUSE, CONSERVE, new UUID(0, 9),
                Optional.of(new UUID(0, 10)), LE, null, null);
        assertThat(report.estRetabli()).isFalse();
        assertThat(report.retabli()).isEmpty();

        ReportDeConsentement clos = report.clore(LE.plusSeconds(60), Optional.of(new UUID(0, 11)));

        assertThat(clos.estRetabli()).isTrue();
        assertThat(clos.retabli()).contains(new UUID(0, 11));
        assertThat(clos.reporte()).contains(new UUID(0, 10));
        assertThat(clos.clore(LE.plusSeconds(120), Optional.empty())).isSameAs(clos);
        assertThat(new ReportDeConsentement(new UUID(0, 8), ICI, CAUSE, CONSERVE, new UUID(0, 9), null, LE,
                Optional.empty(), Optional.empty()).reporte()).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"sans identifiant", "sans établissement", "sans cause", "sans conservé", "sans origine",
        "sans instant"})
    @DisplayName("nomme sa cause, le consentement d'origine et sa date, sous une clé traduite")
    void incomplet(String cas) {
        assertThatThrownBy(() -> new ReportDeConsentement(cas.equals("sans identifiant") ? null : new UUID(0, 8),
                cas.equals("sans établissement") ? null : ICI, cas.equals("sans cause") ? null : CAUSE,
                cas.equals("sans conservé") ? null : CONSERVE, cas.equals("sans origine") ? null : new UUID(0, 9),
                Optional.empty(), cas.equals("sans instant") ? null : LE, Optional.empty(), Optional.empty()))
                .isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.consentement.report-nomme-cause-origine-date"));
    }
}
