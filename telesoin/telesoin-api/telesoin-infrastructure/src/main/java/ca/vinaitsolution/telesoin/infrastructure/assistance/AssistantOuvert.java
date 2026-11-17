package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Assistant distant parlant le protocole ouvert des modèles de langage.
 *
 * <p>Un seul adaptateur pour plusieurs fournisseurs, parce qu'ils exposent tous la même interface :
 * OpenAI, Azure OpenAI en région canadienne, Mistral, ainsi que tout modèle <strong>hébergé par
 * l'établissement lui-même</strong> (vLLM, Ollama, llama.cpp) ou par un fournisseur souverain
 * québécois. Seule l'adresse de base change.
 *
 * <p>C'est le point qui compte pour un organisme public : le choix du fournisseur devient une ligne
 * de configuration, non une reprise de code. Un établissement qui ne veut confier ses
 * renseignements de santé à personne installe un modèle sur ses propres serveurs et pointe cette
 * adresse vers lui ; l'application ne fait pas la différence, et le consentement des personnes,
 * lui, la fait — voir {@link #transmetHorsDuParc()}.
 *
 * <p>Écrit sur {@link RestClient} plutôt que sur la trousse d'un fournisseur, délibérément :
 * dépendre de la trousse d'OpenAI pour parler à un modèle hébergé à Québec serait absurde, et
 * chaque trousse ajoutée est une dépendance de plus à auditer.
 *
 * <p>Les garde-fous ne sont pas ici : ils sont dans {@link ConsigneDAssistance} et dans le domaine,
 * identiques quel que soit le fournisseur. Changer de modèle change la qualité des réponses, jamais
 * leur périmètre.
 */
public class AssistantOuvert implements AssistantConversationnel {

    private static final int JETONS_MAXIMUM = 2000;

    /**
     * Schéma imposé à la sortie du modèle.
     *
     * <p>Écrit à la main parce que le protocole l'exige tel quel, et non engendré depuis
     * l'enregistrement Java. Un essai vérifie que les deux ne divergent pas : c'est le genre
     * d'écart qui ne se voit qu'en production, sur une propriété que le modèle cesse de remplir.
     *
     * <p>{@code additionalProperties: false} et la liste {@code required} ne sont pas décoratifs :
     * sans eux, la plupart des fournisseurs cessent de garantir la structure et rendent du texte
     * libre — c'est-à-dire exactement ce que cette fonction s'interdit.
     */
    static final String SCHEMA = """
            {
              "type": "object",
              "additionalProperties": false,
              "required": ["texte", "sources", "orienteVersLEquipe", "motifDOrientation",
                           "messageProposeALEquipe"],
              "properties": {
                "texte": {"type": "string"},
                "sources": {"type": "array", "items": {"type": "string"}},
                "orienteVersLEquipe": {"type": "boolean"},
                "motifDOrientation": {"type": ["string", "null"]},
                "messageProposeALEquipe": {"type": ["string", "null"]}
              }
            }
            """;

    private final RestClient client;
    private final ObjectMapper lecteur;
    private final String modele;
    private final String fournisseur;
    private final boolean horsDuParc;

    public AssistantOuvert(RestClient client, ObjectMapper lecteur, String modele,
                           String fournisseur, boolean horsDuParc) {
        this.client = client;
        this.lecteur = lecteur;
        this.modele = modele;
        this.fournisseur = fournisseur;
        this.horsDuParc = horsDuParc;
    }

    @Override
    public String signature() {
        return "Aide automatisée — modèle %s (%s), consigne VINA TÉLÉSOIN v1"
                .formatted(modele, fournisseur);
    }

    /**
     * Déclaré par l'établissement, non deviné depuis l'adresse.
     *
     * <p>On ne peut pas lire dans une adresse si la machine qui répond appartient au parc : un nom
     * privé, un relais interne ou une adresse de bouclage ne le disent pas de façon fiable. Se
     * tromper ici ne produirait pas une erreur visible — cela ferait répondre l'assistant à une
     * personne qui a refusé que ses données sortent de l'établissement, et personne ne s'en
     * apercevrait.
     *
     * <p>La valeur est donc déclarative, et sa valeur par défaut est {@code true} : dans le doute,
     * on suppose que les données sortent, et le refus de la personne l'emporte.
     */
    @Override
    public boolean transmetHorsDuParc() {
        return horsDuParc;
    }

    @Override
    public ReponseAssistant repondre(QuestionDuDomicile question) {
        Map<String, Object> demande = Map.of(
                "model", modele,
                "max_tokens", JETONS_MAXIMUM,
                // Une aide qui reformule un dossier n'a rien à gagner à varier : à température
                // nulle, deux personnes posant la même question obtiennent la même réponse, ce
                // qu'une équipe de soins peut vérifier.
                "temperature", 0,
                "messages", List.of(
                        Map.of("role", "system", "content", ConsigneDAssistance.TEXTE),
                        Map.of("role", "user", "content", ConsigneDAssistance.exposer(question))),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "reponse_assistant",
                                "strict", true,
                                "schema", lireLeSchema())));

        String corps;
        try {
            corps = client.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(demande)
                    .retrieve()
                    .body(String.class);
        } catch (RuntimeException erreur) {
            throw new AssistanceIndisponible(
                    "L'assistant distant n'a pas répondu : " + erreur.getClass().getSimpleName(),
                    erreur);
        }

        return ConsigneDAssistance.versDomaine(extraire(corps), question);
    }

    /**
     * Sort la structure de l'enveloppe du protocole.
     *
     * <p>Le contenu utile est une chaîne <em>contenant</em> du JSON, imbriquée dans l'enveloppe du
     * fournisseur. Chaque étape peut manquer — modèle en surcharge, filtre de contenu déclenché,
     * quota épuisé — et aucune ne doit produire une réponse approximative : l'absence devient
     * {@link AssistanceIndisponible}, et l'écran propose alors d'écrire à l'équipe.
     */
    private ConsigneDAssistance.ReponseJson extraire(String corps) {
        try {
            JsonNode contenu = lecteur.readTree(corps)
                    .path("choices").path(0).path("message").path("content");
            if (contenu.isMissingNode() || !contenu.isTextual() || contenu.asText().isBlank()) {
                throw new AssistanceIndisponible(
                        "L'assistant distant n'a produit aucune réponse exploitable.");
            }
            return lecteur.readValue(contenu.asText(), ConsigneDAssistance.ReponseJson.class);
        } catch (AssistanceIndisponible connue) {
            throw connue;
        } catch (Exception erreur) {
            throw new AssistanceIndisponible(
                    "La réponse de l'assistant distant est illisible.", erreur);
        }
    }

    private Object lireLeSchema() {
        try {
            return lecteur.readValue(SCHEMA, Map.class);
        } catch (Exception erreur) {
            // Le schéma est une constante du code : s'il ne se lit pas, c'est une faute de frappe
            // introduite à la compilation, pas une condition d'exécution à rattraper.
            throw new IllegalStateException("Schéma de l'assistant illisible.", erreur);
        }
    }
}
