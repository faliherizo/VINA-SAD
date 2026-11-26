package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le dialogue S3 de l'adaptateur, contre un simulateur local : signature, verrou exigé, dépôt idempotent, relecture
 * des versions par pages. Le comportement d'un vrai coffre à verrou est éprouvé par {@code AncrageDuJournalSurMinioTest}.
 */
@DisplayName("Coffre des témoins du journal, dialogue S3 (Devis 16.14, ADR-0115)")
class CoffreDesAncragesS3Test {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("CIUSSS-CN");
    private static final String EMPREINTE = "ab".repeat(32);
    private static final String VERROU = "<ObjectLockConfiguration><ObjectLockEnabled>Enabled</ObjectLockEnabled><Rule>"
            + "<DefaultRetention><Mode>COMPLIANCE</Mode><Days>400</Days></DefaultRetention></Rule></ObjectLockConfiguration>";

    private record Reponse(int statut, String corps) {
    }

    private final List<String> requetes = new ArrayList<>();
    private HttpServer serveur;

    private CoffreDesAncragesS3 coffre(Function<HttpExchange, Reponse> simulateur) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/", echange -> {
            requetes.add(echange.getRequestMethod() + " " + echange.getRequestURI() + " "
                    + echange.getRequestHeaders().getFirst("Authorization"));
            Reponse reponse = simulateur.apply(echange);
            byte[] corps = reponse.corps().getBytes(StandardCharsets.UTF_8);
            echange.sendResponseHeaders(reponse.statut(), "HEAD".equals(echange.getRequestMethod()) || corps.length == 0
                    ? -1 : corps.length);
            if (corps.length > 0 && !"HEAD".equals(echange.getRequestMethod())) {
                echange.getResponseBody().write(corps);
            }
            echange.close();
        });
        serveur.start();
        return new CoffreDesAncragesS3(new CoffreDesAncragesS3.Reglages(
                URI.create("http://127.0.0.1:" + serveur.getAddress().getPort()), "temoins", "ca-central-1", "cle",
                "secret", Duration.ofDays(366)), HttpClient.newHttpClient(),
                Clock.fixed(Instant.parse("2026-11-25T12:00:00Z"), ZoneOffset.UTC));
    }

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    private static AncrageDuJournal temoin(long rang) {
        return new AncrageDuJournal(ICI, NatureDAncrage.TETE, new TeteDeChaine(rang, new Empreinte(EMPREINTE)));
    }

    private static Reponse verrouOu(HttpExchange echange, Reponse sinon) {
        return echange.getRequestURI().toString().contains("object-lock") ? new Reponse(200, VERROU) : sinon;
    }

    @Test
    @DisplayName("un témoin absent est déposé sous sa clé, signé; présent, il n'est pas redéposé")
    void depot() throws IOException {
        boolean[] present = {false};
        CoffreDesAncragesS3 coffre = coffre(echange -> verrouOu(echange, switch (echange.getRequestMethod()) {
            case "HEAD" -> new Reponse(present[0] ? 200 : 404, "");
            case "PUT" -> {
                present[0] = true;
                yield new Reponse(200, "");
            }
            default -> new Reponse(400, "");
        }));

        coffre.deposer(temoin(7));
        coffre.deposer(temoin(7));

        assertThat(coffre.estConfigure()).isTrue();
        assertThat(requetes).filteredOn(requete -> requete.startsWith("PUT")).singleElement().asString()
                .contains("/temoins/journal/CIUSSS-CN/TETE/7-" + EMPREINTE)
                .contains("AWS4-HMAC-SHA256 Credential=cle/20261125/ca-central-1/s3/aws4_request")
                .contains("SignedHeaders=host;x-amz-content-sha256;x-amz-date");
    }

    @Test
    @DisplayName("sans verrou COMPLIANCE assez long, rien n'est déposé")
    void verrouExige() throws IOException {
        for (String verrou : List.of(VERROU.replace("COMPLIANCE", "GOVERNANCE"), VERROU.replace("400", "30"),
                "<ObjectLockConfiguration/>")) {
            requetes.clear();
            CoffreDesAncragesS3 coffre = coffre(echange -> new Reponse(200, verrou));
            assertThatThrownBy(() -> coffre.deposer(temoin(1))).isInstanceOf(CoffreDesAncragesInjoignable.class)
                    .hasMessageContaining("COMPLIANCE");
            assertThat(requetes).noneMatch(requete -> requete.startsWith("PUT"));
            serveur.stop(0);
        }
        String enAnnees = VERROU.replace("<Days>400</Days>", "<Years>2</Years>");
        CoffreDesAncragesS3 coffre = coffre(echange -> echange.getRequestURI().toString().contains("object-lock")
                ? new Reponse(200, enAnnees) : new Reponse(200, ""));
        coffre.deposer(temoin(1));
        assertThat(requetes).noneMatch(requete -> requete.startsWith("PUT"));
    }

    @Test
    @DisplayName("la relecture parcourt les versions page après page, et ignore ce qui n'est pas un témoin")
    void relectureParPages() throws IOException {
        String page1 = "<ListVersionsResult><IsTruncated>true</IsTruncated><NextKeyMarker>journal/CIUSSS-CN/TETE/2-"
                + EMPREINTE + "</NextKeyMarker><NextVersionIdMarker>v 2</NextVersionIdMarker>"
                + "<Version><Key>journal/CIUSSS-CN/TETE/2-" + EMPREINTE + "</Key></Version>"
                + "<DeleteMarker><Key>journal/CIUSSS-CN/TETE/3-" + EMPREINTE + "</Key></DeleteMarker>"
                + "<Version><Key>journal/CIUSSS-CN/autre-chose</Key></Version></ListVersionsResult>";
        String page2 = "<ListVersionsResult><IsTruncated>false</IsTruncated>"
                + "<Version><Key>journal/CIUSSS-CN/EPURATION/1-" + EMPREINTE + "</Key></Version>"
                + "<Version><Key>journal/CIUSSS-CN/TETE/2-" + EMPREINTE + "</Key></Version></ListVersionsResult>";
        CoffreDesAncragesS3 coffre = coffre(echange -> new Reponse(200,
                echange.getRequestURI().getRawQuery().contains("key-marker") ? page2 : page1));

        List<AncrageDuJournal> temoins = coffre.deposes(ICI);

        assertThat(temoins).containsExactly(temoin(2),
                new AncrageDuJournal(ICI, NatureDAncrage.EPURATION, new TeteDeChaine(1, new Empreinte(EMPREINTE))));
        assertThat(requetes.get(0)).contains("?prefix=journal%2FCIUSSS-CN%2F&versions=");
        assertThat(requetes.get(1)).contains("version-id-marker=v%202");
    }

    @Test
    @DisplayName("une page tronquée sans marque de version se poursuit par la clé seule")
    void suiteSansVersion() throws IOException {
        int[] appels = {0};
        CoffreDesAncragesS3 coffre = coffre(echange -> new Reponse(200, appels[0]++ == 0
                ? "<ListVersionsResult><IsTruncated>true</IsTruncated></ListVersionsResult>"
                : "<ListVersionsResult/>"));

        assertThat(coffre.deposes(ICI)).isEmpty();
        assertThat(requetes.get(1)).contains("&key-marker= ").doesNotContain("version-id-marker");
    }

    @Test
    @DisplayName("un refus, une réponse illisible ou un coffre éteint ne passent jamais pour une preuve")
    void pannes() throws IOException {
        CoffreDesAncragesS3 refuse = coffre(echange -> new Reponse(403, "<Error/>"));
        assertThatThrownBy(() -> refuse.deposes(ICI)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("statut 403");
        serveur.stop(0);

        CoffreDesAncragesS3 illisible = coffre(echange -> new Reponse(200, "pas du XML"));
        assertThatThrownBy(() -> illisible.deposes(ICI)).hasMessageContaining("illisible");
        serveur.stop(0);

        CoffreDesAncragesS3 depotRefuse = coffre(echange -> verrouOu(echange,
                new Reponse("PUT".equals(echange.getRequestMethod()) ? 500 : 404, "")));
        assertThatThrownBy(() -> depotRefuse.deposer(temoin(1))).hasMessageContaining("dépôt du témoin");
        serveur.stop(0);

        assertThatThrownBy(() -> illisible.deposes(ICI)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("ne répond pas");
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> illisible.deposes(ICI)).hasMessageContaining("interrompu");
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("sans coffre configuré, tout geste le dit; un algorithme absent est une panne nommée")
    void absentEtPrimitive() {
        CoffreDesAncragesAbsent absent = new CoffreDesAncragesAbsent();
        assertThat(absent.estConfigure()).isFalse();
        assertThatThrownBy(() -> absent.deposer(temoin(1))).isInstanceOf(CoffreDesAncragesInjoignable.class);
        assertThatThrownBy(() -> absent.deposes(ICI)).isInstanceOf(CoffreDesAncragesInjoignable.class);
        assertThatThrownBy(() -> SignatureAws4.primitive(() -> {
            throw new java.security.NoSuchAlgorithmException("absent");
        })).isInstanceOf(IllegalStateException.class).hasMessageContaining("absent de la JVM");
    }
}
