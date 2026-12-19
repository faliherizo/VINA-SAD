package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * US-585 (ADR-0184) — la dérogation à un conflit bloquant, de bout en bout sur la vraie base : refusée puis offerte
 * (422, {@code derogeable}), levée avec un motif, consignée avec sa gravité dans la table en ajout seul, relue telle
 * quelle, et nommée dans l'entrée de journal de l'acte — refus compris. Un rôle qui n'a pas la permission ne se la
 * voit pas offrir. Un déplacement levé par dérogation se consigne de même, avec son motif, hors du journal (Liquibase
 * 241).
 */
@AutoConfigureMockMvc
@DisplayName("Dérogation tracée à un conflit d'assignation sur PostgreSQL (US-585)")
class DerogationAuxConflitsSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.derogation.intervenante";
    private static final String COLLEGUE = "essai.derogation.collegue";
    private static final String PILOTE = "essai.derogation.pilote";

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

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/" + type), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private UUID organiser(IdentifiantEtablissement ici) throws Exception {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, COLLEGUE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        List<Map<String, Object>> quarts = new ArrayList<>();
        for (String jour : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            quarts.add(Map.of("jour", jour, "debut", "08:00", "fin", "16:00", "pauses", List.of()));
        }
        mvc.perform(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/versions"), ici)
                        .content(JSON.writeValueAsString(Map.of("dateEffet", LocalDate.now(FUSEAU).toString(),
                                "quarts", quarts, "secteurs", List.of()))))
                .andExpect(status().isCreated());
        return equipe;
    }

    /** Une occurrence, dans sept jours de 9 h à 10 h, qui exige le permis de conduire que personne ne détient. */
    private String occurrenceExigeantLePermis(IdentifiantEtablissement ici, UUID equipe, LocalDate jour)
            throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(),
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "CLSC de Gaspé",
                "dureeMinutes", 60, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        commande.put("competences", List.of(valeur(ici, "competence", "PERMIS_DE_CONDUIRE")));
        return lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande))).get("occurrences").get(0).get("identifiant").asString();
    }

    @Test
    @DisplayName("refusée, offerte, levée avec un motif, consignée avec sa gravité et nommée au journal")
    void derogation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        String occurrence = occurrenceExigeantLePermis(ici, equipe, jour);
        String adresse = "/api/planification/occurrences/" + occurrence;
        Map<String, Object> assignation = new HashMap<>(Map.of("intervenants", List.of(INTERVENANTE),
                "toutesLesOccurrencesAVenir", false, "motifDAcceptation", "Seule infirmière de garde"));

        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(assignation)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.derogeable").value(true))
                .andExpect(jsonPath("$.conflits[0].nature").value("COMPETENCE_MANQUANTE"));
        mvc.perform(comme(post(adresse + "/assignation"), ici, COLLEGUE, "ROLE_TS_INTERVENANT")
                        .content(JSON.writeValueAsString(assignation))).andExpect(status().isForbidden());

        assignation.put("derogation", true);
        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(assignation)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avertissementsAcceptes[?(@.nature == 'COMPETENCE_MANQUANTE')].gravite")
                        .value("BLOCAGE"));
        assertThat(jdbc.queryForObject("select gravite from avertissement_accepte where etablissement = ? "
                + "and nature = 'COMPETENCE_MANQUANTE'", String.class, ici.code())).isEqualTo("BLOCAGE");
        JsonNode lue = lire(pilote(get(adresse), ici));
        assertThat(lue.get("participants").get(0).get("motifDAcceptation").asString())
                .isEqualTo("Seule infirmière de garde");
        assertThat(lue.get("participants").get(0).get("avertissementsAcceptes").toString())
                .contains("Bloquant — Compétence");
        List<String> precisions = jdbc.queryForList("select precision_de_l_acte from journal_utilisation "
                + "where etablissement = ? and acte = 'ASSIGNER_UNE_INTERVENTION' order by survenu_a", String.class,
                ici.code());
        String leve = INTERVENANTE + " COMPETENCE_MANQUANTE (BLOCAGE)";
        assertThat(precisions).as("le refus, puis la dérogation, nommés au journal")
                .anySatisfy(precision -> assertThat(precision).startsWith("Refus, conflits bloquants : ")
                        .contains(leve))
                .anySatisfy(precision -> assertThat(precision).startsWith("Dérogation, conflits levés : ")
                        .contains(leve));
    }

    @Test
    @DisplayName("un déplacement levé par dérogation garde son motif et la gravité de ses conflits, en ajout seul, "
            + "sans que le motif n'entre au journal")
    void deplacementParDerogation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        String occurrence = occurrenceExigeantLePermis(ici, equipe, jour);
        String adresse = "/api/planification/occurrences/" + occurrence;
        mvc.perform(pilote(post(adresse + "/assignation"), ici).content(JSON.writeValueAsString(Map.of(
                        "intervenants", List.of(INTERVENANTE), "toutesLesOccurrencesAVenir", false,
                        "motifDAcceptation", "Seule infirmière de garde", "derogation", true))))
                .andExpect(status().isOk());
        String motif = "Rendez-vous médical de l'usagère déplacé";
        Map<String, Object> deplacement = new HashMap<>(Map.of("debut", jour.atTime(13, 0).toString(),
                "motifDAcceptation", motif));

        mvc.perform(pilote(post(adresse + "/deplacement"), ici).content(JSON.writeValueAsString(deplacement)))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.derogeable").value(true));
        assertThat(jdbc.queryForObject("select count(*) from deplacement_occurrence where etablissement = ?",
                Integer.class, ici.code())).as("un refus ne consigne rien").isZero();
        deplacement.put("derogation", true);
        mvc.perform(pilote(post(adresse + "/deplacement"), ici).content(JSON.writeValueAsString(deplacement)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.debut").value("13:00"));

        Map<String, Object> consigne = jdbc.queryForMap("select identifiant, deplace_par, motif_acceptation, "
                + "nouveau_debut, debut_quitte from deplacement_occurrence where etablissement = ? and occurrence_id = ?",
                ici.code(), UUID.fromString(occurrence));
        assertThat(consigne.get("deplace_par")).isEqualTo(PILOTE);
        assertThat(consigne.get("motif_acceptation")).isEqualTo(motif);
        assertThat(consigne.get("nouveau_debut").toString()).isNotEqualTo(consigne.get("debut_quitte").toString());
        assertThat(jdbc.queryForList("select intervenant || ' ' || nature || ' ' || gravite from "
                + "conflit_accepte_au_deplacement where deplacement_id = ? order by rang", String.class,
                consigne.get("identifiant"))).containsExactly(INTERVENANTE + " COMPETENCE_MANQUANTE BLOCAGE",
                INTERVENANTE + " PERMISSION_MANQUANTE AVERTISSEMENT");
        mvc.perform(pilote(get(adresse + "/deplacements"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nouvelle").value(jour + " 13:00–14:00"))
                .andExpect(jsonPath("$[0].par").value(PILOTE))
                .andExpect(jsonPath("$[0].motif").value(motif))
                .andExpect(jsonPath("$[0].derogation").value(true))
                .andExpect(jsonPath("$[0].conflits[0].nature").value("COMPETENCE_MANQUANTE"))
                .andExpect(jsonPath("$[0].conflits[0].gravite").value("BLOCAGE"))
                .andExpect(jsonPath("$[1]").doesNotExist());
        mvc.perform(pilote(get(adresse + "/deplacements"), nouvelEtablissement()))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForList("select j::text from journal_utilisation j where etablissement = ? "
                + "and acte = 'DEPLACER_UNE_OCCURRENCE'", String.class, ici.code()))
                .as("le journal nomme les conflits, jamais le motif")
                .anySatisfy(entree -> assertThat(entree).contains("Dérogation, conflits levés : "))
                .allSatisfy(entree -> assertThat(entree).doesNotContain(motif));
        assertThatThrownBy(() -> jdbc.update("update deplacement_occurrence set motif_acceptation = 'réécrit' "
                + "where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from conflit_accepte_au_deplacement where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
    }
}
