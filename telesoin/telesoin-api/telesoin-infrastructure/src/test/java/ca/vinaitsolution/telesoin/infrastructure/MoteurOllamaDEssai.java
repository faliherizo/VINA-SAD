package ca.vinaitsolution.telesoin.infrastructure;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Volume;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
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
 * manifeste est donc vérifiée à chaque démarrage, et un écart fait échouer le démarrage plutôt que de laisser l'essai
 * changer de modèle sans le dire. Le modèle (≈ 1 Go) est tiré une fois dans un volume nommé, réutilisé d'une
 * exécution à l'autre : seul le premier essai d'une machine paie le téléchargement.
 *
 * <p>Un seul conteneur par JVM, démarré au premier usage et arrêté par Testcontainers à la fin : les exécuteurs de
 * contrat le partagent, et le modèle n'est chargé en mémoire qu'une fois.
 */
public final class MoteurOllamaDEssai {

    /** Marque JUnit des essais sur ce moteur : plusieurs gigaoctets et minutes, donc leur propre étape en CI. */
    public static final String MARQUE = "ollama";

    /** Image épinglée : la compatibilité API Messages n'existe pas dans les images anciennes (0.6.x). */
    public static final String IMAGE = "ollama/ollama:0.40.22";

    /**
     * Le plus petit modèle de la famille qui tient les contrats. La version 0.5b a été essayée et écartée : elle range
     * toute question du guide en « hors sujet clinique », y compris l'exportation vers la paie (ADR-0270).
     */
    private static final String MODELE_TIRE = "qwen2.5:1.5b";

    /**
     * Le modèle à demander : les poids de {@link #MODELE_TIRE}, dont seuls deux réglages du moteur changent.
     *
     * <p><em>Le nombre de fils</em> : le moteur ouvre sinon un fil par cœur de l'hôte, quelle que soit la limite du conteneur. Sur une machine
     * partagée ces fils s'attendent en boucle : une réponse de trente jetons dépassait cent secondes, contre deux à
     * cinq une fois bornée (mesuré le 2026-12-15). <em>La pénalité de répétition</em> : à température nulle, un petit modèle boucle sur une
     * saisie absurde jusqu'au plafond de jetons, soit plus de deux minutes. Ni l'un ni l'autre ne se règle par le
     * protocole ouvert, et aucun ne touche à la consigne ni au schéma que l'adaptateur envoie.
     */
    public static final String MODELE = "telesoin-essai:latest";

    private static final int FILS_DE_CALCUL = Math.min(4, Runtime.getRuntime().availableProcessors());

    /** Empreinte du manifeste de {@link #MODELE_TIRE} relevée le 2026-12-15 ({@code GET /api/tags}). */
    static final String EMPREINTE_DU_MODELE = "65ec06548149b04c096a120e4a6da9d4017ea809c91734ea5631e89f96ddc57b";

    /** Volume nommé où le modèle reste en cache entre deux exécutions. */
    private static final String VOLUME_DES_MODELES = "telesoin-essais-ollama";

    private static final int PORT = 11434;

    /**
     * Délai large : il borne l'attente d'un moteur figé sur une machine chargée; il ne mesure rien.
     */
    private static final Duration DELAI_DE_LECTURE = Duration.ofMinutes(5);

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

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
        moteur.preparerLeModele();
        return moteur;
    }

    /** Ne tire que si le modèle manque : une fois en cache, l'essai n'a plus besoin du réseau. */
    private void preparerLeModele() {
        if (empreinteDuModele().isEmpty()) {
            ollama("pull", MODELE_TIRE);
        }
        String empreinte = empreinteDuModele().orElse("aucune");
        if (!EMPREINTE_DU_MODELE.equals(empreinte)) {
            throw new IllegalStateException("Le modèle " + MODELE_TIRE + " n'a plus l'empreinte épinglée ("
                    + EMPREINTE_DU_MODELE + ", lue : " + empreinte + ") : revoir l'épinglage (ADR-0270).");
        }
        conteneur.copyFileToContainer(Transferable.of("FROM " + MODELE_TIRE + "\nPARAMETER num_thread "
                + FILS_DE_CALCUL + "\nPARAMETER repeat_penalty 1.1\n"), "/tmp/Modelfile");
        ollama("create", MODELE, "-f", "/tmp/Modelfile");
    }

    private void ollama(String... arguments) {
        String[] commande = Stream.concat(Stream.of("ollama"), Stream.of(arguments)).toArray(String[]::new);
        try {
            Container.ExecResult resultat = conteneur.execInContainer(commande);
            if (resultat.getExitCode() != 0) {
                throw new IllegalStateException(String.join(" ", commande) + " a échoué : " + resultat.getStderr());
            }
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrompu);
        }
    }

    private Optional<String> empreinteDuModele() {
        for (JsonNode modele : lire("/api/tags").path("models")) {
            if (MODELE_TIRE.equals(modele.path("name").asString())) {
                return Optional.of(modele.path("digest").asString());
            }
        }
        return Optional.empty();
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
