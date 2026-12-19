package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Function;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Un appel authentifié à l'API de service de la plateforme VHP ({@code /api/v1/service/**}), sous une portée.
 *
 * <p>Un jeton refusé (401) est redemandé une fois : l'émetteur a pu renouveler ses clés. Tout autre écart est rendu
 * comme une indisponibilité; aucune redirection n'est suivie, le jeton ne part donc jamais ailleurs.
 */
public final class AppelsDeLaPlateformeVhp {

    private final AccesPlateformeVhp acces;
    private final RestClient client;
    private final JetonsPlateformeVhp jetons;

    private AppelsDeLaPlateformeVhp(AccesPlateformeVhp acces, RestClient client, JetonsPlateformeVhp jetons) {
        this.acces = acces;
        this.client = client;
        this.jetons = jetons;
    }

    /**
     * @param delai  borne de la connexion, puis de chaque réponse
     * @param portee la seule portée que ces appels demanderont
     */
    public static AppelsDeLaPlateformeVhp sousPortee(AccesPlateformeVhp acces, Clock horloge, Duration delai,
                                                     String portee) {
        RestClient client = client(delai);
        MetadonneesOidc metadonnees = new MetadonneesOidc(client, JsonMapper.builderWithJackson2Defaults().build(), horloge);
        return new AppelsDeLaPlateformeVhp(acces, client,
                new JetonsPlateformeVhp(acces, metadonnees, client, horloge, portee));
    }

    private static RestClient client(Duration delai) {
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(delai).followRedirects(HttpClient.Redirect.NEVER).build());
        fabrique.setReadTimeout(delai);
        return RestClient.builder().requestFactory(fabrique).build();
    }

    String module() {
        return acces.module();
    }

    /** @throws PlateformeVhpIndisponible si la plateforme ne rend pas un document JSON */
    JsonNode lire(String chemin) {
        return avecJeton(jeton -> client.get().uri(adresse(chemin))
                .headers(entetes -> entetes.setBearerAuth(jeton)).retrieve().body(JsonNode.class));
    }

    /** @throws PlateformeVhpIndisponible si la plateforme ne rend pas un document JSON */
    JsonNode deposer(String chemin, Object corps) {
        return avecJeton(jeton -> client.put().uri(adresse(chemin))
                .headers(entetes -> entetes.setBearerAuth(jeton)).contentType(MediaType.APPLICATION_JSON)
                .body(corps).retrieve().body(JsonNode.class));
    }

    private URI adresse(String chemin) {
        return acces.plateforme().resolve(chemin);
    }

    private JsonNode avecJeton(Function<String, JsonNode> appel) {
        try {
            return exigerUnCorps(appelerDeuxFoisAuPlus(appel));
        } catch (HttpClientErrorException refus) {
            throw new PlateformeVhpIndisponible("La plateforme VHP refuse l'appel : HTTP "
                    + refus.getStatusCode().value() + ".", refus);
        } catch (RestClientException panne) {
            throw new PlateformeVhpIndisponible("La plateforme VHP ne répond pas, ou sa réponse ne se lit pas.", panne);
        }
    }

    private JsonNode appelerDeuxFoisAuPlus(Function<String, JsonNode> appel) {
        try {
            return appel.apply(jetons.jeton());
        } catch (HttpClientErrorException.Unauthorized perime) {
            jetons.oublier();
            return appel.apply(jetons.jeton());
        }
    }

    private static JsonNode exigerUnCorps(JsonNode corps) {
        if (corps == null) {
            throw new PlateformeVhpIndisponible("La plateforme VHP a rendu une réponse vide.");
        }
        return corps;
    }
}
