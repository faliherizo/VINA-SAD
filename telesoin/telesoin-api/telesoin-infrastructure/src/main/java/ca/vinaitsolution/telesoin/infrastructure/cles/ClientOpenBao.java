package ca.vinaitsolution.telesoin.infrastructure.cles;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Les échanges HTTP avec le coffre de clés OpenBao (ADR-0161) : connexion par AppRole, jeton gardé en mémoire et
 * renouvelé avant son échéance, ou dès que le coffre le refuse.
 *
 * <p>Le jeton n'est jamais écrit ailleurs qu'en mémoire, ni journalisé; l'identifiant de rôle et le secret viennent de
 * l'environnement du conteneur. Le client HTTP fourni porte la confiance TLS : la configuration n'admet que l'autorité
 * déclarée ({@code telesoin.cles.openbao.autorite}).
 */
public class ClientOpenBao {

    private static final Duration DELAI = Duration.ofSeconds(15);
    /** Un jeton qui expire dans moins de cette marge est remplacé avant l'appel, pas après un refus. */
    private static final Duration MARGE = Duration.ofSeconds(30);
    private static final int REFUSE = 403;

    private final Reglages reglages;
    private final HttpClient client;
    private final Clock horloge;
    private final ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();
    private String jeton;
    private Instant echeance = Instant.MIN;

    /**
     * @param adresse adresse du coffre, sans chemin (« https://cles:8200 »)
     * @param approle chemin de montage de la méthode AppRole (« approle »)
     */
    public record Reglages(URI adresse, String approle, String roleId, String secretId) {

        @Override
        public String toString() {
            return "Reglages[" + adresse + ", " + approle + "]";
        }
    }

    /** Statut et corps JSON d'une réponse; corps manquant s'il est vide. */
    record Reponse(int statut, JsonNode corps) {

        boolean reussie() {
            return statut >= 200 && statut < 300;
        }
    }

    public ClientOpenBao(Reglages reglages, HttpClient client, Clock horloge) {
        this.reglages = reglages;
        this.client = client;
        this.horloge = horloge;
    }

    /** Une requête authentifiée; refusée (403), elle est rejouée une fois sous un jeton neuf. */
    Reponse envoyer(String methode, String chemin, Map<String, Object> corps) {
        Reponse reponse = brute(methode, chemin, corps, jeton());
        if (reponse.statut() != REFUSE) {
            return reponse;
        }
        oublierLeJeton();
        return brute(methode, chemin, corps, jeton());
    }

    private synchronized void oublierLeJeton() {
        jeton = null;
        echeance = Instant.MIN;
    }

    private synchronized String jeton() {
        if (jeton == null || horloge.instant().plus(MARGE).isAfter(echeance)) {
            seConnecter();
        }
        return jeton;
    }

    private void seConnecter() {
        Reponse connexion = brute("POST", "/v1/auth/" + reglages.approle() + "/login",
                Map.of("role_id", reglages.roleId(), "secret_id", reglages.secretId()), null);
        JsonNode autorisation = connexion.corps().path("auth");
        if (!connexion.reussie() || !autorisation.path("client_token").isTextual()) {
            throw new CoffreDeClesInjoignable("Connexion AppRole refusée par le coffre de clés (statut %d)."
                    .formatted(connexion.statut()));
        }
        jeton = autorisation.path("client_token").asString();
        long duree = autorisation.path("lease_duration").asLong(0);
        // Une durée nulle est celle d'un jeton sans échéance : il ne se renouvelle que sur refus.
        echeance = duree == 0 ? Instant.MAX : horloge.instant().plusSeconds(duree);
    }

    private Reponse brute(String methode, String chemin, Map<String, Object> corps, String jetonDeLAppel) {
        HttpRequest.Builder requete = HttpRequest.newBuilder(reglages.adresse().resolve(chemin)).timeout(DELAI)
                .method(methode, corps == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(ecrire(corps)))
                .header("Content-Type", "application/json");
        if (jetonDeLAppel != null) {
            requete.header("X-Vault-Token", jetonDeLAppel);
        }
        try {
            HttpResponse<String> reponse = client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
            return new Reponse(reponse.statusCode(), lire(reponse.body()));
        } catch (IOException echec) {
            throw new CoffreDeClesInjoignable("Le coffre de clés ne répond pas.", echec);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new CoffreDeClesInjoignable("Échange interrompu avec le coffre de clés.", interruption);
        }
    }

    private String ecrire(Map<String, Object> corps) {
        try {
            return json.writeValueAsString(corps);
        } catch (JacksonException impossible) {
            throw new IllegalArgumentException("Corps de requête non sérialisable.", impossible);
        }
    }

    private JsonNode lire(String corps) {
        if (corps == null || corps.isBlank()) {
            return MissingNode.getInstance();
        }
        try {
            return json.readTree(corps);
        } catch (JacksonException illisible) {
            throw new CoffreDeClesInjoignable("Réponse illisible du coffre de clés.", illisible);
        }
    }
}
