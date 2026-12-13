package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static ca.vinaitsolution.telesoin.domain.facturationusagers.DecompteDesUsagersTest.usager;
import static ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrixTest.ICI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Clôture figée par empreinte, pseudonymes et avoirs (US-630, B.4 points 4 et 5)")
class ReleveClosEtAvoirTest {

    static final SelDePseudonymisation SEL = new SelDePseudonymisation(2, "sel-de-l-etablissement-1234");
    static final Geste CLOTURE = new Geste("vina", Instant.parse("2027-06-02T13:00:00Z"));
    static final MoisDeFacturation MAI = MoisDeFacturation.de("2027-05");

    static TotauxDuReleve totaux(String total) {
        CumulAuVolume cumul = new CumulAuVolume(1, 12L, 0L, -11L, false);
        return new TotauxDuReleve(ICI, MAI, ModeleDeLicence.USAGERS, 1, 1,
                new EffectifsDuMois(1, 1, 0, 2, 1, 1, 0),
                new FacturationDuType(TypeDeSuivi.COURT_TERME, 1, Montant.de("60"), Montant.de("5"), cumul),
                new FacturationDuType(TypeDeSuivi.LONG_TERME, 1, Montant.de("120"), Montant.de("10"), cumul),
                total == null ? null : Montant.de(total));
    }

    static List<LigneDuReleve> lignes() {
        return List.of(new LigneDuReleve(UsagerPseudonymise.de(usager(2), SEL), TypeDeSuivi.LONG_TERME, true),
                new LigneDuReleve(UsagerPseudonymise.de(usager(1), SEL), TypeDeSuivi.COURT_TERME, false));
    }

    static ReleveClos clos() {
        return ReleveClos.clore(totaux("15"), lignes(), SEL.version(), CLOTURE);
    }

    @Nested
    @DisplayName("Pseudonyme de facturation")
    class Pseudonyme {

        @Test
        @DisplayName("stable sous un même sel, distinct d'un usager à l'autre et d'un sel à l'autre")
        void stable() {
            UsagerPseudonymise une = UsagerPseudonymise.de(usager(1), SEL);
            assertThat(une).isEqualTo(UsagerPseudonymise.de(usager(1), SEL));
            assertThat(une).isNotEqualTo(UsagerPseudonymise.de(usager(2), SEL));
            assertThat(une).isNotEqualTo(UsagerPseudonymise.de(usager(1),
                    new SelDePseudonymisation(3, "un-autre-sel-de-seize-car")));
            assertThat(une.toString()).hasSize(16).doesNotContain(usager(1).valeur().toString());
        }

        @Test
        @DisplayName("propre à la facturation : il ne recoupe pas le condensat d'une extraction sous le même sel")
        void finalite() {
            String extraction = Condensat.sha256(SEL.valeur() + ":" + usager(1).valeur()).substring(0, 16);
            assertThat(UsagerPseudonymise.de(usager(1), SEL).valeur()).isNotEqualTo(extraction);
        }

        @Test
        @DisplayName("refuse une forme autre que seize chiffres hexadécimaux")
        void forme() {
            assertThatThrownBy(() -> new UsagerPseudonymise("ABC")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new UsagerPseudonymise(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("la clôture trie les lignes, horodate, et fige totaux et lignes par une empreinte vérifiable")
    void cloture() {
        ReleveClos releve = clos();

        assertThat(releve.lignes()).extracting(ligne -> ligne.pseudonyme().valeur()).isSorted();
        assertThat(releve.closLe()).isEqualTo(CLOTURE.le());
        assertThat(releve.closPar()).isEqualTo("vina");
        assertThat(releve.versionDuSel()).isEqualTo(2);
        assertThat(releve.estIntegre()).isTrue();
        assertThat(releve.empreinte().hex()).hasSize(64);
        assertThat(clos().empreinte()).isEqualTo(releve.empreinte());
        assertThat(releve.empreinte()).hasToString(releve.empreinte().hex());
    }

    @Test
    @DisplayName("une ligne ou un total changés hors de l'application rompent l'empreinte")
    void alteration() {
        ReleveClos releve = clos();
        List<LigneDuReleve> autres = new ArrayList<>(releve.lignes());
        autres.remove(0);
        assertThat(new ReleveClos(releve.totaux(), autres, 2, releve.empreinte(), releve.closLe(), "vina")
                .estIntegre()).isFalse();
        assertThat(new ReleveClos(totaux("15.01"), releve.lignes(), 2, releve.empreinte(), releve.closLe(), "vina")
                .estIntegre()).isFalse();
        assertThat(new ReleveClos(releve.totaux(), releve.lignes(), 3, releve.empreinte(), releve.closLe(), "vina")
                .estIntegre()).isFalse();
    }

    @Test
    @DisplayName("un relevé sans montant ne se clôt pas")
    void nonFacturable() {
        assertThatThrownBy(() -> ReleveClos.clore(totaux(null), lignes(), 2, CLOTURE))
                .isInstanceOf(ReleveNonFacturable.class).hasMessageContaining("2027-05");
    }

    @Test
    @DisplayName("un relevé clos porte ses totaux, son empreinte, sa date et son auteur; une ligne, son pseudonyme")
    void invariantes() {
        ReleveClos releve = clos();
        EmpreinteDuReleve empreinte = releve.empreinte();
        Instant le = releve.closLe();
        assertThatThrownBy(() -> new ReleveClos(null, null, 1, empreinte, le, "v")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveClos(totaux("1"), null, 1, null, le, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveClos(totaux("1"), null, 1, empreinte, null, "v"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveClos(totaux("1"), null, 1, empreinte, le, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ReleveClos(totaux("1"), null, 1, empreinte, le, " "))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(new ReleveClos(totaux("1"), null, 1, empreinte, le, "v").lignes()).isEmpty();
        assertThatThrownBy(() -> new EmpreinteDuReleve("XYZ")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EmpreinteDuReleve(null)).isInstanceOf(RegleMetierViolee.class);
        UsagerPseudonymise pseudonyme = UsagerPseudonymise.de(usager(1), SEL);
        assertThatThrownBy(() -> new LigneDuReleve(null, TypeDeSuivi.LONG_TERME, false))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LigneDuReleve(pseudonyme, null, false)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new LigneDuReleve(pseudonyme, TypeDeSuivi.COURT_TERME, true))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le condensat refuse un algorithme absent plutôt que de rendre un résultat faux")
    void algorithmeAbsent() {
        assertThatThrownBy(() -> Condensat.par("SHA-999", "x")).isInstanceOf(IllegalStateException.class);
    }

    @Nested
    @DisplayName("Avoirs")
    class Avoirs {

        private final Geste emission = new Geste("vina", Instant.parse("2027-06-20T13:00:00Z"));

        private Avoir emettre(List<Avoir> deja, String montant, String motif) {
            return Avoir.emettre(clos(), deja, new Avoir.Emission(UUID.randomUUID(), Montant.de(montant), motif),
                    emission);
        }

        @Test
        @DisplayName("s'ajoutent, numérotés, sans toucher au relevé clos")
        void ajoutSeul() {
            Avoir premier = emettre(List.of(), "5", "Usager compté deux fois");
            Avoir second = emettre(List.of(premier), "10", "Erreur de type");
            assertThat(premier.numero()).isEqualTo(1);
            assertThat(second.numero()).isEqualTo(2);
            assertThat(second.moisCorrige()).isEqualTo(MAI);
            assertThat(second.etablissement()).isEqualTo(ICI);
            assertThat(Avoir.total(List.of(premier, second))).hasToString("15.00");
            assertThat(clos().estIntegre()).isTrue();
        }

        @Test
        @DisplayName("ne dépassent jamais le montant du mois, et disent ce qui reste à déduire")
        void plafond() {
            Avoir premier = emettre(List.of(), "10", "Erreur");
            assertThatThrownBy(() -> emettre(List.of(premier), "5.01", "Encore"))
                    .isInstanceOf(AvoirExcedentaire.class).hasMessageContaining("5.00");
        }

        @Test
        @DisplayName("se motivent, et portent un montant supérieur à zéro")
        void refus() {
            assertThatThrownBy(() -> emettre(List.of(), "0", "Rien")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("supérieur à zéro");
            assertThatThrownBy(() -> emettre(List.of(), "1", " ")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("se motive");
            assertThatThrownBy(() -> emettre(List.of(), "1", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> emettre(List.of(), "1", "x".repeat(501))).isInstanceOf(RegleMetierViolee.class);
            UUID id = UUID.randomUUID();
            Montant un = Montant.de("1");
            Instant le = emission.le();
            assertThatThrownBy(() -> new Avoir(null, ICI, MAI, 1, un, "m", le, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, null, MAI, 1, un, "m", le, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, null, 1, un, "m", le, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, MAI, 0, un, "m", le, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, MAI, 1, null, "m", le, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, MAI, 1, un, "m", null, "v")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, MAI, 1, un, "m", le, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Avoir(id, ICI, MAI, 1, un, "m", le, " ")).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("les refus d'état disent le mois en cause")
    void refusDEtat() {
        assertThat(new MoisDejaClos(MAI)).hasMessageContaining("2027-05").hasMessageContaining("avoir");
        assertThat(new MoisNonEchu(MAI)).hasMessageContaining("2027-05");
        assertThat(new MoisNonClos(MAI)).hasMessageContaining("2027-05");
        assertThat(new GrilleDePrixAbsente("SQ-CN")).hasMessageContaining("SQ-CN");
        assertThat(new EmissionConcurrente()).hasMessageContaining("rechargez");
    }
}
