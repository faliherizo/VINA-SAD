package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile.ElementDuDossier;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import ca.vinaitsolution.telesoin.infrastructure.ServeurAnthropicLocal;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Adaptateur Anthropic de l'assistant, éprouvé contre un serveur HTTP <strong>local</strong>.
 *
 * <p>Ce qui est éprouvé est ce que fait l'adaptateur, non la qualité du modèle : ce qu'il envoie
 * (consigne en cache, sortie contrainte), ce qu'il rend, et le fait que toute défaillance distante
 * devient {@link AssistanceIndisponible} — jamais une réponse inventée.
 */
@DisplayName("Assistant distant — appels HTTP contre un serveur local")
class AssistantClaudeServeurLocalTest {

    private final ServeurAnthropicLocal serveur = new ServeurAnthropicLocal();

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private static QuestionDuDomicile question() {
        return new QuestionDuDomicile("Quand est ma prochaine mesure ?", "MPOC-1",
                "la personne suivie elle-même",
                List.of(new ElementDuDossier("vos mesures attendues",
                        "Saturation, attendue le 2026-08-26")),
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    @Test
    @DisplayName("rend la réponse sourcée et envoie la consigne en cache avec une sortie contrainte")
    void reponseSourcee() throws IOException {
        serveur.repondreAvec("""
                {"texte":"Votre saturation est attendue demain.",
                 "sources":["vos mesures attendues"],"orienteVersLEquipe":false,
                 "motifDOrientation":null,"messageProposeALEquipe":null}
                """);

        ReponseAssistant reponse =
                new AssistantClaude(serveur.client(), "modele-d-essai").repondre(question());

        assertThat(reponse.texte()).isEqualTo("Votre saturation est attendue demain.");
        assertThat(reponse.sources()).containsExactly("vos mesures attendues");
        assertThat(reponse.orienteVersLEquipe()).isFalse();
        JsonNode envoye = JsonMapper.builderWithJackson2Defaults().build().readTree(serveur.derniereRequete());
        assertThat(envoye.path("model").asString()).isEqualTo("modele-d-essai");
        assertThat(envoye.path("system").path(0).path("text").asString())
                .isEqualTo(ConsigneDAssistance.TEXTE);
        assertThat(envoye.path("system").path(0).path("cache_control").path("type").asString())
                .isEqualTo("ephemeral");
        assertThat(envoye.path("output_config").path("format").isMissingNode())
                .as("la sortie est contrainte par schéma, jamais du texte libre").isFalse();
    }

    @Test
    @DisplayName("une erreur du service devient « assistance indisponible », nommée")
    void erreurDuService() {
        serveur.echouerAvec(529, "overloaded_error");
        AssistantClaude assistant = new AssistantClaude(serveur.client(), null);
        QuestionDuDomicile question = question();

        assertThatThrownBy(() -> assistant.repondre(question))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("n'a pas répondu");
    }

    @Test
    @DisplayName("une réponse sans texte devient « assistance indisponible », jamais une réponse vide")
    void reponseSansTexte() {
        serveur.repondreAvec(null);
        AssistantClaude assistant = new AssistantClaude(serveur.client(), "m");
        QuestionDuDomicile question = question();

        assertThatThrownBy(() -> assistant.repondre(question))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("aucune réponse exploitable");
    }

    @Test
    @DisplayName("du texte libre à la place de la structure devient « assistance indisponible »")
    void texteLibreAuLieuDeLaStructure() {
        // C'est ce que rend un moteur compatible qui ne sert pas la sortie structurée (Ollama,
        // US-651) : la lecture paresseuse de la trousse échouait hors de toute garde.
        serveur.repondreAvec("Désolé, je ne peux pas répondre à cette question.");
        AssistantClaude assistant = new AssistantClaude(serveur.client(), "m");
        QuestionDuDomicile question = question();

        assertThatThrownBy(() -> assistant.repondre(question))
                .isInstanceOf(AssistanceIndisponible.class)
                .hasMessageContaining("illisible")
                // Le texte du modèle peut porter des renseignements de santé : il ne sort pas en erreur.
                .hasNoCause().hasMessageNotContaining("Désolé");
    }

    @Test
    @DisplayName("un fournisseur injoignable devient « assistance indisponible »")
    void injoignable() {
        AssistantClaude assistant = new AssistantClaude(serveur.client(), "m");
        QuestionDuDomicile question = question();
        serveur.close();

        assertThatThrownBy(() -> assistant.repondre(question))
                .isInstanceOf(AssistanceIndisponible.class);
    }

    @Test
    @DisplayName("se nomme avec son modèle et se déclare hors du parc")
    void signature() {
        AssistantClaude parDefaut = new AssistantClaude(serveur.client(), " ");

        assertThat(parDefaut.signature()).contains(AssistantClaude.MODELE).contains("Anthropic");
        assertThat(new AssistantClaude(serveur.client(), "autre").signature()).contains("autre");
        assertThat(parDefaut.transmetHorsDuParc()).isTrue();
    }
}
