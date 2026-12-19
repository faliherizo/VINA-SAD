package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.rapport.ContratDuDepotDesCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Addenda 1, Q33 (ADR-0175, Liquibase 216), sur la vraie base : le contrat du dépôt des cibles commun au double en
 * mémoire; les usagers en attente d'un premier service et la durée de l'attente relus des demandes et de leur
 * historique (priorité à la date, clôture sans service, liste d'attente), comparés à la cible déclarée; le détail
 * nominatif journalisé; l'ajout seul tenu par la base; rien qui franchisse l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Cibles de l'attente d'un premier service sur PostgreSQL (addenda 1, Q33; ADR-0175)")
class CiblesDeLAttenteSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Instant FIN = Instant.parse("2026-11-30T17:00:00Z");
    private static final Instant DEBUT = FIN.minusSeconds(30L * 86_400);
    private static final String PILOTE = "essai.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotCiblesDIndicateurs depot;

    @Nested
    @DisplayName("Contrat du dépôt des cibles d'indicateurs")
    class Contrat extends ContratDuDepotDesCiblesDIndicateurs {

        @Override
        protected DepotCiblesDIndicateurs depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                    + "values (?, ?, 'service-offert', ?, null, 99, true)", id, etablissement.code(),
                    "CONTRAT-" + id.toString().substring(0, 8).toUpperCase());
            return new IdentifiantValeur(id);
        }
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", role.equals("ROLE_TS_PILOTAGE") ? PILOTE : "essai.autre")
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder periode(MockHttpServletRequestBuilder requete) {
        return requete.param("debut", DEBUT.toString()).param("fin", FIN.toString());
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, "ROLE_TS_PILOTAGE"))) {
            if (code == null || valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private static LocalDateTime le(String jour) {
        return LocalDateTime.ofInstant(Instant.parse(jour + "T12:00:00Z"), ZoneOffset.UTC);
    }

    /** Les valeurs semées que les demandes nomment. */
    private record Valeurs(UUID soins, UUID aide, UUID programme, UUID reguliere, UUID urgente, UUID provenance) {
    }

    private Valeurs valeurs(IdentifiantEtablissement ici) throws Exception {
        return new Valeurs(valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                valeur(ici, "service-offert", "AIDE_A_DOMICILE"), valeur(ici, "programme", null),
                valeur(ici, "priorite-de-demande", "REGULIERE"), valeur(ici, "priorite-de-demande", "URGENTE"),
                valeur(ici, "provenance-de-demande", null));
    }

    private UUID demande(IdentifiantEtablissement ici, Valeurs v, UUID usager, UUID service, String recue) {
        UUID demande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "programme_valeur_id, provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, "
                + "nature, version_du_cycle) values (?, ?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)",
                demande, ici.code(), usager, service, v.programme(), v.provenance(), v.reguliere(), le(recue),
                UUID.randomUUID());
        evenement(ici, demande, usager, 1, "RECEPTION", "NOUVELLE", null, null, recue);
        return demande;
    }

    private void evenement(IdentifiantEtablissement ici, UUID demande, UUID usager, int rang, String nature,
                           String natureEtat, String avant, String apres, String jour) {
        jdbc.update("insert into demande_evenement (identifiant, demande_id, rang, etablissement, usager_id, nature, "
                + "etat, nature_etat, transition, version_du_cycle, avant, apres, motif, auteur, survenue_a, consigne_a) "
                + "values (?, ?, ?, ?, ?, ?, 'X', ?, ?, 1, ?, ?, ?, 'essai', ?, ?)", UUID.randomUUID(), demande, rang,
                ici.code(), usager, nature, natureEtat, nature.equals("TRANSITION") ? "REFUSER" : null, avant, apres,
                avant == null ? null : "Aggravation", le(jour), le(jour));
    }

    /**
     * Marie : soins infirmiers reçue le 1er novembre, passée en urgente le 20, inscrite en liste; aide à domicile reçue
     * le 2. Luc : soins reçue le 15. Paul : servi le 10 novembre après 20 jours. Rose : refusée sans service. Jean :
     * servi en juin, hors période.
     */
    private IdentifiantEtablissement attente() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Valeurs v = valeurs(ici);
        UUID marie = UUID.randomUUID();
        UUID soinsDeMarie = demande(ici, v, marie, v.soins(), "2026-11-01");
        evenement(ici, soinsDeMarie, marie, 2, "PRIORISATION", "NOUVELLE", v.reguliere().toString(),
                v.urgente().toString(), "2026-11-20");
        jdbc.update("insert into liste_attente_inscription (identifiant, demande_id, etablissement, usager_id, "
                + "service_valeur_id, equipe_id, priorite_valeur_id, inscrite_a, inscrite_par) values (?, ?, ?, ?, ?, "
                + "?, ?, ?, 'essai')", UUID.randomUUID(), soinsDeMarie, ici.code(), marie, v.soins(), UUID.randomUUID(),
                v.urgente(), le("2026-11-03"));
        demande(ici, v, marie, v.aide(), "2026-11-02");
        demande(ici, v, UUID.randomUUID(), v.soins(), "2026-11-15");
        UUID paul = UUID.randomUUID();
        evenement(ici, demande(ici, v, paul, v.soins(), "2026-10-21"), paul, 2, "PREMIERE_INTERVENTION", "EN_COURS",
                null, null, "2026-11-10");
        UUID rose = UUID.randomUUID();
        evenement(ici, demande(ici, v, rose, v.soins(), "2026-11-05"), rose, 2, "TRANSITION", "REFUSEE", null, null,
                "2026-11-08");
        UUID jean = UUID.randomUUID();
        evenement(ici, demande(ici, v, jean, v.soins(), "2026-05-01"), jean, 2, "PREMIERE_INTERVENTION", "EN_COURS",
                null, null, "2026-06-01");
        return ici;
    }

    private String cible(String indicateur, String statistique, String valeur) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("indicateur", indicateur);
        corps.put("statistique", statistique);
        corps.put("niveau", "ETABLISSEMENT");
        corps.put("cible", valeur);
        corps.put("du", "2026-01-01");
        corps.put("source", "Entente de gestion 2026-2027");
        return JSON.writeValueAsString(corps);
    }

    private static List<String> ligne(JsonNode rapport, String niveau, String regroupement, String attente) {
        for (JsonNode ligne : rapport.get("lignes")) {
            if (ligne.get(0).asString().equals(niveau) && ligne.get(1).asString().equals(regroupement)
                    && (attente == null || ligne.get(2).asString().equals(attente))) {
                return JSON.convertValue(ligne, JSON.getTypeFactory().constructCollectionType(List.class, String.class));
            }
        }
        throw new AssertionError("ligne absente : " + niveau + "/" + regroupement + " dans " + rapport.get("lignes"));
    }

    @Test
    @DisplayName("Q33 — usagers en attente et durée de l'attente relus des demandes, comparés à la cible déclarée")
    void indicateursEtCibles() throws Exception {
        IdentifiantEtablissement ici = attente();

        JsonNode sansCible = lire(periode(comme(get("/api/rapports/usagers_en_attente_premier_service"), ici,
                "ROLE_TS_PILOTAGE")));
        assertThat(ligne(sansCible, "ETABLISSEMENT", "", null)).containsExactly("ETABLISSEMENT", "", "2", "3", "1", "",
                "", "", "A_FIXER");
        assertThat(ligne(sansCible, "PRIORITE", "Urgente", null)).startsWith("PRIORITE", "Urgente", "1", "1", "1");
        assertThat(ligne(sansCible, "SERVICE", "Soins infirmiers", null)).startsWith("SERVICE", "Soins infirmiers",
                "2", "2", "1");

        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE")
                        .content(cible("USAGERS_EN_ATTENTE", "NOMBRE", "1")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.versions[0].etat").value("EN_VIGUEUR"));
        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE")
                .content(cible("DUREE_DE_L_ATTENTE", "MEDIANE", "30"))).andExpect(status().isCreated());

        JsonNode avecCible = lire(periode(comme(get("/api/rapports/usagers_en_attente_premier_service"), ici,
                "ROLE_TS_EXTRACTION")));
        assertThat(ligne(avecCible, "ETABLISSEMENT", "", null)).endsWith("NOMBRE", "1", "+1", "NON_ATTEINTE");
        JsonNode durees = lire(periode(comme(get("/api/rapports/duree_attente_premier_service"), ici,
                "ROLE_TS_PILOTAGE")));
        assertThat(ligne(durees, "ETABLISSEMENT", "", "ECOULEE")).startsWith("ETABLISSEMENT", "", "ECOULEE", "1",
                "20.0", "20.0", "20.0", "1").endsWith("MEDIANE", "30.0", "-10.0", "ATTEINTE");
        assertThat(ligne(durees, "ETABLISSEMENT", "", "EN_COURS")).startsWith("ETABLISSEMENT", "", "EN_COURS", "3");
        String csv = mvc.perform(periode(comme(get("/api/rapports/usagers_en_attente_premier_service/csv"), ici,
                "ROLE_TS_PILOTAGE")).param("filtre", "niveau:EGAL:ETABLISSEMENT")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv.lines().toList()).hasSize(2).last().isEqualTo("ETABLISSEMENT,,2,3,1,NOMBRE,1,+1,NON_ATTEINTE");
    }

    @Test
    @DisplayName("11.2 — le détail d'une ligne nomme les demandes en attente, se journalise, reste fermé à l'extraction")
    void detail() throws Exception {
        IdentifiantEtablissement ici = attente();
        MockHttpServletRequestBuilder urgente = periode(comme(get(
                "/api/rapports/usagers_en_attente_premier_service/detail"), ici, "ROLE_TS_PILOTAGE"))
                .param("ligne.niveau", "PRIORITE").param("ligne.regroupement", "Urgente");

        mvc.perform(urgente).andExpect(status().isOk())
                .andExpect(jsonPath("$.elements.length()").value(1))
                .andExpect(jsonPath("$.elements[0].cellules[3]").value("Soins infirmiers"))
                .andExpect(jsonPath("$.elements[0].cellules[5]").value("29.2"))
                .andExpect(jsonPath("$.elements[0].cellules[6]").value("true"))
                .andExpect(jsonPath("$.elements[0].lien").value(org.hamcrest.Matchers.startsWith("/demandes/")));
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'CONSULTER_LE_DETAIL_D_UN_INDICATEUR' and auteur = ?", Long.class, ici.code(), PILOTE)).isOne();
        mvc.perform(periode(comme(get("/api/rapports/usagers_en_attente_premier_service/detail"), ici,
                        "ROLE_TS_PILOTAGE")).param("ligne.niveau", "ETABLISSEMENT").param("ligne.regroupement", ""))
                .andExpect(jsonPath("$.elements.length()").value(3));
        mvc.perform(periode(comme(get("/api/rapports/usagers_en_attente_premier_service/detail"), ici,
                        "ROLE_TS_EXTRACTION")).param("ligne.niveau", "PRIORITE").param("ligne.regroupement", "Urgente"))
                .andExpect(status().isForbidden());
        mvc.perform(periode(comme(get("/api/rapports/usagers_en_attente_premier_service/detail"), ici,
                        "ROLE_TS_PILOTAGE")).param("ligne.niveau", "TERRITOIRE").param("ligne.regroupement", ""))
                .andExpect(status().is4xxClientError());
        mvc.perform(periode(comme(get("/api/rapports/usagers_en_attente_premier_service/detail"),
                        nouvelEtablissement(), "ROLE_TS_PILOTAGE")).param("ligne.niveau", "ETABLISSEMENT")
                        .param("ligne.regroupement", ""))
                .andExpect(jsonPath("$.elements.length()").value(0));
    }

    @Test
    @DisplayName("Q33 — cibles en ajout seul, cloisonnées, décrites; déclarées par le pilotage seulement, refus typés")
    void ajoutSeulEtDroits() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        mvc.perform(comme(get("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.versions.length()").value(0))
                .andExpect(jsonPath("$.peutDeclarer").value(true))
                .andExpect(jsonPath("$.regroupements.SERVICE.length()").value(org.hamcrest.Matchers.greaterThan(0)));
        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE")
                .content(cible("USAGERS_EN_ATTENTE", "NOMBRE", "12"))).andExpect(status().isCreated());

        assertThatThrownBy(() -> jdbc.update("update cible_indicateur set valeur = 1 where etablissement = ?",
                ici.code())).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from cible_indicateur where etablissement = ?", ici.code()))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = 'cible_indicateur'",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                + "where c.relname = 'cible_indicateur' and a.attnum > 0 and not a.attisdropped "
                + "and col_description(c.oid, a.attnum) is null", Long.class)).as("colonnes sans commentaire").isZero();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'DECLARER_UNE_CIBLE_D_INDICATEUR' and reussi", Long.class, ici.code())).isOne();

        mvc.perform(comme(get("/api/rapports/cibles"), nouvelEtablissement(), "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$.versions.length()").value(0));
        mvc.perform(comme(get("/api/rapports/cibles"), ici, "ROLE_TS_EXTRACTION")).andExpect(status().isOk())
                .andExpect(jsonPath("$.peutDeclarer").value(false));
        mvc.perform(comme(get("/api/rapports/cibles"), ici, "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_EXTRACTION")
                .content(cible("USAGERS_EN_ATTENTE", "NOMBRE", "3"))).andExpect(status().isForbidden());
        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE")
                        .content(cible("USAGERS_EN_ATTENTE", "NOMBRE", "-3")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Une cible est un nombre positif ou nul, à une décimale au plus."));
        mvc.perform(comme(post("/api/rapports/cibles"), ici, "ROLE_TS_PILOTAGE").header("Accept-Language", "en")
                        .content(cible("DUREE_DE_L_ATTENTE", "NOMBRE", "3")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("This statistic does not apply to this indicator."));
    }
}
