package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Alertes combinant une mesure physiologique et une réponse à un questionnaire.
 *
 * <p>C'est l'exigence de la section 10.2 : « combiner des mesures physiologiques et des réponses à
 * des questionnaires ». Le modèle portait une conjonction générale, mais aucune règle ne savait lire
 * une réponse — et la conjonction n'était ni persistable ni éditable. L'exigence n'était donc
 * satisfaite nulle part, alors qu'un commentaire affirmait le contraire.
 *
 * <p>Ce que la combinaison apporte tient en un cas : une saturation basse chez quelqu'un qui se sent
 * comme d'habitude n'est pas la même chose qu'une saturation basse chez quelqu'un qui déclare un
 * essoufflement nettement accru. La première est fréquente et souvent bénigne ; alerter sur les deux
 * de la même façon revient à noyer la seconde.
 */
@DisplayName("Alerte sur réponse à un questionnaire")
class AlerteSurReponseTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");
    private static final Instant PRISE_A = Instant.parse("2026-08-18T09:00:00Z");

    private static final RegleAlerte.ReponseAuQuestionnaire COMBINEE =
            RegleAlerte.ReponseAuQuestionnaire.combineeAvecLaMesure("SPO2-ET-ESSOUFFLEMENT",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "MPOC-SYMPTOMES",
                    "ESSOUFFLEMENT", Set.of("BEAUCOUP_PLUS"), Duration.ofHours(24));

    private static final RegleAlerte.ReponseAuQuestionnaire SEULE =
            RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("ESSOUFFLEMENT-SEUL",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "MPOC-SYMPTOMES",
                    "ESSOUFFLEMENT", Set.of("BEAUCOUP_PLUS"), Duration.ofHours(24));

    private static Mesure saturation(String valeur) {
        return Mesure.saisie(USAGER, SQ_CN, Parametre.SATURATION_OXYGENE, new BigDecimal(valeur),
                PRISE_A, PRISE_A, ModeCollecte.SAISIE_USAGER);
    }

    private static JeuDeSeuils seuils() {
        return JeuDeSeuils.initial(USAGER, PRISE_A.minus(Duration.ofDays(10)), "inf.tremblay",
                Map.of(Parametre.SATURATION_OXYGENE, new Seuil(new BigDecimal("92"), null)));
    }

    private static MoteurDeRegles.Historique avecReponse(String valeur, Duration anciennete) {
        return new MoteurDeRegles.Historique(List.of(),
                List.of(new MoteurDeRegles.ReponseObservee("MPOC-SYMPTOMES", "ESSOUFFLEMENT",
                        valeur, PRISE_A.minus(anciennete))));
    }

    @Nested
    @DisplayName("Combinée à la mesure")
    class Combinee {

        @Test
        @DisplayName("alerte quand la mesure est hors seuil et le symptôme déclaré")
        void lesDeuxConditions() {
            List<MoteurDeRegles.Declenchement> declenchements = MoteurDeRegles.evaluer(
                    List.of(COMBINEE), saturation("88"), seuils(),
                    avecReponse("BEAUCOUP_PLUS", Duration.ofHours(6)));

            assertThat(declenchements).singleElement().satisfies(declenchement -> {
                assertThat(declenchement.niveau()).isEqualTo(NiveauAlerte.URGENTE);
                assertThat(declenchement.explication())
                        .contains("hors des bornes")
                        .contains("ESSOUFFLEMENT");
                assertThat(declenchement.seuilApplique()).isNotNull();
            });
        }

        @Test
        @DisplayName("se tait si la mesure est normale, même avec le symptôme")
        void mesureNormale() {
            // C'est tout l'intérêt de la combinaison : un symptôme déclaré sur une mesure normale
            // n'est pas une décompensation, et en faire une alerte noierait celles qui en sont.
            assertThat(MoteurDeRegles.evaluer(List.of(COMBINEE), saturation("97"), seuils(),
                    avecReponse("BEAUCOUP_PLUS", Duration.ofHours(6)))).isEmpty();
        }

        @Test
        @DisplayName("se tait si la mesure est basse sans symptôme déclaré")
        void sansSymptome() {
            assertThat(MoteurDeRegles.evaluer(List.of(COMBINEE), saturation("88"), seuils(),
                    avecReponse("HABITUEL", Duration.ofHours(6)))).isEmpty();
        }

        @Test
        @DisplayName("se tait si aucune réponse n'a été donnée")
        void aucuneReponse() {
            assertThat(MoteurDeRegles.evaluer(List.of(COMBINEE), saturation("88"), seuils(),
                    MoteurDeRegles.Historique.vide())).isEmpty();
        }

        @Test
        @DisplayName("ignore une réponse plus ancienne que la fenêtre")
        void reponsePerimee() {
            // Sans fenêtre, une réponse donnée trois semaines plus tôt armerait la règle
            // indéfiniment, et l'alerte se déclencherait sur une mesure sans rapport avec
            // l'épisode qui l'avait motivée.
            assertThat(MoteurDeRegles.evaluer(List.of(COMBINEE), saturation("88"), seuils(),
                    avecReponse("BEAUCOUP_PLUS", Duration.ofHours(30)))).isEmpty();
        }

        @Test
        @DisplayName("ignore une réponse postérieure à la mesure")
        void reponsePosterieure() {
            MoteurDeRegles.Historique posterieure = new MoteurDeRegles.Historique(List.of(),
                    List.of(new MoteurDeRegles.ReponseObservee("MPOC-SYMPTOMES", "ESSOUFFLEMENT",
                            "BEAUCOUP_PLUS", PRISE_A.plusSeconds(3600))));

            // Une mesure retransmise après une coupure doit s'évaluer avec ce que l'usager
            // déclarait *alors* : lui appliquer une réponse ultérieure daterait l'alerte à faux.
            assertThat(MoteurDeRegles.evaluer(List.of(COMBINEE), saturation("88"), seuils(),
                    posterieure)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Sur la seule réponse")
    class SurLaSeuleReponse {

        @Test
        @DisplayName("alerte sur le symptôme, quelle que soit la mesure")
        void mesureIndifferente() {
            assertThat(MoteurDeRegles.evaluer(List.of(SEULE), saturation("97"), seuils(),
                    avecReponse("BEAUCOUP_PLUS", Duration.ofHours(2))))
                    .singleElement()
                    .satisfies(declenchement -> {
                        assertThat(declenchement.niveau()).isEqualTo(NiveauAlerte.VIGILANCE);
                        assertThat(declenchement.seuilApplique())
                                .as("aucun seuil n'a été appliqué : la règle ne regarde pas la mesure")
                                .isNull();
                    });
        }
    }

    @Nested
    @DisplayName("Bornes de la règle")
    class Bornes {

        @Test
        @DisplayName("refuse une règle sans réponse déclenchante")
        void sansValeur() {
            assertThatThrownBy(() -> RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("R1",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "Q", "QUESTION",
                    Set.of(), Duration.ofHours(24)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déclenchante");
        }

        @Test
        @DisplayName("refuse une fenêtre absente ou nulle")
        void sansFenetre() {
            assertThatThrownBy(() -> RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("R1",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "Q", "QUESTION",
                    Set.of("OUI"), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("R1",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "Q", "QUESTION",
                    Set.of("OUI"), Duration.ZERO))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une fenêtre déraisonnable")
        void fenetreTropLongue() {
            assertThatThrownBy(() -> RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("R1",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "Q", "QUESTION",
                    Set.of("OUI"), Duration.ofDays(45)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("trente jours");
        }

        @Test
        @DisplayName("refuse une règle sans question observée")
        void sansQuestion() {
            assertThatThrownBy(() -> RegleAlerte.ReponseAuQuestionnaire.surLaSeuleReponse("R1",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, "Q", "  ",
                    Set.of("OUI"), Duration.ofHours(24)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se décrit en une phrase que le pilote relit")
        void description() {
            assertThat(COMBINEE.description())
                    .contains("Saturation")
                    .contains("ESSOUFFLEMENT")
                    .contains("24");
            assertThat(SEULE.description()).doesNotContain("hors des seuils");
        }
    }

    @Nested
    @DisplayName("Cohérence avec le protocole")
    class Coherence {

        private BrouillonProtocole brouillon() {
            BrouillonProtocole brouillon = BrouillonProtocole.creer("MPOC", SQ_CN, "Suivi MPOC",
                    "dr.gagnon", PRISE_A);
            brouillon.definirLesParametres(List.of(new ParametreSuivi(Parametre.SATURATION_OXYGENE,
                    Duration.ofHours(12), Duration.ofHours(2),
                    new Seuil(new BigDecimal("92"), null))), "dr.gagnon", PRISE_A);
            return brouillon;
        }

        @Test
        @DisplayName("refuse une règle qui observe un questionnaire absent du protocole")
        void questionnaireNonRattache() {
            BrouillonProtocole brouillon = brouillon();

            // L'usager ne répond pas à ce qu'on ne lui demande pas : la règle ne se déclencherait
            // jamais, et le pilote croirait avoir armé une surveillance qui n'existe pas.
            assertThatThrownBy(() ->
                    brouillon.definirLesRegles(List.of(COMBINEE), "dr.gagnon", PRISE_A))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne présente pas");
        }

        @Test
        @DisplayName("accepte la règle dès que le questionnaire est rattaché")
        void questionnaireRattache() {
            BrouillonProtocole brouillon = brouillon();
            brouillon.rattacherUnQuestionnaire("MPOC-SYMPTOMES", "dr.gagnon", PRISE_A);

            brouillon.definirLesRegles(List.of(COMBINEE), "dr.gagnon", PRISE_A);

            assertThat(brouillon.regles()).containsExactly(COMBINEE);
        }
    }
}
