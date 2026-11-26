package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.documents.BacASableAzurite;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.common.policy.RequestRetryOptions;
import com.azure.storage.common.policy.RetryPolicyType;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le dialogue de l'adaptateur Azure Blob avec un service qui <em>applique</em> l'immuabilité, simulé en local
 * (ADR-0134) : Azurite ne renvoie ni la propriété d'immuabilité du conteneur ni la politique de l'objet. Le simulateur
 * renvoie les en-têtes que documente l'API Blob ({@code x-ms-immutable-storage-with-versioning-enabled},
 * {@code x-ms-immutability-policy-mode}, {@code x-ms-immutability-policy-until-date}, {@code x-ms-creation-time}); qu'Azure
 * réel les renvoie pour une politique héritée du conteneur reste à constater sur l'abonnement (⛔).
 */
@DisplayName("Coffre des témoins Azure Blob, dialogue avec un service à immuabilité verrouillée (ADR-0134)")
class CoffreDesAncragesAzureBlobDialogueTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("CIUSSS-CN");
    private static final AncrageDuJournal TEMOIN = new AncrageDuJournal(ICI, NatureDAncrage.TETE,
            new TeteDeChaine(7, new Empreinte("ab".repeat(32))));
    private static final String CREATION = "Thu, 26 Nov 2026 12:00:00 GMT";

    private final List<String> requetes = new ArrayList<>();
    private int statutDuDepot = 201;
    private HttpServer serveur;

    private CoffreDesAncragesAzureBlob coffre(String mode, String echeance) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/", echange -> repondre(echange, mode, echeance));
        serveur.start();
        return new CoffreDesAncragesAzureBlob(new BlobServiceClientBuilder()
                .connectionString(BacASableAzurite.chaineDeConnexion("http://127.0.0.1:" + serveur.getAddress().getPort()
                        + "/" + BacASableAzurite.COMPTE))
                .retryOptions(new RequestRetryOptions(RetryPolicyType.FIXED, 1, 5, null, null, null))
                .buildClient().getBlobContainerClient("temoins"), new ImmuabiliteVerrouilleeAzure(Duration.ofDays(366)));
    }

    private void repondre(HttpExchange echange, String mode, String echeance) throws IOException {
        String methode = echange.getRequestMethod();
        requetes.add(methode + " " + echange.getRequestURI().getPath() + " " + echange.getRequestHeaders().getFirst("If-None-Match"));
        Map<String, String> entetes = Map.of("ETag", "\"0x1\"", "Last-Modified", CREATION, "x-ms-version", "2025-01-05");
        entetes.forEach(echange.getResponseHeaders()::add);
        if (echange.getRequestURI().getRawQuery() != null && echange.getRequestURI().getRawQuery().contains("restype=container")) {
            echange.getResponseHeaders().add("x-ms-immutable-storage-with-versioning-enabled", "true");
            echange.sendResponseHeaders(200, -1);
        } else if ("PUT".equals(methode)) {
            echange.getRequestBody().readAllBytes();
            echange.sendResponseHeaders(statutDuDepot, -1);
        } else {
            echange.getResponseHeaders().add("x-ms-blob-type", "BlockBlob");
            echange.getResponseHeaders().add("x-ms-creation-time", CREATION);
            echange.getResponseHeaders().add("x-ms-immutability-policy-mode", mode);
            echange.getResponseHeaders().add("x-ms-immutability-policy-until-date", echeance);
            echange.getResponseHeaders().add("Content-Length", "0");
            echange.sendResponseHeaders(200, -1);
        }
        echange.close();
    }

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    @Test
    @DisplayName("le témoin est déposé sans écrasement possible, puis relu verrouillé pour 366 jours : admis")
    void depotVerrouille() throws IOException {
        CoffreDesAncragesAzureBlob coffre = coffre("locked", "Sat, 27 Nov 2027 12:00:00 GMT");

        coffre.deposer(TEMOIN);

        assertThat(requetes).anySatisfy(requete -> assertThat(requete)
                .startsWith("PUT /devstoreaccount1/temoins/journal/CIUSSS-CN/TETE/7-" + "ab".repeat(32)).endsWith(" *"));
        assertThat(requetes).anyMatch(requete -> requete.startsWith("HEAD /devstoreaccount1/temoins/journal/"));
    }

    @Test
    @DisplayName("relu déverrouillé, ou verrouillé moins de 366 jours, le témoin n'atteste de rien : refus")
    void depotNonVerrouille() throws IOException {
        for (String[] cas : new String[][] {{"unlocked", "Sat, 27 Nov 2027 12:00:00 GMT"},
            {"locked", "Wed, 01 Dec 2026 12:00:00 GMT"}}) {
            CoffreDesAncragesAzureBlob coffre = coffre(cas[0], cas[1]);
            assertThatThrownBy(() -> coffre.deposer(TEMOIN)).as(cas[0]).isInstanceOf(CoffreDesAncragesInjoignable.class)
                    .hasMessageContaining("rétention verrouillée");
            arreter();
            serveur = null;
        }
    }

    @Test
    @DisplayName("un dépôt refusé pour une autre raison qu'un témoin déjà présent : le port le dit, avec le statut")
    void depotRefuse() throws IOException {
        statutDuDepot = 403;
        CoffreDesAncragesAzureBlob coffre = coffre("locked", "Sat, 27 Nov 2027 12:00:00 GMT");

        assertThatThrownBy(() -> coffre.deposer(TEMOIN)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("dépôt du témoin, statut 403");
        assertThat(requetes).noneMatch(requete -> requete.startsWith("HEAD"));
    }
}
