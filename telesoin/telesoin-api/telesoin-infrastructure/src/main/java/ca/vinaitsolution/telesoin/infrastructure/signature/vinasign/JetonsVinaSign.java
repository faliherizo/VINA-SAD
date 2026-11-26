package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import com.fasterxml.jackson.databind.JsonNode;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Le jeton d'accès de Télésoin chez VinaSign (VS-012) : client credentials authentifiés par une assertion RFC 7523
 * signée RS256, gardé jusqu'à trente secondes de son échéance. Un refus du point de jeton n'est pas une panne de
 * Télésoin : il est rendu comme une indisponibilité de la signature électronique.
 */
public final class JetonsVinaSign {

    private static final Duration MARGE = Duration.ofSeconds(30);
    private static final Duration VIE_DE_L_ASSERTION = Duration.ofSeconds(60);

    private final AccesVinaSign acces;
    private final RestClient client;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;
    private final String portees;
    private String jeton;
    private Instant echeance = Instant.EPOCH;

    public JetonsVinaSign(AccesVinaSign acces, RestClient client, Clock horloge, Supplier<UUID> identifiants) {
        this(acces, client, horloge, identifiants, AccesVinaSign.PORTEE);
    }

    /** @param portees les portées demandées, séparées par une espace (RFC 6749) */
    public JetonsVinaSign(AccesVinaSign acces, RestClient client, Clock horloge, Supplier<UUID> identifiants,
                          String portees) {
        this.acces = acces;
        this.client = client;
        this.horloge = horloge;
        this.identifiants = identifiants;
        this.portees = portees;
    }

    /** Un jeton valide encore au moins trente secondes. */
    public synchronized String jeton() {
        if (jeton == null || !horloge.instant().isBefore(echeance.minus(MARGE))) {
            JsonNode reponse = demander();
            jeton = reponse.path("access_token").asText();
            echeance = horloge.instant().plusSeconds(reponse.path("expires_in").asLong(60));
        }
        return jeton;
    }

    /** Le jeton a été refusé par l'API : le prochain appel en redemande un. */
    public synchronized void oublier() {
        jeton = null;
    }

    private JsonNode demander() {
        MultiValueMap<String, String> formulaire = new LinkedMultiValueMap<>();
        formulaire.add("grant_type", "client_credentials");
        formulaire.add("client_id", acces.clientId());
        formulaire.add("scope", portees);
        formulaire.add("client_assertion_type", "urn:ietf:params:oauth:client-assertion-type:jwt-bearer");
        formulaire.add("client_assertion", assertion());
        try {
            JsonNode reponse = client.post().uri(acces.serveur().resolve("/oauth2/token"))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(formulaire).retrieve().body(JsonNode.class);
            if (reponse == null || reponse.path("access_token").asText().isEmpty()) {
                throw new SignatureElectroniqueIndisponible("VinaSign n'a rendu aucun jeton d'accès.");
            }
            return reponse;
        } catch (RestClientException refus) {
            throw new SignatureElectroniqueIndisponible("VinaSign refuse ou ne répond pas au point de jeton.", refus);
        }
    }

    String assertion() {
        Instant maintenant = horloge.instant();
        JWTClaimsSet revendications = new JWTClaimsSet.Builder().issuer(acces.clientId()).subject(acces.clientId())
                .audience(acces.emetteur()).jwtID(identifiants.get().toString()).issueTime(Date.from(maintenant))
                .expirationTime(Date.from(maintenant.plus(VIE_DE_L_ASSERTION))).build();
        JWSHeader entete = new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT)
                .keyID(acces.kid().orElse(null)).build();
        SignedJWT assertion = new SignedJWT(entete, revendications);
        try {
            assertion.sign(new RSASSASigner(acces.cle()));
        } catch (JOSEException | IllegalArgumentException cleInutilisable) {
            throw new SignatureElectroniqueIndisponible("La clé de Télésoin ne signe pas l'assertion VinaSign.",
                    cleInutilisable);
        }
        return assertion.serialize();
    }
}
