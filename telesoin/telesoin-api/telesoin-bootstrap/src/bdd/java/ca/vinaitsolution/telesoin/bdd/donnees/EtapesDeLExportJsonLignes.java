package ca.vinaitsolution.telesoin.bdd.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import ca.vinaitsolution.telesoin.persistance.ReimportDuPaquet;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Étapes de « Export JSON Lines et essai de réimport » (lot TI 16, CE-01 à CE-03), dans l'application
 * démarrée sur PostgreSQL.
 */
public class EtapesDeLExportJsonLignes {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final SchemaDeLaBase schema;
    private final EtablissementsDEssai etablissements;
    /* Les codes possédés ailleurs, liés par le rechargement comme par l'export (ADR-0230). */
    @org.springframework.beans.factory.annotation.Autowired
    private ca.vinaitsolution.telesoin.infrastructure.donnees.CodesDesAutresEtablissements codes;
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;
    private List<ReimportDuPaquet.Rapprochement> rapprochements;

    public EtapesDeLExportJsonLignes(MockMvc mvc, JdbcTemplate jdbc, SchemaDeLaBase schema,
                                     CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                     DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.schema = schema;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf avec un usager inscrit, pour l'export")
    public void etablissementAvecUsager() {
        ici = etablissements.nouveau();
        String marque = UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Tremblay', ?, ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                UUID.randomUUID(), ici.code(), ("BDDJ" + marque).toUpperCase().substring(0, 12),
                "Louise, \"" + marque + "\"", java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.from(Instant.now()));
    }

    @Quand("l'administration exporte toutes les données")
    public void exporter() throws Exception {
        exporterEn("ROLE_TS_ADMINISTRATION");
    }

    @Quand("une intervenante exporte toutes les données")
    public void exporterSansDroit() throws Exception {
        exporterEn("ROLE_TS_INTERVENANT");
    }

    @Quand("les fichiers JSON Lines sont rechargés dans un schéma vierge")
    public void recharger() throws Exception {
        rapprochements = new ReimportDuPaquet(jdbc, schema, codes).rapprocher(reponse.getContentAsByteArray(), ici);
    }

    @Alors("l'export répond {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).isEqualTo(attendu);
    }

    @Alors("chaque table du paquet a son fichier JSON Lines, d'empreinte conforme au manifeste")
    public void fichiersJsonLignes() throws Exception {
        Map<String, byte[]> paquet = decompresser(reponse.getContentAsByteArray());
        Map<String, String> empreintes = new LinkedHashMap<>();
        JSON.readTree(paquet.get("manifeste.json")).get("fichiers")
                .forEach(fichier -> empreintes.put(fichier.get("nom").asString(), fichier.get("sha256").asString()));
        List<String> tables = paquet.keySet().stream().filter(nom -> nom.startsWith("donnees/"))
                .map(nom -> nom.substring("donnees/".length(), nom.length() - ".csv".length())).toList();
        assertThat(tables).isNotEmpty();
        for (String table : tables) {
            String fichier = "donnees-jsonl/" + table + ".jsonl";
            assertThat(paquet).as(fichier).containsKey(fichier);
            assertThat(sha256(paquet.get(fichier))).as(fichier).isEqualTo(empreintes.get(fichier));
        }
        String usagers = new String(paquet.get("donnees-jsonl/usager.jsonl"), StandardCharsets.UTF_8);
        assertThat(usagers.lines()).singleElement().satisfies(ligne ->
                assertThat(JSON.readTree(ligne).get("date_naissance").asString()).isEqualTo("1940-01-01"));
    }

    @Alors("le dictionnaire nomme le fichier JSON Lines de chaque table")
    public void dictionnaire() throws Exception {
        JsonNode dictionnaire = JSON.readTree(decompresser(reponse.getContentAsByteArray()).get("dictionnaire.json"));
        assertThat(dictionnaire.get("format").asString()).isEqualTo("telesoin-paquet-de-donnees/2");
        dictionnaire.get("tables").forEach(table -> assertThat(table.get("fichierJsonLignes").asString())
                .isEqualTo("donnees-jsonl/" + table.get("nom").asString() + ".jsonl"));
    }

    @Alors("chaque table rechargée concorde avec la base, en lignes et en empreinte du contenu")
    public void concorde() {
        assertThat(rapprochements).isNotEmpty();
        assertThat(rapprochements).filteredOn(rapprochement -> !rapprochement.concorde()).isEmpty();
        assertThat(rapprochements).filteredOn(rapprochement -> rapprochement.table().equals("usager"))
                .singleElement().satisfies(usager -> assertThat(usager.lignesReimportees()).isEqualTo(1));
    }

    private void exporterEn(String role) throws Exception {
        reponse = mvc.perform(get("/api/administration/donnees/export")
                        .header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                        .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", role))
                .andReturn().getResponse();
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

    private static String sha256(byte[] octets) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }
}
