package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Profils et photos, par la voie HTTP.
 *
 * <p>Ce qui ne se voit qu'ici : l'envoi multipart, le type de la réponse, l'en-tête de cache, et le
 * refus d'un fichier qui n'est pas une image. Un test de cas d'utilisation reçoit des octets déjà
 * normalisés — il ne peut pas constater que le fichier a bien traversé la couche d'exposition, ni
 * que la photo ressort avec le bon type.
 *
 * <p>Le cas le plus important est celui du <strong>cache privé</strong> : une photo de profil est
 * une donnée personnelle, et un relais partagé n'a pas à en conserver de copie. Le défaut serait
 * invisible — la photo s'afficherait parfaitement.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-profils;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Profils par HTTP")
class ProfilsHttpTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private TestRestTemplate client;

    /** Identifiant du métier de ce code dans le référentiel de l'établissement (FONC-T03). */
    private String metier(String code) throws IOException {
        ResponseEntity<String> reponse = client.exchange("/api/referentiels/profession", HttpMethod.GET,
                new HttpEntity<>(entetes()), String.class);
        for (JsonNode valeur : JSON.readTree(reponse.getBody())) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError(code + " absent du référentiel des métiers");
    }

    private HttpHeaders entetes() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "inf.tremblay");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private static byte[] imagePng() throws IOException {
        BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = image.createGraphics();
        dessin.setColor(Color.GREEN);
        dessin.fillRect(0, 0, 400, 300);
        dessin.dispose();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "png", sortie);
        return sortie.toByteArray();
    }

    private ResponseEntity<String> envoyerLaPhoto(byte[] contenu, String nom) {
        HttpHeaders entetes = entetes();
        entetes.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> corps = new LinkedMultiValueMap<>();
        corps.add("fichier", new ByteArrayResource(contenu) {
            @Override
            public String getFilename() {
                return nom;
            }
        });

        return client.exchange("/api/profils/moi/photo", HttpMethod.POST,
                new HttpEntity<>(corps, entetes), String.class);
    }

    @Test
    @Order(1)
    @DisplayName("rend un profil par défaut tant que rien n'est renseigné")
    void profilParDefaut() {
        ResponseEntity<String> reponse = client.exchange("/api/profils/moi", HttpMethod.GET,
                new HttpEntity<>(entetes()), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).contains("\"nomAffichage\":\"inf.tremblay\"")
                .contains("\"avecPhoto\":false")
                // Rien de déclaré : la valeur générique semée par la migration 061 (« Autre »).
                .contains("\"libelleProfession\":\"Autre\"");
    }

    @Test
    @Order(2)
    @DisplayName("les métiers proposés viennent du référentiel de l'établissement, avec leurs attributs")
    void professions() {
        ResponseEntity<String> reponse = client.exchange("/api/referentiels/profession", HttpMethod.GET,
                new HttpEntity<>(entetes()), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).contains("INFIRMIERE").contains("Médecin")
                .contains("\"estSoignante\":\"true\"").contains("\"estGenerique\":\"true\"");
    }

    @Test
    @Order(3)
    @DisplayName("enregistre le nom et le métier, choisi par son identifiant")
    void decrire() throws IOException {
        ResponseEntity<String> ecriture = client.exchange("/api/profils/moi", HttpMethod.PUT,
                new HttpEntity<>("""
                        {"nomAffichage":"Julie Tremblay","profession":"%s",
                         "precision":"soins à domicile"}""".formatted(metier("INFIRMIERE")), entetes()), String.class);
        assertThat(ecriture.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<String> relecture = client.exchange("/api/profils/moi", HttpMethod.GET,
                new HttpEntity<>(entetes()), String.class);
        assertThat(relecture.getBody()).contains("Julie Tremblay")
                .contains("Infirmière ou infirmier — soins à domicile")
                .contains("\"profession\":\"" + metier("INFIRMIERE") + "\"");

        // Un code d'énumération n'est plus un métier : seul l'identifiant d'une valeur l'est.
        ResponseEntity<String> ancienCode = client.exchange("/api/profils/moi", HttpMethod.PUT,
                new HttpEntity<>("{\"nomAffichage\":\"Julie Tremblay\",\"profession\":\"INFIRMIERE\"}", entetes()),
                String.class);
        assertThat(ancienCode.getStatusCode().is4xxClientError()).isTrue();
    }

    @Test
    @Order(4)
    @DisplayName("accepte une image, la ré-encode et la sert avec un cache privé")
    void deposerEtServirLaPhoto() throws IOException {
        assertThat(envoyerLaPhoto(imagePng(), "portrait.png").getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<byte[]> photo = client.exchange("/api/profils/inf.tremblay/photo",
                HttpMethod.GET, new HttpEntity<>(entetes()), byte[].class);

        assertThat(photo.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(photo.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
        assertThat(photo.getBody()).isNotEmpty();

        // Cache privé : un relais partagé n'a pas à conserver une copie du visage d'un usager.
        assertThat(photo.getHeaders().getCacheControl()).contains("private");
    }

    @Test
    @Order(5)
    @DisplayName("refuse un fichier qui n'est pas une image, quel que soit son nom")
    void refuseUnFauxFichier() {
        byte[] faux = "Ceci n'est pas une image".getBytes(StandardCharsets.UTF_8);

        ResponseEntity<String> reponse = envoyerLaPhoto(faux, "portrait.png");

        // Le nom et le type déclarés sont des affirmations du client : seul le décodage établit
        // qu'il s'agissait d'une image.
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    @Order(6)
    @DisplayName("retire la photo, et ne la sert plus")
    void retirerLaPhoto() {
        ResponseEntity<String> retrait = client.exchange("/api/profils/moi/photo",
                HttpMethod.DELETE, new HttpEntity<>(entetes()), String.class);
        assertThat(retrait.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<byte[]> photo = client.exchange("/api/profils/inf.tremblay/photo",
                HttpMethod.GET, new HttpEntity<>(entetes()), byte[].class);
        assertThat(photo.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Order(7)
    @DisplayName("une personne sans photo n'en a pas")
    void photoAbsente() {
        ResponseEntity<byte[]> photo = client.exchange("/api/profils/inf.inconnue/photo",
                HttpMethod.GET, new HttpEntity<>(entetes()), byte[].class);

        assertThat(photo.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
