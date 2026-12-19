package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.ReglesMinimalesFhirR4;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot B4 — critère 3.8 du Devis (ADR-0054), de bout en bout sur la vraie base : un dossier peuplé (note et
 * son addenda, fiches de formulaire et leur correction, historique de la fiche), exporté par le pilotage;
 * l'archive relue, chaque empreinte du manifeste recalculée, la rubrique que le pilotage ne peut pas lire
 * exclue et dite; refus sans la permission, introuvable d'un autre établissement; chaque tentative au journal.
 */
@AutoConfigureMockMvc
@DisplayName("Export complet du dossier d'un usager sur PostgreSQL (critère 3.8)")
class ExportDuDossierSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String PILOTE = "essai.export.pilote";
    private static final String PILOTE_FHIR = "essai.export.fhir";
    private static final String LOUISE_DE_LA_DEMONSTRATION = "11111111-1111-4111-8111-111111111111";
    private static final String EXEMPLE = "../../../docs/XX977349-261102/analyse/05_gouvernance/"
            + "16_exemple_export_dossier_fhir_r4.json";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String usager(IdentifiantEtablissement ici) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .andReturn().getResponse();
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("identifiant").asString();
    }

    private static Map<String, byte[]> lire(byte[] archive) throws Exception {
        Map<String, byte[]> fichiers = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                fichiers.put(entree.getName(), zip.readAllBytes());
            }
        }
        return fichiers;
    }

    private static String sha256(byte[] octets) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }

    @Test
    @DisplayName("3.8 — archive relue, empreintes vérifiées, rubrique exclue faute de droit, cloisonnement, journal")
    void exportComplet() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = usager(ici);
        UUID identifiant = UUID.fromString(louise);
        ConsignationDEssai.peupler(jdbc, ici, identifiant, "b4");
        FicheUsagerDEssai.peupler(jdbc, ici, identifiant, "b4");
        // Les jeux d'essai partagés sèment leurs valeurs de référentiel sans libellé; une valeur réelle en porte
        // toujours un en français, que la lecture des rubriques exige.
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) select v.id, 'fr-CA', v.code "
                + "from valeur_referentiel v where v.etablissement = ? and not exists (select 1 from "
                + "libelle_referentiel l where l.valeur_id = v.id and l.langue = 'fr-CA')", ici.code());

        MockHttpServletResponse reponse = mvc.perform(comme(get("/api/registre-usagers/" + louise + "/dossier/export"),
                ici, PILOTE, "ROLE_TS_PILOTAGE")).andExpect(status().isOk()).andReturn().getResponse();

        assertThat(reponse.getContentType()).isEqualTo("application/zip");
        assertThat(reponse.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(reponse.getHeader("Content-Disposition")).contains("attachment")
                .contains("dossier-" + louise + "-").doesNotContain("Tremblay");
        byte[] archive = reponse.getContentAsByteArray();
        assertThat(reponse.getHeader("X-Telesoin-Empreinte-Sha256")).isEqualTo(sha256(archive));

        Map<String, byte[]> fichiers = lire(archive);
        assertThat(fichiers).containsKeys("dossier.pdf", "manifeste.json", "rubriques/note_d_intervention.json",
                "rubriques/fiche_usager.json");
        JsonNode manifeste = JSON.readTree(fichiers.get("manifeste.json"));
        assertThat(manifeste.get("origine").get("etablissement").asString()).isEqualTo(ici.code());
        assertThat(manifeste.get("origine").get("produitPar").asString()).isEqualTo(PILOTE);
        assertThat(manifeste.get("origine").get("usager").get("identifiant").asString()).isEqualTo(louise);
        // Le manifeste ne se décrit pas, ni le sceau qui le scelle (ADR-0113).
        assertThat(manifeste.get("fichiers")).hasSize(fichiers.size() - 2);
        for (JsonNode fichier : manifeste.get("fichiers")) {
            assertThat(fichier.get("sha256").asString()).as(fichier.get("nom").asString())
                    .isEqualTo(sha256(fichiers.get(fichier.get("nom").asString())));
        }
        // Le pilotage ne remplit pas de formulaires : les fiches sont exclues, et le manifeste le dit.
        assertThat(manifeste.get("rubriquesExclues")).anySatisfy(exclue -> {
            assertThat(exclue.get("code").asString()).isEqualTo("FICHE_DE_FORMULAIRE");
            assertThat(exclue.get("raison").asString()).isEqualTo("DROIT_MANQUANT");
        });
        // Les pièces jointes sont tenues (ADR-0130) : sans pièce au dossier, la rubrique est incluse, vide.
        assertThat(manifeste.get("rubriquesExclues").findValuesAsString("code")).doesNotContain("PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsString("code")).contains("PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsString("code"))
                .contains("NOTE_D_INTERVENTION", "FICHE_USAGER").doesNotContain("FICHE_DE_FORMULAIRE");
        assertThat(fichiers.keySet()).doesNotContain("rubriques/fiche_de_formulaire.json");

        JsonNode notes = JSON.readTree(fichiers.get("rubriques/note_d_intervention.json"));
        assertThat(notes.get("elements")).hasSize(1);
        assertThat(notes.get("elements").get(0).get("complements").get(0).get("texte").asString()).isEqualTo("addenda-b4");
        assertThat(JSON.readTree(fichiers.get("rubriques/fiche_usager.json")).get("modifications").get(0)
                .get("auteur").asString()).isEqualTo("auteur-b4");
        PdfReader pdf = new PdfReader(fichiers.get("dossier.pdf"));
        assertThat(new PdfTextExtractor(pdf).getTextFromPage(1)).contains("Louise Tremblay", ici.code(), PILOTE);

        // Refus par défaut : l'intervenante n'a pas la permission d'exporter.
        mvc.perform(comme(get("/api/registre-usagers/" + louise + "/dossier/export"), ici, "essai.export.inf",
                "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        // Cloisonnement : le pilotage d'un autre établissement ne trouve pas l'usagère.
        mvc.perform(comme(get("/api/registre-usagers/" + louise + "/dossier/export"), nouvelEtablissement(), PILOTE,
                "ROLE_TS_PILOTAGE")).andExpect(status().isNotFound());

        List<Map<String, Object>> traces = jdbc.queryForList("select auteur, reussi from journal_utilisation "
                + "where etablissement = ? and usager_id = ? and acte = 'EXPORTER_LE_DOSSIER_D_UN_USAGER'",
                ici.code(), identifiant);
        assertThat(traces).extracting(trace -> trace.get("auteur") + "|" + trace.get("reussi"))
                .containsExactlyInAnyOrder(PILOTE + "|true", "essai.export.inf|false");
        assertThat(jdbc.queryForObject("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and usager_id = ? and acte = 'EXPORTER_LE_DOSSIER_D_UN_USAGER' and reussi", String.class, ici.code(),
                identifiant)).isEqualTo("Format d'export : Archive ZIP : document PDF lisible, JSON par rubrique, "
                + "manifeste; pièces jointes livrées : 0");
    }

    /**
     * Critères 3.8 et 22.2 (ADR-0088) — le dossier de démonstration de Louise Tremblay (SQ-CN, contexte {@code demo})
     * exporté en FHIR R4 par le pilotage : un Bundle {@code document} qui tient les règles minimales de FHIR R4, ses
     * problèmes, allergies et médicaments en ressources propres, l'entrée au journal précisée du format; un format
     * inconnu est refusé (400).
     *
     * <p>C'est l'exemple d'export demandé par 22.2 : {@code -Dexemple-fhir.consigner=true} le dépose à côté de la
     * description de 20.2 ({@value #EXEMPLE}). Les dates de la démonstration suivent le jour de l'essai.
     */
    @Test
    @DisplayName("22.2 — exemple d'export FHIR R4 sur les données de démonstration, règles minimales tenues, journal")
    void exempleFhirSurLaDemonstration() throws Exception {
        IdentifiantEtablissement capitale = new IdentifiantEtablissement("SQ-CN");
        String adresse = "/api/registre-usagers/" + LOUISE_DE_LA_DEMONSTRATION + "/dossier/export";

        MockHttpServletResponse reponse = mvc.perform(comme(get(adresse).param("format", "FHIR_R4"), capitale,
                PILOTE_FHIR, "ROLE_TS_PILOTAGE")).andExpect(status().isOk()).andReturn().getResponse();

        assertThat(reponse.getContentType()).isEqualTo("application/fhir+json");
        assertThat(reponse.getHeader("Content-Disposition"))
                .contains("dossier-" + LOUISE_DE_LA_DEMONSTRATION + "-").contains(".fhir.json");
        byte[] bundle = reponse.getContentAsByteArray();
        assertThat(reponse.getHeader("X-Telesoin-Empreinte-Sha256")).isEqualTo(sha256(bundle));
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).isEmpty();
        JsonNode lu = JSON.readTree(bundle);
        assertThat(lu.get("type").asString()).isEqualTo("document");
        assertThat(lu.findValuesAsString("resourceType")).contains("Composition", "Patient", "Organization");
        if (Boolean.getBoolean("exemple-fhir.consigner")) {
            Files.write(Path.of(EXEMPLE), bundle);
        }

        mvc.perform(comme(get(adresse).param("format", "CDA"), capitale, PILOTE_FHIR, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isBadRequest());
        List<String> precisions = jdbc.queryForList("select precision_de_l_acte from journal_utilisation "
                + "where etablissement = ? and auteur = ? and acte = 'EXPORTER_LE_DOSSIER_D_UN_USAGER' and reussi", String.class,
                capitale.code(), PILOTE_FHIR);
        assertThat(precisions).anyMatch(precision -> precision.startsWith(
                "Format d'export : FHIR R4 : Bundle de type document, en JSON; pièces jointes livrées : "));
    }

    /** Un NAM valide et propre à l'essai : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "EXPD%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
