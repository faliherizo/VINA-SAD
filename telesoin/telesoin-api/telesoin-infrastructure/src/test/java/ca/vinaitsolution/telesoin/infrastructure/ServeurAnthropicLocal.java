package ca.vinaitsolution.telesoin.infrastructure;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Serveur HTTP local qui imite l'API Messages d'Anthropic, pour éprouver les adaptateurs sans
 * réseau ni clef réelle.
 *
 * <p>Il retient la dernière requête reçue et rend la réponse qu'on lui a préparée. Le client du
 * SDK est pointé vers lui; aucun appel ne quitte la machine.
 */
public final class ServeurAnthropicLocal implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final HttpServer serveur;
    private volatile String derniereRequete;
    private volatile int statut = 200;
    private volatile String corps = "{}";

    public ServeurAnthropicLocal() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
        serveur.createContext("/v1/messages", echange -> {
            derniereRequete = new String(echange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("content-type", "application/json");
            echange.sendResponseHeaders(statut, octets.length);
            echange.getResponseBody().write(octets);
            echange.close();
        });
        serveur.start();
    }

    /** Client du SDK pointé vers ce serveur, sans reprise : l'essai porte sur l'adaptateur. */
    public AnthropicClient client() {
        return AnthropicOkHttpClient.builder()
                .apiKey("cle-d-essai-locale")
                .baseUrl("http://127.0.0.1:" + serveur.getAddress().getPort())
                .maxRetries(0)
                .build();
    }

    /** Réponse Messages réussie dont l'unique bloc texte porte la sortie structurée. */
    public void repondreAvec(String sortieStructuree) {
        ObjectNode message = JSON.createObjectNode()
                .put("id", "msg_essai").put("type", "message").put("role", "assistant")
                .put("model", "modele-d-essai").put("stop_reason", "end_turn")
                .putNull("stop_sequence");
        var contenu = message.putArray("content");
        if (sortieStructuree != null) {
            contenu.addObject().put("type", "text").put("text", sortieStructuree);
        }
        message.putObject("usage").put("input_tokens", 10).put("output_tokens", 10);
        statut = 200;
        corps = message.toString();
    }

    /** Réponse d'erreur au format de l'API. */
    public void echouerAvec(int codeHttp, String typeDErreur) {
        statut = codeHttp;
        corps = JSON.createObjectNode().put("type", "error").<ObjectNode>set("error",
                JSON.createObjectNode().put("type", typeDErreur).put("message", "Erreur d'essai"))
                .toString();
    }

    public String derniereRequete() {
        return derniereRequete;
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
