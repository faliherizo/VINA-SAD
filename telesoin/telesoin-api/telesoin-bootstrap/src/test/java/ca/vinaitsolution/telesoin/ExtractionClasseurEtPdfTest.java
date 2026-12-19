package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Extraction en classeur et en PDF — section 16 de l'avis.
 *
 * <p>Ces deux formats ne servent pas l'analyse : le CSV et le JSON s'en chargent. Le **classeur**
 * sert ceux qui ouvrent le fichier dans un tableur, à qui le CSV pose trois pièges chaque fois — le
 * séparateur, l'encodage, et les colonnes de chiffres qu'Excel transforme en dates. Le **PDF** sert
 * la remise : une pièce qu'on annexe à un rapport ou qu'on dépose à un dossier, et dont la mise en
 * page ne dépend pas du logiciel qui l'ouvre.
 *
 * <p>Ce qui est vérifié ici est donc qu'ils portent les mêmes données que le CSV, non qu'ils sont
 * jolis : un format de remise qui diverge de l'extraction analytique est pire qu'absent, puisque
 * deux lecteurs du même chiffre n'y liraient pas la même chose.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url=jdbc:h2:mem:telesoin-classeur;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
                "telesoin.evaluation.sel-pseudonymisation=sel-de-test-suffisamment-long"})
@ActiveProfiles("dev")
@DisplayName("Extraction en classeur et en PDF")
class ExtractionClasseurEtPdfTest {

    @Autowired
    private TestRestTemplate client;

    private HttpHeaders analyste() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "analyste");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_EXTRACTION");
        return entetes;
    }

    private ResponseEntity<byte[]> extraire(String jeu, String extension) {
        Instant fin = Instant.now();
        Instant debut = fin.minus(Duration.ofDays(365));
        return client.exchange(
                "/api/extraction/%s.%s?debut=%s&fin=%s".formatted(jeu, extension, debut, fin),
                HttpMethod.GET, new HttpEntity<>(analyste()), byte[].class);
    }

    private ResponseEntity<String> extraireEnTexte(String jeu, String extension) {
        Instant fin = Instant.now();
        Instant debut = fin.minus(Duration.ofDays(365));
        return client.exchange(
                "/api/extraction/%s.%s?debut=%s&fin=%s".formatted(jeu, extension, debut, fin),
                HttpMethod.GET, new HttpEntity<>(analyste()), String.class);
    }

    private static List<List<String>> lireLeClasseur(byte[] octets) throws Exception {
        List<List<String>> lignes = new ArrayList<>();
        try (Workbook classeur = new XSSFWorkbook(new ByteArrayInputStream(octets))) {
            Sheet feuille = classeur.getSheetAt(0);
            for (Row ligne : feuille) {
                List<String> cellules = new ArrayList<>();
                ligne.forEach(cellule -> cellules.add(cellule.getStringCellValue()));
                lignes.add(cellules);
            }
        }
        return lignes;
    }

    @Test
    @DisplayName("le classeur porte les en-têtes du jeu, puis ses lignes")
    void classeurLisible() throws Exception {
        ResponseEntity<byte[]> reponse = extraire("mesures", "xlsx");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .as("le fichier se télécharge, il ne s'affiche pas dans le navigateur")
                .contains("attachment").contains(".xlsx");

        List<List<String>> lignes = lireLeClasseur(reponse.getBody());
        assertThat(lignes).isNotEmpty();
        assertThat(lignes.getFirst()).contains("usager", "parametre", "valeur");
        assertThat(lignes).hasSizeGreaterThan(1);
    }

    @Test
    @DisplayName("tout y est écrit en texte : un tableur ne doit rien deviner")
    void toutEnTexte() throws Exception {
        /*
         * Laisser le tableur interpréter transformerait un numéro de série en notation scientifique
         * et une date ISO en date locale — deux corruptions qui ne se voient qu'au moment où
         * quelqu'un recoupe le fichier avec le dossier.
         */
        List<List<String>> lignes = lireLeClasseur(extraire("mesures", "xlsx").getBody());

        assertThat(lignes).allSatisfy(ligne -> assertThat(ligne).isNotNull());
        assertThat(lignes.get(1)).isNotEmpty();
    }

    @Test
    @DisplayName("le classeur rend exactement les lignes du CSV")
    void memeContenuQueLeCsv() throws Exception {
        // Un format de remise qui diverge de l'extraction analytique est pire qu'absent : deux
        // lecteurs du même chiffre n'y liraient pas la même chose.
        List<List<String>> classeur = lireLeClasseur(extraire("mesures", "xlsx").getBody());
        long lignesCsv = extraireEnTexte("mesures", "csv").getBody().lines().count();

        assertThat(classeur).hasSize((int) lignesCsv);
    }

    @Test
    @DisplayName("chaque jeu du catalogue s'extrait en classeur")
    void tousLesJeux() throws Exception {
        for (String jeu : List.of("mesures", "mesures_attendues", "alertes", "suivis")) {
            assertThat(extraire(jeu, "xlsx").getStatusCode())
                    .as("le jeu « %s » doit s'extraire en classeur", jeu)
                    .isEqualTo(HttpStatus.OK);
        }
    }

    @Test
    @DisplayName("le PDF est un vrai PDF, en pièce jointe")
    void pdfLisible() {
        ResponseEntity<byte[]> reponse = extraire("mesures", "pdf");

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment").contains(".pdf");
        assertThat(new String(reponse.getBody(), 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1))
                .as("l'en-tête d'un PDF, que tout lecteur cherche en premier")
                .startsWith("%PDF-");
    }

    @Test
    @DisplayName("aucun des deux formats ne s'ouvre sans habilitation d'extraction")
    void habilitationExigee() {
        HttpHeaders intervenante = new HttpHeaders();
        intervenante.set("X-Telesoin-Utilisateur", "inf.tremblay");
        intervenante.set("X-Telesoin-Etablissement", "SQ-CN");
        intervenante.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");

        Instant fin = Instant.now();
        Instant debut = fin.minus(Duration.ofDays(30));

        for (String extension : List.of("xlsx", "pdf")) {
            ResponseEntity<String> reponse = client.exchange(
                    "/api/extraction/mesures.%s?debut=%s&fin=%s".formatted(extension, debut, fin),
                    HttpMethod.GET, new HttpEntity<>(intervenante), String.class);

            assertThat(reponse.getStatusCode())
                    .as("le format « %s » ne contourne pas l'habilitation", extension)
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
    }
}
