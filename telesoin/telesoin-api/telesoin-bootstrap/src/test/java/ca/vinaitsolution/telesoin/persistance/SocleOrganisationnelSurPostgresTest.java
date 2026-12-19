package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot A1 — critères 1.3 et 12.1 du Devis, sur la vraie base : la structure de Santé Québec Gaspésie
 * (4 RLS, 5 équipes dont 2 à la Baie-des-Chaleurs) et celle du Bas-Saint-Laurent (8 RLS) se déclarent
 * sans développement; un paramètre vaut autrement par territoire et par unité, et la charge des
 * territoires le lit; rien ne franchit l'établissement.
 *
 * <p>Les noms de territoires sont ceux de la mise en contexte du Devis; les unités et les équipes sont
 * des noms d'essai, faute d'en connaître les vrais.
 */
@AutoConfigureMockMvc
@DisplayName("Socle organisationnel SAD sur PostgreSQL (critères 1.3, 12.1)")
class SocleOrganisationnelSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final java.util.concurrent.atomic.AtomicInteger NAMS = new java.util.concurrent.atomic.AtomicInteger();
    private static final String CIBLE = "chargeDeCasCibleParIntervenant";
    private static final List<String> RLS_GASPESIE = List.of("La Côte-de-Gaspé", "La Baie-des-Chaleurs",
            "Le Rocher-Percé", "La Haute-Gaspésie");
    private static final List<String> RLS_BAS_SAINT_LAURENT = List.of("La Matapédia", "La Matanie", "La Mitis",
            "Rimouski-Neigette", "Les Basques", "Rivière-du-Loup", "Témiscouata", "Kamouraska");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_PILOTAGE");
    }

    private static MockHttpServletRequestBuilder administration(MockHttpServletRequestBuilder requete,
                                                               IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_ADMINISTRATION");
    }

    private static String code(String libelle) {
        return java.text.Normalizer.normalize(libelle, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^A-Za-z]+", "-").toUpperCase();
    }

    private void territoire(IdentifiantEtablissement etablissement, String libelle) throws Exception {
        mvc.perform(pilote(post("/api/organisation/territoires"), etablissement)
                        .content(JSON.writeValueAsString(java.util.Map.of("code", code(libelle), "libelle", libelle))))
                .andExpect(status().isCreated());
    }

    private void unite(IdentifiantEtablissement etablissement, String code, String territoire) throws Exception {
        mvc.perform(pilote(post("/api/organisation/points-de-service"), etablissement).content(JSON.writeValueAsString(
                        java.util.Map.of("code", code, "codeTerritoire", territoire, "libelle", "Unité " + code))))
                .andExpect(status().isCreated());
    }

    private void equipe(IdentifiantEtablissement etablissement, String unite, String libelle) throws Exception {
        mvc.perform(pilote(post("/api/organisation/equipes"), etablissement).content(JSON.writeValueAsString(
                        java.util.Map.of("codePointDeService", unite, "libelle", libelle, "membres",
                                List.of("intervenant." + unite.toLowerCase())))))
                .andExpect(status().isCreated());
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        JsonNode valeurs = JSON.readTree(mvc.perform(pilote(get("/api/referentiels/" + type), etablissement))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        for (JsonNode valeur : valeurs) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    /* Un NAM valide, distinct à chaque appel : le chiffre de contrôle se cherche, il ne se recopie pas. */
    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "GAGP4001%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return java.util.stream.IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private UUID usager(IdentifiantEtablissement etablissement) {
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Nom', 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai')",
                usager, etablissement.code(), nam(),
                java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)), Timestamp.from(Instant.now()));
        return usager;
    }

    /** La structure de Santé Québec Gaspésie, telle que la décrit la mise en contexte du Devis. */
    private IdentifiantEtablissement gaspesie() throws Exception {
        IdentifiantEtablissement gaspesie = nouvelEtablissement();
        for (String rls : RLS_GASPESIE) {
            territoire(gaspesie, rls);
        }
        unite(gaspesie, "UNITE-COTE", code("La Côte-de-Gaspé"));
        unite(gaspesie, "UNITE-BAIE-1", code("La Baie-des-Chaleurs"));
        unite(gaspesie, "UNITE-BAIE-2", code("La Baie-des-Chaleurs"));
        unite(gaspesie, "UNITE-ROCHER", code("Le Rocher-Percé"));
        unite(gaspesie, "UNITE-HAUTE", code("La Haute-Gaspésie"));
        for (String unite : List.of("UNITE-COTE", "UNITE-BAIE-1", "UNITE-BAIE-2", "UNITE-ROCHER", "UNITE-HAUTE")) {
            equipe(gaspesie, unite, "Équipe SAD " + unite);
        }
        return gaspesie;
    }

    @Test
    @DisplayName("12.1 — Gaspésie (4 RLS, 5 équipes) et Bas-Saint-Laurent (8 RLS) se déclarent sur la même plateforme")
    void deuxStructures() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        IdentifiantEtablissement basSaintLaurent = nouvelEtablissement();
        for (String rls : RLS_BAS_SAINT_LAURENT) {
            territoire(basSaintLaurent, rls);
        }

        mvc.perform(pilote(get("/api/organisation/territoires"), gaspesie)).andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(pilote(get("/api/organisation/equipes"), gaspesie)).andExpect(jsonPath("$", hasSize(5)));
        mvc.perform(pilote(get("/api/organisation/points-de-service"), gaspesie)
                        .param("territoire", code("La Baie-des-Chaleurs")))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(pilote(get("/api/organisation/territoires"), basSaintLaurent))
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[?(@.code == 'KAMOURASKA')].actif").value(true));
    }

    @Test
    @DisplayName("1.2 — une unité se qualifie d'un type et de services; territoire et unité se désactivent sans disparaître")
    void qualifierEtDesactiver() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        String clsc = valeur(gaspesie, "type-d-unite-administrative", "CLSC");
        String soins = valeur(gaspesie, "service-offert", "SOINS_INFIRMIERS");

        mvc.perform(pilote(put("/api/organisation/points-de-service/UNITE-ROCHER"), gaspesie)
                        .content("""
                                {"libelle":"Unité du Rocher-Percé","adresse":null,"type":"%s","services":["%s"],"actif":true}
                                """.formatted(clsc, soins)))
                .andExpect(status().isNoContent());
        mvc.perform(pilote(get("/api/organisation/points-de-service"), gaspesie).param("territoire", "LE-ROCHER-PERCE"))
                .andExpect(jsonPath("$[0].type.code").value("CLSC"))
                .andExpect(jsonPath("$[0].services[0].code").value("SOINS_INFIRMIERS"));

        mvc.perform(pilote(put("/api/organisation/territoires/LA-HAUTE-GASPESIE"), gaspesie)
                        .content("{\"libelle\":\"La Haute-Gaspésie\",\"actif\":false}"))
                .andExpect(status().isNoContent());
        mvc.perform(pilote(get("/api/organisation/territoires"), gaspesie))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[?(@.code == 'LA-HAUTE-GASPESIE')].actif").value(false));
        mvc.perform(pilote(post("/api/organisation/points-de-service"), gaspesie).content(
                        "{\"code\":\"UNITE-HAUTE-2\",\"codeTerritoire\":\"LA-HAUTE-GASPESIE\",\"libelle\":\"Autre\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(put("/api/organisation/territoires/LA-HAUTE-GASPESIE"), gaspesie, "ROLE_TS_INTERVENANT")
                        .content("{\"libelle\":\"X\",\"actif\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("1.3 — la cible vaut par unité, puis territoire, puis établissement; la charge la lit; rien ne franchit l'établissement")
    void parametresParLieu() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        IdentifiantEtablissement voisin = gaspesie();
        String sapa = valeur(gaspesie, "programme", "SAPA");
        String baie = code("La Baie-des-Chaleurs");
        for (String intervenant : List.of("inf.a", "inf.b")) {
            mvc.perform(administration(put("/api/organisation/rattachements/intervenants/" + intervenant
                            + "/port-d-attache"), gaspesie).content("{\"codePointDeService\":\"UNITE-BAIE-1\"}"))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(administration(put("/api/organisation/rattachements/intervenants/inf.c/port-d-attache"), gaspesie)
                        .content("{\"codePointDeService\":\"UNITE-BAIE-2\"}"))
                .andExpect(status().isNoContent());
        for (int i = 0; i < 3; i++) {
            mvc.perform(pilote(put("/api/registre-usagers/" + usager(gaspesie) + "/rattachement"), gaspesie)
                            .content("{\"territoire\":\"%s\",\"programmes\":[\"%s\"]}".formatted(baie, sapa)))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(administration(put("/api/administration/parametres/usager/" + CIBLE), gaspesie)
                .content("{\"valeur\":\"40\"}")).andExpect(status().isOk());
        surcharger(gaspesie, "TERRITOIRE", baie, "30", null).andExpect(status().isOk());
        surcharger(gaspesie, "UNITE", "UNITE-BAIE-1", "2", null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.valeur").value("2"));
        String demain = LocalDate.now(ZoneId.of("America/Toronto")).plusDays(2).toString();
        surcharger(gaspesie, "UNITE", "UNITE-BAIE-2", "99", demain).andExpect(status().isOk());

        String charge = "$.territoires[?(@.code == '" + baie + "')]";
        mvc.perform(pilote(get("/api/registre-usagers/charge-des-territoires"), gaspesie))
                .andExpect(status().isOk())
                .andExpect(jsonPath(charge + ".usagers").value(3))
                .andExpect(jsonPath(charge + ".intervenants").value(3))
                .andExpect(jsonPath(charge + ".capacite").value(34))
                .andExpect(jsonPath(charge + ".programmes[0].programme.code").value("SAPA"))
                .andExpect(jsonPath(charge + ".unites[?(@.code == 'UNITE-BAIE-1')].provenance").value("UNITE"))
                .andExpect(jsonPath(charge + ".unites[?(@.code == 'UNITE-BAIE-2')].cible").value(30))
                .andExpect(jsonPath(charge + ".unites[?(@.code == 'UNITE-BAIE-2')].provenance").value("TERRITOIRE"))
                .andExpect(jsonPath("$.territoires[?(@.code == 'LE-ROCHER-PERCE')].unites[0].provenance")
                        .value("ETABLISSEMENT"));
        mvc.perform(administration(get("/api/organisation/parametres-locaux"), gaspesie))
                .andExpect(jsonPath("$[?(@.module == 'usager')].territoires[?(@.code == '" + baie
                        + "')].unites[?(@.code == 'UNITE-BAIE-2')].historique[0].valeur").value("99"));

        mvc.perform(pilote(get("/api/registre-usagers/charge-des-territoires"), voisin))
                .andExpect(jsonPath(charge + ".usagers").value(0))
                .andExpect(jsonPath(charge + ".unites[?(@.code == 'UNITE-BAIE-1')].provenance").value("DEFAUT"));
        surcharger(gaspesie, "UNITE", "UNITE-BAIE-1", "", null).andExpect(jsonPath("$.valeur").doesNotExist());
        mvc.perform(pilote(get("/api/registre-usagers/charge-des-territoires"), gaspesie))
                .andExpect(jsonPath(charge + ".unites[?(@.code == 'UNITE-BAIE-1')].provenance").value("TERRITOIRE"));
        assertThat(jdbc.queryForObject("select count(*) from parametre_localise where etablissement = ?", Long.class,
                gaspesie.code())).as("ajout seul : le retour à l'héritage est une ligne de plus").isEqualTo(4);
    }

    @Test
    @DisplayName("1.3 — refus : date passée, paramètre d'établissement, lieu désactivé, autre rôle")
    void refus() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        surcharger(gaspesie, "TERRITOIRE", "LE-ROCHER-PERCE", "20", "2001-01-01").andExpect(status().isUnprocessableEntity());
        mvc.perform(administration(put("/api/organisation/parametres-locaux/identite/motDePasseLongueurMinimale"), gaspesie)
                        .content("{\"niveau\":\"TERRITOIRE\",\"code\":\"LE-ROCHER-PERCE\",\"valeur\":\"20\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(pilote(put("/api/organisation/territoires/LE-ROCHER-PERCE"), gaspesie)
                .content("{\"libelle\":\"Le Rocher-Percé\",\"actif\":false}")).andExpect(status().isNoContent());
        surcharger(gaspesie, "TERRITOIRE", "LE-ROCHER-PERCE", "20", null).andExpect(status().isUnprocessableEntity());
        mvc.perform(pilote(put("/api/registre-usagers/" + usager(gaspesie) + "/rattachement"), gaspesie)
                        .content("{\"territoire\":\"LE-ROCHER-PERCE\",\"programmes\":[]}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(pilote(get("/api/organisation/parametres-locaux"), gaspesie)).andExpect(status().isForbidden());
        mvc.perform(en(get("/api/registre-usagers/rattachements"), gaspesie, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("US-613 — les cinq paramètres SAD se règlent par lieu, nommés; la tournée lit la durée hors ligne au port d'attache")
    void parametresSadParLieu() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        String baie = code("La Baie-des-Chaleurs");
        mvc.perform(administration(get("/api/organisation/parametres-locaux"), gaspesie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.module == 'planification')].champs[?(@.cle == 'conflitChevauchement')]"
                        + ".libelle").value("Conflit de planification : interventions qui se chevauchent"))
                .andExpect(jsonPath("$[?(@.module == 'planification')].champs[?(@.cle == 'conflitChevauchement')]"
                        + ".choix[1]").value("BLOCAGE"))
                .andExpect(jsonPath("$[?(@.module == 'planification')].champs[?(@.cle == "
                        + "'routeToleranceDEcartMinutes')].cle").exists())
                .andExpect(jsonPath("$[?(@.module == 'dossier-sante')].champs[0].cle").value("noteTardiveApresMinutes"))
                .andExpect(jsonPath("$[?(@.module == 'telesurveillance')].champs[?(@.cle == "
                        + "'delaiPriseEnChargeCritiqueMinutes')].cle").exists())
                .andExpect(jsonPath("$[?(@.module == 'terrain')].champs[0].cle").value("tourneeConservationHeures"));

        surcharge(gaspesie, "dossier-sante/noteTardiveApresMinutes", "TERRITOIRE", baie, "240")
                .andExpect(status().isOk());
        surcharge(gaspesie, "planification/conflitChevauchement", "UNITE", "UNITE-BAIE-1", "BLOCAGE")
                .andExpect(status().isOk());
        surcharge(gaspesie, "planification/conflitChevauchement", "UNITE", "UNITE-BAIE-1", "PEUT-ETRE")
                .andExpect(status().isUnprocessableEntity());
        surcharge(gaspesie, "terrain/tourneeJoursSuivants", "TERRITOIRE", baie, "2")
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(administration(get("/api/organisation/parametres-locaux"), gaspesie))
                .andExpect(jsonPath("$[?(@.module == 'dossier-sante')].territoires[?(@.code == '" + baie
                        + "')].valeurs[0].valeur").value("240"))
                .andExpect(jsonPath("$[?(@.module == 'planification')].territoires[?(@.code == '" + baie
                        + "')].unites[?(@.code == 'UNITE-BAIE-1')].valeurs[?(@.cle == 'conflitChevauchement')]"
                        + ".niveau").value("UNITE"));

        mvc.perform(administration(put("/api/organisation/rattachements/intervenants/inf.a/port-d-attache"), gaspesie)
                .content("{\"codePointDeService\":\"UNITE-BAIE-1\"}")).andExpect(status().isNoContent());
        surcharge(gaspesie, "terrain/tourneeConservationHeures", "UNITE", "UNITE-BAIE-1", "8")
                .andExpect(status().isOk());
        assertThat(dureeHorsLigne(gaspesie, "inf.a")).as("port d'attache UNITE-BAIE-1").isEqualTo(Duration.ofHours(8));
        assertThat(dureeHorsLigne(gaspesie, "inf.b")).as("sans port d'attache : défaut").isEqualTo(Duration.ofHours(24));
    }

    private Duration dureeHorsLigne(IdentifiantEtablissement etablissement, String intervenante) throws Exception {
        JsonNode paquet = JSON.readTree(mvc.perform(get("/api/terrain/tournee")
                        .header("X-Telesoin-Utilisateur", intervenante)
                        .header("X-Telesoin-Etablissement", etablissement.code())
                        .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        return Duration.between(Instant.parse(paquet.get("telechargeA").asString()),
                Instant.parse(paquet.get("expireA").asString()));
    }

    private org.springframework.test.web.servlet.ResultActions surcharge(IdentifiantEtablissement etablissement,
                                                                      String parametre, String niveau, String code,
                                                                      String valeur) throws Exception {
        return mvc.perform(administration(put("/api/organisation/parametres-locaux/" + parametre), etablissement)
                .content(JSON.writeValueAsString(java.util.Map.of("niveau", niveau, "code", code, "valeur", valeur))));
    }

    @Test
    @DisplayName("les rattachements se relisent : usager avec territoire et programmes, intervenant avec équipes et port")
    void relire() throws Exception {
        IdentifiantEtablissement gaspesie = gaspesie();
        UUID usager = usager(gaspesie);
        String sapa = valeur(gaspesie, "programme", "SAPA");
        mvc.perform(pilote(put("/api/registre-usagers/" + usager + "/rattachement"), gaspesie)
                        .content("{\"territoire\":\"LA-COTE-DE-GASPE\",\"programmes\":[\"%s\"]}".formatted(sapa)))
                .andExpect(status().isNoContent());
        mvc.perform(administration(put("/api/organisation/rattachements/intervenants/intervenant.unite-cote/port-d-attache"),
                gaspesie).content("{\"codePointDeService\":\"UNITE-COTE\"}")).andExpect(status().isNoContent());

        mvc.perform(administration(get("/api/registre-usagers/rattachements"), gaspesie))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elements[0].territoire.code").value("LA-COTE-DE-GASPE"))
                .andExpect(jsonPath("$.elements[0].programmes[0].code").value("SAPA"));
        mvc.perform(administration(get("/api/organisation/rattachements/intervenants"), gaspesie))
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[?(@.identifiant == 'intervenant.unite-cote')].portDAttache.code").value("UNITE-COTE"))
                .andExpect(jsonPath("$[?(@.identifiant == 'intervenant.unite-haute')].equipes[0]")
                        .value("Équipe SAD UNITE-HAUTE"));
        mvc.perform(administration(put("/api/organisation/rattachements/intervenants/intervenant.unite-cote/port-d-attache"),
                gaspesie).content("{\"codePointDeService\":null}")).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from port_d_attache where etablissement = ?", Long.class,
                gaspesie.code())).isZero();
    }

    private org.springframework.test.web.servlet.ResultActions surcharger(IdentifiantEtablissement etablissement,
                                                                       String niveau, String code, String valeur,
                                                                       String du) throws Exception {
        java.util.Map<String, Object> corps = new java.util.HashMap<>();
        corps.put("niveau", niveau);
        corps.put("code", code);
        corps.put("valeur", valeur);
        corps.put("effectifDu", du);
        return mvc.perform(administration(put("/api/organisation/parametres-locaux/usager/" + CIBLE), etablissement)
                .content(JSON.writeValueAsString(corps)));
    }
}
