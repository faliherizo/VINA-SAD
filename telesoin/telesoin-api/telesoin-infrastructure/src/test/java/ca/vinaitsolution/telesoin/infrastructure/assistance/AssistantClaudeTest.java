package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import ca.vinaitsolution.telesoin.infrastructure.assistance.ConsigneDAssistance.ReponseJson;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Assistant distant — ce qui part, et ce qui revient.
 *
 * <p>L'appel au modèle n'est pas éprouvé ici : il suppose un service tiers, et un essai qui
 * l'appellerait vraiment mesurerait la disponibilité d'Anthropic plutôt que la justesse de cet
 * adaptateur. Ce qui est éprouvé est ce dont l'adaptateur répond seul : <strong>ce qu'il expose</strong>
 * au modèle, et <strong>ce qu'il accepte</strong> en retour.
 */
@DisplayName("Assistant distant")
class AssistantClaudeTest {

    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private static QuestionDuDomicile question(ElementDuDossier... dossier) {
        return new QuestionDuDomicile("Quand est ma prochaine mesure ?", "MPOC-STD",
                "la personne suivie elle-même", List.of(dossier), MAINTENANT);
    }

    @Test
    @DisplayName("il déclare faire sortir des données, et signe ce qu'il rend")
    void declarations() {
        /*
         * La déclaration est ce contre quoi le consentement de l'usager est évalué. La déduire de
         * la configuration plutôt que de la demander à l'assistant permettrait d'ajouter un jour un
         * assistant distant qui contournerait en silence un refus déjà exprimé.
         */
        AssistantClaude assistant = new AssistantClaude(null, null);

        assertThat(assistant.transmetHorsDuParc()).isTrue();
        assertThat(assistant.signature())
                .contains(AssistantClaude.MODELE)
                .contains("Aide automatisée");
    }

    @Test
    @DisplayName("un modèle imposé par la configuration l'emporte sur le défaut")
    void modeleConfigure() {
        assertThat(new AssistantClaude(null, "claude-sonnet-5").signature())
                .contains("claude-sonnet-5");
        assertThat(new AssistantClaude(null, "  ").signature())
                .as("une valeur vide retombe sur le défaut plutôt que de signer « modèle   »")
                .contains(AssistantClaude.MODELE);
    }

    @Test
    @DisplayName("ce qui est exposé porte le dossier et la question, jamais une identité")
    void expositionSansIdentite() {
        String expose = ConsigneDAssistance.exposer(question(
                new ElementDuDossier("vos mesures attendues", "Saturation, attendue à 8 h")));

        assertThat(expose)
                .contains("Quand est ma prochaine mesure ?")
                .contains("vos mesures attendues")
                .contains("Saturation, attendue à 8 h")
                .contains("MPOC-STD")
                .contains("la personne suivie elle-même");
    }

    @Test
    @DisplayName("un dossier vide le dit, plutôt que de laisser une section muette")
    void dossierVideAnnonce() {
        // Une section vide se lit comme une donnée manquante par erreur ; le dire empêche le modèle
        // de combler ce qu'il croit être un oubli.
        assertThat(ConsigneDAssistance.exposer(question()))
                .contains("aucun extrait de dossier disponible");
    }

    @Test
    @DisplayName("une réponse sourcée est acceptée telle quelle")
    void reponseSourcee() {
        ReponseAssistant reponse = ConsigneDAssistance.versDomaine(
                new ReponseJson("Votre mesure est à 8 h.", List.of("vos mesures attendues"),
                        false, null, null),
                question());

        assertThat(reponse.orienteVersLEquipe()).isFalse();
        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
    }

    @Test
    @DisplayName("une réponse sans source est refusée, non corrigée")
    void reponseSansSourceRefusee() {
        /*
         * Corriger reviendrait à afficher sous la signature du modèle un texte que le modèle n'a
         * pas produit. Le refus devient une indisponibilité : l'écran dit que le service manque et
         * propose d'écrire à l'équipe.
         */
        assertThatThrownBy(() -> ConsigneDAssistance.versDomaine(
                new ReponseJson("Votre tension est normale.", List.of(), false, null, null),
                question()))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("ne respecte pas les règles de la plateforme");
    }

    @Test
    @DisplayName("une orientation sans message retombe sur la question posée")
    void messageRetombeSurLaQuestion() {
        /*
         * La personne a déjà écrit ce qu'elle voulait dire. Le lui faire retaper est le moment où
         * elle renonce — et une question sur un essoufflement qui ne part jamais est exactement
         * celle qu'il fallait recevoir.
         */
        ReponseAssistant reponse = ConsigneDAssistance.versDomaine(
                new ReponseJson("Votre équipe répondra.", List.of(), true, "porte sur un symptôme",
                        "  "),
                question());

        assertThat(reponse.messageProposeALEquipe()).isEqualTo("Quand est ma prochaine mesure ?");
    }

    @Test
    @DisplayName("une orientation avec message conserve le message rédigé")
    void messageConserve() {
        ReponseAssistant reponse = ConsigneDAssistance.versDomaine(
                new ReponseJson("Votre équipe répondra.", null, true, "porte sur un symptôme",
                        "Je suis essoufflée depuis hier."),
                question());

        assertThat(reponse.messageProposeALEquipe()).isEqualTo("Je suis essoufflée depuis hier.");
        assertThat(reponse.motifDOrientation()).isEqualTo("porte sur un symptôme");
    }

    @Test
    @DisplayName("une orientation sans motif est refusée : la personne croirait qu'on l'éconduit")
    void orientationSansMotifRefusee() {
        assertThatThrownBy(() -> ConsigneDAssistance.versDomaine(
                new ReponseJson("Adressez-vous à votre équipe.", List.of(), true, null, "message"),
                question()))
                .isInstanceOf(AssistanceIndisponible.class);
    }
}
