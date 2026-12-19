package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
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
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * L'analyse antivirus des pièces jointes de bout en bout (critère 3.7, ADR-0094, Liquibase 135) : l'API réelle, la
 * vraie base, l'entrepôt sur Azurite et un {@code clamd} réel ({@code clamav/clamav}) en conteneur, sous la règle
 * « refuser les fichiers non analysés ». Un PDF sain entre, avec son verdict en base et à l'écran; le fichier d'essai
 * EICAR est refusé (422 rédigé) et la tentative est journalisée avec la signature trouvée.
 */
@AutoConfigureMockMvc
@DisplayName("Pièces jointes analysées par ClamAV réel, sur PostgreSQL et Azurite (critère 3.7, ADR-0094)")
class PiecesJointesAvecClamAvSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final byte[] PDF = "%PDF-1.7\nCompte rendu de visite".getBytes(StandardCharsets.UTF_8);
    @SuppressWarnings("resource")
    private static final GenericContainer<?> AZURITE = new GenericContainer<>(
            DockerImageName.parse("mcr.microsoft.com/azure-storage/azurite:3.33.0"))
            .withCommand("azurite-blob", "--blobHost", "0.0.0.0", "--skipApiVersionCheck", "--loose")
            .withExposedPorts(10000);
    @SuppressWarnings("resource")
    private static final GenericContainer<?> CLAMAV = new GenericContainer<>(DockerImageName.parse("clamav/clamav:1.4"))
            .withEnv("CLAMAV_NO_FRESHCLAMD", "true")
            .withExposedPorts(3310)
            .waitingFor(Wait.forLogMessage(".*socket found, clamd started.*", 1)
                    .withStartupTimeout(Duration.ofMinutes(5)));

    /**
     * Le fichier d'essai EICAR, construit à l'exécution à partir de fragments inversés pour n'apparaître en clair ni
     * dans le dépôt ni dans les classes. Même construction que {@code FichierDEssaiEicar} des essais de l'application,
     * dont l'archive d'essais n'est pas sur ce chemin de classes : les essais d'architecture l'analyseraient.
     */
    private static byte[] eicar() {
        StringBuilder chaine = new StringBuilder();
        List.of("$}7)CC7)^P(45XZP\\4[PA@%P!O5X", "-SURIVITNA-DRADNATS-RACIE", "*H+H$!ELIF-TSET")
                .forEach(fragment -> chaine.append(new StringBuilder(fragment).reverse()));
        return chaine.toString().getBytes(StandardCharsets.US_ASCII);
    }

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry proprietes) {
        AZURITE.start();
        CLAMAV.start();
        proprietes.add("telesoin.documents.entrepot",
                () -> "http://" + AZURITE.getHost() + ":" + AZURITE.getMappedPort(10000) + "/devstoreaccount1");
        proprietes.add("telesoin.documents.bac-a-sable", () -> "true");
        proprietes.add("telesoin.antivirus.clamav.hote", CLAMAV::getHost);
        proprietes.add("telesoin.antivirus.clamav.port", () -> CLAMAV.getMappedPort(3310));
        proprietes.add("telesoin.antivirus.si-non-analyse", () -> "REFUSER");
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
        String debut = "AVTR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String documents(IdentifiantEtablissement ici) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/categorie-de-piece-jointe"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asString().equals("DOCUMENT_CLINIQUE")) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("catégorie absente des semences : DOCUMENT_CLINIQUE");
    }

    private MockHttpServletResponse deposer(IdentifiantEtablissement ici, String usager, String categorie,
                                            String nom, byte[] contenu) throws Exception {
        return mvc.perform(comme(multipart("/api/dossier-sante/usagers/" + usager + "/pieces-jointes")
                        .file(new MockMultipartFile("fichier", nom, "application/pdf", contenu))
                        .param("categorie", categorie).param("titre", "Compte rendu"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT")).andReturn().getResponse();
    }

    @Test
    @DisplayName("un PDF sain entre avec le verdict SAIN; EICAR est refusé, rien n'est déposé, le journal le précise")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String usager = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("nam", nam(),
                        "nom", "Tremblay", "prenom", "Louise", "dateDeNaissance", "1948-03-12"))))
                .get("identifiant").asString();
        String documents = documents(ici);

        MockHttpServletResponse sain = deposer(ici, usager, documents, "compte-rendu.pdf", PDF);
        assertThat(sain.getStatus()).as(sain.getContentAsString()).isEqualTo(201);
        JsonNode vue = JSON.readTree(sain.getContentAsString(StandardCharsets.UTF_8));
        assertThat(vue.get("analyse").asString()).isEqualTo("SAIN");
        assertThat(jdbc.queryForObject("select verdict_analyse from piece_jointe where identifiant = ?",
                String.class, UUID.fromString(vue.get("identifiant").asString()))).isEqualTo("SAIN");

        MockHttpServletResponse infecte = deposer(ici, usager, documents, "eicar.pdf", eicar());
        assertThat(infecte.getStatus()).isEqualTo(422);
        assertThat(infecte.getContentAsString(StandardCharsets.UTF_8)).contains("menace");
        assertThat(lire(comme(get("/api/dossier-sante/usagers/" + usager + "/pieces-jointes"), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"))).hasSize(1);
        assertThat(jdbc.queryForList("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and acte = 'DEPOSER_UNE_PIECE_JOINTE' and not reussi", String.class, ici.code()))
                .singleElement().asString().startsWith("Fichier refusé par l'antivirus : MENACE (")
                .containsIgnoringCase("eicar");
    }
}
