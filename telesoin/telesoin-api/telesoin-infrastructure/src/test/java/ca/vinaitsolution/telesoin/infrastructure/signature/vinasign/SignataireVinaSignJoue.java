package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import tools.jackson.databind.JsonNode;
import java.net.URI;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Le signataire joué comme l'interface intégrée de VinaSign le fait (VS-040 à VS-052) : ouverture de la session par le
 * jeton de l'adresse intégrée, consentement au texte affiché, puis signature (nom tapé) ou refus — par l'API du
 * signataire, en-tête {@code X-Session-Signataire}.
 *
 * <p>Le parcours passe par l'API plutôt que par l'écran : l'écran du signataire de VinaSign charge un document PDF
 * avant d'offrir la signature, ce qu'une enveloppe « empreinte » n'a pas (écart signalé, voir ADR-0126).
 */
final class SignataireVinaSignJoue {

    private final URI serveur;
    private final RestClient client = RestClient.create();

    SignataireVinaSignJoue(URI serveur) {
        this.serveur = serveur;
    }

    /** Ouvre la session et consent : rend le jeton de session du signataire. */
    JsonNode ouvrir(SessionDeSignaturePersonnelle session) {
        String chemin = session.adresse().getPath();
        String jeton = chemin.substring(chemin.lastIndexOf('/') + 1);
        JsonNode vue = client.post().uri(serveur.resolve("/api/v1/signataire/ouverture"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("jeton", jeton)).retrieve().body(JsonNode.class);
        client.post().uri(serveur.resolve("/api/v1/signataire/consentement"))
                .header("X-Session-Signataire", vue.path("jetonSession").asString())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("version", vue.path("versionConsentement").asString()))
                .retrieve().toBodilessEntity();
        return vue;
    }

    void signer(SessionDeSignaturePersonnelle session) {
        JsonNode vue = ouvrir(session);
        client.post().uri(serveur.resolve("/api/v1/signataire/signature"))
                .header("X-Session-Signataire", vue.path("jetonSession").asString())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("nomSaisi", vue.path("nom").asString()))
                .retrieve().toBodilessEntity();
    }

    void refuser(SessionDeSignaturePersonnelle session) {
        JsonNode vue = ouvrir(session);
        client.post().uri(serveur.resolve("/api/v1/signataire/refus"))
                .header("X-Session-Signataire", vue.path("jetonSession").asString())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of()).retrieve().toBodilessEntity();
    }

    /** L'écran du signataire lit le document de l'enveloppe avant d'offrir la signature (statut HTTP rendu). */
    int lireLeDocument(SessionDeSignaturePersonnelle session) {
        JsonNode vue = ouvrir(session);
        return client.get().uri(serveur.resolve("/api/v1/signataire/document"))
                .header("X-Session-Signataire", vue.path("jetonSession").asString())
                .exchange((requete, reponse) -> reponse.getStatusCode().value());
    }
}
