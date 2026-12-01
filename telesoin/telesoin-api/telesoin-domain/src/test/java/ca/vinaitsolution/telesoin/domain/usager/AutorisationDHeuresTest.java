package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures.Decision;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures.HeuresParPeriode;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures.Termes;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures.Validite;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures.Visee;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Etat;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Ligne;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Heures autorisées en allocation directe (CES/AAD) au dossier (addenda 1, Q27; ADR-0174)")
class AutorisationDHeuresTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant LE = Instant.parse("2026-11-01T14:00:00Z");
    private static final LocalDate JANVIER = LocalDate.of(2026, 1, 5);
    private static final LocalDate JUIN = LocalDate.of(2026, 6, 30);

    private static HeuresParPeriode heures(String nombre) {
        return new HeuresParPeriode(new BigDecimal(nombre), Periodicite.SEMAINE);
    }

    private static Termes termes(LocalDate du, LocalDate au) {
        return new Termes(heures("12"), new Validite(du, Optional.ofNullable(au)),
                new Visee(AIDE, Optional.of("Aide au bain")));
    }

    private static AutorisationDHeures autorisation(Termes termes, Instant le, UUID remplace) {
        return new AutorisationDHeures(UUID.randomUUID(), LOUISE, ICI, termes,
                new Decision(JANVIER, Optional.empty(), "inf.tremblay", le), Optional.ofNullable(remplace));
    }

    @Nested
    @DisplayName("Ce qui est autorisé")
    class Termesautorises {

        @Test
        @DisplayName("un nombre d'heures positif, au centième au plus, mis au centième, borné par la période")
        void nombreDHeures() {
            assertThat(heures("12").heures()).isEqualTo(new BigDecimal("12.00"));
            assertThat(heures("7.50").heures()).isEqualTo(new BigDecimal("7.50"));
            assertThat(heures("7.2500").heures()).isEqualTo(new BigDecimal("7.25"));
            assertThat(heures("168").heures()).isEqualTo(new BigDecimal("168.00"));
            assertThat(new HeuresParPeriode(new BigDecimal("744"), Periodicite.MOIS).periodicite())
                    .isEqualTo(Periodicite.MOIS);
            for (String refuse : new String[] {"0", "-1", "1.255"}) {
                assertThatThrownBy(() -> heures(refuse)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessage("Le nombre d'heures autorisées est positif, au centième d'heure au plus.");
            }
            assertThatThrownBy(() -> heures("168.01"))
                    .hasMessage("On n'autorise pas plus d'heures que la période n'en compte.");
            assertThatThrownBy(() -> new HeuresParPeriode(new BigDecimal("745"), Periodicite.MOIS))
                    .hasMessage("On n'autorise pas plus d'heures que la période n'en compte.");
            assertThatThrownBy(() -> new HeuresParPeriode(null, Periodicite.MOIS))
                    .hasMessage("Des heures autorisées se disent en nombre d'heures par semaine ou par mois.");
            assertThatThrownBy(() -> new HeuresParPeriode(BigDecimal.ONE, null))
                    .hasMessage("Des heures autorisées se disent en nombre d'heures par semaine ou par mois.");
        }

        @Test
        @DisplayName("une période commence un jour; sa fin, facultative, ne précède pas son début")
        void validite() {
            assertThat(new Validite(JANVIER, null).au()).isEmpty();
            assertThat(new Validite(JANVIER, Optional.of(JANVIER)).au()).contains(JANVIER);
            assertThatThrownBy(() -> new Validite(null, Optional.empty()))
                    .hasMessage("Une autorisation d'heures dit à partir de quel jour elle vaut.");
            assertThatThrownBy(() -> new Validite(JANVIER, Optional.of(JANVIER.minusDays(1))))
                    .hasMessage("La fin de l'autorisation ne précède pas son début.");
        }

        @Test
        @DisplayName("un service de la liste est visé; les besoins, facultatifs, se nettoient et sont bornés")
        void visee() {
            assertThat(new Visee(AIDE, Optional.of("  Aide au bain ")).besoins()).contains("Aide au bain");
            assertThat(new Visee(AIDE, Optional.of("   ")).besoins()).isEmpty();
            assertThat(new Visee(AIDE, null).besoins()).isEmpty();
            assertThat(new Visee(AIDE, Optional.of("b".repeat(500))).besoins()).hasValueSatisfying(
                    besoins -> assertThat(besoins).hasSize(500));
            assertThatThrownBy(() -> new Visee(AIDE, Optional.of("b".repeat(501))))
                    .hasMessage("Les besoins visés tiennent en 500 caractères.");
            assertThatThrownBy(() -> new Visee(null, Optional.empty()))
                    .hasMessage("Une autorisation d'heures vise un service de la liste de l'établissement.");
        }

        @Test
        @DisplayName("des termes disent combien, quand et pour quoi")
        void termesComplets() {
            Validite validite = new Validite(JANVIER, Optional.empty());
            Visee visee = new Visee(AIDE, Optional.empty());
            String refus = "Une autorisation d'heures dit combien d'heures, pendant quelle période et pour quel service.";
            assertThatThrownBy(() -> new Termes(null, validite, visee)).hasMessage(refus);
            assertThatThrownBy(() -> new Termes(heures("1"), null, visee)).hasMessage(refus);
            assertThatThrownBy(() -> new Termes(heures("1"), validite, null)).hasMessage(refus);
        }

        @Test
        @DisplayName("Q27 — aucun champ ne porte d'heures effectuées : seules les heures autorisées sont au dossier")
        void aucuneHeureEffectuee() {
            for (Class<?> type : List.of(AutorisationDHeures.class, Termes.class, HeuresParPeriode.class,
                    Validite.class, Visee.class, Decision.class)) {
                assertThat(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName))
                        .noneMatch(nom -> nom.toLowerCase().contains("effectu"));
            }
        }
    }

    @Nested
    @DisplayName("Décision")
    class Decisions {

        @Test
        @DisplayName("une décision est datée, nomme son auteur borné et son instant; sa référence est bornée")
        void decision() {
            assertThat(new Decision(JANVIER, Optional.of(" D-2026-118 "), "a".repeat(128), LE).reference())
                    .contains("D-2026-118");
            assertThat(new Decision(JANVIER, null, "inf", LE).reference()).isEmpty();
            assertThat(new Decision(JANVIER, Optional.of("r".repeat(100)), "inf", LE).reference()).isPresent();
            assertThatThrownBy(() -> new Decision(JANVIER, Optional.of("r".repeat(101)), "inf", LE))
                    .hasMessage("La référence de la décision tient en 100 caractères.");
            assertThatThrownBy(() -> new Decision(null, Optional.empty(), "inf", LE))
                    .hasMessage("Une décision d'heures autorisées porte le jour où elle a été rendue.");
            for (String par : new String[] {null, " ", "a".repeat(129)}) {
                assertThatThrownBy(() -> new Decision(JANVIER, Optional.empty(), par, LE))
                        .hasMessage("Une autorisation d'heures nomme qui l'a inscrite, et quand.");
            }
            assertThatThrownBy(() -> new Decision(JANVIER, Optional.empty(), "inf", null))
                    .hasMessage("Une autorisation d'heures nomme qui l'a inscrite, et quand.");
        }

        @Test
        @DisplayName("une autorisation nomme son usager, son établissement, ses termes, sa décision; jamais elle-même")
        void autorisationComplete() {
            Termes termes = termes(JANVIER, null);
            Decision decision = new Decision(JANVIER, Optional.empty(), "inf", LE);
            UUID id = UUID.randomUUID();
            String refus = "Une autorisation d'heures nomme son usager, son établissement, ses termes et sa décision.";
            assertThatThrownBy(() -> new AutorisationDHeures(null, LOUISE, ICI, termes, decision, Optional.empty()))
                    .hasMessage(refus);
            assertThatThrownBy(() -> new AutorisationDHeures(id, null, ICI, termes, decision, Optional.empty()))
                    .hasMessage(refus);
            assertThatThrownBy(() -> new AutorisationDHeures(id, LOUISE, null, termes, decision, Optional.empty()))
                    .hasMessage(refus);
            assertThatThrownBy(() -> new AutorisationDHeures(id, LOUISE, ICI, null, decision, Optional.empty()))
                    .hasMessage(refus);
            assertThatThrownBy(() -> new AutorisationDHeures(id, LOUISE, ICI, termes, null, Optional.empty()))
                    .hasMessage(refus);
            assertThatThrownBy(() -> new AutorisationDHeures(id, LOUISE, ICI, termes, decision, Optional.of(id)))
                    .hasMessage("Une autorisation d'heures ne se remplace pas elle-même.");
            assertThat(new AutorisationDHeures(id, LOUISE, ICI, termes, decision, null).remplace()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Historique")
    class Historique {

        @Test
        @DisplayName("à venir, en vigueur du premier au dernier jour, puis échue")
        void etats() {
            AutorisationDHeures semestre = autorisation(termes(JANVIER, JUIN), LE, null);
            Ligne ligne = HistoriqueDesAutorisationsDHeures.de(List.of(semestre)).lignes().getFirst();

            assertThat(ligne.etatLe(JANVIER.minusDays(1))).isEqualTo(Etat.A_VENIR);
            assertThat(ligne.etatLe(JANVIER)).isEqualTo(Etat.EN_VIGUEUR);
            assertThat(ligne.etatLe(JUIN)).isEqualTo(Etat.EN_VIGUEUR);
            assertThat(ligne.etatLe(JUIN.plusDays(1))).isEqualTo(Etat.ECHUE);
            assertThat(ligne.remplaceePar()).isEmpty();
            AutorisationDHeures ouverte = autorisation(termes(JANVIER, null), LE, null);
            assertThat(HistoriqueDesAutorisationsDHeures.de(List.of(ouverte)).enVigueurLe(LocalDate.of(2040, 1, 1)))
                    .containsExactly(ouverte);
        }

        @Test
        @DisplayName("une décision nouvelle remplace l'ancienne, qui reste lisible sans plus valoir")
        void remplacement() {
            AutorisationDHeures ancienne = autorisation(termes(JANVIER, null), LE, null);
            AutorisationDHeures nouvelle = autorisation(termes(JANVIER.plusMonths(2), null), LE.plusSeconds(60),
                    ancienne.identifiant());

            HistoriqueDesAutorisationsDHeures historique = HistoriqueDesAutorisationsDHeures.de(
                    List.of(ancienne, nouvelle));

            assertThat(historique.lignes()).extracting(Ligne::autorisation).containsExactly(nouvelle, ancienne);
            assertThat(historique.lignes().get(1).remplaceePar()).contains(nouvelle.identifiant());
            assertThat(historique.lignes().get(1).etatLe(JANVIER.plusDays(1))).isEqualTo(Etat.REMPLACEE);
            assertThat(historique.enVigueurLe(JANVIER.plusDays(1))).isEmpty();
            assertThat(historique.enVigueurLe(JANVIER.plusMonths(3))).containsExactly(nouvelle);
        }

        @Test
        @DisplayName("deux services autorisés ensemble valent ensemble; même jour, la plus récente d'abord")
        void plusieursServices() {
            AutorisationDHeures premiere = autorisation(termes(JANVIER, null), LE, null);
            AutorisationDHeures seconde = autorisation(termes(JANVIER, null), LE.plusSeconds(60), null);

            HistoriqueDesAutorisationsDHeures historique = HistoriqueDesAutorisationsDHeures.de(
                    List.of(premiere, seconde));

            assertThat(historique.lignes()).extracting(Ligne::autorisation).containsExactly(seconde, premiere);
            assertThat(historique.enVigueurLe(JANVIER)).containsExactly(seconde, premiere);
        }

        @Test
        @DisplayName("on ne remplace qu'une autorisation du dossier, et qui n'est pas déjà remplacée")
        void remplacable() {
            AutorisationDHeures ancienne = autorisation(termes(JANVIER, null), LE, null);
            AutorisationDHeures nouvelle = autorisation(termes(JANVIER, null), LE.plusSeconds(60),
                    ancienne.identifiant());
            HistoriqueDesAutorisationsDHeures historique = HistoriqueDesAutorisationsDHeures.de(
                    List.of(ancienne, nouvelle));

            assertThat(historique.exigerRemplacable(nouvelle.identifiant())).isEqualTo(nouvelle);
            assertThatThrownBy(() -> historique.exigerRemplacable(ancienne.identifiant()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cette autorisation est déjà remplacée : remplacez la plus récente.");
            assertThatThrownBy(() -> historique.exigerRemplacable(UUID.randomUUID()))
                    .hasMessage("L'autorisation à remplacer n'est pas au dossier de cet usager.");
        }

        @Test
        @DisplayName("chaque période a son plafond : 168 heures la semaine, 744 le mois")
        void plafonds() {
            assertThat(Periodicite.SEMAINE.plafond()).isEqualTo(new BigDecimal("168"));
            assertThat(Periodicite.MOIS.plafond()).isEqualTo(new BigDecimal("744"));
        }
    }
}
