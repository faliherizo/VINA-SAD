package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * La voie iOS : APNs, type « voip » (PushKit), au format public de {@code POST /3/device/{jeton}} en HTTP/2 (US-634,
 * ADR-0251). L'application rapporte chaque poussée à CallKit, qui fait sonner même application fermée.
 *
 * <p>Authentification par jeton du fournisseur : JWT ES256 signé de la clé « .p8 » de l'équipe ({@code kid},
 * {@code iss}, {@code iat}), réutilisé moins d'une heure comme Apple l'exige — régénéré après {@link #VIE_DU_JWT}, ou
 * aussitôt qu'APNs le dit périmé. Réponses : 200 remis; 410, ou 400 {@code BadDeviceToken} / {@code Unregistered} /
 * {@code DeviceTokenNotForTopic}, jeton périmé; 429, 5xx, {@code ExpiredProviderToken} ou injoignable, échec
 * temporaire; tout autre refus, échec définitif.
 */
public class PasserelleApnsVoip implements PasserelleDeSonnerie {

    static final Duration VIE_DU_JWT = Duration.ofMinutes(50);
    private static final Duration DELAI = Duration.ofSeconds(10);
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Set<String> JETON_PERIME = Set.of("BadDeviceToken", "Unregistered", "DeviceTokenNotForTopic");

    /** Ce qui identifie l'application auprès d'APNs : l'équipe, la clé et le paquet. */
    public record Fournisseur(String equipe, String identifiantDeCle, String paquet, PrivateKey cle) {
    }

    private final URI adresse;
    private final Fournisseur fournisseur;
    private final HttpClient client;
    private final Clock horloge;
    private String jwt;
    private Instant jwtEmisA = Instant.MIN;

    public PasserelleApnsVoip(URI adresse, Fournisseur fournisseur, HttpClient client, Clock horloge) {
        this.adresse = adresse;
        this.fournisseur = fournisseur;
        this.client = client;
        this.horloge = horloge;
    }

    /** Lit la clé « .p8 » (PEM PKCS#8, courbe P-256). */
    public static PrivateKey cle(String pem) {
        return JetonsSignes.clePrivee(pem, "EC");
    }

    @Override
    public VoieDeSonnerie voie() {
        return VoieDeSonnerie.APNS_VOIP;
    }

    @Override
    public IssueDeSonnerie pousser(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        try {
            HttpResponse<String> reponse = client.send(requete(jeton, signal), HttpResponse.BodyHandlers.ofString());
            return interpreter(reponse);
        } catch (IOException | JacksonException injoignable) {
            return new IssueDeSonnerie.Echec("APNs injoignable.", true);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            return new IssueDeSonnerie.Echec("Envoi interrompu.", true);
        }
    }

    private HttpRequest requete(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        ObjectNode corps = JSON.createObjectNode();
        corps.putObject("aps");
        signal.chargeUtile().forEach(corps::put);
        return HttpRequest.newBuilder(adresse.resolve("/3/device/" + jeton.valeur())).timeout(DELAI)
                .header("authorization", "bearer " + jwt())
                .header("apns-push-type", "voip")
                .header("apns-topic", fournisseur.paquet() + ".voip")
                .header("apns-priority", "10")
                .header("apns-expiration", String.valueOf(signal.expireA().getEpochSecond()))
                .header("apns-collapse-id", signal.appel().toString())
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps.toString())).build();
    }

    private synchronized String jwt() {
        Instant maintenant = horloge.instant();
        if (jwt == null || !maintenant.isBefore(jwtEmisA.plus(VIE_DU_JWT))) {
            Map<String, Object> entete = new LinkedHashMap<>();
            entete.put("alg", "ES256");
            entete.put("kid", fournisseur.identifiantDeCle());
            Map<String, Object> revendications = new LinkedHashMap<>();
            revendications.put("iss", fournisseur.equipe());
            revendications.put("iat", maintenant.getEpochSecond());
            jwt = JetonsSignes.jwt("ES256", entete, revendications, fournisseur.cle());
            jwtEmisA = maintenant;
        }
        return jwt;
    }

    private synchronized void oublierLeJwt() {
        jwt = null;
    }

    private IssueDeSonnerie interpreter(HttpResponse<String> reponse) throws IOException {
        int statut = reponse.statusCode();
        if (statut == 200) {
            return new IssueDeSonnerie.Remise();
        }
        String raison = raison(reponse.body());
        if (statut == 410 || (statut == 400 && JETON_PERIME.contains(raison))) {
            return new IssueDeSonnerie.JetonPerime("APNs : " + statut + " " + raison);
        }
        if ("ExpiredProviderToken".equals(raison)) {
            oublierLeJwt();
            return new IssueDeSonnerie.Echec("APNs : jeton du fournisseur périmé, renouvelé.", true);
        }
        return new IssueDeSonnerie.Echec("APNs : " + statut + " " + raison, statut == 429 || statut >= 500);
    }

    private static String raison(String corps) throws IOException {
        return corps == null || corps.isBlank() ? "" : JSON.readTree(corps).path("reason").asString();
    }
}
