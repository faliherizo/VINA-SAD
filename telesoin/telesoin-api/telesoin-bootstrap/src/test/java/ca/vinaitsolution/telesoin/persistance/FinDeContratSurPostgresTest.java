package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S05 (Contrat 10.05, 10.06) — sur la vraie base et par HTTP : l'engagement de la clôture fixe
 * l'échéance; la clôture définitive est refusée sans remise; l'exploitation produit le paquet de
 * l'établissement en clôture et en consigne la remise; l'organisme, sans session, accuse réception sur
 * l'empreinte de l'archive; puis la clôture passe. Le registre est en ajout seul.
 */
@AutoConfigureMockMvc
@DisplayName("Fin de contrat sur PostgreSQL (FONC-S05)")
class FinDeContratSurPostgresTest extends SurPostgresReel {

    private static final String REGISTRE = "/api/exploitation/etablissements";
    private static final String ACCUSE = "/api/fin-de-contrat/accuse-de-reception";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotFinsDeContrat finsDeContrat;

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation.fdc")
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String inscrireEtEngager() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String code = "FDC-" + suffixe;
        mvc.perform(exploitation(post(REGISTRE)).content("""
                {"code":"%s","nom":"Fin de contrat %s"}""".formatted(code, code))).andExpect(status().isCreated());
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Tremblay', 'Rose', ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                UUID.randomUUID(), code, "NAM" + suffixe, java.sql.Date.valueOf(LocalDate.of(1948, 3, 4)),
                Timestamp.from(Instant.now()));
        mvc.perform(exploitation(post(REGISTRE + "/" + code + "/engagement-de-cloture")))
                .andExpect(status().isNoContent());
        return code;
    }

    private JsonNode finDeContrat(String code) throws Exception {
        return JSON.readTree(mvc.perform(exploitation(get(REGISTRE + "/" + code + "/fin-de-contrat")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static Map<String, byte[]> decompresser(byte[] archive) throws Exception {
        Map<String, byte[]> entrees = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                entrees.put(entree.getName(), zip.readAllBytes());
            }
        }
        return entrees;
    }

    private static String accuse(String code, String empreinte) {
        return """
                {"etablissement":"%s","empreinte":"%s","signataire":"Marie Tremblay","fonction":"Responsable des archives"}"""
                .formatted(code, empreinte);
    }

    @Test
    @DisplayName("de l'engagement à la clôture : échéance, refus sans remise, paquet, remise, accusé, clôture")
    void parcoursComplet() throws Exception {
        String code = inscrireEtEngager();
        LocalDate aujourdhui = LocalDate.now(ZoneId.of("America/Toronto"));

        JsonNode engagee = finDeContrat(code);
        assertThat(engagee.get("expiration").asString()).isEqualTo(aujourdhui.toString());
        assertThat(engagee.get("echeance").asString()).isEqualTo(aujourdhui.plusDays(30).toString());
        assertThat(engagee.get("delaiEnJours").asInt()).isEqualTo(30);
        assertThat(engagee.get("situation").asString()).isEqualTo("EN_COURS");
        assertThat(engagee.get("engageePar").asString()).isEqualTo("exploitation.fdc");

        mvc.perform(exploitation(post(REGISTRE + "/" + code + "/cloture")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Contrat 10.06")));

        byte[] archive = mvc.perform(exploitation(get(REGISTRE + "/" + code + "/fin-de-contrat/paquet")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String empreinte = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(archive));
        Map<String, byte[]> paquet = decompresser(archive);
        assertThat(new String(paquet.get("donnees/usager.csv"), StandardCharsets.UTF_8)).contains("Tremblay");
        assertThat(JSON.readTree(paquet.get("manifeste.json")).get("etablissement").asString()).isEqualTo(code);

        JsonNode produit = finDeContrat(code).get("paquets").get(0);
        assertThat(produit.get("empreinte").asString()).isEqualTo(empreinte);
        mvc.perform(exploitation(post(REGISTRE + "/" + code + "/fin-de-contrat/remise")).content("""
                {"paquet":"%s","moyen":"Dépôt sécurisé de l'organisme"}""".formatted(produit.get("identifiant").asString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remise.empreinte").value(empreinte))
                .andExpect(jsonPath("$.situation").value("REMISE_DANS_LE_DELAI"));
        mvc.perform(exploitation(get(REGISTRE + "/" + code + "/fin-de-contrat/paquet")))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post(ACCUSE).contentType(MediaType.APPLICATION_JSON).content(accuse(code, "0".repeat(64))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post(ACCUSE).contentType(MediaType.APPLICATION_JSON)
                        .content(accuse(code.toLowerCase(), empreinte.toUpperCase())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.signataire").value("Marie Tremblay"));
        mvc.perform(post(ACCUSE).contentType(MediaType.APPLICATION_JSON).content(accuse(code, empreinte)))
                .andExpect(status().isUnprocessableEntity());
        assertThat(finDeContrat(code).get("accuse").get("fonction").asString()).isEqualTo("Responsable des archives");

        mvc.perform(exploitation(post(REGISTRE + "/" + code + "/cloture"))).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select etat from etablissement where code = ?", String.class, code))
                .isEqualTo("CLOTURE");
    }

    @Test
    @DisplayName("le registre n'écrase rien : un second enregistrement garde l'échéance, la remise et l'accusé")
    void ajoutSeul() throws Exception {
        String code = inscrireEtEngager();
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        FinDeContrat premiere = finsDeContrat.de(etablissement).orElseThrow();

        finsDeContrat.enregistrer(FinDeContrat.engager(etablissement, "autre", Optional.of(LocalDate.of(2020, 1, 1)),
                java.time.Clock.systemUTC()));

        assertThat(finsDeContrat.de(etablissement).orElseThrow()).isEqualTo(premiere);
        assertThat(finsDeContrat.de(new IdentifiantEtablissement("FDC-ABSENT"))).isEmpty();
    }

    @Test
    @DisplayName("l'administration d'un établissement n'entre pas dans la fin de contrat; une demande anonyme non plus")
    void reserveALExploitation() throws Exception {
        String code = inscrireEtEngager();

        mvc.perform(get(REGISTRE + "/" + code + "/fin-de-contrat")
                        .header("X-Telesoin-Utilisateur", "admin.cn")
                        .header("X-Telesoin-Etablissement", code)
                        .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
        mvc.perform(get(REGISTRE + "/" + code + "/fin-de-contrat")).andExpect(status().isUnauthorized());
    }
}
