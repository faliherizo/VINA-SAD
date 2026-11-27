package ca.vinaitsolution.telesoin.intrusion;

import ca.vinaitsolution.telesoin.intrusion.ComposeurDeRequetes.Requete;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.ResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

/**
 * Le client HTTP des essais d'intrusion : il ne suit aucune redirection, ne lève rien sur un code d'erreur, borne la
 * durée de chaque échange, et parle {@code PATCH} (le client par défaut de Java ne le sait pas).
 */
final class ClientDIntrusion {

    /** Une réponse lue : code, en-têtes, corps en texte, durée. {@code code} vaut 0 si le délai est dépassé. */
    record Reponse(int code, HttpHeaders entetes, String corps, Duration duree) {

        boolean reussie() {
            return code >= 200 && code < 300;
        }
    }

    /** Une session ouverte : témoins et jeton anti-rejeu, comme le navigateur les renverrait. */
    record Session(String temoins, String jeton) {
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private final RestTemplate http;
    private final String racine;

    ClientDIntrusion(int port) {
        this(port, Duration.ofSeconds(90));
    }

    /** {@code delai} : durée maximale d'un échange (la première description OpenAPI se génère lentement). */
    ClientDIntrusion(int port, Duration delai) {
        this.racine = "http://127.0.0.1:" + port;
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
        fabrique.setReadTimeout(delai);
        this.http = new RestTemplate(fabrique);
        this.http.setErrorHandler(new ResponseErrorHandler() {
            @Override
            public boolean hasError(ClientHttpResponse reponse) {
                return false;
            }
        });
    }

    Session ouvrir(String identifiant, String motDePasse) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        String corps = JSON.createObjectNode().put("identifiant", identifiant).put("motDePasse", motDePasse)
                .toString();
        ResponseEntity<String> reponse = http.exchange(URI.create(racine + "/api/session"), HttpMethod.POST,
                new HttpEntity<>(corps, entetes), String.class);
        if (!reponse.getStatusCode().is2xxSuccessful()) {
            throw new IllegalStateException("Connexion de " + identifiant + " refusée : " + reponse.getStatusCode()
                    + " " + reponse.getBody());
        }
        String temoins = String.join("; ", reponse.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of())
                .stream().map(temoin -> temoin.split(";", 2)[0]).toList());
        try {
            return new Session(temoins, JSON.readTree(reponse.getBody()).path("jetonAntiRejeu").asText());
        } catch (com.fasterxml.jackson.core.JsonProcessingException illisible) {
            throw new IllegalStateException("Réponse de connexion illisible", illisible);
        }
    }

    /** Envoie la requête composée, au nom de la session (ou sans session si {@code null}). */
    Reponse envoyer(HttpMethod methode, Requete requete, Session session) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.putAll(requete.entetes());
        entetes.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.ALL));
        if (session != null) {
            entetes.add(HttpHeaders.COOKIE, session.temoins());
            entetes.add("X-XSRF-TOKEN", session.jeton());
        }
        long debut = System.nanoTime();
        try {
            ResponseEntity<byte[]> reponse = http.exchange(URI.create(racine + requete.adresse()), methode,
                    new HttpEntity<>(requete.corps(), entetes), byte[].class);
            byte[] corps = reponse.getBody();
            return new Reponse(reponse.getStatusCode().value(), reponse.getHeaders(),
                    corps == null ? "" : new String(corps, StandardCharsets.UTF_8),
                    Duration.ofNanos(System.nanoTime() - debut));
        } catch (ResourceAccessException delaiDepasse) {
            return new Reponse(0, new HttpHeaders(), String.valueOf(delaiDepasse.getMessage()),
                    Duration.ofNanos(System.nanoTime() - debut));
        }
    }
}
