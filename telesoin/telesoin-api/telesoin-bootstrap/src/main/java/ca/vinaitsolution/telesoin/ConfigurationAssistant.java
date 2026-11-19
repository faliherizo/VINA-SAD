package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.infrastructure.assistance.AssistantClaude;
import ca.vinaitsolution.telesoin.infrastructure.assistance.AssistantLocal;
import ca.vinaitsolution.telesoin.infrastructure.assistance.AssistantOuvert;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Choix de l'assistant conversationnel — même règle que pour l'aide à l'interprétation.
 *
 * <p>L'assistant <strong>local est le défaut</strong> : il ne transmet aucun renseignement de santé
 * hors du parc informatique. Passer à l'assistant distant est une décision d'établissement, prise
 * explicitement, jamais atteinte par inadvertance — et elle ne suffit d'ailleurs pas : chaque
 * personne doit en outre y consentir, et son refus s'oppose à la configuration.
 *
 * <p>Configuré séparément du rédacteur clinique, délibérément. Les deux traitements n'ont ni le même
 * lecteur ni le même risque : l'un écrit pour une personne soignante qui relira, l'autre répond
 * directement à une personne seule chez elle. Un établissement peut vouloir un modèle distant pour
 * le premier et rien d'autre que le local pour le second ; les lier par une seule clef de
 * configuration lui retirerait ce choix.
 *
 * <p>Si la configuration désigne l'assistant distant sans clef d'accès, le démarrage échoue. Le
 * repli silencieux sur l'assistant local serait pire : l'écran afficherait des réponses signées
 * « assistant local » là où l'établissement croit avoir activé un modèle.
 */
@Configuration
public class ConfigurationAssistant {

    /**
     * Délai court, à l'inverse de l'aide à l'interprétation.
     *
     * <p>Une personne attend devant une bulle vide. Au-delà d'une trentaine de secondes, elle
     * conclut à une panne et referme — mieux vaut lui dire que l'assistant ne répond pas et lui
     * proposer d'écrire à son équipe.
     */
    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(30);

    /** Clé du système au registre des usages (libellés « ia.systeme.assistant.* »). */
    private static final String SYSTEME = "assistant";

    @Bean
    public AssistantConversationnel assistantConversationnel(
            @Value("${telesoin.assistant.moteur:local}") String moteur,
            @Value("${telesoin.assistant.modele:claude-haiku-4-5}") String modele,
            @Value("${telesoin.assistant.cle-api:}") String cleApi,
            @Value("${telesoin.assistant.url-base:}") String urlBase,
            @Value("${telesoin.assistant.fournisseur:}") String fournisseur,
            @Value("${telesoin.assistant.hors-du-parc:true}") boolean horsDuParc,
            ObjectMapper lecteur) {

        return switch (moteur == null ? "local" : moteur.strip().toLowerCase(Locale.ROOT)) {
            case "anthropic" -> anthropic(modele, cleApi);
            case "ouvert" -> ouvert(modele, cleApi, urlBase, fournisseur, horsDuParc, lecteur);
            default -> new AssistantLocal();
        };
    }

    /**
     * Les assistants offerts aux établissements (ADR-0027) : l'assistant local, toujours, en premier — il
     * sert tant qu'un établissement n'en a pas retenu d'autre —, puis l'assistant configuré s'il est
     * distant. Configurer un moteur distant l'<em>offre</em>; seul l'établissement le <em>retient</em>.
     *
     * <p>Le moteur distant déclare son fournisseur et son lieu de traitement; un lieu hors du Canada fait
     * échouer le démarrage (Devis 20.3).
     */
    @Bean
    public MoteursDIa<AssistantConversationnel> moteursDeLAssistant(
            AssistantConversationnel assistantConversationnel,
            @Value("${telesoin.assistant.moteur:local}") String moteur,
            @Value("${telesoin.assistant.fournisseur:}") String fournisseur,
            @Value("${telesoin.assistant.hebergement.pays:}") String pays,
            @Value("${telesoin.assistant.hebergement.region:}") String region,
            DepotChoixDesMoteursIa choix, DepotAutorisationsIa autorisations,
            CalendrierDesEtablissements calendrier) {
        List<MoteursDIa.Offert<AssistantConversationnel>> offerts = new ArrayList<>();
        offerts.add(new MoteursDIa.Offert<>(new AssistantLocal(), assistant -> DeclarationDesMoteursIa.integre(
                SYSTEME, assistant.signature(), assistant.estFondeSurUnModele(), assistant.transmetHorsDuParc())));
        if (!(assistantConversationnel instanceof AssistantLocal)) {
            String prefixe = "telesoin.assistant";
            LieuDeTraitement lieu = DeclarationDesMoteursIa.lieuDeclare(prefixe, moteur, pays, region);
            String quiFournit = assistantConversationnel instanceof AssistantClaude
                    ? "Anthropic" : DeclarationDesMoteursIa.fournisseurExige(prefixe, fournisseur);
            String cle = DeclarationDesMoteursIa.cleDistante(SYSTEME, moteur);
            offerts.add(new MoteursDIa.Offert<>(assistantConversationnel, assistant -> new MoteurDIa(cle,
                    assistant.signature(), quiFournit, lieu, assistant.estFondeSurUnModele(),
                    assistant.transmetHorsDuParc())));
        }
        return new MoteursDIa<>(SYSTEME, offerts, choix, autorisations, calendrier);
    }

    private AssistantConversationnel anthropic(String modele, String cleApi) {
        exigerLaClef(cleApi, "anthropic", "ANTHROPIC_API_KEY");
        AnthropicClient client = AnthropicOkHttpClient.builder()
                .apiKey(cleApi)
                .timeout(DELAI_MAXIMAL)
                .build();
        return new AssistantClaude(client, modele);
    }

    /**
     * Assistant parlant le protocole ouvert — OpenAI, Azure OpenAI, Mistral, modèle auto-hébergé.
     *
     * <p>L'adresse de base est <strong>obligatoire et sans valeur par défaut</strong>. Faire pointer
     * par défaut vers un fournisseur commercial ferait sortir des renseignements de santé du Québec
     * sur une simple faute de configuration ; exiger l'adresse oblige à écrire noir sur blanc à qui
     * l'on parle.
     *
     * <p>{@code hors-du-parc} vaut vrai par défaut pour la même raison : c'est le réglage sous
     * lequel le refus d'une personne s'oppose à l'assistant. Un établissement qui héberge le modèle
     * sur ses propres serveurs le met à faux <em>en connaissance de cause</em>, et cette déclaration
     * l'engage.
     */
    private AssistantConversationnel ouvert(String modele, String cleApi, String urlBase,
                                            String fournisseur, boolean horsDuParc,
                                            ObjectMapper lecteur) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.assistant.moteur=ouvert exige telesoin.assistant.url-base — "
                            + "l'adresse complète du point d'entrée de conversation, par exemple "
                            + "https://api.openai.com/v1/chat/completions. Aucune valeur par "
                            + "défaut : elle désigne qui recevra des renseignements de santé.");
        }
        if (modele == null || modele.isBlank() || modele.startsWith("claude-")) {
            throw new IllegalStateException(
                    "telesoin.assistant.moteur=ouvert exige telesoin.assistant.modele — le nom du "
                            + "modèle tel que le fournisseur le désigne. La valeur par défaut vise "
                            + "l'autre moteur et ne conviendrait pas.");
        }
        // Une clef vide reste admise : un modèle hébergé par l'établissement n'en demande pas.
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) DELAI_MAXIMAL.toMillis());
        fabrique.setReadTimeout((int) DELAI_MAXIMAL.toMillis());

        RestClient.Builder constructeur = RestClient.builder()
                .requestFactory(fabrique)
                .baseUrl(urlBase);
        if (cleApi != null && !cleApi.isBlank()) {
            constructeur = constructeur.defaultHeader("Authorization", "Bearer " + cleApi);
        }
        return new AssistantOuvert(constructeur.build(), lecteur, modele,
                fournisseur == null || fournisseur.isBlank() ? "fournisseur déclaré" : fournisseur,
                horsDuParc);
    }

    private static void exigerLaClef(String cleApi, String moteur, String variable) {
        if (cleApi == null || cleApi.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.assistant.moteur=%s exige une clef d'accès (variable %s). Aucun repli "
                            .formatted(moteur, variable)
                            + "silencieux : une réponse signée par un assistant que l'établissement "
                            + "n'a pas choisi serait invérifiable.");
        }
    }
}
