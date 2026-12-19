package ca.vinaitsolution.telesoin.intrusion;

import ca.vinaitsolution.telesoin.intrusion.ComposeurDeRequetes.Requete;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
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

    /**
     * Taille de tête de requête (ligne et en-têtes) au-delà de laquelle le connecteur refuse sans consulter
     * l'application : {@code server.max-http-request-header-size}, 8 Ko par défaut dans Spring Boot, que l'application
     * ne modifie pas.
     */
    static final int TETE_MAXIMALE = 8 * 1024;

    /** En-tête que porte un refus du connecteur reconstitué (voir {@link #envoyer}). */
    static final String REFUS_RECONSTITUE = "X-Essai-Refus-Du-Connecteur";

    /**
     * Une réponse lue : code, en-têtes, corps en texte, durée. {@code code} vaut 0 si aucune réponse n'est arrivée
     * (délai dépassé, connexion coupée); le corps porte alors la cause.
     */
    record Reponse(int code, HttpHeaders entetes, String corps, Duration duree) {

        boolean reussie() {
            return code >= 200 && code < 300;
        }
    }

    /** Une session ouverte : témoins et jeton anti-rejeu, comme le navigateur les renverrait. */
    record Session(String temoins, String jeton) {
    }

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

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
            return new Session(temoins, JSON.readTree(reponse.getBody()).path("jetonAntiRejeu").asString());
        } catch (tools.jackson.core.JacksonException illisible) {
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
        } catch (ResourceAccessException coupure) {
            Duration duree = Duration.ofNanos(System.nanoTime() - debut);
            if (!(coupure.getCause() instanceof HttpTimeoutException)
                    && requete.adresse().toString().length() > TETE_MAXIMALE) {
                // Une adresse plus longue que la tête admise est refusée par le connecteur, page 400 statique, avant
                // toute application; il ferme ensuite la connexion sans lire le corps. Une fermeture qui laisse des
                // octets non lus part en RST, qui peut effacer la page 400 avant que le client la lise : le même refus
                // arrive alors en « header parser received no bytes » (reproduit sur Tomcat 10.1 seul, adresse de
                // 40 Ko et corps de 240 Ko : 1 à 3 réponses perdues sur 1 000, sous Linux comme sous macOS). Il est
                // compté comme le refus qu'il est, et non comme un délai dépassé — la chaîne de livraison avait relevé
                // 1 298 refus au lieu de 1 300, et deux « délais » sur des écritures, que rien ne rejoue.
                HttpHeaders refus = new HttpHeaders();
                refus.add(REFUS_RECONSTITUE, String.valueOf(coupure.getMessage()));
                return new Reponse(400, refus, "", duree);
            }
            return new Reponse(0, new HttpHeaders(), String.valueOf(coupure.getMessage()), duree);
        }
    }
}
