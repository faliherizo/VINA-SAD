package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SimulateurDeVoie.Reponse;
import tools.jackson.databind.JsonNode;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La voie FCM HTTP v1 face à un simulateur fidèle au contrat public de Google (US-634) : jeton d'accès OAuth obtenu par
 * une assertion RS256 vérifiable, message à priorité haute dont la durée de vie est le reste de l'appel, notification
 * du canal « appels » pour sonner seulement, et chaque réponse traduite en issue.
 */
@DisplayName("Passerelle FCM : contrat du port et API HTTP v1 (US-634)")
class PasserelleFcmTest implements ContratDeLaPasserelleDeSonnerie {

    private static final KeyPair CLE = Cles.rsa();
    private static final String ENVOI = "/v1/projects/vina-telesoin-essai/messages:send";
    private static final String DESINSCRIT = "desinscrit:" + "d".repeat(40);
    private static final String JETONS_OK = "{\"access_token\":\"acces-1\",\"expires_in\":3600,\"token_type\":\"Bearer\"}";

    private final SimulateurDeVoie google = new SimulateurDeVoie();
    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final PasserelleFcm fcm = passerelle(horloge);

    PasserelleFcmTest() {
        google.repondre("/token", new Reponse(200, JETONS_OK));
        google.repondreSelon(ENVOI, requete -> requete.corps().contains(DESINSCRIT)
                ? new Reponse(404, "{\"error\":{\"code\":404,\"status\":\"NOT_FOUND\",\"details\":[{\"@type\":"
                + "\"type.googleapis.com/google.firebase.fcm.v1.FcmError\",\"errorCode\":\"UNREGISTERED\"}]}}")
                : new Reponse(200, "{\"name\":\"projects/vina-telesoin-essai/messages/1\"}"));
    }

    private PasserelleFcm passerelle(Clock horlogeDeLaPasserelle) {
        String compte = """
                {"type":"service_account","project_id":"vina-telesoin-essai",
                 "client_email":"sonnerie@vina-telesoin-essai.iam.gserviceaccount.com",
                 "token_uri":"%s/token","private_key":%s}""".formatted(google.adresse(),
                tools.jackson.databind.node.StringNode.valueOf(Cles.pem(CLE)).toString());
        return new PasserelleFcm(google.adresse(), PasserelleFcm.CompteDeService.lire(compte),
                HttpClient.newHttpClient(), horlogeDeLaPasserelle);
    }

    @AfterEach
    void arreter() {
        google.close();
    }

    @Override
    public PasserelleDeSonnerie passerelle() {
        return fcm;
    }

    @Override
    public VoieDeSonnerie voieAttendue() {
        return VoieDeSonnerie.FCM;
    }

    @Override
    public JetonDeSonnerie appareilInscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.FCM, "inscrit:" + "i".repeat(40));
    }

    @Override
    public JetonDeSonnerie appareilDesinscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.FCM, DESINSCRIT);
    }

    @Override
    public Map<String, String> derniereChargeRecue() {
        try {
            JsonNode donnees = Cles.json(google.vers(ENVOI).getLast().corps()).path("message").path("data");
            Map<String, String> charge = new HashMap<>();
            donnees.properties().forEach(entree -> charge.put(entree.getKey(), entree.getValue().asString()));
            return charge;
        } catch (Exception illisible) {
            throw new AssertionError(illisible);
        }
    }

    @Test
    @DisplayName("l'assertion OAuth est signée RS256 du compte de service; le jeton d'accès sert jusqu'à son échéance")
    void jetonDAcces() throws Exception {
        fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));
        fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.TAIRE));

        assertThat(google.vers("/token")).singleElement().satisfies(requete -> {
            Map<String, String> formulaire = new HashMap<>();
            for (String paire : requete.corps().split("&")) {
                String[] cleValeur = paire.split("=", 2);
                formulaire.put(cleValeur[0], URLDecoder.decode(cleValeur[1], StandardCharsets.UTF_8));
            }
            assertThat(formulaire).containsEntry("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
            JsonNode[] jwt = Cles.verifier(formulaire.get("assertion"), CLE.getPublic(), "SHA256withRSA");
            assertThat(jwt[0].path("alg").asString()).isEqualTo("RS256");
            assertThat(jwt[1].path("iss").asString()).isEqualTo("sonnerie@vina-telesoin-essai.iam.gserviceaccount.com");
            assertThat(jwt[1].path("scope").asString()).isEqualTo(PasserelleFcm.PORTEE);
            assertThat(jwt[1].path("aud").asString()).isEqualTo(google.adresse() + "/token");
            assertThat(jwt[1].path("exp").asLong() - jwt[1].path("iat").asLong()).isEqualTo(3600);
        });
        assertThat(google.vers(ENVOI)).hasSize(2)
                .allSatisfy(requete -> assertThat(requete.entete("Authorization")).isEqualTo("Bearer acces-1"));
    }

    @Test
    @DisplayName("sonner : priorité haute, durée de vie du reste de l'appel, notification générique du canal « appels »")
    void messageQuiSonne() throws Exception {
        fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));

        JsonNode message = Cles.json(google.vers(ENVOI).getLast().corps()).path("message");
        assertThat(message.path("token").asString()).isEqualTo(appareilInscrit().valeur());
        JsonNode android = message.path("android");
        assertThat(android.path("priority").asString()).isEqualTo("HIGH");
        assertThat(android.path("ttl").asString()).isEqualTo("120s");
        assertThat(android.path("collapse_key").asString()).isEqualTo(APPEL.toString());
        assertThat(android.path("notification").path("channel_id").asString()).isEqualTo("appels");
        assertThat(android.path("notification").path("title").asString()).isEqualTo("Appel de votre équipe");
        assertThat(android.path("notification").path("body").asString()).isEqualTo("Touchez pour répondre.");
        assertThat(android.path("notification").path("tag").asString()).isEqualTo(APPEL.toString());
        assertThat(message.has("notification")).as("aucune notification hors Android").isFalse();
    }

    @Test
    @DisplayName("taire : des données seules, sans notification; une échéance passée vaut une durée de vie nulle")
    void messageQuiTait() throws Exception {
        fcm.pousser(appareilInscrit(), new SignalDeSonnerie(APPEL, SignalDeSonnerie.Geste.TAIRE, false,
                MAINTENANT.minusSeconds(5)));

        JsonNode android = Cles.json(google.vers(ENVOI).getLast().corps()).path("message").path("android");
        assertThat(android.has("notification")).isFalse();
        assertThat(android.path("ttl").asString()).isEqualTo("0s");
    }

    @Test
    @DisplayName("400 INVALID_ARGUMENT : jeton périmé; 429 et 5xx : temporaire; 403 : définitif")
    void reponses() {
        google.repondre(ENVOI,
                new Reponse(400, "{\"error\":{\"code\":400,\"status\":\"INVALID_ARGUMENT\"}}"),
                new Reponse(429, "{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\"}}"),
                new Reponse(503, ""),
                new Reponse(403, "{\"error\":{\"code\":403,\"status\":\"PERMISSION_DENIED\"}}"));
        JetonDeSonnerie jeton = appareilInscrit();
        SignalDeSonnerie sonner = signal(SignalDeSonnerie.Geste.SONNER);

        assertThat(fcm.pousser(jeton, sonner)).isInstanceOf(IssueDeSonnerie.JetonPerime.class);
        assertThat(fcm.pousser(jeton, sonner)).isEqualTo(new IssueDeSonnerie.Echec("FCM : 429 RESOURCE_EXHAUSTED", true));
        assertThat(fcm.pousser(jeton, sonner)).isEqualTo(new IssueDeSonnerie.Echec("FCM : 503 ", true));
        assertThat(fcm.pousser(jeton, sonner)).isEqualTo(new IssueDeSonnerie.Echec("FCM : 403 PERMISSION_DENIED", false));
    }

    @Test
    @DisplayName("401 : le jeton d'accès est oublié et redemandé à la poussée suivante")
    void accesRefuse() {
        google.repondre(ENVOI, new Reponse(401, "{\"error\":{\"code\":401,\"status\":\"UNAUTHENTICATED\"}}"),
                new Reponse(200, "{}"));

        assertThat(fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isEqualTo(new IssueDeSonnerie.Echec("FCM : jeton d'accès refusé, renouvelé.", true));
        assertThat(fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isInstanceOf(IssueDeSonnerie.Remise.class);
        assertThat(google.vers("/token")).hasSize(2);
    }

    @Test
    @DisplayName("un jeton d'accès près de son échéance est redemandé")
    void echeanceDuJetonDAcces() {
        google.repondre("/token", new Reponse(200, "{\"access_token\":\"court\",\"expires_in\":30}"));

        fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));
        fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));

        assertThat(google.vers("/token")).hasSize(2);
    }

    @Test
    @DisplayName("Google refuse le compte : échec définitif; Google en panne ou injoignable : temporaire")
    void jetonsRefuses() {
        google.repondre("/token", new Reponse(400, "{\"error\":\"invalid_grant\"}"), new Reponse(500, ""));

        assertThat(fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isEqualTo(new IssueDeSonnerie.Echec("FCM : jeton d'accès refusé par Google.", false));
        assertThat(fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isEqualTo(new IssueDeSonnerie.Echec("FCM injoignable.", true));
        google.close();
        PasserelleFcm sansReseau = passerelle(Clock.fixed(Instant.parse("2027-11-15T15:00:00Z"), ZoneOffset.UTC));
        assertThat(sansReseau.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isEqualTo(new IssueDeSonnerie.Echec("FCM injoignable.", true));
    }

    @Test
    @DisplayName("un envoi interrompu se dit temporaire et rend l'interruption au fil")
    void interrompu() {
        Thread.currentThread().interrupt();
        try {
            IssueDeSonnerie issue = fcm.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));
            assertThat(issue).isInstanceOf(IssueDeSonnerie.Echec.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("un compte de service illisible ou sans clé est refusé")
    void compteIllisible() {
        assertThatThrownBy(() -> PasserelleFcm.CompteDeService.lire("pas du json"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("illisible");
        assertThatThrownBy(() -> PasserelleFcm.CompteDeService.lire("{\"private_key\":\"rien\"}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("PEM");
        assertThatThrownBy(() -> JetonsSignes.clePrivee("-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----",
                "RSA")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("illisible");
        assertThatThrownBy(() -> JetonsSignes.clePrivee(null, "RSA")).isInstanceOf(IllegalArgumentException.class);
        assertThat(PasserelleFcm.CompteDeService.lire("{\"private_key\":" + tools.jackson.databind.node
                .StringNode.valueOf(Cles.pem(CLE)) + "}").adresseDesJetons())
                .isEqualTo(URI.create("https://oauth2.googleapis.com/token"));
    }
}
