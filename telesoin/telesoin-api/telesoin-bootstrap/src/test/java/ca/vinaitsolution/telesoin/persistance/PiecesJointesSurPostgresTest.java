package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Pièces jointes de bout en bout (critère 3.7, ADR-0061, Liquibase 105) : l'API réelle, la vraie base et l'entrepôt
 * Azure Blob sur son bac à sable Azurite. Le contenu arrive chiffré à l'entrepôt; le service de clés est ici un
 * double qui n'enveloppe pas — il est éprouvé contre son propre bac à sable (ServiceDeClesAzureKeyVaultTest).
 */
@AutoConfigureMockMvc
@DisplayName("Pièces jointes sur PostgreSQL et Azurite (critère 3.7, Liquibase 105)")
class PiecesJointesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final byte[] PDF = "%PDF-1.7\nRésumé d'hospitalisation de Louise".getBytes(StandardCharsets.UTF_8);
    @SuppressWarnings("resource")
    private static final GenericContainer<?> AZURITE = new GenericContainer<>(
            DockerImageName.parse("mcr.microsoft.com/azure-storage/azurite:3.33.0"))
            .withCommand("azurite-blob", "--blobHost", "0.0.0.0", "--skipApiVersionCheck", "--loose")
            .withExposedPorts(10000);

    @DynamicPropertySource
    static void entrepot(DynamicPropertyRegistry proprietes) {
        AZURITE.start();
        proprietes.add("telesoin.documents.entrepot",
                () -> "http://" + AZURITE.getHost() + ":" + AZURITE.getMappedPort(10000) + "/devstoreaccount1");
        proprietes.add("telesoin.documents.bac-a-sable", () -> "true");
    }

    /** Un service de clés qui n'enveloppe pas : l'enveloppe est éprouvée ailleurs, sur son bac à sable. */
    @TestConfiguration
    static class ClesDEssai {
        @Bean
        @Primary
        ServiceDeCles serviceDeClesDEssai() {
            return new ServiceDeCles() {
                @Override
                public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
                    return new CleEnveloppee("essai/" + etablissement.code(), cleDeDonnees);
                }

                @Override
                public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
                    return cle.octets();
                }

                @Override
                public String pivoter(IdentifiantEtablissement etablissement) {
                    return "essai/" + etablissement.code();
                }

                @Override
                public void detruire(IdentifiantEtablissement etablissement) {
                    // Rien à détruire : aucune clé n'est créée.
                }
            };
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntrepotDeDocuments entrepot;

    private static AbstractMockHttpServletRequestBuilder<?> comme(AbstractMockHttpServletRequestBuilder<?> requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role);
    }

    private JsonNode lire(AbstractMockHttpServletRequestBuilder<?> requete) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private static String nam() {
        String debut = "PJTR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String categorie(IdentifiantEtablissement ici, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/categorie-de-piece-jointe"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("catégorie absente des semences : " + code);
    }

    private MockHttpServletResponse deposer(IdentifiantEtablissement ici, String usager, String categorie,
                                            byte[] contenu, String role) throws Exception {
        return mvc.perform(comme(multipart("/api/dossier-sante/usagers/" + usager + "/pieces-jointes")
                        .file(new MockMultipartFile("fichier", "resume.pdf", "application/pdf", contenu))
                        .param("categorie", categorie).param("titre", "Résumé de sortie"), ici, "inf.essai", role))
                .andReturn().getResponse();
    }

    @Test
    @DisplayName("déposer, lister, télécharger à l'identique, retirer; le contenu est chiffré à l'entrepôt")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("nam", nam(),
                        "nom", "Tremblay", "prenom", "Louise", "dateDeNaissance", "1948-03-12"))))
                .get("identifiant").asString();
        String documents = categorie(ici, "DOCUMENT_CLINIQUE");

        MockHttpServletResponse depot = deposer(ici, louise, documents, PDF, "ROLE_TS_INTERVENANT");
        assertThat(depot.getStatus()).as(depot.getContentAsString()).isEqualTo(201);
        String piece = JSON.readTree(depot.getContentAsString(StandardCharsets.UTF_8)).get("identifiant").asString();

        byte[] stocke = entrepot.lire(ici, new IdentifiantUsager(UUID.fromString(louise)), UUID.fromString(piece));
        assertThat(new String(stocke, StandardCharsets.ISO_8859_1)).startsWith("TSC1").doesNotContain("Louise");
        assertThat(lire(comme(get("/api/dossier-sante/usagers/" + louise + "/pieces-jointes"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).hasSize(1);
        MockHttpServletResponse contenu = mvc.perform(comme(get("/api/dossier-sante/usagers/" + louise
                + "/pieces-jointes/" + piece + "/contenu"), ici, "inf.essai", "ROLE_TS_INTERVENANT"))
                .andReturn().getResponse();
        assertThat(contenu.getContentAsByteArray()).isEqualTo(PDF);
        assertThat(contenu.getHeader("Content-Disposition")).startsWith("attachment");
        assertThat(contenu.getHeader("Cache-Control")).isEqualTo("no-store");

        // L'export de l'établissement verse la pièce en clair, à côté de la table qui la décrit.
        byte[] archive = mvc.perform(comme(get("/api/administration/donnees/export"), ici, "admin.essai",
                "ROLE_TS_ADMINISTRATION")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        java.util.Map<String, byte[]> paquet = new java.util.HashMap<>();
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(
                new java.io.ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (var entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                paquet.put(entree.getName(), zip.readAllBytes());
            }
        }
        assertThat(paquet.get("pieces-jointes/" + louise + "/" + piece + "-resume.pdf")).isEqualTo(PDF);

        assertThat(lire(comme(post("/api/dossier-sante/usagers/" + louise + "/pieces-jointes/" + piece + "/retrait"),
                ici, "inf.essai", "ROLE_TS_INTERVENANT").contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Mauvais usager\"}")).get("retiree").asBoolean()).isTrue();
        mvc.perform(comme(get("/api/dossier-sante/usagers/" + louise + "/pieces-jointes/" + piece + "/contenu"), ici,
                "inf.essai", "ROLE_TS_INTERVENANT")).andExpect(status().isUnprocessableEntity());
        assertThatThrownBy(() -> jdbc.update("update piece_jointe set titre = 'x' where identifiant = ?",
                UUID.fromString(piece))).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("un format non reconnu est refusé; le pilotage ne dépose pas; un usager inconnu est introuvable")
    void refus() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String documents = categorie(ici, "DOCUMENT_CLINIQUE");
        String inconnu = UUID.randomUUID().toString();

        assertThat(deposer(ici, inconnu, documents, PDF, "ROLE_TS_INTERVENANT").getStatus()).isEqualTo(404);
        assertThat(deposer(ici, inconnu, documents, PDF, "ROLE_TS_PILOTAGE").getStatus()).isEqualTo(403);
        assertThat(deposer(ici, inconnu, documents, "MZ exécutable".getBytes(StandardCharsets.ISO_8859_1),
                "ROLE_TS_INTERVENANT").getStatus()).isIn(404, 422);
    }
}
