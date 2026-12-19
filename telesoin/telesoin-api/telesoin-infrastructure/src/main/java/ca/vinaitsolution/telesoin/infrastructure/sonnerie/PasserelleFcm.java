package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * La voie Android : Firebase Cloud Messaging, API HTTP v1 ({@code POST /v1/projects/{projet}/messages:send}), priorité
 * haute (US-634, ADR-0251).
 *
 * <p>« Sonner » porte une notification sur le canal « appels » de l'application, que le système affiche et fait sonner
 * même application fermée — avec un texte générique, jamais clinique; « taire » ne porte que des données. La durée de
 * vie du message est le temps qui reste avant l'échéance de l'appel : un téléphone rallumé plus tard ne sonne pas pour
 * un appel éteint.
 *
 * <p>Authentification OAuth 2.0 du compte de service (assertion JWT RS256, {@code jwt-bearer}); le jeton d'accès est
 * gardé jusqu'à une minute de son échéance. Réponses : 200 remis; 404, {@code UNREGISTERED} ou 400
 * {@code INVALID_ARGUMENT}, jeton périmé; 401 : jeton d'accès oublié, échec temporaire; 429, 5xx ou injoignable, échec
 * temporaire; tout autre refus, échec définitif.
 */
public class PasserelleFcm implements PasserelleDeSonnerie {

    static final String PORTEE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final Duration DELAI = Duration.ofSeconds(10);
    private static final Duration MARGE = Duration.ofMinutes(1);
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    /** Le compte de service Google : projet, courriel, adresse des jetons et clé RSA. */
    public record CompteDeService(String projet, String courriel, URI adresseDesJetons, PrivateKey cle) {

        /** Lit le fichier JSON du compte de service tel que Google le remet. */
        public static CompteDeService lire(String json) {
            try {
                JsonNode compte = JSON.readTree(json);
                return new CompteDeService(compte.path("project_id").asString(), compte.path("client_email").asString(),
                        URI.create(compte.path("token_uri").asString("https://oauth2.googleapis.com/token")),
                        JetonsSignes.clePrivee(compte.path("private_key").asString(), "RSA"));
            } catch (JacksonException illisible) {
                throw new IllegalArgumentException("Compte de service FCM illisible.", illisible);
            }
        }
    }

    private record JetonDAcces(String valeur, Instant expireA) {
    }

    private final URI adresse;
    private final CompteDeService compte;
    private final HttpClient client;
    private final Clock horloge;
    private JetonDAcces acces;

    public PasserelleFcm(URI adresse, CompteDeService compte, HttpClient client, Clock horloge) {
        this.adresse = adresse;
        this.compte = compte;
        this.client = client;
        this.horloge = horloge;
    }

    @Override
    public VoieDeSonnerie voie() {
        return VoieDeSonnerie.FCM;
    }

    @Override
    public IssueDeSonnerie pousser(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        try {
            Optional<String> jetonDAcces = jetonDAcces();
            if (jetonDAcces.isEmpty()) {
                return new IssueDeSonnerie.Echec("FCM : jeton d'accès refusé par Google.", false);
            }
            HttpResponse<String> reponse = client.send(requete(jetonDAcces.get(), jeton, signal),
                    HttpResponse.BodyHandlers.ofString());
            return interpreter(reponse);
        } catch (IOException | JacksonException injoignable) {
            return new IssueDeSonnerie.Echec("FCM injoignable.", true);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            return new IssueDeSonnerie.Echec("Envoi interrompu.", true);
        }
    }

    /** Le message HTTP v1 : la charge utile en données, et la notification du canal « appels » pour sonner. */
    ObjectNode message(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        ObjectNode racine = JSON.createObjectNode();
        ObjectNode message = racine.putObject("message");
        message.put("token", jeton.valeur());
        ObjectNode donnees = message.putObject("data");
        signal.chargeUtile().forEach(donnees::put);
        ObjectNode android = message.putObject("android");
        android.put("priority", "HIGH");
        android.put("ttl", signal.resteA(horloge.instant()).toSeconds() + "s");
        android.put("collapse_key", signal.appel().toString());
        if (signal.sonne()) {
            android.putObject("notification").put("title", "Appel de votre équipe")
                    .put("body", "Touchez pour répondre.").put("channel_id", "appels")
                    .put("tag", signal.appel().toString());
        }
        return racine;
    }

    private HttpRequest requete(String jetonDAcces, JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        return HttpRequest.newBuilder(adresse.resolve("/v1/projects/" + compte.projet() + "/messages:send"))
                .timeout(DELAI).header("Authorization", "Bearer " + jetonDAcces)
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(message(jeton, signal).toString())).build();
    }

    private synchronized Optional<String> jetonDAcces() throws IOException, InterruptedException {
        Instant maintenant = horloge.instant();
        if (acces != null && maintenant.isBefore(acces.expireA().minus(MARGE))) {
            return Optional.of(acces.valeur());
        }
        HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(compte.adresseDesJetons()).timeout(DELAI)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("grant_type="
                        + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", StandardCharsets.UTF_8)
                        + "&assertion=" + assertion(maintenant))).build(), HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() >= 500) {
            throw new IOException("Jetons Google : statut " + reponse.statusCode());
        }
        if (reponse.statusCode() != 200) {
            return Optional.empty();
        }
        JsonNode corps = JSON.readTree(reponse.body());
        acces = new JetonDAcces(corps.path("access_token").asString(),
                maintenant.plusSeconds(corps.path("expires_in").asLong(3600)));
        return Optional.of(acces.valeur());
    }

    private String assertion(Instant maintenant) {
        Map<String, Object> entete = new LinkedHashMap<>();
        entete.put("alg", "RS256");
        entete.put("typ", "JWT");
        Map<String, Object> revendications = new LinkedHashMap<>();
        revendications.put("iss", compte.courriel());
        revendications.put("scope", PORTEE);
        revendications.put("aud", compte.adresseDesJetons().toString());
        revendications.put("iat", maintenant.getEpochSecond());
        revendications.put("exp", maintenant.plusSeconds(3600).getEpochSecond());
        return JetonsSignes.jwt("RS256", entete, revendications, compte.cle());
    }

    private synchronized void oublierLeJetonDAcces() {
        acces = null;
    }

    private IssueDeSonnerie interpreter(HttpResponse<String> reponse) throws IOException {
        int statut = reponse.statusCode();
        if (statut == 200) {
            return new IssueDeSonnerie.Remise();
        }
        String etat = etat(reponse.body());
        if (statut == 404 || "UNREGISTERED".equals(etat) || (statut == 400 && "INVALID_ARGUMENT".equals(etat))) {
            return new IssueDeSonnerie.JetonPerime("FCM : " + statut + " " + etat);
        }
        if (statut == 401) {
            oublierLeJetonDAcces();
            return new IssueDeSonnerie.Echec("FCM : jeton d'accès refusé, renouvelé.", true);
        }
        return new IssueDeSonnerie.Echec("FCM : " + statut + " " + etat, statut == 429 || statut >= 500);
    }

    /** L'état d'erreur : celui de FCM ({@code details[].errorCode}) s'il est donné, sinon celui de Google. */
    private static String etat(String corps) throws IOException {
        if (corps == null || corps.isBlank()) {
            return "";
        }
        JsonNode erreur = JSON.readTree(corps).path("error");
        for (JsonNode detail : erreur.path("details")) {
            if (detail.has("errorCode")) {
                return detail.path("errorCode").asString();
            }
        }
        return erreur.path("status").asString();
    }
}
