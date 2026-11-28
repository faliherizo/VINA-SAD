package ca.vinaitsolution.telesoin.infrastructure.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cles.ContratDuServiceDeCles;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le dialogue de l'adaptateur OpenBao (ADR-0161) contre un simulateur local : le contrat du port, puis chaque chemin
 * que le vrai coffre ne produit pas à la demande — jeton révoqué, connexion refusée, statuts inattendus, réponse
 * illisible, coffre injoignable. Le contrat est rejoué contre OpenBao lui-même par {@code ServiceDeClesSurOpenBaoTest}.
 */
@DisplayName("Service de clés OpenBao, dialogue transit et AppRole — contrat du port (ADR-0060, ADR-0161)")
class ServiceDeClesOpenBaoTest extends ContratDuServiceDeCles {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private SimulateurOpenBao coffre;
    private ServiceDeClesOpenBao service;

    @BeforeEach
    void demarrer() throws IOException {
        coffre = new SimulateurOpenBao();
        service = service(coffre.adresse(), SimulateurOpenBao.SECRET, Clock.systemUTC());
    }

    @AfterEach
    void arreter() {
        coffre.close();
    }

    private static ServiceDeClesOpenBao service(URI adresse, String secret, Clock horloge) {
        return new ServiceDeClesOpenBao(new ClientOpenBao(new ClientOpenBao.Reglages(adresse, "approle",
                SimulateurOpenBao.ROLE, secret), HTTP, horloge), "transit");
    }

    @Override
    protected ServiceDeCles service() {
        return service;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-OB" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("le nom de clé au coffre est celui du coffre Azure : lettres, chiffres et traits d'union")
    void nomDeLaCle() {
        assertThat(ServiceDeClesOpenBao.nomDeLaCle(new IdentifiantEtablissement("SQ-CN"))).isEqualTo("telesoin-sq-cn");
        assertThat(ServiceDeClesOpenBao.nomDeLaCle(new IdentifiantEtablissement("ab_c.d"))).isEqualTo("telesoin-ab-c-d");
    }

    @Test
    @DisplayName("l'enveloppe nomme le montage, la clé et la version; la clé est créée non exportable, en AES-256-GCM")
    void enveloppeNommee() {
        IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-NOM");

        CleEnveloppee enveloppee = service.envelopper(ici, new byte[] {1, 2, 3});

        assertThat(enveloppee.versionDeCle()).isEqualTo("openbao:transit/telesoin-sq-nom/v1");
        assertThat(new String(enveloppee.octets(), StandardCharsets.UTF_8)).startsWith("vault:v1:");
        assertThat(ServiceDeClesOpenBao.TYPE_DE_CLE).isEqualTo("aes256-gcm96");
        assertThat(coffre.requetes()).extracting(requete -> requete.substring(0, requete.lastIndexOf(' ')))
                .containsSubsequence("GET /v1/transit/keys/telesoin-sq-nom", "POST /v1/transit/keys/telesoin-sq-nom",
                        "POST /v1/transit/encrypt/telesoin-sq-nom");
    }

    @Test
    @DisplayName("pivoter une clé encore absente la crée : sa première version est rendue")
    void pivoterSansCle() {
        assertThat(service.pivoter(new IdentifiantEtablissement("SQ-NEUF"))).isEqualTo("openbao:transit/telesoin-sq-neuf/v1");
    }

    @Test
    @DisplayName("détruire une clé absente, ou déjà détruite, ne lève pas : la destruction se rejoue")
    void destructionRejouee() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        service.detruire(ici);
        service.envelopper(ici, new byte[32]);
        service.detruire(ici);
        service.detruire(ici);
        assertThat(coffre.requetes()).filteredOn(requete -> requete.startsWith("DELETE")).hasSize(1);
    }

    @Test
    @DisplayName("une enveloppe d'un autre montage ou d'une clé voisine au nom proche est refusée sans appel au coffre")
    void cloisonnementAuNom() {
        IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-1");
        CleEnveloppee voisine = new CleEnveloppee("openbao:transit/telesoin-sq-10/v1", new byte[] {1});

        assertThatThrownBy(() -> service.desenvelopper(ici, voisine)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("n'appartient pas");
        assertThat(coffre.requetes()).isEmpty();
    }

    @Test
    @DisplayName("un jeton révoqué est remplacé par une nouvelle connexion, et l'appel rejoué une fois")
    void jetonRevoque() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        CleEnveloppee enveloppee = service.envelopper(ici, new byte[] {7});

        coffre.revoquerLeJeton();

        assertThat(service.desenvelopper(ici, enveloppee)).containsExactly(7);
        assertThat(coffre.connexions()).isEqualTo(2);
    }

    @Test
    @DisplayName("un jeton proche de son échéance est remplacé avant l'appel; un jeton sans échéance est gardé")
    void echeanceDuJeton() {
        MutableClock horloge = new MutableClock();
        ServiceDeClesOpenBao avecHorloge = service(coffre.adresse(), SimulateurOpenBao.SECRET, horloge);
        IdentifiantEtablissement ici = nouvelEtablissement();
        avecHorloge.envelopper(ici, new byte[] {1});
        horloge.avancer(3600);
        avecHorloge.envelopper(ici, new byte[] {2});
        assertThat(coffre.connexions()).isEqualTo(2);

        coffre.dureeDuJeton(0);
        horloge.avancer(3600);
        avecHorloge.envelopper(ici, new byte[] {3});
        horloge.avancer(10 * 3600);
        avecHorloge.envelopper(ici, new byte[] {4});
        assertThat(coffre.connexions()).isEqualTo(3);
    }

    @Test
    @DisplayName("une connexion AppRole refusée est une panne nommée, sans le secret")
    void connexionRefusee() {
        ServiceDeClesOpenBao mauvais = service(coffre.adresse(), "mauvais-secret", Clock.systemUTC());

        assertThatThrownBy(() -> mauvais.envelopper(nouvelEtablissement(), new byte[] {1}))
                .isInstanceOf(CoffreDeClesInjoignable.class).hasMessageContaining("AppRole")
                .hasMessageContaining("400").hasMessageNotContaining("mauvais-secret");
    }

    @Test
    @DisplayName("une connexion acceptée sans jeton est une panne, non un succès")
    void connexionSansJeton() {
        coffre.panne("POST /v1/auth/approle/login", 200, "{\"auth\":{}}");

        assertThatThrownBy(() -> service.envelopper(nouvelEtablissement(), new byte[] {1}))
                .isInstanceOf(CoffreDeClesInjoignable.class).hasMessageContaining("AppRole");
    }

    @Test
    @DisplayName("lecture de clé, création, enveloppe, rotation ou suppression refusées : pannes nommées par leur geste")
    void statutsInattendus() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String cle = ServiceDeClesOpenBao.nomDeLaCle(ici);

        coffre.panne("GET /v1/transit/keys/" + cle, 500, "");
        assertThatThrownBy(() -> service.envelopper(ici, new byte[] {1})).isInstanceOf(CoffreDeClesInjoignable.class)
                .hasMessageContaining("lecture de la clé").hasMessageContaining("500");

        coffre.panne("POST /v1/transit/keys/" + cle, 503, "");
        assertThatThrownBy(() -> service.envelopper(ici, new byte[] {1})).hasMessageContaining("création de la clé");

        coffre.panne("POST /v1/transit/encrypt/" + cle, 500, "");
        assertThatThrownBy(() -> service.envelopper(ici, new byte[] {1})).hasMessageContaining("enveloppe");

        coffre.panne("POST /v1/transit/keys/" + cle + "/rotate", 500, "");
        assertThatThrownBy(() -> service.pivoter(ici)).hasMessageContaining("rotation");

        coffre.panne("POST /v1/transit/keys/" + cle + "/config", 500, "");
        assertThatThrownBy(() -> service.detruire(ici)).hasMessageContaining("permission de suppression");

        coffre.panne("DELETE /v1/transit/keys/" + cle, 500, "");
        assertThatThrownBy(() -> service.detruire(ici)).hasMessageContaining("suppression");
    }

    @Test
    @DisplayName("la lecture qui suit une rotation refusée est une panne nommée")
    void lectureApresRotation() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        service.envelopper(ici, new byte[] {1});
        // La première lecture (existence de la clé) passe; la seconde, celle de la version courante, échoue.
        coffre.panneApres("GET /v1/transit/keys/" + ServiceDeClesOpenBao.nomDeLaCle(ici), 1, 500, "");

        assertThatThrownBy(() -> service.pivoter(ici)).isInstanceOf(CoffreDeClesInjoignable.class)
                .hasMessageContaining("lecture de la clé");
    }

    @Test
    @DisplayName("une enveloppe sans version, ou une réponse illisible, est une panne et non une clé")
    void reponsesIllisibles() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String cle = ServiceDeClesOpenBao.nomDeLaCle(ici);
        service.envelopper(ici, new byte[] {1});

        coffre.panne("POST /v1/transit/encrypt/" + cle, 200, "{\"data\":{\"ciphertext\":\"sans-version\"}}");
        assertThatThrownBy(() -> service.envelopper(ici, new byte[] {1})).isInstanceOf(CoffreDeClesInjoignable.class)
                .hasMessageContaining("sans version");

        coffre.panne("POST /v1/transit/encrypt/" + cle, 200, "{pas du json");
        assertThatThrownBy(() -> service.envelopper(ici, new byte[] {1})).isInstanceOf(CoffreDeClesInjoignable.class)
                .hasMessageContaining("illisible");
    }

    @Test
    @DisplayName("un désenveloppement refusé alors que la clé existe est une panne, non une destruction")
    void desenveloppementRefuse() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        CleEnveloppee enveloppee = service.envelopper(ici, new byte[] {1});
        coffre.panne("POST /v1/transit/decrypt/" + ServiceDeClesOpenBao.nomDeLaCle(ici), 500, "");

        assertThatThrownBy(() -> service.desenvelopper(ici, enveloppee)).isInstanceOf(CoffreDeClesInjoignable.class)
                .isNotInstanceOf(CleDetruite.class).hasMessageContaining("désenveloppe");
    }

    @Test
    @DisplayName("un coffre injoignable est une panne nommée")
    void coffreInjoignable() {
        coffre.close();
        assertThatThrownBy(() -> service.envelopper(nouvelEtablissement(), new byte[] {1}))
                .isInstanceOf(CoffreDeClesInjoignable.class).hasMessageContaining("ne répond pas");
    }

    @Test
    @DisplayName("un échange interrompu rend la main en gardant l'interruption")
    void echangeInterrompu() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> service.envelopper(nouvelEtablissement(), new byte[] {1}))
                    .isInstanceOf(CoffreDeClesInjoignable.class).hasMessageContaining("interrompu");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("les réglages ne disent jamais le secret AppRole")
    void reglagesSansSecret() {
        assertThat(new ClientOpenBao.Reglages(URI.create("https://cles:8200"), "approle", "role", "secret-x"))
                .hasToString("Reglages[https://cles:8200, approle]");
    }

    /** Une horloge qu'on avance à la main. */
    private static final class MutableClock extends Clock {
        private Instant maintenant = Instant.parse("2026-11-27T12:00:00Z");

        void avancer(long secondes) {
            maintenant = maintenant.plusSeconds(secondes);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }
}
