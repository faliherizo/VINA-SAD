package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee.Rattachement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 5.2 — une intervention unique ou récurrente, sa règle bornée, ses occurrences matérialisées au
 * fuseau de l'établissement, et l'exception sur une occurrence (déplacer, annuler).
 */
@DisplayName("Intervention planifiée et récurrence (critère 5.2)")
class InterventionPlanifieeTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(1, 1));
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(2, 2));
    private static final IdentifiantValeur SERVICE = new IdentifiantValeur(new UUID(3, 1));
    private static final IdentifiantValeur MODE = new IdentifiantValeur(new UUID(3, 2));
    private static final IdentifiantValeur PRIORITE = new IdentifiantValeur(new UUID(3, 3));
    private static final FenetreHoraire MATIN = new FenetreHoraire(LocalTime.of(9, 0), LocalTime.of(11, 0));

    private static Caracteristiques caracteristiques(Duration duree) {
        return new Caracteristiques(SERVICE, MODE, PRIORITE, "  12, rue des Érables  ", duree, MATIN, null);
    }

    private static InterventionPlanifiee intervention(LocalDate premier, RegleDeRecurrence regle) {
        return new InterventionPlanifiee(new UUID(9, 9), ICI, EQUIPE, Optional.of(USAGER),
                caracteristiques(Duration.ofMinutes(45)), premier, Optional.ofNullable(regle), null, "pilote",
                MAINTENANT);
    }

    private static RegleDeRecurrence hebdo(int intervalle, Set<DayOfWeek> jours, LocalDate jusquAu, Integer nombre) {
        return new RegleDeRecurrence(FrequenceDeRecurrence.HEBDOMADAIRE, intervalle, jours, jusquAu, nombre);
    }

    @Nested
    @DisplayName("Fenêtre et caractéristiques")
    class FenetreEtCaracteristiques {

        @Test
        @DisplayName("une fenêtre finit après son début, le même jour; une durée y tient ou non")
        void fenetre() {
            assertThat(MATIN.duree()).isEqualTo(Duration.ofHours(2));
            assertThat(MATIN.admet(Duration.ofHours(2))).isTrue();
            assertThat(MATIN.admet(Duration.ofMinutes(121))).isFalse();
            assertThatThrownBy(() -> new FenetreHoraire(null, LocalTime.NOON)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreHoraire(LocalTime.NOON, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreHoraire(LocalTime.NOON, LocalTime.NOON))
                    .hasMessageContaining("même jour");
        }

        @Test
        @DisplayName("le lieu est rogné; aucune compétence requise par défaut")
        void normalisees() {
            Caracteristiques lues = caracteristiques(Duration.ofMinutes(30));
            assertThat(lues.lieu()).isEqualTo("12, rue des Érables");
            assertThat(lues.competencesRequises()).isEmpty();
            IdentifiantValeur permis = new IdentifiantValeur(new UUID(4, 4));
            assertThat(new Caracteristiques(SERVICE, MODE, PRIORITE, "Domicile", Duration.ofMinutes(30), MATIN,
                    Set.of(permis)).competencesRequises()).containsExactly(permis);
        }

        @Test
        @DisplayName("service, mode, priorité, lieu, fenêtre et durée sont exigés et cohérents")
        void refusees() {
            Duration demiHeure = Duration.ofMinutes(30);
            assertThatThrownBy(() -> new Caracteristiques(null, MODE, PRIORITE, "x", demiHeure, MATIN, null))
                    .hasMessageContaining("service");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, null, PRIORITE, "x", demiHeure, MATIN, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, null, "x", demiHeure, MATIN, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, null, demiHeure, MATIN, null))
                    .hasMessageContaining("lieu");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "  ", demiHeure, MATIN, null))
                    .hasMessageContaining("lieu");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "x".repeat(301), demiHeure, MATIN,
                    null)).hasMessageContaining("300");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "x", demiHeure, null, null))
                    .hasMessageContaining("cinq minutes");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "x", null, MATIN, null))
                    .hasMessageContaining("cinq minutes");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "x", Duration.ofMinutes(4), MATIN,
                    null)).hasMessageContaining("cinq minutes");
            assertThatThrownBy(() -> new Caracteristiques(SERVICE, MODE, PRIORITE, "x", Duration.ofHours(3), MATIN,
                    null)).hasMessageContaining("dépasse sa fenêtre");
        }
    }

    @Nested
    @DisplayName("Règle de récurrence bornée")
    class Recurrence {

        @Test
        @DisplayName("tous les deux jours jusqu'à une date, au format RFC 5545")
        void quotidienne() {
            RegleDeRecurrence regle = new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 2, null,
                    LUNDI.plusDays(6), null);
            assertThat(regle.jours(LUNDI)).containsExactly(LUNDI, LUNDI.plusDays(2), LUNDI.plusDays(4),
                    LUNDI.plusDays(6));
            assertThat(regle.rfc5545()).isEqualTo("FREQ=DAILY;INTERVAL=2;UNTIL=20261129");
            assertThat(new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, Set.of(), null, 3).jours(LUNDI))
                    .containsExactly(LUNDI, LUNDI.plusDays(1), LUNDI.plusDays(2));
        }

        @Test
        @DisplayName("lundi et jeudi, une semaine sur deux, pour cinq occurrences; le premier jour hors règle ne compte pas")
        void hebdomadaire() {
            RegleDeRecurrence regle = hebdo(2, Set.of(DayOfWeek.THURSDAY, DayOfWeek.MONDAY), null, 5);
            assertThat(regle.jours(LUNDI.plusDays(1))).containsExactly(LUNDI.plusDays(3), LUNDI.plusDays(14),
                    LUNDI.plusDays(17), LUNDI.plusDays(28), LUNDI.plusDays(31));
            assertThat(regle.rfc5545()).isEqualTo("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,TH;COUNT=5");
            assertThat(hebdo(1, Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LUNDI.plusDays(7), null).jours(LUNDI))
                    .as("la fin est comprise, et rien au-delà").containsExactly(LUNDI, LUNDI.plusDays(4),
                            LUNDI.plusDays(7));
            assertThat(hebdo(1, Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), null, 1).jours(LUNDI))
                    .as("le compte atteint en milieu de semaine arrête la série").containsExactly(LUNDI);
        }

        @Test
        @DisplayName("une règle sans fin, à double fin ou démesurée est refusée")
        void bornee() {
            assertThatThrownBy(() -> new RegleDeRecurrence(null, 1, null, null, 3)).hasMessageContaining("fréquence");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 0, null, null, 3))
                    .hasMessageContaining("intervalle");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 53, null, null, 3))
                    .hasMessageContaining("intervalle");
            assertThatThrownBy(() -> hebdo(1, Set.of(), null, 3)).hasMessageContaining("au moins un jour");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1,
                    Set.of(DayOfWeek.MONDAY), null, 3)).hasMessageContaining("quotidienne");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, null))
                    .hasMessageContaining("bornée");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, LUNDI, 3))
                    .hasMessageContaining("bornée");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 0))
                    .hasMessageContaining("200");
            assertThatThrownBy(() -> new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 201))
                    .hasMessageContaining("200");
        }

        @Test
        @DisplayName("la fin précède le premier jour ou dépasse un an; trop d'occurrences; aucune occurrence")
        void horizon() {
            RegleDeRecurrence avant = new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null,
                    LUNDI.minusDays(1), null);
            assertThatThrownBy(() -> avant.jours(LUNDI)).hasMessageContaining("d'un an au plus");
            RegleDeRecurrence troisCentSoixanteSix = new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 7, null,
                    LUNDI.plusDays(RegleDeRecurrence.HORIZON_EN_JOURS - 1L), null);
            assertThat(troisCentSoixanteSix.jours(LUNDI)).hasSize(53);
            RegleDeRecurrence auDela = new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null,
                    LUNDI.plusDays(RegleDeRecurrence.HORIZON_EN_JOURS), null);
            assertThatThrownBy(() -> auDela.jours(LUNDI)).hasMessageContaining("d'un an au plus");
            assertThatThrownBy(() -> hebdo(4, Set.of(DayOfWeek.MONDAY), null, 20).jours(LUNDI))
                    .hasMessageContaining("dépassent un an");
            assertThatThrownBy(() -> hebdo(1, Set.of(DayOfWeek.MONDAY), LUNDI.plusDays(5), null).jours(LUNDI.plusDays(1)))
                    .hasMessageContaining("aucune occurrence");
            assertThat(new RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 200).jours(LUNDI))
                    .hasSize(RegleDeRecurrence.NOMBRE_MAXIMAL);
        }

        @Test
        @DisplayName("la fréquence se dit en RFC 5545")
        void frequences() {
            assertThat(FrequenceDeRecurrence.QUOTIDIENNE.rfc5545()).isEqualTo("DAILY");
            assertThat(FrequenceDeRecurrence.HEBDOMADAIRE.rfc5545()).isEqualTo("WEEKLY");
        }
    }

    @Nested
    @DisplayName("Intervention et occurrences")
    class Occurrences {

        @Test
        @DisplayName("unique : une occurrence au début de la fenêtre, pour sa durée")
        void unique() {
            InterventionPlanifiee unique = intervention(LUNDI, null);
            assertThat(unique.estRecurrente()).isFalse();
            assertThat(unique.rattachement().estVide()).isTrue();
            AtomicLong compteur = new AtomicLong();
            List<OccurrenceDIntervention> occurrences = unique.occurrences(TORONTO,
                    () -> new UUID(7, compteur.incrementAndGet()));
            assertThat(occurrences).singleElement().satisfies(occurrence -> {
                assertThat(occurrence.periode()).isEqualTo(new Intervalle(Instant.parse("2026-11-23T14:00:00Z"),
                        Instant.parse("2026-11-23T14:45:00Z")));
                assertThat(occurrence.usager()).contains(USAGER);
                assertThat(occurrence.equipe()).isEqualTo(EQUIPE);
                assertThat(occurrence.estActive()).isTrue();
                assertThat(occurrence.participants()).isEmpty();
            });
        }

        @Test
        @DisplayName("récurrente : 9 h reste 9 h de part et d'autre du passage à l'heure avancée")
        void changementDHeure() {
            LocalDate vendredi = LocalDate.of(2027, 3, 12);
            InterventionPlanifiee serie = intervention(vendredi, new RegleDeRecurrence(
                    FrequenceDeRecurrence.QUOTIDIENNE, 3, null, null, 2));
            assertThat(serie.estRecurrente()).isTrue();
            assertThat(serie.occurrences(TORONTO, UUID::randomUUID)).extracting(occ -> occ.periode().debut())
                    .containsExactly(Instant.parse("2027-03-12T14:00:00Z"), Instant.parse("2027-03-15T13:00:00Z"));
        }

        @Test
        @DisplayName("on ne planifie pas hier; un rattachement exige un usager")
        void reglesDeLaSerie() {
            intervention(LUNDI, null).exigerAVenir(LUNDI);
            assertThatThrownBy(() -> intervention(LUNDI, null).exigerAVenir(LUNDI.plusDays(1)))
                    .hasMessageContaining("à compter d'aujourd'hui");
            Rattachement aUnPlan = new Rattachement(null, Optional.of(new UUID(5, 5)));
            assertThat(aUnPlan.demande()).isEmpty();
            assertThat(aUnPlan.estVide()).isFalse();
            assertThat(new Rattachement(Optional.of(new UUID(5, 6)), null).estVide()).isFalse();
            Caracteristiques caracteristiques = caracteristiques(Duration.ofMinutes(30));
            assertThatThrownBy(() -> new InterventionPlanifiee(new UUID(9, 1), ICI, EQUIPE, null, caracteristiques,
                    LUNDI, null, aUnPlan, "pilote", MAINTENANT)).hasMessageContaining("son usager");
            InterventionPlanifiee rencontre = new InterventionPlanifiee(new UUID(9, 1), ICI, EQUIPE, null,
                    caracteristiques, LUNDI, null, null, "pilote", MAINTENANT);
            assertThat(rencontre.usager()).isEmpty();
            assertThat(rencontre.recurrence()).isEmpty();
        }

        @Test
        @DisplayName("une intervention a son établissement, son auteur, son équipe, ses caractéristiques et son premier jour")
        void exigences() {
            Caracteristiques c = caracteristiques(Duration.ofMinutes(30));
            Optional<IdentifiantUsager> u = Optional.of(USAGER);
            UUID id = new UUID(9, 1);
            assertThatThrownBy(() -> new InterventionPlanifiee(null, ICI, EQUIPE, u, c, LUNDI, null, null, "p",
                    MAINTENANT)).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, null, EQUIPE, u, c, LUNDI, null, null, "p",
                    MAINTENANT)).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, EQUIPE, u, c, LUNDI, null, null, null,
                    MAINTENANT)).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, EQUIPE, u, c, LUNDI, null, null, " ",
                    MAINTENANT)).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, EQUIPE, u, c, LUNDI, null, null, "p", null))
                    .hasMessageContaining("établissement");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, null, u, c, LUNDI, null, null, "p",
                    MAINTENANT)).hasMessageContaining("équipe");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, EQUIPE, u, null, LUNDI, null, null, "p",
                    MAINTENANT)).hasMessageContaining("premier jour");
            assertThatThrownBy(() -> new InterventionPlanifiee(id, ICI, EQUIPE, u, c, null, null, null, "p",
                    MAINTENANT)).hasMessageContaining("premier jour");
        }
    }

    @Nested
    @DisplayName("Exception sur une occurrence")
    class ExceptionSurUneOccurrence {

        private OccurrenceDIntervention occurrence() {
            return intervention(LUNDI.plusDays(1), null).occurrences(TORONTO, () -> new UUID(7, 1)).getFirst();
        }

        @Test
        @DisplayName("déplacée au jour où elle commence; jamais dans le passé")
        void deplacer() {
            Intervalle jeudi = new Intervalle(Instant.parse("2026-11-27T04:30:00Z"),
                    Instant.parse("2026-11-27T05:15:00Z"));
            OccurrenceDIntervention deplacee = occurrence().deplacer(jeudi, TORONTO, MAINTENANT);
            assertThat(deplacee.deplacee()).isTrue();
            assertThat(deplacee.jour()).as("4 h 30 UTC, c'est 23 h 30 la veille à Toronto")
                    .isEqualTo(LocalDate.of(2026, 11, 26));
            Intervalle hier = new Intervalle(MAINTENANT.minusSeconds(3600), MAINTENANT);
            assertThatThrownBy(() -> occurrence().deplacer(hier, TORONTO, MAINTENANT))
                    .hasMessageContaining("passé");
        }

        @Test
        @DisplayName("annulée une fois, elle ne change plus et ne reçoit personne")
        void annuler() {
            Annulation motif = new Annulation("pilote", MAINTENANT, "Usager hospitalisé");
            OccurrenceDIntervention annulee = occurrence().annuler(motif);
            assertThat(annulee.estActive()).isFalse();
            assertThat(annulee.annulationEventuelle()).contains(motif);
            assertThat(occurrence().annulationEventuelle()).isEmpty();
            assertThatThrownBy(() -> annulee.annuler(motif)).hasMessageContaining("annulée");
            assertThatThrownBy(() -> annulee.deplacer(occurrence().periode(), TORONTO, MAINTENANT))
                    .hasMessageContaining("annulée");
            assertThatThrownBy(() -> annulee.accueillir(List.of())).hasMessageContaining("annulée");
        }

        @Test
        @DisplayName("plusieurs participants pour une intervention conjointe, chacun une fois")
        void participants() {
            Participant infA = new Participant("inf.a", "pilote", MAINTENANT, null, null);
            Participant infB = new Participant(" inf.b ", "pilote", MAINTENANT, "ignoré sans avertissement", List.of());
            OccurrenceDIntervention conjointe = occurrence().accueillir(List.of(infA, infB));
            assertThat(conjointe.intervenants()).containsExactlyInAnyOrder("inf.a", "inf.b");
            assertThat(infB.motifDAcceptation()).isNull();
            assertThatThrownBy(() -> conjointe.accueillir(List.of(infA))).hasMessageContaining("participe déjà");
        }

        @Test
        @DisplayName("une occurrence a son intervention, son établissement, son équipe, son jour et sa période")
        void exigences() {
            Intervalle p = occurrence().periode();
            UUID id = new UUID(7, 7);
            assertThatThrownBy(() -> new OccurrenceDIntervention(null, id, ICI, EQUIPE, null, LUNDI, p, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIntervention(id, null, ICI, EQUIPE, null, LUNDI, p, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIntervention(id, id, null, EQUIPE, null, LUNDI, p, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIntervention(id, id, ICI, null, null, LUNDI, p, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIntervention(id, id, ICI, EQUIPE, null, null, p, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OccurrenceDIntervention(id, id, ICI, EQUIPE, null, LUNDI, null, false, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            OccurrenceDIntervention minimale = new OccurrenceDIntervention(id, id, ICI, EQUIPE, null, LUNDI, p, false,
                    null, null);
            assertThat(minimale.usager()).isEmpty();
            assertThat(minimale.participants()).isEmpty();
        }
    }
}
