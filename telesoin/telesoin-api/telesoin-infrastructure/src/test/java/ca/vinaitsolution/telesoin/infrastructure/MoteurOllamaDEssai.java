package ca.vinaitsolution.telesoin.infrastructure;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Volume;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Un vrai modèle de langage, servi localement par Ollama dans un conteneur (US-651, lacune L1, ADR-0270).
 *
 * <p>Les suites de contrat des adaptateurs de modèle de langage ne se jouaient que contre les doublures locales : une
 * réponse préparée d'avance ne prouve pas qu'un adaptateur tient son port face à un modèle réel. Ollama sert un petit
 * modèle ouvert, sans clé ni réseau sortant une fois le modèle en cache, par le protocole ouvert
 * ({@code /v1/chat/completions}) et par une compatibilité avec l'API Messages ({@code /v1/messages}).
 *
 * <p><strong>Image et modèle épinglés</strong> : l'étiquette d'un modèle Ollama peut être republiée; l'empreinte du
 * manifeste est donc vérifiée après le tirage, et un écart fait échouer le démarrage plutôt que de laisser l'essai
 * changer de modèle sans le dire. Le modèle (≈ 400 Mo) est tiré une fois dans un volume nommé, réutilisé d'une
 * exécution à l'autre : seul le premier essai d'une machine paie le téléchargement.
 *
 * <p>Un seul conteneur par JVM, démarré au premier usage et arrêté par Testcontainers à la fin : les exécuteurs de
 * contrat le partagent, et le modèle n'est chargé en mémoire qu'une fois.
 */
public final class MoteurOllamaDEssai {

    /** Image épinglée : la compatibilité API Messages n'existe pas dans les images anciennes (0.6.x). */
    public static final String IMAGE = "ollama/ollama:0.40.22";

    /** Le plus petit modèle de la famille qui remplit un schéma JSON : l'essai éprouve l'adaptateur, pas le modèle. */
    public static final String MODELE = "qwen2.5:0.5b";

    /** Empreinte du manifeste de {@link #MODELE} relevée le 2026-12-15 ({@code GET /api/tags}). */
    static final String EMPREINTE_DU_MODELE = "a8b0c51577010a279d933d14c2a8ab4b268079d44c5c8830c0a93900f1827c67";

    /** Volume nommé où le modèle reste en cache entre deux exécutions. */
    private static final String VOLUME_DES_MODELES = "telesoin-essais-ollama";

    private static final int PORT = 11434;

    /**
     * Délai de lecture large : sur une machine chargée, un appel au modèle en processeur seul a pris jusqu'à une
     * minute. Le délai borne l'attente d'un moteur figé; il ne mesure rien.
     */
    private static final Duration DELAI_DE_LECTURE = Duration.ofMinutes(5);

    private static final ObjectMapper JSON = new ObjectMapper();

    private final GenericContainer<?> conteneur;

    private MoteurOllamaDEssai(GenericContainer<?> conteneur) {
        this.conteneur = conteneur;
    }

    /** Le moteur partagé par les essais de cette JVM, démarré et modèle vérifié au premier appel. */
    public static MoteurOllamaDEssai partage() {
        return Instance.MOTEUR;
    }

    /** Porteur paresseux : le conteneur ne démarre que si un essai d'intégration le demande. */
    private static final class Instance {
        private static final MoteurOllamaDEssai MOTEUR = demarrer();
    }

    @SuppressWarnings("resource")
    private static MoteurOllamaDEssai demarrer() {
        GenericContainer<?> conteneur = new GenericContainer<>(DockerImageName.parse(IMAGE))
                .withExposedPorts(PORT)
                .withCreateContainerCmdModifier(commande -> commande.getHostConfig()
                        .withBinds(new Bind(VOLUME_DES_MODELES, new Volume("/root/.ollama"))))
                .waitingFor(Wait.forHttp("/api/version").forPort(PORT));
        conteneur.start();
        MoteurOllamaDEssai moteur = new MoteurOllamaDEssai(conteneur);
        moteur.tirerLeModele();
        moteur.verifierLEmpreinte();
        return moteur;
    }

    private void tirerLeModele() {
        try {
            Container.ExecResult tirage = conteneur.execInContainer("ollama", "pull", MODELE);
            if (tirage.getExitCode() != 0) {
                throw new IllegalStateException("Tirage du modèle " + MODELE + " impossible : " + tirage.getStderr());
            }
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrompu);
        }
    }

    private void verifierLEmpreinte() {
        JsonNode modeles = lire("/api/tags").path("models");
        String empreinte = null;
        for (JsonNode modele : modeles) {
            if (MODELE.equals(modele.path("name").asText())) {
                empreinte = modele.path("digest").asText();
            }
        }
        if (!EMPREINTE_DU_MODELE.equals(empreinte)) {
            throw new IllegalStateException("Le modèle " + MODELE + " n'a plus l'empreinte épinglée ("
                    + EMPREINTE_DU_MODELE + ", lue : " + empreinte + ") : revoir l'épinglage (ADR-0270).");
        }
    }

    private JsonNode lire(String chemin) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(URI.create(adresse() + chemin)).GET()
                    .build(), HttpResponse.BodyHandlers.ofString());
            return JSON.readTree(reponse.body());
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrompu);
        }
    }

    /** Version du moteur, telle qu'il la déclare. */
    public String version() {
        return lire("/api/version").path("version").asText();
    }

    /** Racine du moteur, sans chemin. */
    public String adresse() {
        return "http://" + conteneur.getHost() + ":" + conteneur.getMappedPort(PORT);
    }

    /** Client du protocole ouvert, pointé sur le point d'entrée de conversation, comme la configuration le fait. */
    public RestClient clientDuProtocoleOuvert() {
        return clientDuProtocoleOuvert(adresse());
    }

    /** Client du protocole ouvert pointé vers une racine quelconque : un port fermé simule le moteur injoignable. */
    public static RestClient clientDuProtocoleOuvert(String racine) {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(5));
        fabrique.setReadTimeout(DELAI_DE_LECTURE);
        return RestClient.builder().requestFactory(fabrique).baseUrl(racine + "/v1/chat/completions").build();
    }

    /** Client de la trousse Anthropic pointé sur la compatibilité API Messages du moteur; aucune clé réelle. */
    public AnthropicClient clientDeLApiMessages() {
        return AnthropicOkHttpClient.builder()
                .apiKey("ollama-sans-cle")
                .baseUrl(adresse())
                .timeout(DELAI_DE_LECTURE)
                .maxRetries(0)
                .build();
    }

    /** Une racine où rien n'écoute : le port 1 est réservé et fermé sur les machines d'essai. */
    public static String adresseInjoignable() {
        return "http://127.0.0.1:1";
    }
}
