package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Le jeton de service du module SAD, pour une seule portée (RFC 6749, client credentials; US-639).
 *
 * <p>Une instance par portée : le jeton qui lit l'état d'un module ne peut pas écrire un manifeste, et inversement.
 */
public final class JetonsPlateformeVhp {

    private static final Duration MARGE = Duration.ofSeconds(30);
    /** Vie supposée d'un jeton dont l'émetteur tait l'échéance. */
    private static final long VIE_PAR_DEFAUT = 60;

    private final AccesPlateformeVhp acces;
    private final MetadonneesOidc metadonnees;
    private final RestClient client;
    private final Clock horloge;
    private final String portee;
    private String jeton;
    private Instant echeance = Instant.EPOCH;

    @SuppressWarnings("java:S107") // Assemblage : chaque collaborateur est injecté, horloge comprise.
    JetonsPlateformeVhp(AccesPlateformeVhp acces, MetadonneesOidc metadonnees, RestClient client, Clock horloge,
                        String portee) {
        this.acces = acces;
        this.metadonnees = metadonnees;
        this.client = client;
        this.horloge = horloge;
        this.portee = portee;
    }

    /** Un jeton valide encore au moins trente secondes. */
    synchronized String jeton() {
        if (jeton == null || !horloge.instant().isBefore(echeance.minus(MARGE))) {
            JsonNode reponse = demander();
            jeton = reponse.path("access_token").asText();
            echeance = horloge.instant().plusSeconds(reponse.path("expires_in").asLong(VIE_PAR_DEFAUT));
        }
        return jeton;
    }

    /** La plateforme a refusé ce jeton : le prochain appel en redemande un. */
    synchronized void oublier() {
        jeton = null;
    }

    private JsonNode demander() {
        MultiValueMap<String, String> formulaire = new LinkedMultiValueMap<>();
        formulaire.add("grant_type", "client_credentials");
        formulaire.add("scope", portee);
        AccesPlateformeVhp.ClientDeService compte = acces.client();
        try {
            JsonNode reponse = client.post().uri(pointDeJeton())
                    .headers(entetes -> entetes.setBasicAuth(compte.identifiant(), compte.secret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(formulaire).retrieve().body(JsonNode.class);
            if (reponse == null || reponse.path("access_token").asText().isEmpty()) {
                throw new PlateformeVhpIndisponible("L'émetteur VHP n'a rendu aucun jeton de portée " + portee + ".");
            }
            return reponse;
        } catch (RestClientException refus) {
            throw new PlateformeVhpIndisponible("L'émetteur VHP refuse la portée " + portee + " ou ne répond pas.",
                    refus);
        }
    }

    private URI pointDeJeton() {
        try {
            return metadonnees.points(acces.emetteur()).jeton();
        } catch (AttestationRefusee illisible) {
            throw new PlateformeVhpIndisponible("La découverte de l'émetteur VHP est injoignable ou illisible.",
                    illisible);
        }
    }
}
