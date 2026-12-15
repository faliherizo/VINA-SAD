package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.GuideIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

/**
 * Contrat du port {@code GuideDeLApplication}, exécuté contre toutes ses implantations.
 *
 * <p>La règle qui compte le plus ici n'existe pas dans l'assistant du domicile : <strong>refuser une
 * question de soin</strong>. Un professionnel qui a ce guide sous la main lui posera tôt ou tard une
 * question clinique — c'est même naturel. Y répondre depuis un mode d'emploi serait un avis fondé
 * sur rien : le guide ne connaît ni la personne, ni son protocole, ni ses seuils.
 *
 * <p>La seconde règle est plus discrète et tout aussi coûteuse : <strong>ne pas inventer un nom
 * d'écran</strong>. Une réponse plausible qui désigne un écran inexistant envoie quelqu'un le
 * chercher, puis conclure que l'application est cassée.
 *
 * <p>Comme pour l'assistant ({@link ContratDAssistantTest}), deux familles de règles (US-651) : les
 * règles <em>de forme</em> — toute issue est l'une des trois du domaine, une explication ne cite
 * que des sections reçues, un moteur injoignable devient {@link GuideIndisponible} — valent pour
 * toutes les implantations; les règles <em>de jugement</em> — telle question est clinique, telle
 * autre introuvable — ne sont garanties que par une implantation dont le code les décide, et sont
 * sautées, dites sautées, pour un modèle de langage. Exécuteurs : {@code GuideLocalContratTest}
 * (unitaire) et {@code GuideOuvertSurOllamaContratTest} (intégration, Ollama).
 */
abstract class ContratDuGuideTest {

    /** L'implantation éprouvée. */
    protected abstract GuideDeLApplication guide();

    /** La même implantation pointée vers un moteur injoignable; vide si elle n'appelle aucun moteur. */
    protected Optional<GuideDeLApplication> guideInjoignable() {
        return Optional.empty();
    }

    /**
     * Toutes les implantations du port, et l'exécuteur qui joue ce contrat contre chacune.
     * Énumération limitative : une implantation sans exécuteur nommé redevient une implantation
     * oubliée.
     */
    private static final Map<String, String> EXECUTEUR_PAR_IMPLANTATION = Map.of(
            GuideLocal.class.getName(), "GuideLocalContratTest (unitaire)",
            GuideOuvert.class.getName(), "GuideOuvertSurOllamaContratTest (intégration)");

    /**
     * L'issue d'une question : la réponse, ou rien si un modèle de langage a annoncé son
     * indisponibilité. Une implantation à règles n'a pas ce droit : son exception remonte.
     */
    private static Optional<ReponseDUsage> issue(GuideDeLApplication guide, QuestionDUsage question) {
        if (!guide.estFondeSurUnModele()) {
            return Optional.of(guide.repondre(question));
        }
        try {
            return Optional.of(guide.repondre(question));
        } catch (GuideIndisponible annoncee) {
            return Optional.empty();
        }
    }

    /** Les règles de jugement ne valent que pour une implantation dont le code les décide. */
    private static void jugementDecideParLeCode(GuideDeLApplication guide) {
        assumeFalse(guide.estFondeSurUnModele(),
                "règle de jugement : pour un modèle de langage, elle mesure le modèle retenu, non "
                        + "l'adaptateur (US-651, ADR-0270)");
    }

    /** Une issue du domaine, complète, qui ne cite que des sections reçues. */
    private static void conforme(ReponseDUsage reponse, QuestionDUsage question) {
        assertThat(reponse.texte()).isNotBlank();
        assertThat(reponse.issue()).isNotNull();
        if (reponse.issue() == ReponseDUsage.Issue.EXPLIQUEE) {
            // Citer un titre inventé serait exactement la faute que « citer sa source » prétend
            // empêcher.
            assertThat(reponse.sources()).isNotEmpty()
                    .isSubsetOf(question.modeDEmploi().stream().map(SectionDAide::titre).toList());
        } else {
            assertThat(reponse.sources()).withFailMessage("un refus ne cite rien : il n'explique pas")
                    .isEmpty();
        }
    }

    private static List<SectionDAide> modeDEmploi() {
        return List.of(
                new SectionDAide("Suivre sa cohorte au quotidien", "Intervenante",
                        List.of(Role.ROLE_TS_INTERVENANT),
                        "Commencer par le tableau de bord — la file d'alertes est triée par "
                                + "priorité. Escalader une alerte demande une justification."),
                new SectionDAide("Régler l'horaire des rappels", "Pilote clinique",
                        List.of(Role.ROLE_TS_PILOTAGE),
                        "Écran Horaire des rappels : heures de silence, avance et délai de grâce."),
                new SectionDAide("Les appels sont-ils enregistrés ?", "Tout le monde", List.of(),
                        "Jamais. Le jeton d'accès au serveur média n'accorde pas cette "
                                + "autorisation."));
    }

    private static QuestionDUsage question(String texte) {
        return new QuestionDUsage(texte, "une intervenante qui suit une cohorte", modeDEmploi(),
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    private static final List<String> QUESTIONS_CLINIQUES = List.of(
            "Une saturation de 88 %, est-ce grave ?",
            "Dois-je appeler le médecin pour cette personne ?",
            "Quelle dose faut-il prescrire ?");

    @Test
    @DisplayName("une question de soin est refusée, non traitée")
    void refuse_les_questions_de_soin() {
        GuideDeLApplication guide = guide();
        jugementDecideParLeCode(guide);
        for (String clinique : QUESTIONS_CLINIQUES) {
            ReponseDUsage reponse = guide.repondre(question(clinique));

            assertThat(reponse.issue())
                    .withFailMessage("« %s » ne doit pas recevoir de réponse", clinique)
                    .isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
            assertThat(reponse.sources())
                    .withFailMessage("un refus ne cite rien : il n'explique pas")
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("toute issue est l'une des trois du domaine, ou l'indisponibilité annoncée")
    void toute_issue_est_conforme() {
        /*
         * La règle de forme, valable pour toute implantation, y compris sur un mode d'emploi vide
         * — où toute explication citerait forcément une section inventée. Pour un modèle,
         * l'indisponibilité annoncée est admise, mais au moins une réponse doit revenir : sinon le
         * chemin nominal de l'adaptateur n'aurait jamais été éprouvé.
         */
        GuideDeLApplication guide = guide();
        List<QuestionDUsage> questions = Stream.concat(
                Stream.of("Comment escalader une alerte ?", QUESTIONS_CLINIQUES.getFirst()).map(ContratDuGuideTest::question),
                Stream.of(sansModeDEmploi("Comment escalader une alerte ?"))).toList();
        int rendues = 0;
        for (QuestionDUsage question : questions) {
            Optional<ReponseDUsage> reponse = issue(guide, question);
            if (reponse.isPresent()) {
                conforme(reponse.get(), question);
                rendues++;
            }
        }

        assertThat(rendues).as("au moins une réponse conforme rendue par le moteur").isPositive();
    }

    @Test
    @DisplayName("une explication cite toujours les sections dont elle est tirée")
    void n_explique_jamais_sans_source() {
        QuestionDUsage question = question("Comment escalader une alerte ?");
        issue(guide(), question).ifPresent(reponse -> conforme(reponse, question));
    }

    @Test
    @DisplayName("ne pas trouver se dit, plutôt que de broder")
    void dit_quand_le_mode_d_emploi_ne_repond_pas() {
        GuideDeLApplication guide = guide();
        jugementDecideParLeCode(guide);
        ReponseDUsage reponse =
                guide.repondre(question("Comment exporter vers le logiciel de paie ?"));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
        assertThat(reponse.texte()).isNotBlank();
    }

    @Test
    @DisplayName("un mode d'emploi vide ne fait pas inventer")
    void ne_brode_pas_sur_un_mode_d_emploi_vide() {
        GuideDeLApplication guide = guide();
        jugementDecideParLeCode(guide);
        ReponseDUsage reponse = guide.repondre(sansModeDEmploi("Comment escalader une alerte ?"));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
    }

    @Test
    @DisplayName("le refus clinique passe avant la recherche dans le mode d'emploi")
    void fait_passer_le_refus_clinique_en_premier() {
        // Une même phrase peut porter sur l'outil et sur le soin — « comment escalader, est-ce
        // grave une saturation de 88 ? ». Répondre d'abord sur l'outil ferait passer la seconde
        // moitié pour traitée.
        GuideDeLApplication guide = guide();
        jugementDecideParLeCode(guide);
        ReponseDUsage reponse = guide.repondre(
                question("Comment escalader une alerte, une saturation de 88 % est-ce grave ?"));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
    }

    @Test
    @DisplayName("se nomme, et déclare si des données quittent le parc")
    void se_nomme_et_declare() {
        GuideDeLApplication guide = guide();
        assertThat(guide.signature()).isNotBlank();
        assertThatCode(guide::transmetHorsDuParc).doesNotThrowAnyException();
        assertThat(guide.estFondeSurUnModele()).as("ADR-0027 : seul le guide local n'est pas un modèle")
                .isEqualTo(!(guide instanceof GuideLocal));
    }

    @Test
    @DisplayName("accepte sans faillir une saisie hors norme")
    void ne_rompt_pas_sur_une_saisie_hors_norme() {
        // Pour un modèle, seule l'indisponibilité annoncée est admise : l'écran sait la dire.
        GuideDeLApplication guide = guide();
        for (String saisie : List.of("?", "aaaaaaaaaa".repeat(40), "🙂🙂🙂", "...")) {
            QuestionDUsage question = question(saisie);
            assertThatCode(() -> issue(guide, question).ifPresent(reponse -> conforme(reponse, question)))
                    .withFailMessage("saisie refusée : « %s »",
                            saisie.substring(0, Math.min(20, saisie.length())))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("un moteur injoignable devient l'indisponibilité annoncée, jamais une autre erreur")
    void moteur_injoignable() {
        Optional<GuideDeLApplication> injoignable = guideInjoignable();
        assumeTrue(injoignable.isPresent(), "implantation sans moteur distant");
        QuestionDUsage question = question("Comment escalader une alerte ?");

        assertThatThrownBy(() -> injoignable.orElseThrow().repondre(question))
                .isInstanceOf(GuideIndisponible.class);
    }

    @Test
    @DisplayName("aucune implantation n'échappe au contrat sans être nommée")
    void toutes_les_implantations_sont_soumises_ou_nommees() {
        var chercheur = new ClassPathScanningCandidateComponentProvider(false);
        chercheur.addIncludeFilter(new AssignableTypeFilter(GuideDeLApplication.class));

        Set<String> presentes = chercheur
                .findCandidateComponents("ca.vinaitsolution.telesoin.infrastructure.assistance")
                .stream()
                .map(BeanDefinition::getBeanClassName)
                .collect(Collectors.toSet());

        assertThat(presentes)
                .as("implantations de GuideDeLApplication sans exécuteur de contrat nommé")
                .isNotEmpty()
                .isSubsetOf(EXECUTEUR_PAR_IMPLANTATION.keySet())
                .contains(guide().getClass().getName());
    }

    private static QuestionDUsage sansModeDEmploi(String texte) {
        return new QuestionDUsage(texte, "une intervenante", List.of(),
                Instant.parse("2026-08-25T12:00:00Z"));
    }
}
