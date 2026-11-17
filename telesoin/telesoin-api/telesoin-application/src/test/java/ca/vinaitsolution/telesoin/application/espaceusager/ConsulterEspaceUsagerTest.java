package ca.vinaitsolution.telesoin.application.espaceusager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'espace que l'usagère ouvre chez elle.
 *
 * <p>C'est l'écran le plus lu de la plateforme, et le seul dont le lecteur n'a reçu aucune
 * formation. Tout y est donc formulé comme une <strong>action</strong> — « prendre votre
 * saturation » — plutôt que comme une donnée manquante, et rien n'y figure qui ne serve à décider
 * quoi faire dans l'heure.
 */
@DisplayName("Espace de l'usager")
class ConsulterEspaceUsagerTest {

    private static final IdentifiantEtablissement CIUSSS =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Questionnaires questionnaires;
    private ConsulterEspaceUsager consulter;

    private static ContexteAutorisation usager() {
        return new ContexteAutorisation(USAGER.toString(), CIUSSS, Set.of(),
                Set.of(Role.ROLE_TS_USAGER));
    }

    @BeforeEach
    void preparer() {
        mesures = new DepotsEnMemoire.Mesures();
        attendues = new DepotsEnMemoire.MesuresAttendues();
        questionnaires = new DepotsEnMemoire.Questionnaires();
        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));

        consulter = new ConsulterEspaceUsager(episodes, mesures, attendues, questionnaires,
                new DepotsEnMemoire.Consentements(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private void occurrence(Instant echeance, Duration tolerance) {
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, echeance, tolerance, 1)));
    }

    private void mesure(String valeur, Instant priseA) {
        mesures.enregistrer(Mesure.automatique(USAGER, CIUSSS, Parametre.SATURATION_OXYGENE,
                new BigDecimal(valeur), priseA, priseA, "OXY-1"));
    }

    @Test
    @DisplayName("seules les mesures à prendre dans les prochaines heures sont proposées")
    void horizonDesTaches() {
        /*
         * Au-delà de l'horizon, afficher une échéance n'aide pas : elle encombre. Une usagère qui
         * ouvre son espace le matin et y voit quatorze mesures étalées sur la semaine ne sait plus
         * laquelle prendre maintenant — et c'est précisément la question à laquelle l'écran répond.
         */
        occurrence(MAINTENANT.plus(Duration.ofHours(1)), Duration.ofHours(2));
        occurrence(MAINTENANT.plus(Duration.ofDays(3)), Duration.ofHours(2));

        assertThat(consulter.executer(usager(), USAGER).taches()).hasSize(1);
    }

    @Test
    @DisplayName("les tâches vont de la plus proche à la plus lointaine, et signalent le retard")
    void ordreEtRetard() {
        /*
         * L'ordre est ce qui rend la liste utilisable : la première ligne doit être celle à faire
         * en premier. Le retard, lui, se signale plutôt que de se déduire — une échéance passée
         * lue par quelqu'un qui n'a pas la tête aux heures ne dit rien.
         */
        Instant echue = MAINTENANT.minus(Duration.ofHours(6));
        occurrence(MAINTENANT.plus(Duration.ofHours(2)), Duration.ofHours(1));
        occurrence(echue, Duration.ofHours(1));

        List<ConsulterEspaceUsager.Tache> taches = consulter.executer(usager(), USAGER).taches();

        assertThat(taches).extracting(ConsulterEspaceUsager.Tache::echeance).isSorted();
        assertThat(taches.get(0).enRetard()).as("l'échéance dépassée est signalée").isTrue();
        assertThat(taches.get(1).enRetard()).isFalse();
        assertThat(taches.get(0).libelle()).isEqualTo(Parametre.SATURATION_OXYGENE.libelle());
        assertThat(taches.get(0).unite())
                .isEqualTo(Parametre.SATURATION_OXYGENE.uniteCanonique().symbole());
    }

    @Test
    @DisplayName("les dernières mesures vont de la plus récente à la plus ancienne, avec leur unité")
    void dernieresMesures() {
        mesure("91", MAINTENANT.minus(Duration.ofHours(30)));
        mesure("95", MAINTENANT.minus(Duration.ofHours(2)));

        List<ConsulterEspaceUsager.MesureFaite> faites =
                consulter.executer(usager(), USAGER).dernieresMesures();

        assertThat(faites).extracting(ConsulterEspaceUsager.MesureFaite::priseA)
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(faites).first().satisfies(faite -> {
            assertThat(faite.valeur()).isEqualByComparingTo("95");
            assertThat(faite.libelle()).isEqualTo(Parametre.SATURATION_OXYGENE.libelle());
            assertThat(faite.unite())
                    .isEqualTo(Parametre.SATURATION_OXYGENE.uniteCanonique().symbole());
        });
    }

    @Test
    @DisplayName("un questionnaire arrive avec ses questions, ses choix et sa condition d'affichage")
    void questionnaireComplet() {
        /*
         * C'est le mappage le plus profond de la plateforme : version → questions → choix, plus la
         * condition qui décide si une question s'affiche. Une branche perdue en chemin donne un
         * questionnaire qui paraît complet et qui ne l'est pas — et une usagère ne peut pas savoir
         * qu'on ne lui a pas posé une question.
         */
        questionnaires.versions.add(new VersionQuestionnaire("MPOC-HEBDO", 2, "Suivi hebdomadaire",
                List.of(
                        new Question("q_dyspnee", "Êtes-vous essoufflée au repos ?", "Au calme.",
                                TypeQuestion.CHOIX_UNIQUE,
                                List.of(new Choix("oui", "Oui"), new Choix("non", "Non")),
                                true, null),
                        new Question("q_depuis", "Depuis combien de jours ?", null,
                                TypeQuestion.NUMERIQUE, List.of(), false,
                                new ConditionAffichage("q_dyspnee", Set.of("OUI")))),
                MAINTENANT.minus(Duration.ofDays(30))));
        questionnaires.rattachements.put("MPOC-STD", List.of("MPOC-HEBDO"));

        assertThat(consulter.executer(usager(), USAGER).questionnaires()).singleElement()
                .satisfies(vue -> {
                    assertThat(vue.code()).isEqualTo("MPOC-HEBDO");
                    assertThat(vue.numeroVersion()).isEqualTo(2);
                    assertThat(vue.titre()).isEqualTo("Suivi hebdomadaire");
                    assertThat(vue.questions()).hasSize(2);

                    ConsulterEspaceUsager.QuestionADEmander premiere = vue.questions().get(0);
                    assertThat(premiere.code()).isEqualTo("q_dyspnee");
                    assertThat(premiere.libelle()).isEqualTo("Êtes-vous essoufflée au repos ?");
                    assertThat(premiere.aide()).isEqualTo("Au calme.");
                    assertThat(premiere.type()).isEqualTo(TypeQuestion.CHOIX_UNIQUE.name());
                    assertThat(premiere.obligatoire()).isTrue();
                    assertThat(premiere.condition()).isNull();
                    assertThat(premiere.choix())
                            .extracting(ConsulterEspaceUsager.OptionDeReponse::code)
                            .as("le code d'option est normalisé par le domaine, pas rejeté")
                            .containsExactly("OUI", "NON");
                    assertThat(premiere.choix())
                            .extracting(ConsulterEspaceUsager.OptionDeReponse::libelle)
                            .containsExactly("Oui", "Non");

                    ConsulterEspaceUsager.QuestionADEmander seconde = vue.questions().get(1);
                    assertThat(seconde.aide()).as("absente plutôt qu'inventée").isNull();
                    assertThat(seconde.obligatoire()).isFalse();
                    assertThat(seconde.condition()).isNotNull();
                    assertThat(seconde.condition().codeQuestion()).isEqualTo("q_dyspnee");
                    assertThat(seconde.condition().valeursAttendues()).containsExactly("OUI");
                });
    }

    @Test
    @DisplayName("« tout est fait » ne se dit que lorsqu'il ne reste rien à faire")
    void toutEstFait() {
        // Annoncer « tout est fait » à tort est pire que de ne rien annoncer : l'usagère refermera
        // son espace en confiance, sans prendre la mesure qui l'attendait.
        assertThat(consulter.executer(usager(), USAGER).toutEstFait()).isTrue();

        occurrence(MAINTENANT.plus(Duration.ofHours(1)), Duration.ofHours(2));

        assertThat(consulter.executer(usager(), USAGER).toutEstFait()).isFalse();
    }
}
