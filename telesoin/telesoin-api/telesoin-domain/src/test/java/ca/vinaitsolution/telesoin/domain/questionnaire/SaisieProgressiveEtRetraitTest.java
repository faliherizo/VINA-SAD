package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Saisie progressive (critère 4.5) et retrait daté d'une version (critère 4.10). */
@DisplayName("Saisie progressive et retrait d'une version")
class SaisieProgressiveEtRetraitTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("ETAB");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant OUVERTURE = Instant.parse("2026-11-19T14:00:00Z");
    private static final UUID IDENTIFIANT = UUID.fromString("00000000-0000-0000-0000-00000000a003");

    private static VersionQuestionnaire evaluation() {
        return FormulaireEnrichiTest.version(Destination.INTERVENANT, List.of(
                new Question("POIDS", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true),
                new Question("ALLERGIES", "Allergies", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, "SANTE.ALLERGIES")),
                new Question("DOUBLE", "Double", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, "POIDS * 2", null)),
                new Question("SUIVI", "Suivi", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, "POIDS > 100", null, null))),
                List.of(), List.of(), null);
    }

    private static OrigineDuPreremplissage origine(String valeur) {
        return new OrigineDuPreremplissage("SANTE.ALLERGIES", "Allergies au dossier", valeur, OUVERTURE);
    }

    private static SaisieEnCours ouvrir(Map<String, OrigineDuPreremplissage> lues) {
        return SaisieEnCours.ouvrir(new SaisieEnCours.Ouverture(IDENTIFIANT, ETABLISSEMENT, USAGER, "inf",
                "DOMICILE", OUVERTURE), evaluation(), lues);
    }

    @Nested
    @DisplayName("Ouverture et préremplissage")
    class Ouverture {

        @Test
        @DisplayName("préremplit ce que la question reçoit, avec sa provenance, et écarte le reste")
        void preremplissage() {
            Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
            lues.put("ALLERGIES", origine("Pénicilline"));
            lues.put("POIDS", origine("lourd"));
            lues.put("SUIVI", origine(" "));
            lues.put("FANTOME", origine("x"));

            SaisieEnCours saisie = ouvrir(lues);

            assertThat(saisie.reponses()).containsExactly(Map.entry("ALLERGIES", "Pénicilline"));
            assertThat(saisie.origines()).containsOnlyKeys("ALLERGIES");
            assertThat(saisie.statut()).isEqualTo(StatutDeSaisie.EN_COURS);
            assertThat(saisie.codeFormulaire()).isEqualTo("F");
            assertThat(saisie.numeroVersion()).isOne();
            assertThat(saisie.contexte()).contains("DOMICILE");
            assertThat(saisie.ouverteA()).isEqualTo(OUVERTURE);
            assertThat(saisie.modifieeA()).isEqualTo(OUVERTURE);
            assertThat(saisie.fiche()).isEmpty();
            assertThat(saisie.closeA()).isEmpty();
            assertThat(saisie.identifiant()).isEqualTo(IDENTIFIANT);
            assertThat(saisie.etablissement()).isEqualTo(ETABLISSEMENT);
            assertThat(saisie.usager()).isEqualTo(USAGER);
            assertThat(saisie.auteur()).isEqualTo("inf");
            assertThat(saisie.appartientA("inf")).isTrue();
            assertThat(saisie.appartientA("autre")).isFalse();
            assertThat(ouvrir(null).reponses()).isEmpty();
        }

        @Test
        @DisplayName("ne s'ouvre pas sur un questionnaire de l'usager")
        void destination() {
            VersionQuestionnaire usager = new VersionQuestionnaire("Q", 1, "Questionnaire", List.of(
                    Question.ouiNon("Q", "Q ?", true)), Instant.EPOCH);

            assertThatThrownBy(() -> SaisieEnCours.ouvrir(new SaisieEnCours.Ouverture(IDENTIFIANT, ETABLISSEMENT,
                    USAGER, "inf", null, OUVERTURE), usager, Map.of())).hasMessageContaining("ne se remplit pas ici");
        }

        @Test
        @DisplayName("une provenance nomme sa source, la valeur lue et sa date")
        void provenance() {
            assertThatThrownBy(() -> new OrigineDuPreremplissage(null, "l", "v", OUVERTURE)).hasMessageContaining("source");
            assertThatThrownBy(() -> new OrigineDuPreremplissage(" ", "l", "v", OUVERTURE)).hasMessageContaining("source");
            assertThatThrownBy(() -> new OrigineDuPreremplissage("S", null, "v", OUVERTURE)).hasMessageContaining("source");
            assertThatThrownBy(() -> new OrigineDuPreremplissage("S", " ", "v", OUVERTURE)).hasMessageContaining("source");
            assertThatThrownBy(() -> new OrigineDuPreremplissage("S", "l", null, OUVERTURE)).hasMessageContaining("sa date");
            assertThatThrownBy(() -> new OrigineDuPreremplissage("S", "l", "v", null)).hasMessageContaining("sa date");
        }

        @Test
        @DisplayName("se reconstitue, avec des valeurs par défaut pour ce que la persistance n'a pas")
        void reconstitution() {
            SaisieEnCours saisie = SaisieEnCours.reconstituer(new SaisieEnCours.Etat(IDENTIFIANT, ETABLISSEMENT, USAGER,
                    "F", 1, "inf", null, OUVERTURE, null, null, null, null, null, null));

            assertThat(saisie.modifieeA()).isEqualTo(OUVERTURE);
            assertThat(saisie.reponses()).isEmpty();
            assertThat(saisie.origines()).isEmpty();
            assertThat(saisie.statut()).isEqualTo(StatutDeSaisie.EN_COURS);
            assertThat(saisie.contexte()).isEmpty();
            assertThatThrownBy(() -> SaisieEnCours.reconstituer(new SaisieEnCours.Etat(IDENTIFIANT, null, USAGER, "F",
                    1, "inf", null, OUVERTURE, null, null, null, null, null, null))).hasMessageContaining("établissement");
            assertThatThrownBy(() -> SaisieEnCours.reconstituer(new SaisieEnCours.Etat(IDENTIFIANT, ETABLISSEMENT, null,
                    "F", 1, "inf", null, OUVERTURE, null, null, null, null, null, null))).hasMessageContaining("usager");
            assertThatThrownBy(() -> SaisieEnCours.reconstituer(new SaisieEnCours.Etat(IDENTIFIANT, ETABLISSEMENT, USAGER,
                    "F", 1, null, null, OUVERTURE, null, null, null, null, null, null))).hasMessageContaining("imputable");
            assertThatThrownBy(() -> SaisieEnCours.reconstituer(new SaisieEnCours.Etat(IDENTIFIANT, ETABLISSEMENT, USAGER,
                    "F", 1, " ", null, OUVERTURE, null, null, null, null, null, null))).hasMessageContaining("imputable");
        }
    }

    @Nested
    @DisplayName("Enregistrement au fil de la saisie")
    class Enregistrement {

        @Test
        @DisplayName("garde les réponses non vides, même incomplètes, et fait tomber une provenance modifiée")
        void enregistrer() {
            SaisieEnCours saisie = ouvrir(Map.of("ALLERGIES", origine("Pénicilline")));
            Map<String, String> reponses = new HashMap<>();
            reponses.put("POIDS", " 72 ");
            reponses.put("SUIVI", " ");
            reponses.put("DOUBLE", null);
            reponses.put("ALLERGIES", "Pénicilline");

            saisie.enregistrer("inf", reponses, evaluation(), OUVERTURE.plusSeconds(30));

            assertThat(saisie.reponses()).containsOnly(Map.entry("POIDS", "72"), Map.entry("ALLERGIES", "Pénicilline"));
            assertThat(saisie.origines()).containsOnlyKeys("ALLERGIES");
            assertThat(saisie.modifieeA()).isEqualTo(OUVERTURE.plusSeconds(30));

            saisie.enregistrer("inf", Map.of("ALLERGIES", "Aucune"), evaluation(), OUVERTURE.plusSeconds(60));
            assertThat(saisie.origines()).isEmpty();
            saisie.enregistrer("inf", null, evaluation(), OUVERTURE.plusSeconds(90));
            assertThat(saisie.reponses()).isEmpty();
        }

        @Test
        @DisplayName("refuse une clé étrangère au formulaire, une réponse trop longue ou trop de réponses")
        void bornes() {
            SaisieEnCours saisie = ouvrir(Map.of());
            VersionQuestionnaire version = evaluation();
            Map<String, String> trop = new HashMap<>();
            for (int rang = 1; rang <= SaisieEnCours.REPONSES_MAXIMUM + 1; rang++) {
                trop.put("POIDS[" + rang + "]", "1");
            }
            Map<String, String> sansCle = new HashMap<>();
            sansCle.put(null, "x");

            assertThatThrownBy(() -> saisie.enregistrer("inf", Map.of("FANTOME", "x"), version, OUVERTURE))
                    .hasMessageContaining("Question inconnue");
            assertThatThrownBy(() -> saisie.enregistrer("inf", sansCle, version, OUVERTURE))
                    .hasMessageContaining("Question inconnue");
            assertThatThrownBy(() -> saisie.enregistrer("inf", Map.of("POIDS", "1".repeat(1025)), version, OUVERTURE))
                    .hasMessageContaining("1024 caractères");
            assertThatThrownBy(() -> saisie.enregistrer("inf", trop, version, OUVERTURE))
                    .hasMessageContaining("au plus 500 réponses");
        }

        @Test
        @DisplayName("n'est reprise que par son auteur")
        void auteur() {
            SaisieEnCours saisie = ouvrir(Map.of());

            assertThatThrownBy(() -> saisie.enregistrer("autre", Map.of(), evaluation(), OUVERTURE))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> saisie.abandonner("autre", OUVERTURE)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Finalisation et abandon")
    class Cloture {

        @Test
        @DisplayName("finalise en fiche validée, sans les réponses d'une branche masquée, calculs recalculés")
        void finaliser() {
            SaisieEnCours saisie = ouvrir(Map.of("ALLERGIES", origine("Pénicilline")));
            saisie.enregistrer("inf", Map.of("POIDS", "72", "SUIVI", "reste d'une branche", "DOUBLE", "999",
                    "ALLERGIES", "Pénicilline"), evaluation(), OUVERTURE);
            UUID fiche = UUID.randomUUID();
            Instant maintenant = OUVERTURE.plus(Duration.ofMinutes(5));

            ReponseQuestionnaire remplie = saisie.finaliser("inf", evaluation(), LocalDate.of(2026, 11, 19),
                    maintenant, fiche);

            assertThat(remplie.identifiant()).isEqualTo(fiche);
            assertThat(remplie.reponses()).containsOnly(Map.entry("POIDS", "72"), Map.entry("ALLERGIES", "Pénicilline"),
                    Map.entry("DOUBLE", "144"));
            assertThat(remplie.modeCollecte()).isEqualTo(ModeCollecte.SAISIE_INTERVENANT);
            assertThat(saisie.statut()).isEqualTo(StatutDeSaisie.FINALISEE);
            assertThat(saisie.fiche()).contains(fiche);
            assertThat(saisie.closeA()).contains(maintenant);
            assertThatThrownBy(() -> saisie.enregistrer("inf", Map.of(), evaluation(), maintenant))
                    .hasMessageContaining("déjà finalisée");
        }

        @Test
        @DisplayName("refuse de finaliser une saisie incomplète, qui reste en cours")
        void incomplete() {
            SaisieEnCours saisie = ouvrir(Map.of());

            assertThatThrownBy(() -> saisie.finaliser("inf", evaluation(), LocalDate.EPOCH, OUVERTURE, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("POIDS");
            assertThat(saisie.statut()).isEqualTo(StatutDeSaisie.EN_COURS);
        }

        @Test
        @DisplayName("abandonne sans rien produire, et ne se reprend plus")
        void abandonner() {
            SaisieEnCours saisie = ouvrir(Map.of());

            saisie.abandonner("inf", OUVERTURE.plusSeconds(1));

            assertThat(saisie.statut()).isEqualTo(StatutDeSaisie.ABANDONNEE);
            assertThat(saisie.closeA()).contains(OUVERTURE.plusSeconds(1));
            assertThatThrownBy(() -> saisie.abandonner("inf", OUVERTURE)).hasMessageContaining("abandonnée");
        }
    }

    @Nested
    @DisplayName("Soumission d'une version enrichie")
    class Soumission {

        @Test
        @DisplayName("recalcule les valeurs calculées au serveur, quoi que le client ait envoyé")
        void calculsRecalcules() {
            ReponseQuestionnaire fiche = ReponseQuestionnaire.soumettre(evaluation(), new ReponseQuestionnaire.Soumission(
                    USAGER, ETABLISSEMENT, OUVERTURE, "inf", ModeCollecte.SAISIE_INTERVENANT,
                    Map.of("POIDS", "50", "DOUBLE", "1")));

            assertThat(fiche.reponses()).containsEntry("DOUBLE", "100");
        }

        @Test
        @DisplayName("prend la date du jour en UTC quand l'appelant ne la donne pas")
        void jour() {
            assertThat(new ReponseQuestionnaire.Soumission(USAGER, ETABLISSEMENT, OUVERTURE, "inf",
                    ModeCollecte.SAISIE_INTERVENANT, null).jour()).isEqualTo(LocalDate.of(2026, 11, 19));
            assertThat(new ReponseQuestionnaire.Soumission(USAGER, ETABLISSEMENT, null, "inf",
                    ModeCollecte.SAISIE_INTERVENANT, null, null).jour()).isNull();
            assertThat(new ReponseQuestionnaire.Soumission(USAGER, ETABLISSEMENT, OUVERTURE, "inf",
                    ModeCollecte.SAISIE_INTERVENANT, null, LocalDate.EPOCH).jour()).isEqualTo(LocalDate.EPOCH);
        }
    }

    @Nested
    @DisplayName("Retrait daté d'une version")
    class Retrait {

        private final VersionQuestionnaire version = evaluation();

        @Test
        @DisplayName("se décide maintenant ou à une date à venir, avec un motif")
        void decider() {
            RetraitDeVersion immediat = RetraitDeVersion.decider(version, ETABLISSEMENT, null, "pilote",
                    " Échelle remplacée ", OUVERTURE);
            RetraitDeVersion planifie = RetraitDeVersion.decider(version, ETABLISSEMENT, OUVERTURE.plusSeconds(3600),
                    "pilote", "Fin du projet", OUVERTURE);

            assertThat(immediat.effectifA()).isEqualTo(OUVERTURE);
            assertThat(immediat.motif()).isEqualTo("Échelle remplacée");
            assertThat(immediat.estEffectifA(OUVERTURE)).isTrue();
            assertThat(planifie.estEffectifA(OUVERTURE)).isFalse();
            assertThat(planifie.consigneA()).isEqualTo(OUVERTURE);
            assertThat(RetraitDeVersion.decider(version, ETABLISSEMENT, OUVERTURE.minusSeconds(60), "pilote", "m",
                    OUVERTURE).effectifA()).isEqualTo(OUVERTURE.minusSeconds(60));
        }

        @Test
        @DisplayName("ne se date pas dans le passé, et dit toujours qui et pourquoi")
        void refus() {
            assertThatThrownBy(() -> RetraitDeVersion.decider(version, ETABLISSEMENT, OUVERTURE.minusSeconds(3600),
                    "pilote", "m", OUVERTURE)).hasMessageContaining("dans le passé");
            assertThatThrownBy(() -> new RetraitDeVersion(null, 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p", "m"))
                    .hasMessageContaining("version publiée");
            assertThatThrownBy(() -> new RetraitDeVersion(" ", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p", "m"))
                    .hasMessageContaining("version publiée");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 0, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p", "m"))
                    .hasMessageContaining("version publiée");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, null, OUVERTURE, OUVERTURE, "p", "m"))
                    .hasMessageContaining("version publiée");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, null, OUVERTURE, "p", "m"))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, null, "p", "m"))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, null, "m"))
                    .hasMessageContaining("imputable");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, " ", "m"))
                    .hasMessageContaining("imputable");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p", null))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p", " "))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new RetraitDeVersion("F", 1, ETABLISSEMENT, OUVERTURE, OUVERTURE, "p",
                    "m".repeat(501))).hasMessageContaining("500 caractères");
        }
    }
}
