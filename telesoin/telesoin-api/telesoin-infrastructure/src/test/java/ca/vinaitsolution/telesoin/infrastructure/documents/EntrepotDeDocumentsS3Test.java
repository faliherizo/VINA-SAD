package ca.vinaitsolution.telesoin.infrastructure.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.piecejointe.ContratDeLEntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le dialogue S3 de l'entrepôt de documents (ADR-0161) contre un simulateur local : le contrat du port — pagination
 * comprise, par pages de deux clés —, puis la signature, l'écriture conditionnelle, la garde du seau sans versions et
 * chaque refus. Le contrat est rejoué contre MinIO lui-même par {@code EntrepotDeDocumentsSurMinioTest}.
 */
@DisplayName("Entrepôt de documents S3 compatible, dialogue — contrat du port (ADR-0061, ADR-0161)")
class EntrepotDeDocumentsS3Test extends ContratDeLEntrepotDeDocuments {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());

    private SimulateurS3 stockage;
    private EntrepotDeDocumentsS3 entrepot;

    @BeforeEach
    void demarrer() throws IOException {
        stockage = new SimulateurS3();
        entrepot = entrepot(stockage.adresse());
    }

    @AfterEach
    void arreter() {
        stockage.close();
    }

    private static EntrepotDeDocumentsS3 entrepot(URI adresse) {
        return new EntrepotDeDocumentsS3(new EntrepotDeDocumentsS3.Reglages(adresse, SimulateurS3.SEAU,
                "ca-central-1", "documents", "documents-secret"), HTTP, Clock.systemUTC());
    }

    @Override
    protected EntrepotDeDocuments entrepot() {
        return entrepot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-S3-" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("le préfixe d'un établissement suit le conteneur Azure : minuscules, chiffres, traits d'union simples")
    void prefixe() {
        assertThat(EntrepotDeDocumentsS3.prefixe(new IdentifiantEtablissement("SQ-CN"))).isEqualTo("telesoin-sq-cn/");
        assertThat(EntrepotDeDocumentsS3.prefixe(new IdentifiantEtablissement("A__B.c-"))).isEqualTo("telesoin-a-b-c/");
    }

    @Test
    @DisplayName("chaque requête est signée AWS4 sous le compte d'accès; le dépôt est conditionnel")
    void signatureEtDepotConditionnel() {
        IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-SIG");
        UUID piece = UUID.randomUUID();

        entrepot.deposer(ici, LOUISE, piece, new byte[] {9});

        assertThat(stockage.requetes()).singleElement().asString()
                .startsWith("PUT /telesoin-documents/telesoin-sq-sig/" + LOUISE.valeur() + "/" + piece)
                .contains("AWS4-HMAC-SHA256 Credential=documents/");
        assertThatThrownBy(() -> entrepot.deposer(ici, LOUISE, piece, new byte[] {8}))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("ne s'écrase pas");
        assertThat(entrepot.lire(ici, LOUISE, piece)).containsExactly(9);
    }

    @Test
    @DisplayName("l'effacement parcourt toutes les pages de la liste, jeton de suite compris")
    void effacementSurPlusieursPages() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        for (int i = 0; i < 5; i++) {
            entrepot.deposer(ici, LOUISE, UUID.randomUUID(), new byte[] {(byte) i});
        }

        assertThat(entrepot.effacerLUsager(ici, LOUISE)).isEqualTo(5);
        assertThat(stockage.requetes()).filteredOn(requete -> requete.contains("continuation-token=")).hasSize(2);
        assertThat(entrepot.effacerLEtablissement(ici)).isZero();
    }

    @Test
    @DisplayName("un seau sans versions est admis; versionné ou suspendu, refusé; absent ou refusé, refusé")
    void gardeDuSeau() {
        entrepot.exigerLeSeau();

        stockage.versionnement("<VersioningConfiguration><Status>Enabled</Status></VersioningConfiguration>");
        assertThatThrownBy(entrepot::exigerLeSeau).isInstanceOf(EntrepotDeDocumentsInjoignable.class)
                .hasMessageContaining("versionné (Enabled)");
        stockage.versionnement("<VersioningConfiguration><Status>Suspended</Status></VersioningConfiguration>");
        assertThatThrownBy(entrepot::exigerLeSeau).hasMessageContaining("versionné (Suspended)");

        stockage.panne("GET /telesoin-documents?versioning", 403);
        assertThatThrownBy(entrepot::exigerLeSeau).isInstanceOf(EntrepotDeDocumentsInjoignable.class)
                .hasMessageContaining("introuvable ou refusé").hasMessageContaining("403");
    }

    @Test
    @DisplayName("dépôt, lecture, liste, présence ou effacement refusés : pannes nommées par leur geste")
    void refus() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID piece = UUID.randomUUID();
        entrepot.deposer(ici, LOUISE, piece, new byte[] {1});

        stockage.panne("PUT /", 500);
        assertThatThrownBy(() -> entrepot.deposer(ici, LOUISE, UUID.randomUUID(), new byte[] {1}))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("dépôt");
        stockage.panne("GET /telesoin-documents/", 500);
        assertThatThrownBy(() -> entrepot.lire(ici, LOUISE, piece)).hasMessageContaining("lecture");
        stockage.panne("GET /telesoin-documents?list-type", 500);
        assertThatThrownBy(() -> entrepot.effacerLEtablissement(ici)).hasMessageContaining("liste");
        stockage.panne("HEAD /", 500);
        assertThatThrownBy(() -> entrepot.effacerDesPieces(ici, LOUISE, Set.of(piece)))
                .hasMessageContaining("présence d'une pièce");
        stockage.panne("DELETE /", 500);
        assertThatThrownBy(() -> entrepot.effacerLUsager(ici, LOUISE)).hasMessageContaining("effacement");
    }

    @Test
    @DisplayName("une liste illisible est une panne, non une liste vide")
    void listeIllisible() {
        stockage.panne("GET /telesoin-documents?list-type", 200);
        assertThatThrownBy(() -> entrepot.effacerLEtablissement(nouvelEtablissement()))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("illisible");
    }

    @Test
    @DisplayName("un stockage injoignable est une panne nommée")
    void stockageInjoignable() {
        stockage.close();
        assertThatThrownBy(() -> entrepot.lire(nouvelEtablissement(), LOUISE, UUID.randomUUID()))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("ne répond pas");
    }

    @Test
    @DisplayName("un échange interrompu rend la main en gardant l'interruption")
    void echangeInterrompu() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> entrepot.lire(nouvelEtablissement(), LOUISE, UUID.randomUUID()))
                    .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("interrompu");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("les réglages ne disent jamais le secret du compte d'accès")
    void reglagesSansSecret() {
        assertThat(new EntrepotDeDocumentsS3.Reglages(URI.create("https://documents:9000"), "seau", "ca-central-1",
                "cle", "secret-x")).hasToString("Reglages[https://documents:9000, seau, ca-central-1]");
    }
}
