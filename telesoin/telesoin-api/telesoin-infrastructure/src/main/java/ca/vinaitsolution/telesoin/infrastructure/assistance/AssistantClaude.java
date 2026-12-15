package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseAssistant;
import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.TextBlockParam;
import java.util.List;

/**
 * Assistant distant : un modèle de langage tenu par une consigne et par un schéma.
 *
 * <p>Adaptateur <strong>optionnel</strong> — l'assistant par défaut est {@link AssistantLocal}, qui
 * ne transmet rien hors du parc. Celui-ci suppose une décision d'établissement, et le consentement
 * de chaque personne : des renseignements de santé quittent l'infrastructure.
 *
 * <p>Ce qui rend cet adaptateur défendable en contexte clinique n'est pas la qualité du modèle mais
 * <strong>ce qu'il lui est impossible de rendre</strong> :
 *
 * <ul>
 *   <li>la sortie est <strong>contrainte par schéma</strong>. Le modèle remplit une structure ;
 *       il ne produit pas du texte libre que l'on découperait ensuite. La phrase de conseil glissée
 *       en fin de réponse n'a aucun endroit où se mettre ;</li>
 *   <li>le domaine <strong>refuse une réponse sans source</strong>. Un modèle qui répondrait de
 *       mémoire — c'est-à-dire avec ce qu'il a lu sur d'autres personnes — voit sa réponse rejetée
 *       à la construction, non corrigée ;</li>
 *   <li>toute anomalie — panne, quota, réponse non conforme — devient
 *       {@link AssistanceIndisponible}. L'écran dit alors que le service manque et propose d'écrire
 *       à l'équipe ; il n'invente rien pour combler.</li>
 * </ul>
 */
public class AssistantClaude implements AssistantConversationnel {

    /**
     * Un modèle rapide suffit, et c'est un choix, non une économie.
     *
     * <p>Contrairement à l'aide à l'interprétation, cet assistant ne raisonne pas sur des données
     * cliniques : il reformule ce qui est déjà dans le dossier, ou il passe la main. La latence,
     * elle, se voit — une personne qui attend huit secondes devant une bulle vide referme
     * l'application.
     */
    static final String MODELE = "claude-haiku-4-5";

    private static final long JETONS_MAXIMUM = 2000L;

    private final AnthropicClient client;
    private final String modele;

    public AssistantClaude(AnthropicClient client, String modele) {
        this.client = client;
        this.modele = modele == null || modele.isBlank() ? MODELE : modele;
    }

    @Override
    public String signature() {
        return "Aide automatisée — modèle " + modele + " (Anthropic), consigne VINA TÉLÉSOIN v1";
    }

    @Override
    public boolean transmetHorsDuParc() {
        return true;
    }

    @Override
    public boolean estFondeSurUnModele() {
        return true;
    }

    @Override
    public ReponseAssistant repondre(QuestionDuDomicile question) {
        StructuredMessageCreateParams<ConsigneDAssistance.ReponseJson> parametres = MessageCreateParams.builder()
                .model(modele)
                .maxTokens(JETONS_MAXIMUM)
                .systemOfTextBlockParams(List.of(TextBlockParam.builder()
                        .text(ConsigneDAssistance.TEXTE)
                        .cacheControl(CacheControlEphemeral.builder().build())
                        .build()))
                .outputConfig(ConsigneDAssistance.ReponseJson.class)
                .addUserMessage(ConsigneDAssistance.exposer(question))
                .build();

        StructuredMessage<ConsigneDAssistance.ReponseJson> reponse;
        try {
            reponse = client.messages().create(parametres);
        } catch (AnthropicServiceException erreur) {
            throw new AssistanceIndisponible(
                    "L'assistant distant n'a pas répondu : " + erreur.getClass().getSimpleName(),
                    erreur);
        } catch (RuntimeException erreur) {
            throw new AssistanceIndisponible("Appel à l'assistant distant impossible.", erreur);
        }

        return ConsigneDAssistance.versDomaine(extraire(reponse), question);
    }

    /**
     * Sort la structure du message rendu.
     *
     * <p>La trousse ne lit le JSON qu'à la demande, ici, et non pendant l'appel : un serveur qui
     * ignore la contrainte de schéma et rend du texte libre — c'est le cas d'un moteur compatible
     * qui ne sert pas la sortie structurée — fait échouer cette lecture. Sans cette garde, l'échec
     * sortait de l'adaptateur comme une erreur de la trousse, hors du contrat du port.
     *
     * <p>L'erreur de la trousse n'est <strong>pas</strong> jointe en cause : son message recopie la
     * réponse entière du modèle, donc possiblement des renseignements de santé, qui finiraient au
     * journal technique.
     */
    private static ConsigneDAssistance.ReponseJson extraire(
            StructuredMessage<ConsigneDAssistance.ReponseJson> reponse) {
        try {
            return reponse.content().stream()
                    .flatMap(bloc -> bloc.text().stream())
                    .findFirst()
                    .map(bloc -> bloc.text())
                    .orElseThrow(() -> new AssistanceIndisponible(
                            "L'assistant distant n'a produit aucune réponse exploitable."));
        } catch (AssistanceIndisponible connue) {
            throw connue;
        } catch (RuntimeException illisible) {
            throw new AssistanceIndisponible("La réponse de l'assistant distant est illisible : "
                    + illisible.getClass().getSimpleName());
        }
    }

}
