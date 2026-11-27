package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.infrastructure.securite.GardeDesAdressesSortantes.AdresseSortanteRefusee;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@DisplayName("Garde des adresses sortantes : SSRF de la fédération (TI-SSRF-01 à 03, ADR-0145)")
class GardeDesAdressesSortantesTest {

    private final AtomicInteger visitesDeLaCible = new AtomicInteger();
    private final AtomicInteger visitesDuRelais = new AtomicInteger();
    private HttpServer cible;
    private HttpServer relais;

    @AfterEach
    void arreter() {
        if (cible != null) {
            cible.stop(0);
        }
        if (relais != null) {
            relais.stop(0);
        }
    }

    private static InetAddress adresse(String texte) throws UnknownHostException {
        return InetAddress.getByName(texte);
    }

    private static GardeDesAdressesSortantes resolvantEn(String... adresses) {
        return new GardeDesAdressesSortantes(false, hote -> {
            InetAddress[] resolues = new InetAddress[adresses.length];
            for (int rang = 0; rang < adresses.length; rang++) {
                resolues[rang] = InetAddress.getByAddress(hote, adresse(adresses[rang]).getAddress());
            }
            return resolues;
        });
    }

    @ParameterizedTest(name = "{0} n'est pas publique")
    @ValueSource(strings = {"127.0.0.1", "127.8.9.10", "::1", "0.0.0.0", "169.254.169.254", "10.1.2.3", "172.16.0.1",
            "172.31.255.254", "192.168.1.1", "100.64.0.1", "100.127.255.254", "fd00::1", "fc12::5", "fe80::1",
            "224.0.0.1", "::ffff:127.0.0.1"})
    void nonPubliques(String texte) throws UnknownHostException {
        assertThat(GardeDesAdressesSortantes.nonPublique(adresse(texte))).isTrue();
    }

    @ParameterizedTest(name = "{0} est publique")
    @ValueSource(strings = {"8.8.8.8", "52.1.1.1", "100.63.255.255", "100.128.0.1", "172.32.0.1", "2001:4860::8888"})
    void publiques(String texte) throws UnknownHostException {
        assertThat(GardeDesAdressesSortantes.nonPublique(adresse(texte))).isFalse();
    }

    @Test
    @DisplayName("un nom qui se résout, même en partie, vers une adresse interne est refusé; un nom public passe")
    void resolution() {
        assertThatThrownBy(() -> resolvantEn("169.254.169.254").verifier(URI.create("https://metadonnees.exemple/")))
                .isInstanceOf(AdresseSortanteRefusee.class).hasMessageContaining("non publique");
        assertThatThrownBy(() -> resolvantEn("52.1.1.1", "10.0.0.7").verifier(URI.create("https://idp.exemple/")))
                .isInstanceOf(AdresseSortanteRefusee.class);
        assertThatCode(() -> resolvantEn("52.1.1.1").verifier(URI.create("https://idp.exemple/realms/x")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("hôte absent ou inconnu : refusé, sans dire pourquoi au-delà")
    void sansHote() {
        GardeDesAdressesSortantes garde = new GardeDesAdressesSortantes(false, hote -> {
            throw new UnknownHostException(hote);
        });
        assertThatThrownBy(() -> garde.verifier(URI.create("file:///etc/passwd")))
                .isInstanceOf(AdresseSortanteRefusee.class).hasMessageContaining("sans hôte");
        assertThatThrownBy(() -> garde.verifier(URI.create("https://inconnu.invalid/")))
                .isInstanceOf(AdresseSortanteRefusee.class).hasMessageContaining("inconnu");
    }

    @Test
    @DisplayName("en développement et en essai, les réseaux internes restent joignables")
    void permis() {
        GardeDesAdressesSortantes garde = new GardeDesAdressesSortantes(true, hote -> {
            throw new AssertionError("aucune résolution quand tout est permis");
        });
        assertThatCode(() -> garde.verifier(URI.create("http://127.0.0.1:8080/actuator/env")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("le client gardé ne joint jamais la boucle locale : la cible ne reçoit aucune requête")
    void clientGarde() throws IOException {
        demarrerLaCible();
        RestClient client = GardeDesAdressesSortantes.client(Duration.ofSeconds(5), false);
        assertThatThrownBy(() -> client.get().uri(adresseDe(cible) + "/.well-known/openid-configuration").retrieve()
                .body(String.class)).isInstanceOf(ResourceAccessException.class)
                .hasRootCauseInstanceOf(AdresseSortanteRefusee.class);
        assertThat(visitesDeLaCible).hasValue(0);
    }

    @Test
    @DisplayName("une redirection n'est jamais suivie : la cible désignée par la redirection n'est pas jointe")
    void redirectionNonSuivie() throws IOException {
        demarrerLaCible();
        relais = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        relais.createContext("/", echange -> {
            visitesDuRelais.incrementAndGet();
            echange.getResponseHeaders().add("Location", adresseDe(cible) + "/latest/meta-data/");
            echange.sendResponseHeaders(302, -1);
            echange.close();
        });
        relais.start();
        RestClient client = GardeDesAdressesSortantes.client(Duration.ofSeconds(5), true);

        ResponseEntity<String> reponse = client.get().uri(adresseDe(relais) + "/.well-known/openid-configuration")
                .retrieve().toEntity(String.class);

        assertThat(reponse.getStatusCode().value()).isEqualTo(302);
        assertThat(visitesDuRelais).hasValue(1);
        assertThat(visitesDeLaCible).hasValue(0);
    }

    private void demarrerLaCible() throws IOException {
        cible = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        cible.createContext("/", echange -> {
            visitesDeLaCible.incrementAndGet();
            byte[] corps = "{\"secret\":\"interne\"}".getBytes();
            echange.sendResponseHeaders(200, corps.length);
            echange.getResponseBody().write(corps);
            echange.close();
        });
        cible.start();
    }

    private static String adresseDe(HttpServer serveur) {
        return "http://127.0.0.1:" + serveur.getAddress().getPort();
    }
}
