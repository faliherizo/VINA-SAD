package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot K1 — critères 11.2 à 11.4 du Devis (ADR-0034), de bout en bout sur la vraie base : rapport filtré et
 * trié par l'adresse, détail nominatif journalisé et refusé à l'extraction, vues enregistrées, partagées et
 * gardées par leur auteur, dictionnaire de données tiré des commentaires, dictionnaire des interventions et
 * ses correspondances datées — et rien qui franchisse l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Rapports, vues et dictionnaires sur PostgreSQL (critères 11.2 à 11.4)")
class RapportsVuesEtDictionnairesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.pilote";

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

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                        IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, PILOTE, "ROLE_TS_PILOTAGE");
    }

    private static MockHttpServletRequestBuilder administration(MockHttpServletRequestBuilder requete,
                                                                IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, "essai.admin", "ROLE_TS_ADMINISTRATION");
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "RAPK8103%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        String corps = mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return corps.isBlank() ? JSON.nullNode() : JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/" + type), etablissement))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    /**
     * Deux demandes assignées 2 h et 6 h après leur réception, dans l'équipe de l'intervenante; rend
     * l'établissement. La seconde est reçue la première.
     */
    private IdentifiantEtablissement deuxDemandesAssignees() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String usager = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile Nord', true)", equipe, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, INTERVENANTE);
        Instant recue = Instant.now().minus(Duration.ofDays(1));
        for (int heures : List.of(2, 6)) {
            Map<String, Object> commande = new HashMap<>(Map.of("usager", usager,
                    "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"), "territoire", "GASPE",
                    "provenance", valeur(ici, "provenance-de-demande", "CENTRE_HOSPITALIER"),
                    "priorite", valeur(ici, "priorite-de-demande", "REGULIERE"), "objet", "Soins de plaie",
                    "equipe", equipe.toString(), "recueA", recue.toString()));
            String id = lire(comme(post("/api/demandes"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                    .content(JSON.writeValueAsString(commande))).get("identifiant").asString();
            lire(comme(post("/api/demandes/" + id + "/assignation"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")
                    .content(JSON.writeValueAsString(Map.of("intervenant", INTERVENANTE))));
            // L'assignation est horodatée à l'instant du geste, et son historique est en ajout seul : c'est la
            // réception, qui se saisit, que l'on recule pour fixer le délai.
            jdbc.update("update demande_service set recue_a = (select survenue_a from demande_evenement where "
                    + "demande_id = ? and nature = 'ASSIGNATION') - make_interval(hours => ?) where identifiant = ?",
                    UUID.fromString(id), heures, UUID.fromString(id));
        }
        return ici;
    }

    @Test
    @DisplayName("11.2 — filtre et tri par l'adresse, sur les colonnes déclarées seulement")
    void filtreEtTri() throws Exception {
        IdentifiantEtablissement ici = deuxDemandesAssignees();

        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("jours", "7")
                        .param("filtre", "intervalle:EGAL:RECEPTION_ASSIGNATION")
                        .param("tri", "demandes").param("sens", "DECROISSANT"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0][3]").value("2"))
                .andExpect(jsonPath("$.lignes[0][4]").value("4.0"));
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("jours", "7")
                        .param("filtre", "demandes:AU_MOINS:1"), ici))
                .andExpect(jsonPath("$.lignes.length()").value(1));
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("jours", "7").param("territoire", "AILLEURS"),
                ici)).andExpect(jsonPath("$.vide").value(true));
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("filtre", "usager_id:EGAL:x"), ici))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("tri", "1; drop table usager"), ici))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("filtre", "service:PARMI:x"), ici))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("filtre", "service"), ici))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes").param("tri", "service").param("sens", "AU_HASARD"),
                ici)).andExpect(status().is4xxClientError());
        String csv = mvc.perform(pilote(get("/api/rapports/delais_des_demandes/csv").param("jours", "7")
                        .param("filtre", "intervalle:EGAL:RECEPTION_ASSIGNATION"), ici))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv.lines()).hasSize(2);
        mvc.perform(pilote(get("/api/rapports"), ici))
                .andExpect(jsonPath("$[?(@.code == 'delais_des_demandes')].dimensionsDuDetail[0]").value("service"));
    }

    @Test
    @DisplayName("11.2 — le détail d'une ligne nomme les demandes comptées, se journalise, et reste fermé à l'extraction")
    void detail() throws Exception {
        IdentifiantEtablissement ici = deuxDemandesAssignees();
        MockHttpServletRequestBuilder ligne = get("/api/rapports/delais_des_demandes/detail").param("jours", "7")
                .param("ligne.service", "Soins infirmiers").param("ligne.territoire", "GASPE")
                .param("ligne.intervalle", "RECEPTION_ASSIGNATION");

        mvc.perform(pilote(ligne, ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.elements.length()").value(2))
                .andExpect(jsonPath("$.elements[0].cellules[0]").value("Tremblay, Louise"))
                .andExpect(jsonPath("$.elements[0].cellules[1]").value("Soutien à domicile Nord"))
                .andExpect(jsonPath("$.elements[0].cellules[4]").value("6.0"))
                .andExpect(jsonPath("$.elements[1].cellules[4]").value("2.0"))
                .andExpect(jsonPath("$.elements[0].lien").value(org.hamcrest.Matchers.startsWith("/demandes/")))
                .andExpect(jsonPath("$.tronque").value(false));
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'CONSULTER_LE_DETAIL_D_UN_INDICATEUR' and auteur = ?", Long.class, ici.code(), PILOTE)).isOne();

        mvc.perform(comme(get("/api/rapports/delais_des_demandes/detail").param("jours", "7")
                        .param("ligne.service", "Soins infirmiers").param("ligne.territoire", "GASPE")
                        .param("ligne.intervalle", "RECEPTION_ASSIGNATION"), ici, "essai.extraction", "ROLE_TS_EXTRACTION"))
                .andExpect(status().isForbidden());
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes/detail").param("ligne.service", "Soins infirmiers")
                .param("ligne.territoire", "").param("ligne.intervalle", "AU_HASARD"), ici))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/parc/detail").param("ligne.famille", "x"), ici))
                .andExpect(status().is4xxClientError());
        IdentifiantEtablissement voisin = nouvelEtablissement();
        mvc.perform(pilote(get("/api/rapports/delais_des_demandes/detail").param("jours", "7")
                        .param("ligne.service", "Soins infirmiers").param("ligne.territoire", "GASPE")
                        .param("ligne.intervalle", "RECEPTION_ASSIGNATION"), voisin))
                .andExpect(jsonPath("$.elements.length()").value(0));
    }

    @Test
    @DisplayName("11.2 — une vue s'enregistre avec ses filtres, se partage sous permission et n'appartient qu'à son auteur")
    void vues() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Map<String, Object> saisie = new HashMap<>(Map.of("nom", "Assignations lentes", "codeRapport",
                "delais_des_demandes", "periodeJours", 90, "filtres", List.of(
                        Map.of("colonne", "intervalle", "operateur", "EGAL", "valeur", "RECEPTION_ASSIGNATION"),
                        Map.of("colonne", "mediane_heures", "operateur", "AU_MOINS", "valeur", "48")),
                "triColonne", "mediane_heures", "triSens", "DECROISSANT", "partage", "PERSONNELLE"));

        JsonNode vue = lire(pilote(post("/api/rapports/vues"), ici).content(JSON.writeValueAsString(saisie)));
        String id = vue.get("identifiant").asString();
        assertThat(vue.get("filtres")).hasSize(2);
        assertThat(jdbc.queryForList("select colonne from vue_de_rapport_filtre where vue_id = ? order by rang",
                String.class, UUID.fromString(id))).containsExactly("intervalle", "mediane_heures");

        mvc.perform(comme(get("/api/rapports/vues"), ici, "essai.autre-pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(comme(post("/api/rapports/vues"), ici, "essai.extraction", "ROLE_TS_EXTRACTION")
                        .content(JSON.writeValueAsString(Map.of("nom", "Partagée", "codeRapport", "parc",
                                "partage", "ETABLISSEMENT"))))
                .andExpect(status().isForbidden());

        saisie.put("partage", "ETABLISSEMENT");
        saisie.put("filtres", List.of());
        lire(pilote(put("/api/rapports/vues/" + id), ici).content(JSON.writeValueAsString(saisie)));
        assertThat(jdbc.queryForObject("select count(*) from vue_de_rapport_filtre where vue_id = ?", Long.class,
                UUID.fromString(id))).isZero();
        mvc.perform(comme(get("/api/rapports/vues"), ici, "essai.extraction", "ROLE_TS_EXTRACTION"))
                .andExpect(jsonPath("$[0].nom").value("Assignations lentes"))
                .andExpect(jsonPath("$[0].mienne").value(false));
        mvc.perform(comme(delete("/api/rapports/vues/" + id), ici, "essai.autre-pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(pilote(post("/api/rapports/vues"), ici).content(JSON.writeValueAsString(saisie)))
                .andExpect(status().is4xxClientError());
        mvc.perform(pilote(get("/api/rapports/vues"), nouvelEtablissement())).andExpect(jsonPath("$.length()").value(0));

        mvc.perform(pilote(delete("/api/rapports/vues/" + id), ici)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from vue_de_rapport where etablissement = ?", Long.class,
                ici.code())).isZero();
    }

    @Test
    @DisplayName("11.3 — le dictionnaire de données se consulte et se télécharge, tiré des commentaires de la base")
    void dictionnaireDeDonnees() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(administration(get("/api/rapports/dictionnaire-de-donnees"), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.versionDuSchema").isNotEmpty())
                .andExpect(jsonPath("$.tables[?(@.nom == 'vue_de_rapport')].signification").value(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("critère 11.2"))))
                .andExpect(jsonPath("$.exclusions[?(@.objet == 'second_facteur')]").exists());
        String csv = mvc.perform(comme(get("/api/rapports/dictionnaire-de-donnees/csv"), ici, "essai.extraction",
                        "ROLE_TS_EXTRACTION")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("table,fichier,portee,signification_table,colonne,type,obligatoire,"
                + "signification_colonne").contains("dictionnaire_correspondance,donnees/dictionnaire_correspondance.csv");
        mvc.perform(comme(get("/api/rapports/dictionnaire-de-donnees"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("11.4 — l'administration documente un service, lui donne un code I-CLSC daté, et le ferme")
    void dictionnaireDesInterventions() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        String heure = valeur(ici, "unite-de-mesure", "HEURE");
        String iClsc = valeur(ici, "nomenclature-externe", "I_CLSC");
        String adresse = "/api/dictionnaire-des-interventions/service-offert/" + soins;

        mvc.perform(administration(put(adresse), ici).content(JSON.writeValueAsString(Map.of("definition",
                "=Soins infirmiers au domicile", "unite", heure, "dureeNormeeMinutes", 45, "valideDu", "2026-01-01"))))
                .andExpect(status().isNoContent());
        mvc.perform(administration(post(adresse + "/correspondances"), ici).content(JSON.writeValueAsString(Map.of(
                "nomenclature", iClsc, "code", "SI-01", "libelle", "Soins infirmiers", "valideDu", "2026-01-01"))))
                .andExpect(status().isCreated());
        mvc.perform(pilote(put(adresse), ici).content(JSON.writeValueAsString(Map.of("definition", "x"))))
                .andExpect(status().isForbidden());

        JsonNode fiches = lire(pilote(get("/api/dictionnaire-des-interventions"), ici));
        JsonNode fiche = null;
        for (JsonNode candidate : fiches) {
            if (candidate.get("valeur").asString().equals(soins)) {
                fiche = candidate;
            }
        }
        assertThat(fiche).isNotNull();
        assertThat(fiche.get("unite").get("code").asString()).isEqualTo("HEURE");
        assertThat(fiche.get("dureeNormeeMinutes").asInt()).isEqualTo(45);
        assertThat(fiche.get("correspondances").get(0).get("code").asString()).isEqualTo("SI-01");
        assertThat(fiches.findValuesAsString("type")).contains("type-d-intervention", "service-offert");
        String correspondance = fiche.get("correspondances").get(0).get("identifiant").asString();

        String csv = mvc.perform(pilote(get("/api/dictionnaire-des-interventions/csv"), ici)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("service-offert,SOINS_INFIRMIERS,Soins infirmiers,true,,'=Soins infirmiers au domicile,"
                + "Heure de service,45,2026-01-01,,I-CLSC,SI-01,Soins infirmiers,2026-01-01,");

        mvc.perform(administration(post(adresse + "/correspondances/" + correspondance + "/fermeture"), ici)
                .content("{\"le\":\"2026-06-01\"}")).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select valide_au from dictionnaire_correspondance where identifiant = ?",
                java.sql.Date.class, UUID.fromString(correspondance)).toString()).isEqualTo("2026-06-01");
        // Déjà close le 1er juin : on ne la ferme pas une seconde fois, plus tard.
        mvc.perform(administration(post(adresse + "/correspondances/" + correspondance + "/fermeture"), ici))
                .andExpect(status().is4xxClientError());

        IdentifiantEtablissement voisin = nouvelEtablissement();
        mvc.perform(administration(put(adresse), voisin).content(JSON.writeValueAsString(Map.of("definition", "x"))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("11.4 (US-608) — un code I-CLSC saisi par erreur se retire le jour même; le bon le remplace aussitôt")
    void retraitDUneCorrespondance() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        String iClsc = valeur(ici, "nomenclature-externe", "I_CLSC");
        String adresse = "/api/dictionnaire-des-interventions/service-offert/" + soins;
        mvc.perform(administration(put(adresse), ici).content(JSON.writeValueAsString(Map.of("definition", "Soins"))))
                .andExpect(status().isNoContent());
        mvc.perform(administration(post(adresse + "/correspondances"), ici).content(JSON.writeValueAsString(Map.of(
                "nomenclature", iClsc, "code", "SI-0I")))).andExpect(status().isCreated());
        String erronee = jdbc.queryForObject("select identifiant from dictionnaire_correspondance where code = 'SI-0I' "
                + "and etablissement = ?", String.class, ici.code());

        mvc.perform(pilote(post(adresse + "/correspondances/" + erronee + "/retrait"), ici))
                .andExpect(status().isForbidden());
        mvc.perform(administration(post(adresse + "/correspondances/" + erronee + "/retrait"), ici))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select retiree_par from dictionnaire_correspondance where identifiant = ?",
                String.class, UUID.fromString(erronee))).isNotBlank();
        mvc.perform(administration(post(adresse + "/correspondances/" + erronee + "/retrait"), ici))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(administration(post(adresse + "/correspondances"), ici).content(JSON.writeValueAsString(Map.of(
                "nomenclature", iClsc, "code", "SI-01")))).andExpect(status().isCreated());

        JsonNode fiche = null;
        for (JsonNode candidate : lire(pilote(get("/api/dictionnaire-des-interventions"), ici))) {
            if (candidate.get("valeur").asString().equals(soins)) {
                fiche = candidate;
            }
        }
        assertThat(fiche).isNotNull();
        List<String> codes = new ArrayList<>();
        for (JsonNode correspondance : fiche.get("correspondances")) {
            codes.add(correspondance.get("code").asString());
            assertThat(correspondance.get("retiree").asBoolean()).isEqualTo(correspondance.get("code").asString().equals("SI-0I"));
        }
        assertThat(codes).containsExactlyInAnyOrder("SI-0I", "SI-01");
        String csv = mvc.perform(pilote(get("/api/dictionnaire-des-interventions/csv"), ici)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("SI-01").doesNotContain("SI-0I");
    }
}
