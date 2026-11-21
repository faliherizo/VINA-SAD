package ca.vinaitsolution.telesoin.domain.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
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

/** Critère 5.6 (ADR-0051) : l'état dérivé de chaque intervention, le décompte par état et les filtres. */
@DisplayName("Suivi des interventions (critère 5.6)")
class SuiviDesInterventionsTest {

    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantValeur VISITE = new IdentifiantValeur(new UUID(3, 1));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(4, 1));
    private static final LocalDate LUNDI = LocalDate.of(2027, 3, 1);
    private static final Intervalle NEUF_HEURES = new Intervalle(Instant.parse("2027-03-01T14:00:00Z"),
            Instant.parse("2027-03-01T15:00:00Z"));

    private static InterventionASuivre prevue(SituationALaPlanification situation, String... intervenants) {
        return new InterventionASuivre(UUID.randomUUID(), SAD, Optional.of(new IdentifiantUsager(new UUID(1, 1))),
                VISITE, SOINS, LUNDI, NEUF_HEURES, situation, false, Set.of(intervenants));
    }

    private static InterventionSuivie suivie(SituationALaPlanification situation, NatureDeRealisation nature,
                                             String... intervenants) {
        return new InterventionSuivie(prevue(situation, intervenants), Optional.ofNullable(nature)
                .map(trouvee -> new Statut(new IdentifiantValeur(new UUID(5, trouvee.ordinal())), trouvee)));
    }

    @Nested
    @DisplayName("état dérivé")
    class Etat {

        @ParameterizedTest(name = "{0} sans constat, {1} participant(s) : {2}")
        @CsvSource({"PREVUE, 1, PLANIFIEE", "PREVUE, 0, NON_ASSIGNEE", "SUSPENDUE, 1, SUSPENDUE",
                "SUSPENDUE, 0, SUSPENDUE", "ANNULEE, 1, ANNULEE", "ANNULEE, 0, ANNULEE"})
        @DisplayName("sans constat, la planification décide : annulée, suspendue, non assignée ou planifiée")
        void sansConstat(SituationALaPlanification situation, int participants, EtatDeLIntervention attendu) {
            String[] intervenants = participants == 0 ? new String[0] : new String[]{"inf.a"};

            assertThat(suivie(situation, null, intervenants).etat()).isEqualTo(attendu);
        }

        @ParameterizedTest(name = "{0} : {1}")
        @CsvSource({"REALISE, REALISEE", "PARTIELLEMENT_REALISE, PARTIELLEMENT_REALISEE",
                "NON_REALISE, NON_REALISEE", "REFUSE, REFUSEE", "REPORTE, REPORTEE", "ANNULE, ANNULEE",
                "REMPLACE, REMPLACEE"})
        @DisplayName("le constat du service rendu prime, quelle que soit la planification")
        void constatPrime(NatureDeRealisation nature, EtatDeLIntervention attendu) {
            assertThat(suivie(SituationALaPlanification.PREVUE, nature, "inf.a").etat()).isEqualTo(attendu);
            assertThat(suivie(SituationALaPlanification.ANNULEE, nature).etat()).isEqualTo(attendu);
        }

        @Test
        @DisplayName("chaque nature du critère 7.2 a son état; une nature absente n'en a pas")
        void natures() {
            assertThat(Arrays.stream(NatureDeRealisation.values()).map(EtatDeLIntervention::constate).distinct())
                    .hasSize(NatureDeRealisation.values().length);
            assertThatThrownBy(() -> EtatDeLIntervention.constate(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("décompte et filtres")
    class Decompte {

        private final SuiviDesInterventions suivi = new SuiviDesInterventions(List.of(
                suivie(SituationALaPlanification.PREVUE, null, "inf.a"),
                suivie(SituationALaPlanification.PREVUE, null),
                suivie(SituationALaPlanification.PREVUE, NatureDeRealisation.REALISE, "inf.a", "inf.b"),
                suivie(SituationALaPlanification.PREVUE, NatureDeRealisation.REFUSE, "inf.b"),
                suivie(SituationALaPlanification.ANNULEE, null, "inf.c")));

        @Test
        @DisplayName("chaque état a son nombre, zéro compris, dans l'ordre des états")
        void parEtat() {
            Map<EtatDeLIntervention, Long> decompte = suivi.decompte();

            assertThat(decompte.keySet()).containsExactly(EtatDeLIntervention.values());
            assertThat(decompte).containsEntry(EtatDeLIntervention.PLANIFIEE, 1L)
                    .containsEntry(EtatDeLIntervention.NON_ASSIGNEE, 1L)
                    .containsEntry(EtatDeLIntervention.REALISEE, 1L)
                    .containsEntry(EtatDeLIntervention.REFUSEE, 1L)
                    .containsEntry(EtatDeLIntervention.ANNULEE, 1L)
                    .containsEntry(EtatDeLIntervention.REPORTEE, 0L);
            assertThat(new SuiviDesInterventions(null).decompte().values()).containsOnly(0L);
        }

        @Test
        @DisplayName("par intervenant : celles où il participe; sans nom, toutes")
        void parIntervenant() {
            assertThat(suivi.deLIntervenant(" inf.b ").interventions()).hasSize(2);
            assertThat(suivi.deLIntervenant(null)).isSameAs(suivi);
            assertThat(suivi.deLIntervenant("  ")).isSameAs(suivi);
            assertThat(suivi.intervenants()).containsExactly("inf.a", "inf.b", "inf.c");
        }

        @Test
        @DisplayName("par état : celles qui y sont; sans état, toutes")
        void parEtatFiltre() {
            assertThat(suivi.dansLEtat(EtatDeLIntervention.NON_ASSIGNEE).interventions()).hasSize(1)
                    .allSatisfy(une -> assertThat(une.prevue().estAssignee()).isFalse());
            assertThat(suivi.dansLEtat(null)).isSameAs(suivi);
        }
    }

    @Nested
    @DisplayName("copies et refus")
    class Copies {

        @Test
        @DisplayName("une intervention à suivre porte ce qui la situe; les facultatifs se complètent")
        void interventionASuivre() {
            InterventionASuivre sansRien = new InterventionASuivre(UUID.randomUUID(), SAD, null, VISITE, SOINS, LUNDI,
                    NEUF_HEURES, SituationALaPlanification.PREVUE, true, null);

            assertThat(sansRien.usager()).isEmpty();
            assertThat(sansRien.intervenants()).isEmpty();
            assertThat(sansRien.deplacee()).isTrue();
            assertThat(new InterventionSuivie(sansRien, null).constat()).isEmpty();
            assertThatThrownBy(() -> new InterventionSuivie(null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @ParameterizedTest(name = "champ absent n° {0}")
        @CsvSource({"0", "1", "2", "3", "4", "5", "6"})
        @DisplayName("sans occurrence, équipe, mode, service, jour, période ou situation : refusée")
        void champsObligatoires(int absent) {
            assertThatThrownBy(() -> new InterventionASuivre(absent == 0 ? null : UUID.randomUUID(),
                    absent == 1 ? null : SAD, Optional.empty(), absent == 2 ? null : VISITE, absent == 3 ? null : SOINS,
                    absent == 4 ? null : LUNDI, absent == 5 ? null : NEUF_HEURES,
                    absent == 6 ? null : SituationALaPlanification.PREVUE, false, Set.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("situation");
        }

        @ParameterizedTest(name = "catégorie « {0} », texte « {1} »")
        @CsvSource(value = {"NUL, Chien", "'  ', Chien", "Risque, NUL", "Risque, '  '"}, nullValues = "NUL")
        @DisplayName("une consigne signalée dit sa catégorie et son texte")
        void consigne(String categorie, String texte) {
            assertThatThrownBy(() -> new ConsigneSignalee(categorie, texte)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new ConsigneSignalee("Risque au domicile", "Chien").texte()).isEqualTo("Chien");
        }
    }
}
