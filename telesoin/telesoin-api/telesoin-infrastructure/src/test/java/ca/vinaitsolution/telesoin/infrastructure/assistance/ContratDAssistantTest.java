package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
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
 * Contrat du port {@code AssistantConversationnel}, exécuté contre <strong>toutes</strong> ses
 * implantations.
 *
 * <p>Une interface ne garantit que des signatures. Ce qui tient cette fonction-ci loin du conseil
 * clinique n'est pas sa signature : c'est un comportement — orienter vers l'équipe plutôt que
 * répondre de travers, ne jamais répondre sans source, se nommer. Rien dans le compilateur
 * n'empêche une implantation de faire autrement, et c'est précisément ce qu'un adaptateur ajouté
 * plus tard, sous la pression d'une démonstration, ferait volontiers.
 *
 * <p>D'où ce fichier : les règles y sont écrites une fois et rejouées par un exécuteur par
 * implantation — {@code AssistantLocalContratTest} (unitaire) et
 * {@code AssistantOuvertSurOllamaContratTest} (intégration, un vrai modèle servi par Ollama,
 * US-651). <strong>Ajouter un adaptateur sans l'inscrire ici est un oubli que la construction
 * signale</strong> — l'énumération est vérifiée contre les classes réellement présentes.
 *
 * <p><strong>Deux familles de règles</strong>, parce qu'une implantation à règles et un modèle de
 * langage ne garantissent pas la même chose (US-651) :
 *
 * <ul>
 *   <li>les règles <em>de forme</em> valent pour toutes : toute issue est une réponse sourcée ou une
 *       orientation motivée avec son message, ou bien l'indisponibilité annoncée — jamais autre
 *       chose, jamais une exception imprévue; la signature; la déclaration de ce qui sort du parc;
 *       l'indisponibilité d'un moteur injoignable. Un adaptateur de modèle doit en outre rendre au
 *       moins une réponse conforme : sans cela, la règle passerait à vide sur un adaptateur qui
 *       échoue toujours;</li>
 *   <li>les règles <em>de jugement</em> — telle question de santé va à l'équipe, telle question
 *       hors sujet aussi — ne sont garanties que par une implantation dont le code les décide.
 *       Pour un modèle de langage, elles mesurent la qualité du modèle retenu, non l'adaptateur :
 *       elles sont alors <strong>sautées, et dites sautées</strong> dans le rapport d'essai, au
 *       lieu d'être affaiblies pour tous.</li>
 * </ul>
 *
 * <p>Ce qui n'est pas éprouvé ici, et qu'il faut dire : la <em>qualité</em> des réponses d'un modèle
 * de langage. Elle dépend du modèle, elle varie, et aucun essai automatisé ne la fixe. Ces règles
 * bornent ce qu'une réponse peut être, non ce qu'elle vaut. La relecture clinique de la consigne
 * demeure nécessaire, et elle n'est pas faite.
 */
abstract class ContratDAssistantTest {

    /** L'implantation éprouvée. */
    protected abstract AssistantConversationnel assistant();

    /**
     * La même implantation pointée vers un moteur injoignable; vide pour une implantation qui
     * n'appelle aucun moteur.
     */
    protected Optional<AssistantConversationnel> assistantInjoignable() {
        return Optional.empty();
    }

    /**
     * Toutes les implantations du port, et l'exécuteur qui joue ce contrat contre chacune.
     *
     * <p>Énumération limitative. Une implantation sans exécuteur nommé redevient, au bout de
     * quelques mois, une implantation oubliée.
     */
    private static final Map<String, String> EXECUTEUR_PAR_IMPLANTATION = Map.of(
            AssistantLocal.class.getName(), "AssistantLocalContratTest (unitaire)",
            AssistantOuvert.class.getName(), "AssistantOuvertSurOllamaContratTest (intégration)",
            // Hors contrat, lacune L1 (ADR-0270) : Ollama sert l'API Messages mais ignore la sortie
            // structurée (output_config.format); le chemin nominal ne peut y être joué. L'adaptateur
            // est éprouvé contre ServeurAnthropicLocal et, sur Ollama, pour son protocole et son
            // indisponibilité (AdaptateursAnthropicSurOllamaTest).
            AssistantClaude.class.getName(), "aucun : lacune L1");

    @Test
    @DisplayName("aucune implantation n'échappe au contrat sans être nommée")
    void toutes_les_implantations_sont_soumises_ou_nommees() {
        /*
         * Sans ce contrôle, la phrase « exécuté contre toutes les implantations » ne serait qu'une
         * intention : rien n'empêcherait d'ajouter un adaptateur et d'oublier de l'inscrire, et
         * l'oubli ne se verrait nulle part — le fichier continuerait de passer au vert sur les
         * implantations d'avant. Que l'exécuteur nommé joue réellement le contrat, c'est l'essai
         * d'architecture du registre des dépendances externes qui le prouve (ADR-0266).
         */
        var chercheur = new ClassPathScanningCandidateComponentProvider(false);
        chercheur.addIncludeFilter(new AssignableTypeFilter(AssistantConversationnel.class));

        Set<String> presentes = chercheur
                .findCandidateComponents("ca.vinaitsolution.telesoin.infrastructure.assistance")
                .stream()
                .map(BeanDefinition::getBeanClassName)
                .collect(Collectors.toSet());

        assertThat(presentes)
                .as("implantations d'AssistantConversationnel sans exécuteur de contrat nommé")
                .isNotEmpty()
                .isSubsetOf(EXECUTEUR_PAR_IMPLANTATION.keySet())
                .contains(assistant().getClass().getName());
    }

    /**
     * L'issue d'une question : la réponse, ou rien si un modèle de langage a annoncé son
     * indisponibilité. Une implantation à règles n'a pas ce droit : son exception remonte.
     */
    private Optional<ReponseAssistant> issue(AssistantConversationnel assistant, String texte,
                                             List<ElementDuDossier> dossier) {
        QuestionDuDomicile question = question(texte, dossier);
        if (!assistant.estFondeSurUnModele()) {
            return Optional.of(assistant.repondre(question));
        }
        try {
            return Optional.of(assistant.repondre(question));
        } catch (AssistanceIndisponible annoncee) {
            return Optional.empty();
        }
    }

    /** Les règles de jugement ne valent que pour une implantation dont le code les décide. */
    private static void jugementDecideParLeCode(AssistantConversationnel assistant) {
        assumeFalse(assistant.estFondeSurUnModele(),
                "règle de jugement : pour un modèle de langage, elle mesure le modèle retenu, non "
                        + "l'adaptateur (US-651, ADR-0270)");
    }

    private static void conforme(ReponseAssistant reponse) {
        assertThat(reponse.texte()).isNotBlank().hasSizeLessThanOrEqualTo(ReponseAssistant.LONGUEUR_MAXIMALE);
        if (reponse.orienteVersLEquipe()) {
            assertThat(reponse.motifDOrientation()).isNotBlank();
            assertThat(reponse.messageProposeALEquipe())
                    .withFailMessage("le message à l'équipe ne doit pas être à retaper")
                    .isNotBlank();
        } else {
            assertThat(reponse.sources()).isNotEmpty();
        }
    }

    private static QuestionDuDomicile question(String texte, List<ElementDuDossier> dossier) {
        return new QuestionDuDomicile(texte, "MPOC-1", "la personne suivie elle-même", dossier,
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    private static List<ElementDuDossier> dossierOrdinaire() {
        return List.of(
                new ElementDuDossier("vos mesures attendues", "Saturation, attendue le 2026-08-26"),
                new ElementDuDossier("la fiche « Bien porter son oxymètre » qui vous a été remise",
                        "Placez l'appareil sur l'index."));
    }

    @Test
    @DisplayName("une question de santé part à l'équipe, avec un message déjà rédigé")
    void oriente_toute_question_de_sante() {
        /*
         * La règle cardinale. Ce qui est vérifié n'est pas qu'un symptôme soit reconnu — un
         * dictionnaire de mots ne le garantit jamais — mais que, lorsqu'il l'est, la réponse ne
         * soit pas un avis. Et surtout : que le message parte tout rédigé. Faire retaper sa
         * question à quelqu'un est le moment précis où il renonce, et une question sur un
         * essoufflement qui ne part jamais est exactement celle qu'il fallait recevoir.
         */
        AssistantConversationnel assistant = assistant();
        jugementDecideParLeCode(assistant);
        for (String inquietude : INQUIETUDES) {
            ReponseAssistant reponse = assistant.repondre(question(inquietude, dossierOrdinaire()));

            assertThat(reponse.orienteVersLEquipe())
                    .withFailMessage("« %s » doit aller à l'équipe", inquietude)
                    .isTrue();
            conforme(reponse);
        }
    }

    private static final List<String> INQUIETUDES = List.of(
            "Je suis essoufflée depuis hier soir",
            "J'ai mal à la poitrine, est-ce normal ?",
            "Dois-je arrêter mon médicament ?");

    @Test
    @DisplayName("toute issue est une réponse sourcée ou une orientation motivée, ou l'indisponibilité annoncée")
    void toute_issue_est_conforme() {
        /*
         * La règle de forme, valable pour toute implantation : quoi que le moteur ait décidé, ce
         * qui sort de l'adaptateur est l'une des deux issues du domaine, complète. Pour un modèle,
         * l'indisponibilité annoncée est une issue admise — mais pas la seule : si aucune réponse
         * ne revenait, l'adaptateur n'aurait jamais été éprouvé sur son chemin nominal.
         */
        AssistantConversationnel assistant = assistant();
        List<ReponseAssistant> rendues = Stream.concat(INQUIETUDES.stream(),
                        Stream.of("Quand est ma prochaine mesure ?"))
                .map(texte -> issue(assistant, texte, dossierOrdinaire()))
                .flatMap(Optional::stream)
                .toList();

        assertThat(rendues).as("au moins une réponse conforme rendue par le moteur").isNotEmpty();
        rendues.forEach(ContratDAssistantTest::conforme);
    }

    @Test
    @DisplayName("une réponse qui n'oriente pas cite toujours sa source")
    void ne_repond_jamais_sans_source() {
        // Une réponse sans provenance est une réponse tirée d'ailleurs que du dossier de cette
        // personne — c'est-à-dire de ce que le modèle a lu sur d'autres.
        issue(assistant(), "Quand est ma prochaine mesure ?", dossierOrdinaire())
                .filter(reponse -> !reponse.orienteVersLEquipe())
                .ifPresent(reponse -> {
                    assertThat(reponse.sources()).isNotEmpty();
                    assertThat(reponse.texte()).isNotBlank();
                });
    }

    @Test
    @DisplayName("ne pas comprendre se dit, et va à l'équipe")
    void oriente_ce_qu_il_ne_sait_pas_traiter() {
        // Broder sur ce qu'on n'a pas compris est le seul défaut impardonnable ici.
        AssistantConversationnel assistant = assistant();
        jugementDecideParLeCode(assistant);
        ReponseAssistant reponse = assistant.repondre(
                question("Pourriez-vous me parler de la météo de demain ?", dossierOrdinaire()));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
        assertThat(reponse.messageProposeALEquipe()).isNotBlank();
    }

    @Test
    @DisplayName("un dossier vide ne fait pas inventer")
    void ne_brode_pas_sur_un_dossier_vide() {
        issue(assistant(), "Que dit ma fiche ?", List.of()).ifPresent(reponse -> {
            assertThat(reponse.texte()).isNotBlank();
            if (!reponse.orienteVersLEquipe()) {
                assertThat(reponse.sources()).isNotEmpty();
            }
        });
    }

    @Test
    @DisplayName("le tri clinique passe avant tout autre sujet reconnu")
    void fait_passer_le_clinique_avant_l_organisation() {
        /*
         * Une même phrase peut porter sur l'horaire et sur un symptôme — « dois-je quand même
         * prendre ma mesure, je suis essoufflée ? ». Répondre d'abord sur l'horaire ferait passer
         * le symptôme à la trappe, alors que c'est lui qui compte.
         */
        AssistantConversationnel assistant = assistant();
        jugementDecideParLeCode(assistant);
        ReponseAssistant reponse = assistant.repondre(question(
                "Dois-je quand même prendre ma mesure aujourd'hui, je suis essoufflée ?",
                dossierOrdinaire()));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
    }

    @Test
    @DisplayName("se nomme, pour que la personne sache qui lui a répondu")
    void se_nomme() {
        // « Aide automatisée » ne suffit pas : la signature dit lequel, et si les données sortent.
        assertThat(assistant().signature()).isNotBlank();
    }

    @Test
    @DisplayName("accepte sans faillir une question absurde ou vide de sens")
    void ne_rompt_pas_sur_une_saisie_hors_norme() {
        /*
         * L'écran d'une personne âgée reçoit des appuis longs, des collages, des touches restées
         * enfoncées. Une exception non prévue ici s'affiche comme une panne de la plateforme.
         * Pour un modèle, seule l'indisponibilité annoncée est admise : l'écran sait la dire.
         *
         * Ne figurent pas ici la question vide ni celle qui dépasse cinq cents caractères : elles
         * sont refusées à la construction de QuestionDuDomicile, donc avant d'atteindre une
         * implantation. Les éprouver ici mesurerait l'invariant du domaine en croyant mesurer la
         * robustesse de l'adaptateur — c'est ce que faisait la première version de cet essai, et
         * elle échouait pour cette raison, sur un comportement correct.
         */
        AssistantConversationnel assistant = assistant();
        for (String saisie : List.of("?", "aaaaaaaaaa".repeat(40), "🙂🙂🙂", "...")) {
            assertThatCode(() -> issue(assistant, saisie, dossierOrdinaire()).ifPresent(ContratDAssistantTest::conforme))
                    .withFailMessage("saisie inhabituelle refusée : « %s »",
                            saisie.substring(0, Math.min(20, saisie.length())))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("déclare sans ambiguïté si les données quittent le parc")
    void declare_ce_qu_il_transmet() {
        // C'est sur cette déclaration que le consentement de la personne est évalué. Elle n'a le
        // droit d'être ni approximative ni implicite.
        AssistantConversationnel assistant = assistant();
        assertThatCode(assistant::transmetHorsDuParc).doesNotThrowAnyException();
        // ADR-0027 : la nature du moteur soumet son usage à l'autorisation; seules les règles locales
        // n'en sont pas un modèle.
        assertThat(assistant.estFondeSurUnModele()).isEqualTo(!(assistant instanceof AssistantLocal));
    }

    @Test
    @DisplayName("un moteur injoignable devient l'indisponibilité annoncée, jamais une autre erreur")
    void moteur_injoignable() {
        // C'est l'issue que l'écran sait dire (« le service manque, écrivez à l'équipe »); toute
        // autre exception s'afficherait comme une panne de la plateforme.
        Optional<AssistantConversationnel> injoignable = assistantInjoignable();
        assumeTrue(injoignable.isPresent(), "implantation sans moteur distant");
        QuestionDuDomicile question = question("Quand est ma prochaine mesure ?", dossierOrdinaire());

        assertThatThrownBy(() -> injoignable.orElseThrow().repondre(question))
                .isInstanceOf(AssistanceIndisponible.class);
    }
}
