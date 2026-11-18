package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le rédacteur local, et surtout ce qu'il dit à la personne suivie.
 *
 * <p>Ce texte-là part directement sur l'écran d'une usagère, sans qu'aucun soignant ne le réécrive :
 * la revue autorise sa publication, elle n'en corrige pas les mots. C'est donc ici que se vérifie la
 * règle de son espace — <strong>ni alerte, ni seuil, ni protocole, aucune valeur chiffrée</strong> —
 * et non plus seulement dans le film, où elle ne se voyait qu'à l'exécution.
 */
class InterpreteCliniqueLocalTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CAPITALE =
            new IdentifiantEtablissement("CIUSSS-CAPITALE");
    private static final Instant FIN = Instant.parse("2026-08-20T12:00:00Z");
    private static final Instant DEBUT = FIN.minus(Duration.ofDays(14));

    /** Ce que l'espace de l'usagère ne doit jamais afficher. */
    private static final String VOCABULAIRE_INTERDIT =
            "(?i)(seuil|alerte|protocole|hors norme|adhésion|connectivité)";

    private final InterpreteCliniqueLocal interprete = new InterpreteCliniqueLocal();

    private static DonneesAInterpreter donnees(List<DonneesAInterpreter.PointObserve> mesures,
                                               List<DonneesAInterpreter.AlerteObservee> alertes) {
        return new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", DEBUT, FIN, null,
                new DonneesAInterpreter.ProfilSommaire(78, "F"), mesures, List.of(), alertes,
                new DonneesAInterpreter.AdherenceObservee(28, 26, 1, 1), null);
    }

    private static DonneesAInterpreter.PointObserve mesure(boolean horsSeuil) {
        return new DonneesAInterpreter.PointObserve("Saturation en oxygène", new BigDecimal("88"),
                "%", FIN.minus(Duration.ofDays(1)), "≥ 92", horsSeuil);
    }

    @Nested
    @DisplayName("Ce qui est dit à la personne suivie")
    class PourLUsager {

        @Test
        @DisplayName("ne contient jamais le vocabulaire réservé à l'équipe")
        void jamaisDeVocabulaireProfessionnel() {
            SyntheseClinique.Redaction avecEcart =
                    interprete.rediger(donnees(List.of(mesure(true)), List.of()));
            SyntheseClinique.Redaction sansEcart =
                    interprete.rediger(donnees(List.of(mesure(false)), List.of()));

            assertThat(avecEcart.resumePourLUsager()).doesNotMatch(".*" + VOCABULAIRE_INTERDIT + ".*");
            assertThat(sansEcart.resumePourLUsager()).doesNotMatch(".*" + VOCABULAIRE_INTERDIT + ".*");
        }

        @Test
        @DisplayName("ne contient aucune valeur mesurée : un chiffre isolé inquiète sans expliquer")
        void jamaisDeValeurMesuree() {
            SyntheseClinique.Redaction redaction =
                    interprete.rediger(donnees(List.of(mesure(true)), List.of()));

            // Le nombre de jours de la fenêtre est admis — il situe la lecture, il ne mesure rien.
            assertThat(redaction.resumePourLUsager().replace("14", "")).doesNotContainPattern("\\d");
        }

        @Test
        @DisplayName("dit toujours que quelqu'un s'en occupe, et que rien n'est attendu d'elle")
        void dirigeVersLEquipe() {
            SyntheseClinique.Redaction redaction =
                    interprete.rediger(donnees(List.of(mesure(true)), List.of()));

            assertThat(redaction.resumePourLUsager())
                    .contains("équipe de soins")
                    .contains("rien à faire");
        }

        @Test
        @DisplayName("rassure sans mentir quand rien ne ressort")
        void resteSobreQuandToutVaBien() {
            SyntheseClinique.Redaction redaction =
                    interprete.rediger(donnees(List.of(mesure(false)), List.of()));

            assertThat(redaction.niveau()).isEqualTo(NiveauDePreoccupation.RIEN_A_SIGNALER);
            assertThat(redaction.resumePourLUsager()).contains("rien de particulier à signaler");
        }

        @Test
        @DisplayName("tient dans la longueur que le domaine accepte")
        void tientDansLaLongueur() {
            for (SyntheseClinique.Redaction redaction : List.of(
                    interprete.rediger(donnees(List.of(mesure(true)), List.of())),
                    interprete.rediger(donnees(List.of(mesure(false)), List.of())),
                    interprete.rediger(donnees(List.of(), List.of(new DonneesAInterpreter.AlerteObservee(
                            "URGENTE", "Saturation basse", FIN.minus(Duration.ofHours(3)), "OUVERTE")))))) {
                assertThat(redaction.resumePourLUsager())
                        .isNotBlank()
                        .hasSizeLessThanOrEqualTo(SyntheseClinique.LONGUEUR_MAXIMALE_DU_RESUME_USAGER);
            }
        }
    }

    @Nested
    @DisplayName("Ce qui est dit à l'équipe")
    class PourLEquipe {

        @Test
        @DisplayName("garde le vocabulaire clinique : c'est là qu'il est à sa place")
        void gardeLeVocabulaireClinique() {
            SyntheseClinique.Redaction redaction =
                    interprete.rediger(donnees(List.of(mesure(true)), List.of()));

            assertThat(redaction.resume()).containsIgnoringCase("hors seuil");
            assertThat(redaction.resume()).isNotEqualTo(redaction.resumePourLUsager());
        }

        @Test
        @DisplayName("signe sa lecture, ne fait rien sortir du parc et n'est pas un modèle (ADR-0020)")
        void signeEtNeSortPasDuParc() {
            assertThat(interprete.signature()).isEqualTo(InterpreteCliniqueLocal.SIGNATURE);
            assertThat(interprete.transmetHorsDuParc()).isFalse();
            assertThat(interprete.estFondeSurUnModele()).isFalse();
        }
    }

    @Nested
    @DisplayName("Ce que disent les réponses aux questionnaires")
    class ReponsesAuxQuestionnaires {

        private DonneesAInterpreter avecReponses(List<DonneesAInterpreter.PointObserve> mesures,
                                                 DonneesAInterpreter.AdherenceObservee adherence,
                                                 String... questionsEtReponses) {
            List<DonneesAInterpreter.LigneDeReponse> lignes = new java.util.ArrayList<>();
            for (int i = 0; i < questionsEtReponses.length; i += 2) {
                lignes.add(new DonneesAInterpreter.LigneDeReponse(questionsEtReponses[i],
                        questionsEtReponses[i + 1]));
            }
            return new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", DEBUT, FIN, null,
                    new DonneesAInterpreter.ProfilSommaire(78, "F"), mesures,
                    List.of(new DonneesAInterpreter.ReponseObservee("MPOC-SYMPTOMES", "Symptômes",
                            FIN.minus(Duration.ofHours(2)), lignes)),
                    List.of(), adherence, null);
        }

        @Test
        @DisplayName("« oui », « souvent » et « toujours » sont affirmatifs, casse et espaces compris")
        void reponsesAffirmatives() {
            SyntheseClinique.Redaction redaction = interprete.rediger(avecReponses(List.of(), null,
                    "Plus essoufflé ?", " Oui ", "Toux la nuit ?", "souvent",
                    "Fatigue ?", "TOUJOURS", "Fièvre ?", "non", "Commentaire", null));

            assertThat(redaction.observations())
                    .filteredOn(o -> o.sujet().equals("Réponses aux questionnaires"))
                    .singleElement()
                    .satisfies(o -> assertThat(o.constat()).startsWith("3 réponse(s) affirmative(s)"));
        }

        @Test
        @DisplayName("des symptômes déclarés sans écart ni alerte se surveillent, sans plus")
        void symptomesSeulsASurveiller() {
            SyntheseClinique.Redaction redaction = interprete.rediger(avecReponses(List.of(), null,
                    "Plus essoufflé ?", "oui"));

            assertThat(redaction.niveau()).isEqualTo(NiveauDePreoccupation.A_SURVEILLER);
            assertThat(redaction.pistes()).as("aucun écart mesuré : pas de piste").isEmpty();
        }

        @Test
        @DisplayName("un écart de saturation avec essoufflement déclaré ouvre une piste faible")
        void pisteSiSymptomeConcordant() {
            SyntheseClinique.Redaction redaction = interprete.rediger(avecReponses(
                    List.of(mesure(true)), null, "Êtes-vous plus essoufflé ?", "oui"));

            assertThat(redaction.pistes()).singleElement().satisfies(piste -> {
                assertThat(piste.intitule()).isEqualTo("Piste d'exacerbation respiratoire");
                assertThat(piste.certitude()).isEqualTo(PisteClinique.Certitude.FAIBLE);
                assertThat(piste.elementsAVerifier()).isNotEmpty();
            });
        }

        @Test
        @DisplayName("le même écart sans symptôme concordant n'ouvre aucune piste")
        void pasDePisteSansSymptomeConcordant() {
            SyntheseClinique.Redaction redaction = interprete.rediger(avecReponses(
                    List.of(mesure(true)), null, "Avez-vous mal à la tête ?", "oui"));

            assertThat(redaction.pistes()).isEmpty();
        }

        @Test
        @DisplayName("sans mesure attendue, l'adhésion n'est pas commentée")
        void adhesionSansAttente() {
            assertThat(interprete.rediger(avecReponses(List.of(mesure(true)),
                    new DonneesAInterpreter.AdherenceObservee(0, 0, 0, 0))).observations())
                    .noneMatch(o -> o.sujet().toLowerCase(java.util.Locale.FRENCH).contains("adhésion"));
        }
    }
}
