package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SimulateurDeVoie.Reponse;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SimulateurDeVoie.Requete;
import tools.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La voie APNs VoIP face à un simulateur fidèle au contrat public d'Apple (US-634) : JWT ES256 du fournisseur
 * vérifiable, réutilisé moins d'une heure; en-têtes « voip », sujet du paquet, priorité, échéance et regroupement; et
 * chaque réponse traduite en issue.
 */
@DisplayName("Passerelle APNs VoIP : contrat du port et API du fournisseur (US-634)")
class PasserelleApnsVoipTest implements ContratDeLaPasserelleDeSonnerie {

    private static final KeyPair CLE = Cles.ec();
    private static final String INSCRIT = "a1".repeat(32);
    private static final String DESINSCRIT = "d0".repeat(32);

    private final SimulateurDeVoie apple = new SimulateurDeVoie();
    private final AtomicReference<Instant> maintenant = new AtomicReference<>(MAINTENANT);
    private final Clock horloge = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant.get();
        }
    };
    private final PasserelleApnsVoip apns = new PasserelleApnsVoip(apple.adresse(),
            new PasserelleApnsVoip.Fournisseur("EQUIPE1234", "CLE9876543", "ca.vinaitsolution.telesoin",
                    PasserelleApnsVoip.cle(Cles.pem(CLE))), HttpClient.newHttpClient(), horloge);

    PasserelleApnsVoipTest() {
        apple.repondre("/3/device/" + INSCRIT, new Reponse(200, ""));
        apple.repondre("/3/device/" + DESINSCRIT, new Reponse(410, "{\"reason\":\"Unregistered\",\"timestamp\":1}"));
    }

    @AfterEach
    void arreter() {
        apple.close();
    }

    @Override
    public PasserelleDeSonnerie passerelle() {
        return apns;
    }

    @Override
    public VoieDeSonnerie voieAttendue() {
        return VoieDeSonnerie.APNS_VOIP;
    }

    @Override
    public JetonDeSonnerie appareilInscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, INSCRIT);
    }

    @Override
    public JetonDeSonnerie appareilDesinscrit() {
        return new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, DESINSCRIT);
    }

    @Override
    public Map<String, String> derniereChargeRecue() {
        try {
            JsonNode corps = Cles.json(apple.recues.getLast().corps());
            Map<String, String> charge = new HashMap<>();
            corps.properties().forEach(entree -> {
                if (!"aps".equals(entree.getKey())) {
                    charge.put(entree.getKey(), entree.getValue().asString());
                }
            });
            return charge;
        } catch (Exception illisible) {
            throw new AssertionError(illisible);
        }
    }

    @Test
    @DisplayName("en-têtes du type « voip » : sujet du paquet, priorité 10, échéance et regroupement par appel")
    void entetes() throws Exception {
        apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));

        Requete requete = apple.recues.getLast();
        assertThat(requete.methode()).isEqualTo("POST");
        assertThat(requete.chemin()).isEqualTo("/3/device/" + INSCRIT);
        assertThat(requete.entete("apns-push-type")).isEqualTo("voip");
        assertThat(requete.entete("apns-topic")).isEqualTo("ca.vinaitsolution.telesoin.voip");
        assertThat(requete.entete("apns-priority")).isEqualTo("10");
        assertThat(requete.entete("apns-expiration")).isEqualTo(String.valueOf(MAINTENANT.plusSeconds(120)
                .getEpochSecond()));
        assertThat(requete.entete("apns-collapse-id")).isEqualTo(APPEL.toString());
        assertThat(Cles.json(requete.corps()).path("aps").isObject()).isTrue();
    }

    @Test
    @DisplayName("le JWT ES256 porte l'équipe et la clé; il sert moins d'une heure, puis se renouvelle")
    void jwt() throws Exception {
        apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER));
        maintenant.set(MAINTENANT.plusSeconds(49 * 60));
        apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.TAIRE));
        maintenant.set(MAINTENANT.plus(PasserelleApnsVoip.VIE_DU_JWT));
        apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.TAIRE));

        String premier = apple.recues.get(0).entete("authorization");
        assertThat(apple.recues.get(1).entete("authorization")).isEqualTo(premier);
        assertThat(apple.recues.get(2).entete("authorization")).isNotEqualTo(premier);
        JsonNode[] jwt = Cles.verifier(premier.substring("bearer ".length()), CLE.getPublic(),
                "SHA256withECDSAinP1363Format");
        assertThat(jwt[0].path("alg").asString()).isEqualTo("ES256");
        assertThat(jwt[0].path("kid").asString()).isEqualTo("CLE9876543");
        assertThat(jwt[1].path("iss").asString()).isEqualTo("EQUIPE1234");
        assertThat(jwt[1].path("iat").asLong()).isEqualTo(MAINTENANT.getEpochSecond());
    }

    @Test
    @DisplayName("400 BadDeviceToken : périmé; ExpiredProviderToken : temporaire et JWT renouvelé; 429, 500 : temporaires; autre 400 : définitif")
    void reponses() {
        apple.repondre("/3/device/" + INSCRIT,
                new Reponse(400, "{\"reason\":\"BadDeviceToken\"}"),
                new Reponse(403, "{\"reason\":\"ExpiredProviderToken\"}"),
                new Reponse(429, "{\"reason\":\"TooManyRequests\"}"),
                new Reponse(500, ""),
                new Reponse(400, "{\"reason\":\"BadTopic\"}"));
        SignalDeSonnerie sonner = signal(SignalDeSonnerie.Geste.SONNER);

        assertThat(apns.pousser(appareilInscrit(), sonner)).isInstanceOf(IssueDeSonnerie.JetonPerime.class);
        assertThat(apns.pousser(appareilInscrit(), sonner))
                .isEqualTo(new IssueDeSonnerie.Echec("APNs : jeton du fournisseur périmé, renouvelé.", true));
        assertThat(apns.pousser(appareilInscrit(), sonner))
                .isEqualTo(new IssueDeSonnerie.Echec("APNs : 429 TooManyRequests", true));
        assertThat(apns.pousser(appareilInscrit(), sonner)).isEqualTo(new IssueDeSonnerie.Echec("APNs : 500 ", true));
        assertThat(apns.pousser(appareilInscrit(), sonner))
                .isEqualTo(new IssueDeSonnerie.Echec("APNs : 400 BadTopic", false));
        assertThat(apple.recues.get(2).entete("authorization"))
                .as("JWT renouvelé après ExpiredProviderToken")
                .isNotEqualTo(apple.recues.get(1).entete("authorization"));
    }

    @Test
    @DisplayName("APNs injoignable ou envoi interrompu : temporaire")
    void injoignable() {
        apple.close();
        assertThat(apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                .isEqualTo(new IssueDeSonnerie.Echec("APNs injoignable.", true));
        Thread.currentThread().interrupt();
        try {
            assertThat(apns.pousser(appareilInscrit(), signal(SignalDeSonnerie.Geste.SONNER)))
                    .isInstanceOf(IssueDeSonnerie.Echec.class);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("une clé .p8 illisible est refusée; une clé RSA ne signe pas un JWT ES256")
    void cleIllisible() {
        assertThatThrownBy(() -> PasserelleApnsVoip.cle("rien")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> JetonsSignes.jwt("ES256", Map.of(), Map.of(), Cles.rsa().getPrivate()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("ES256");
    }
}
