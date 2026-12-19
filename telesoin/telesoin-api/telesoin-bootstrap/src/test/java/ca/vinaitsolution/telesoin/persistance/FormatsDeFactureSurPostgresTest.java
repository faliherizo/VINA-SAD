package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Le format d'import configuré par l'établissement, de bout en bout sur PostgreSQL (critère 9.1, ADR-0110, Liquibase
 * 146) : décrit, essayé à blanc, mis en vigueur, il lit une facture que TFP1 ne lisait pas; puis rétabli. Cloisonné,
 * en ajout seul, journalisé.
 */
@AutoConfigureMockMvc
@DisplayName("Formats d'import des factures sur PostgreSQL (critère 9.1, Liquibase 146)")
class FormatsDeFactureSurPostgresTest extends SurPostgresReel {

    private static final String FORMATS = "/api/facturation/formats";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ServicesConnus servicesConnus;

    private MockHttpServletResponse jouer(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ici,
                                          String role, Object corps) throws Exception {
        requete.header("X-Telesoin-Utilisateur", "pil.essai").header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
        if (corps != null) {
            requete.content(JSON.writeValueAsString(corps));
        }
        return mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode pilote(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ici, Object corps)
            throws Exception {
        MockHttpServletResponse reponse = jouer(requete, ici, "ROLE_TS_PILOTAGE", corps);
        String texte = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(texte).isBetween(200, 299);
        return JSON.readTree(texte);
    }

    private void refuse(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ici, Object corps, int statut,
                        String extrait) throws Exception {
        MockHttpServletResponse reponse = jouer(requete, ici, "ROLE_TS_PILOTAGE", corps);
        assertThat(reponse.getStatus()).isEqualTo(statut);
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(extrait);
    }

    private UUID partenaire(IdentifiantEtablissement ici, String nom) throws Exception {
        JsonNode services = pilote(get("/api/referentiels/service-offert"), ici, null);
        JsonNode types = pilote(get("/api/referentiels/type-de-partenaire"), ici, null);
        return UUID.fromString(pilote(post("/api/partenaires"), ici, Map.of("nom", nom, "type",
                types.get(0).get("id").asString(), "telephone", "418-555-0101", "courriel", "a@eesad.ca", "territoires",
                List.of("GASPE"), "services", List.of(services.get(0).get("id").asString()), "capacite", 10,
                "responsables", List.of(Map.of("nom", "Julie Cyr", "fonction", "Directrice", "courriel",
                        "julie@eesad.ca")))).get("partenaire").get("identifiant").asString());
    }

    private ObjectNode minutes(IdentifiantEtablissement ici, UUID eesad) throws Exception {
        ObjectNode description = (ObjectNode) pilote(get(FORMATS), ici, null).get("livre").deepCopy();
        description.put("encodage", "WINDOWS_1252").put("separateur", "BARRE_VERTICALE").put("entete", false)
                .put("ignoreesFin", 1).put("date", "JJ/MM/AAAA").put("montant", "CENTS").put("quantite", "MINUTE");
        ArrayNode colonnes = description.putArray("colonnes");
        for (String champ : List.of("NAM", "DATE", "SERVICE", "QUANTITE", "MONTANT", "PRESTATAIRE")) {
            colonnes.addObject().put("champ", champ).put("position", colonnes.size());
        }
        description.putObject("services").put("Répit", "SOINS_INFIRMIERS");
        description.putObject("prestataires").put("E-77", eesad.toString());
        return description;
    }

    private static String fichier(String texte) {
        return Base64.getEncoder().encodeToString(texte.getBytes(Charset.forName("windows-1252")));
    }

    @Test
    @DisplayName("décrit, essayé, mis en vigueur : la facture se lit; puis rétabli, TFP1 fait de nouveau foi")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        UUID eesad = partenaire(ici, "EÉSAD de la Côte");
        ObjectNode description = minutes(ici, eesad);
        JsonNode version = pilote(post(FORMATS), ici, Map.of("prestataire", eesad, "nom", "Minutes", "description",
                description));
        assertThat(version.get("numero").asInt()).isEqualTo(1);
        assertThat(version.get("enVigueur").asBoolean()).isFalse();
        String chemin = FORMATS + "/" + version.get("identifiant").asString();

        refuse(post(chemin + "/activation"), ici, Map.of("motif", "Reçu"), 422, "essai à blanc");
        refuse(post(chemin + "/activation"), ici, Map.of("motif", " "), 400, "");
        String ligne = "TREL48531216|02/03/2027|Répit|90|5250|E-77\n";
        JsonNode echec = pilote(post(chemin + "/essais"), ici, Map.of("fichier", fichier(ligne + "x|y\nTOTAL")));
        assertThat(echec.get("reussi").asBoolean()).isFalse();
        assertThat(echec.get("erreurs").get(0).asString()).startsWith("Ligne 2");
        JsonNode essai = pilote(post(chemin + "/essais"), ici, Map.of("fichier", fichier(ligne + "TOTAL")));
        assertThat(essai.get("reussi").asBoolean()).isTrue();
        assertThat(essai.get("apercu").get(0).get("service").asString()).isEqualTo("SOINS_INFIRMIERS");
        assertThat(essai.get("servicesInconnus")).isEmpty();
        JsonNode actif = pilote(post(chemin + "/activation"), ici, Map.of("motif", "Format reçu"));
        assertThat(actif.get("versions").get(0).get("enVigueur").asBoolean()).isTrue();
        JsonNode enVigueur = pilote(get("/api/facturation/partenaires/" + eesad + "/format"), ici, null);
        assertThat(enVigueur.get("nom").asString()).isEqualTo("Minutes");

        Map<String, Object> reception = Map.of("partenaire", eesad, "numero", "F-1", "du", "2027-03-01", "au",
                "2027-03-31", "fichier", fichier(ligne + "TOTAL"));
        JsonNode facture = pilote(post("/api/facturation/factures"), ici, reception);
        assertThat(facture.get("montantEnCents").asLong()).isEqualTo(5_250);
        assertThat(facture.get("detail").get(0).get("quantite").asString()).isEqualTo("1.5");
        assertThat(pilote(get("/api/facturation/factures/" + facture.get("identifiant").asString()), ici, null)
                .get("detail").get(0).get("service").asString()).isEqualTo("SOINS_INFIRMIERS");
        assertThat(jdbc.queryForObject("select count(*) from facture_de_prestataire f join ligne_de_facture l on "
                + "l.facture_id = f.identifiant where f.format_id = ? and l.unite = 'HEURE'", Long.class,
                UUID.fromString(version.get("identifiant").asString()))).isOne();

        assertThat(pilote(get(FORMATS), voisin, null).get("versions")).as("rien chez le voisin").isEmpty();
        refuse(post(chemin + "/essais"), voisin, Map.of("fichier", fichier(ligne)), 404, "introuvable");
        JsonNode rendu = pilote(post(FORMATS + "/retours"), ici, Map.of("prestataire", eesad, "motif", "Retour"));
        assertThat(rendu.get("historique")).hasSize(2);
        assertThat(rendu.get("historique").get(0).has("numero")).isFalse();
        refuse(post("/api/facturation/factures"), ici, Map.of("partenaire", eesad, "numero", "F-2", "du", "2027-03-01",
                "au", "2027-03-31", "fichier", fichier(ligne + "TOTAL")), 422, "ne se lit pas");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte in "
                + "('DECRIRE_UN_FORMAT_DE_FACTURE', 'ESSAYER_UN_FORMAT_DE_FACTURE', "
                + "'CHANGER_LE_FORMAT_DES_FACTURES') and reussi", Long.class, ici.code())).isEqualTo(5L);
        assertThat(jdbc.queryForList("select description from format_de_facture where etablissement = ?", String.class,
                ici.code())).noneMatch(texte -> texte.contains("TREL48531216"));
    }

    @Test
    @DisplayName("refus par défaut, description refusée, ajout seul, un numéro par portée")
    void invariants() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        JsonNode livre = pilote(get(FORMATS), ici, null).get("livre");
        for (String role : List.of("ROLE_TS_INTERVENANT", "ROLE_TS_USAGER")) {
            assertThat(jouer(get(FORMATS), ici, role, null).getStatus()).as(role).isEqualTo(403);
        }
        ObjectNode sansColonne = (ObjectNode) livre.deepCopy();
        sansColonne.putArray("colonnes");
        refuse(post(FORMATS), ici, Map.of("nom", "x", "description", sansColonne), 422, "pas de colonne");
        refuse(post(FORMATS), ici, Map.of("nom", "=x", "description", livre), 422, "commence pas par");
        refuse(post(FORMATS), ici, Map.of("prestataire", UUID.randomUUID(), "nom", "x", "description", livre), 404, "");
        refuse(post(FORMATS + "/retours"), ici, Map.of("motif", "x"), 422, "Aucun format propre");
        JsonNode commune = pilote(post(FORMATS), ici, Map.of("nom", "Commun", "description", livre));
        assertThat(commune.has("prestataire")).as("champ absent, non null").isFalse();
        assertThat(commune.get("description")).isEqualTo(livre);

        for (String geste : List.of("update format_de_facture set nom = 'y' where etablissement = ?",
                "delete from format_de_facture where etablissement = ?")) {
            assertThatThrownBy(() -> jdbc.update(geste, ici.code())).hasMessageContaining("immuable");
        }
        assertThatThrownBy(() -> jdbc.update("insert into format_de_facture (identifiant, etablissement, numero, nom, "
                + "description, cree_par, cree_le) values (?, ?, 1, 'x', '{}', 'x', now())", UUID.randomUUID(),
                ici.code())).isInstanceOf(DataIntegrityViolationException.class);
        // La première lecture du référentiel le sème pour l'établissement.
        pilote(get("/api/referentiels/service-offert"), ici, null);
        assertThat(servicesConnus.codes(new ContexteAutorisation("x", ici, Set.of(), Set.of())))
                .contains("SOINS_INFIRMIERS");
    }
}
