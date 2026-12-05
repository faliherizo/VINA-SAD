package ca.vinaitsolution.telesoin.domain.billetterie;

import static ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutienTest.CN;
import static ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutienTest.NUMERO;
import static ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutienTest.OCCURRENCE;
import static ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutienTest.SAISIE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Délais du soutien en heures ouvrables du Québec (Devis 14.1; Contrat 10.19.03; ADR-0105)")
class DelaisDuSoutienTest {

    static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    static final CalendrierDeSoutien CALENDRIER = new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0),
            LocalTime.of(17, 0), Set.of(LocalDate.of(2026, 12, 25)));

    static Instant local(String quand) {
        return LocalDateTime.parse(quand).atZone(QUEBEC).toInstant();
    }

    static DelaiCible delai(String notation) {
        return DelaiCible.depuisLaNotation(notation).orElseThrow();
    }

    /** Les délais repris du Devis 14.1 et du Contrat 10.19.03. */
    static ReglesDuSoutien reglesDuContrat(Optional<Duration> reouverture) {
        Map<PrioriteDeSoutien, DelaiCible> reponses = new EnumMap<>(Map.of(
                PrioriteDeSoutien.P1, delai("reception:PT30M/PT3H"), PrioriteDeSoutien.P2, delai("reception:PT30M/PT3H"),
                PrioriteDeSoutien.P3, delai("ouvrables:PT12H"), PrioriteDeSoutien.P4, delai("ouvrables:PT48H")));
        Map<PrioriteDeSoutien, DelaiCible> resolutions = new EnumMap<>(Map.of(
                PrioriteDeSoutien.P1, delai("horloge:PT3H"), PrioriteDeSoutien.P2, delai("horloge:PT3H"),
                PrioriteDeSoutien.P3, delai("ouvrables:PT12H"), PrioriteDeSoutien.P4, delai("ouvrables:PT48H")));
        return new ReglesDuSoutien(CALENDRIER, Optional.of(delai("ouvrables:PT2H")), reponses, resolutions,
                reouverture);
    }

    static Geste geste(String quand) {
        return new Geste(UUID.randomUUID(), "soutien.a", local(quand));
    }

    static BilletDeSoutien ouvertLe(String quand) {
        return BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(), NUMERO, new Geste(UUID.randomUUID(), "louise",
                local(quand))), CN, SAISIE);
    }

    @Nested
    @DisplayName("Calendrier des heures de soutien")
    class Calendrier {

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({"2026-11-24T09:00, true", "2026-11-24T07:59, false", "2026-11-24T17:00, false",
                "2026-11-28T10:00, false", "2026-11-29T10:00, false", "2026-12-25T10:00, false",
                "2026-11-24T16:59, true"})
        @DisplayName("ouvert de 8 h à 17 h, en semaine, hors des jours fériés")
        void ouvert(String quand, boolean attendu) {
            assertThat(CALENDRIER.estOuvert(local(quand))).isEqualTo(attendu);
        }

        @ParameterizedTest(name = "{0} + {1} → {2}")
        @CsvSource({"2026-11-24T09:00, PT2H, 2026-11-24T11:00", "2026-11-24T16:30, PT2H, 2026-11-25T09:30",
                "2026-11-27T16:00, PT2H, 2026-11-30T09:00", "2026-11-28T10:00, PT1H, 2026-11-30T09:00",
                "2026-11-24T06:00, PT1H, 2026-11-24T09:00", "2026-12-24T16:00, PT2H, 2026-12-28T09:00",
                "2026-11-24T09:00, PT12H, 2026-11-25T12:00", "2026-11-24T15:00, PT2H, 2026-11-24T17:00",
                "2026-11-24T18:00, PT30M, 2026-11-25T08:30"})
        @DisplayName("les heures ouvrables sautent la nuit, la fin de semaine et les jours fériés")
        void ajouter(String depuis, String duree, String attendu) {
            assertThat(CALENDRIER.ajouter(local(depuis), Duration.parse(duree))).isEqualTo(local(attendu));
        }

        @Test
        @DisplayName("un fuseau et une plage qui ouvre avant de fermer; sans jours fériés, la semaine seule")
        void invalide() {
            assertThatThrownBy(() -> new CalendrierDeSoutien(null, LocalTime.of(8, 0), LocalTime.of(17, 0), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CalendrierDeSoutien(QUEBEC, null, LocalTime.of(17, 0), Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0), null, Set.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CalendrierDeSoutien(QUEBEC, LocalTime.of(17, 0), LocalTime.of(8, 0),
                    Set.of())).isInstanceOf(RegleMetierViolee.class);
            assertThat(new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0), LocalTime.of(17, 0), (JoursFeries) null)
                    .joursFeries().dates()).isEmpty();
            assertThat(new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0), LocalTime.of(17, 0), (Set<LocalDate>) null)
                    .joursFeries().dates()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Délais cibles")
    class Delais {

        @Test
        @DisplayName("la notation vide dit « non fixé »")
        void nonFixe() {
            assertThat(DelaiCible.depuisLaNotation(null)).isEmpty();
            assertThat(DelaiCible.depuisLaNotation("  ")).isEmpty();
        }

        @Test
        @DisplayName("ouvrables, horloge, ou selon l'heure de réception (Contrat 10.19.03, niveaux 1 et 2)")
        void notations() {
            assertThat(delai("ouvrables:PT2H")).isEqualTo(new DelaiCible.EnHeuresOuvrables(Duration.ofHours(2)));
            assertThat(delai("ouvrables:PT2H").enClair()).isEqualTo("2 h ouvrables");
            assertThat(delai(" horloge:PT3H ").enClair()).isEqualTo("3 h d'horloge");
            DelaiCible urgence = delai("reception:PT30M/PT3H");
            assertThat(urgence.enClair()).isEqualTo("30 min pendant les heures de soutien, 3 h en dehors");
            assertThat(urgence.echeance(local("2026-11-24T10:00"), CALENDRIER)).isEqualTo(local("2026-11-24T10:30"));
            assertThat(urgence.echeance(local("2026-11-24T22:00"), CALENDRIER)).isEqualTo(local("2026-11-25T01:00"));
            assertThat(delai("horloge:PT3H").echeance(local("2026-11-28T10:00"), CALENDRIER))
                    .isEqualTo(local("2026-11-28T13:00"));
            assertThat(delai("ouvrables:PT2H").echeance(local("2026-11-28T10:00"), CALENDRIER))
                    .isEqualTo(local("2026-11-30T10:00"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"jours:P1D", "horloge:trois", "reception:PT30M", "horloge", "ouvrables:PT0S",
                "horloge:-PT1H", "reception:PT0S/PT3H", "reception:PT30M/PT0S"})
        @DisplayName("une notation illisible ou une durée nulle est refusée")
        void illisible(String notation) {
            assertThatThrownBy(() -> DelaiCible.depuisLaNotation(notation)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une durée absente est refusée")
        void absente() {
            assertThatThrownBy(() -> new DelaiCible.EnHeuresDHorloge(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Échéances d'une demande")
    class Echeances {

        @Test
        @DisplayName("non qualifiée : la cible générale de prise en charge court (2 h ouvrables), la résolution non")
        void nonQualifiee() {
            EcheancesDuBillet echeances = reglesDuContrat(Optional.empty()).evaluer(ouvertLe("2026-11-24T09:00"),
                    local("2026-11-24T10:00"));
            assertThat(echeances.priseEnCharge().limite()).contains(local("2026-11-24T11:00"));
            assertThat(echeances.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.EN_COURS);
            assertThat(echeances.priseEnCharge().delaiReel()).isEmpty();
            assertThat(echeances.resolution().respect()).isEqualTo(RespectDeLaCible.SANS_CIBLE);
            assertThat(echeances.resolution().depuis()).isEmpty();
        }

        @Test
        @DisplayName("P1 pendant les heures : la plus proche échéance (30 min) fait foi; la résolution court de la "
                + "prise en charge")
        void urgence() {
            BilletDeSoutien billet = ouvertLe("2026-11-24T09:00").qualifier(geste("2026-11-24T09:05"),
                    PrioriteDeSoutien.P1).prendreEnCharge(geste("2026-11-24T09:20"))
                    .resoudre(geste("2026-11-24T13:00"), "Instance redémarrée.");
            EcheancesDuBillet echeances = reglesDuContrat(Optional.empty()).evaluer(billet, local("2026-11-24T14:00"));
            assertThat(echeances.priseEnCharge().limite()).contains(local("2026-11-24T09:30"));
            assertThat(echeances.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.RESPECTEE);
            assertThat(echeances.priseEnCharge().delaiReel()).contains(Duration.ofMinutes(20));
            assertThat(echeances.resolution().limite()).contains(local("2026-11-24T12:20"));
            assertThat(echeances.resolution().respect()).isEqualTo(RespectDeLaCible.DEPASSEE);
            assertThat(echeances.resolution().delaiReel()).contains(Duration.ofMinutes(220));
        }

        @Test
        @DisplayName("échéance passée sans geste : dépassée; prise en charge sans priorité : résolution non fixée")
        void depassee() {
            ReglesDuSoutien regles = reglesDuContrat(Optional.empty());
            assertThat(regles.evaluer(ouvertLe("2026-11-24T09:00"), local("2026-11-24T11:01")).priseEnCharge()
                    .respect()).isEqualTo(RespectDeLaCible.DEPASSEE);
            BilletDeSoutien pris = ouvertLe("2026-11-24T09:00").prendreEnCharge(geste("2026-11-24T12:00"));
            EcheancesDuBillet echeances = regles.evaluer(pris, local("2026-11-24T12:00"));
            assertThat(echeances.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.DEPASSEE);
            assertThat(echeances.resolution().respect()).isEqualTo(RespectDeLaCible.SANS_CIBLE);
            assertThat(echeances.resolution().depuis()).contains(local("2026-11-24T12:00"));
        }

        @Test
        @DisplayName("aucune cible fixée : rien n'est calculé, plutôt qu'un chiffre inventé")
        void sansCible() {
            ReglesDuSoutien vides = new ReglesDuSoutien(CALENDRIER, Optional.empty(), Map.of(), Map.of(),
                    Optional.empty());
            BilletDeSoutien billet = ouvertLe("2026-11-24T09:00").qualifier(geste("2026-11-24T09:05"),
                    PrioriteDeSoutien.P3).prendreEnCharge(geste("2026-11-24T09:20"));
            EcheancesDuBillet echeances = vides.evaluer(billet, local("2026-12-24T09:00"));
            assertThat(echeances.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.SANS_CIBLE);
            assertThat(echeances.resolution().respect()).isEqualTo(RespectDeLaCible.SANS_CIBLE);
            assertThat(vides.reponse(PrioriteDeSoutien.P1)).isEmpty();
            assertThat(vides.resolution(PrioriteDeSoutien.P1)).isEmpty();
            assertThat(reglesDuContrat(Optional.empty()).resolution(PrioriteDeSoutien.P1))
                    .contains(delai("horloge:PT3H"));
        }

        @Test
        @DisplayName("les règles portent leur calendrier et leurs cibles; le délai de réouverture est positif")
        void reglesInvalides() {
            Optional<DelaiCible> aucune = Optional.empty();
            Optional<Duration> sans = Optional.empty();
            Map<PrioriteDeSoutien, DelaiCible> vide = Map.of();
            assertThatThrownBy(() -> new ReglesDuSoutien(null, aucune, vide, vide, sans))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, null, vide, vide, sans))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, aucune, null, vide, sans))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, aucune, vide, null, sans))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, aucune, vide, vide, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, aucune, vide, vide, Optional.of(Duration.ZERO)))
                    .hasMessageContaining("réouverture");
            assertThatThrownBy(() -> new ReglesDuSoutien(CALENDRIER, aucune, vide, vide,
                    Optional.of(Duration.ofDays(-1)))).hasMessageContaining("réouverture");
            assertThat(reglesDuContrat(Optional.of(Duration.ofDays(7))).delaiDeReouverture())
                    .contains(Duration.ofDays(7));
        }
    }

    @Nested
    @DisplayName("Synthèse du mois (Devis 13.8)")
    class Synthese {

        @Test
        @DisplayName("les demandes ouvertes pendant la période : par priorité, supervision, respect des délais, "
                + "délais réels moyen et plus long")
        void synthese() {
            BilletDeSoutien p1 = ouvertLe("2026-11-24T09:00").qualifier(geste("2026-11-24T09:05"), PrioriteDeSoutien.P1)
                    .prendreEnCharge(geste("2026-11-24T09:20")).resoudre(geste("2026-11-24T11:00"), "Fait.");
            BilletDeSoutien p3 = ouvertLe("2026-11-10T09:00").qualifier(geste("2026-11-10T09:05"), PrioriteDeSoutien.P3)
                    .prendreEnCharge(geste("2026-11-10T09:40"));
            BilletDeSoutien nonQualifiee = ouvertLe("2026-11-25T09:00");
            BilletDeSoutien supervision = BilletDeSoutien.ouvrirPourUnIncident(new Ouverture(UUID.randomUUID(),
                    NUMERO, new Geste(UUID.randomUUID(), BilletDeSoutien.SUPERVISION, local("2026-11-12T03:00"))),
                    OCCURRENCE, PrioriteDeSoutien.P2, UUID.randomUUID());
            BilletDeSoutien octobre = ouvertLe("2026-10-31T22:00");
            FenetreTemporelle novembre = new FenetreTemporelle(local("2026-11-01T00:00"), local("2026-12-01T00:00")
                    .minusNanos(1));

            SyntheseDeLaBilletterie synthese = SyntheseDeLaBilletterie.de(novembre,
                    List.of(p1, p3, nonQualifiee, supervision, octobre), reglesDuContrat(Optional.empty()),
                    local("2026-11-25T10:00"));

            assertThat(synthese.billets()).containsExactly(p1, p3, nonQualifiee, supervision);
            assertThat(synthese.parPriorite()).containsEntry(PrioriteDeSoutien.P1, 1L)
                    .containsEntry(PrioriteDeSoutien.P2, 1L).containsEntry(PrioriteDeSoutien.P3, 1L)
                    .containsEntry(PrioriteDeSoutien.P4, 0L);
            assertThat(synthese.nonQualifiees()).isOne();
            assertThat(synthese.ouvertesParLaSupervision()).isOne();
            IndicateursDeDelai prise = synthese.priseEnCharge();
            assertThat(prise).extracting(IndicateursDeDelai::respectes, IndicateursDeDelai::depasses,
                    IndicateursDeDelai::enCours, IndicateursDeDelai::sansCible).containsExactly(2L, 1L, 1L, 0L);
            assertThat(prise.moyen()).contains(Duration.ofMinutes(30));
            assertThat(prise.plusLong()).contains(Duration.ofMinutes(40));
            IndicateursDeDelai resolution = synthese.resolution();
            assertThat(resolution).extracting(IndicateursDeDelai::respectes, IndicateursDeDelai::depasses,
                    IndicateursDeDelai::enCours, IndicateursDeDelai::sansCible).containsExactly(1L, 1L, 0L, 2L);
            assertThat(resolution.plusLong()).contains(Duration.ofMinutes(100));
        }

        @Test
        @DisplayName("un mois sans demande : tout à zéro, aucun délai moyen")
        void vide() {
            SyntheseDeLaBilletterie synthese = SyntheseDeLaBilletterie.de(new FenetreTemporelle(
                    local("2026-11-01T00:00"), local("2026-11-30T23:59")), List.of(),
                    reglesDuContrat(Optional.empty()), local("2026-11-25T10:00"));
            assertThat(synthese.parPriorite()).hasSize(4).allSatisfy((priorite, nombre) -> assertThat(nombre).isZero());
            assertThat(synthese.priseEnCharge().moyen()).isEmpty();
            assertThat(synthese.priseEnCharge().plusLong()).isEmpty();
        }
    }
}
