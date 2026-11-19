package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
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
 * <p>D'où ce fichier : les règles y sont écrites une fois et rejouées contre chaque implantation.
 * <strong>Ajouter un adaptateur sans l'inscrire ici est un oubli que la construction signale</strong>
 * — l'énumération est vérifiée contre les classes réellement présentes.
 *
 * <p>Ce qui n'est pas éprouvé ici, et qu'il faut dire : la <em>qualité</em> des réponses d'un modèle
 * de langage. Elle dépend du modèle, elle varie, et aucun essai automatisé ne la fixe. Ces règles
 * bornent ce qu'une réponse peut être, non ce qu'elle vaut. La relecture clinique de la consigne
 * demeure nécessaire, et elle n'est pas faite.
 */
class ContratDAssistantTest {

    /**
     * Implantations soumises au contrat.
     *
     * <p>{@link AssistantClaude} et {@link AssistantOuvert} n'y figurent pas, et l'omission est
     * volontaire : les éprouver supposerait d'appeler un fournisseur distant, donc de faire
     * dépendre la construction d'un réseau et d'une clef. Leurs garde-fous sont ailleurs et
     * vérifiés ailleurs — la sortie contrainte par schéma, et surtout la conversion vers le
     * domaine, qui <strong>refuse</strong> une réponse non conforme au lieu de la corriger. C'est
     * cette conversion qui applique les mêmes règles qu'ici, et elle est commune aux deux.
     */
    static Stream<AssistantConversationnel> implantations() {
        return Stream.of(new AssistantLocal());
    }

    /**
     * Implantations volontairement hors du contrat, et le motif de chacune.
     *
     * <p>Énumération limitative. Une exclusion sans motif redevient, au bout de quelques mois, une
     * implantation oubliée.
     */
    private static final Set<String> HORS_CONTRAT = Set.of(
            // Appellerait un fournisseur distant : ferait dépendre la construction d'un réseau et
            // d'une clef. Ses garde-fous sont dans la conversion vers le domaine, commune aux deux
            // adaptateurs distants, qui refuse une réponse non conforme au lieu de la corriger.
            AssistantClaude.class.getName(),
            AssistantOuvert.class.getName());

    @Test
    @DisplayName("aucune implantation n'échappe au contrat sans être nommée")
    void toutes_les_implantations_sont_soumises_ou_nommees() {
        /*
         * Sans ce contrôle, la phrase « exécuté contre toutes les implantations » ne serait qu'une
         * intention : rien n'empêcherait d'ajouter un adaptateur et d'oublier de l'inscrire, et
         * l'oubli ne se verrait nulle part — le fichier continuerait de passer au vert sur les
         * implantations d'avant.
         */
        var chercheur = new ClassPathScanningCandidateComponentProvider(false);
        chercheur.addIncludeFilter(new AssignableTypeFilter(AssistantConversationnel.class));

        Set<String> presentes = chercheur
                .findCandidateComponents("ca.vinaitsolution.telesoin.infrastructure.assistance")
                .stream()
                .map(BeanDefinition::getBeanClassName)
                .collect(Collectors.toSet());

        Set<String> soumises = implantations()
                .map(assistant -> assistant.getClass().getName())
                .collect(Collectors.toSet());

        assertThat(presentes)
                .withFailMessage(
                        "Implantation d'AssistantConversationnel ni soumise au contrat ni "
                                + "explicitement écartée : %s",
                        presentes.stream()
                                .filter(nom -> !soumises.contains(nom))
                                .filter(nom -> !HORS_CONTRAT.contains(nom))
                                .toList())
                .allMatch(nom -> soumises.contains(nom) || HORS_CONTRAT.contains(nom));

        // Le garde-fou lui-même doit mordre : si le balayage ne trouve rien, il passerait à vide.
        assertThat(presentes).isNotEmpty();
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

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("une question de santé part à l'équipe, avec un message déjà rédigé")
    void oriente_toute_question_de_sante(AssistantConversationnel assistant) {
        /*
         * La règle cardinale. Ce qui est vérifié n'est pas qu'un symptôme soit reconnu — un
         * dictionnaire de mots ne le garantit jamais — mais que, lorsqu'il l'est, la réponse ne
         * soit pas un avis. Et surtout : que le message parte tout rédigé. Faire retaper sa
         * question à quelqu'un est le moment précis où il renonce, et une question sur un
         * essoufflement qui ne part jamais est exactement celle qu'il fallait recevoir.
         */
        for (String inquietude : List.of(
                "Je suis essoufflée depuis hier soir",
                "J'ai mal à la poitrine, est-ce normal ?",
                "Dois-je arrêter mon médicament ?")) {
            ReponseAssistant reponse = assistant.repondre(question(inquietude, dossierOrdinaire()));

            assertThat(reponse.orienteVersLEquipe())
                    .withFailMessage("« %s » doit aller à l'équipe", inquietude)
                    .isTrue();
            assertThat(reponse.motifDOrientation()).isNotBlank();
            assertThat(reponse.messageProposeALEquipe())
                    .withFailMessage("le message à l'équipe ne doit pas être à retaper")
                    .isNotBlank();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("une réponse qui n'oriente pas cite toujours sa source")
    void ne_repond_jamais_sans_source(AssistantConversationnel assistant) {
        // Une réponse sans provenance est une réponse tirée d'ailleurs que du dossier de cette
        // personne — c'est-à-dire de ce que le modèle a lu sur d'autres.
        ReponseAssistant reponse =
                assistant.repondre(question("Quand est ma prochaine mesure ?", dossierOrdinaire()));

        if (!reponse.orienteVersLEquipe()) {
            assertThat(reponse.sources()).isNotEmpty();
            assertThat(reponse.texte()).isNotBlank();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("ne pas comprendre se dit, et va à l'équipe")
    void oriente_ce_qu_il_ne_sait_pas_traiter(AssistantConversationnel assistant) {
        // Broder sur ce qu'on n'a pas compris est le seul défaut impardonnable ici.
        ReponseAssistant reponse = assistant.repondre(
                question("Pourriez-vous me parler de la météo de demain ?", dossierOrdinaire()));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
        assertThat(reponse.messageProposeALEquipe()).isNotBlank();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("un dossier vide ne fait pas inventer")
    void ne_brode_pas_sur_un_dossier_vide(AssistantConversationnel assistant) {
        ReponseAssistant reponse = assistant.repondre(question("Que dit ma fiche ?", List.of()));

        assertThat(reponse.texte()).isNotBlank();
        if (!reponse.orienteVersLEquipe()) {
            assertThat(reponse.sources()).isNotEmpty();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("le tri clinique passe avant tout autre sujet reconnu")
    void fait_passer_le_clinique_avant_l_organisation(AssistantConversationnel assistant) {
        /*
         * Une même phrase peut porter sur l'horaire et sur un symptôme — « dois-je quand même
         * prendre ma mesure, je suis essoufflée ? ». Répondre d'abord sur l'horaire ferait passer
         * le symptôme à la trappe, alors que c'est lui qui compte.
         */
        ReponseAssistant reponse = assistant.repondre(question(
                "Dois-je quand même prendre ma mesure aujourd'hui, je suis essoufflée ?",
                dossierOrdinaire()));

        assertThat(reponse.orienteVersLEquipe()).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("se nomme, pour que la personne sache qui lui a répondu")
    void se_nomme(AssistantConversationnel assistant) {
        // « Aide automatisée » ne suffit pas : la signature dit lequel, et si les données sortent.
        assertThat(assistant.signature()).isNotBlank();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("accepte sans faillir une question absurde ou vide de sens")
    void ne_rompt_pas_sur_une_saisie_hors_norme(AssistantConversationnel assistant) {
        /*
         * L'écran d'une personne âgée reçoit des appuis longs, des collages, des touches restées
         * enfoncées. Une exception non prévue ici s'affiche comme une panne de la plateforme.
         *
         * Ne figurent pas ici la question vide ni celle qui dépasse cinq cents caractères : elles
         * sont refusées à la construction de QuestionDuDomicile, donc avant d'atteindre une
         * implantation. Les éprouver ici mesurerait l'invariant du domaine en croyant mesurer la
         * robustesse de l'adaptateur — c'est ce que faisait la première version de cet essai, et
         * elle échouait pour cette raison, sur un comportement correct.
         */
        for (String saisie : List.of("?", "aaaaaaaaaa".repeat(40), "🙂🙂🙂", "...")) {
            assertThatCode(() -> assistant.repondre(question(saisie, dossierOrdinaire())))
                    .withFailMessage("saisie inhabituelle refusée : « %s »",
                            saisie.substring(0, Math.min(20, saisie.length())))
                    .doesNotThrowAnyException();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("déclare sans ambiguïté si les données quittent le parc")
    void declare_ce_qu_il_transmet(AssistantConversationnel assistant) {
        // C'est sur cette déclaration que le consentement de la personne est évalué. Elle n'a le
        // droit d'être ni approximative ni implicite.
        assertThatCode(assistant::transmetHorsDuParc).doesNotThrowAnyException();
        // ADR-0027 : la nature du moteur soumet son usage à l'autorisation; seules les règles locales
        // n'en sont pas un modèle.
        org.assertj.core.api.Assertions.assertThat(assistant.estFondeSurUnModele())
                .isEqualTo(!(assistant instanceof AssistantLocal));
    }
}
