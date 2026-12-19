package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * Lot E1 — critère 5.1 du Devis, de bout en bout sur la vraie base : horaire type daté, exception
 * ponctuelle, absences déclarées et annulées, disponibilité effective au fuseau de l'établissement, vue
 * d'équipe; ajout seul imposé par la base, actes journalisés, rien qui franchisse l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Horaires, absences et disponibilités sur PostgreSQL (critère 5.1)")
class HorairesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.horaire.intervenante";
    private static final String PILOTE = "essai.horaire.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DisponibilitesDesIntervenants disponibilites;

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

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                              IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, INTERVENANTE, "ROLE_TS_INTERVENANT");
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private UUID organiser(IdentifiantEtablissement ici) {
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        jdbc.update("insert into point_de_service (code, etablissement, code_territoire, libelle, actif) "
                + "values ('CLSC-GASPE', ?, 'GASPE', 'CLSC de Gaspé', true)", ici.code());
        jdbc.update("insert into port_d_attache (etablissement, intervenant, code_point_de_service) values (?, ?, ?)",
                ici.code(), INTERVENANTE, "CLSC-GASPE");
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC-GASPE', 'Soutien à domicile Gaspé', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        return equipe;
    }

    private static Map<String, Object> horaireDeJour(LocalDate effet) {
        List<Map<String, Object>> quarts = new ArrayList<>();
        for (String jour : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            quarts.add(Map.of("jour", jour, "debut", "08:00", "fin", "16:00",
                    "pauses", List.of(Map.of("debut", "12:00", "fin", "12:30"))));
        }
        return Map.of("dateEffet", effet.toString(), "quarts", quarts, "secteurs", List.of("GASPE"));
    }

    private String maladie(IdentifiantEtablissement ici) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/type-d-absence"), ici))) {
            if (valeur.get("code").asString().equals("MALADIE")) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("type d'absence MALADIE absent des semences");
    }

    @Test
    @DisplayName("5.1 — horaire daté, exception, absence partielle, disponibilité et semaine d'équipe; ajout seul imposé")
    void horaireExceptionAbsenceEtDisponibilite() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        LocalDate apresDemain = aujourdHui.plusDays(2);

        mvc.perform(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/versions"), ici)
                        .content(JSON.writeValueAsString(horaireDeJour(aujourdHui))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.statut").value("EN_VIGUEUR"))
                .andExpect(jsonPath("$.secteurs[0].libelle").value("RLS Gaspé"))
                .andExpect(jsonPath("$.quarts.length()").value(7));
        mvc.perform(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/versions"), ici)
                        .content(JSON.writeValueAsString(horaireDeJour(aujourdHui.minusDays(1)))))
                .andExpect(status().is4xxClientError());
        JsonNode exception = lire(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/exceptions"), ici)
                .content(JSON.writeValueAsString(Map.of("date", aujourdHui.plusDays(1).toString(),
                        "plages", List.of(Map.of("debut", "06:00", "fin", "10:00")), "motif", "Formation"))));
        JsonNode absence = lire(intervenante(post("/api/horaires/mon-horaire/absences"), ici)
                .content(JSON.writeValueAsString(Map.of("type", maladie(ici),
                        "debut", apresDemain + "T13:00", "fin", apresDemain + "T15:00", "motif", "Rendez-vous"))));
        assertThat(absence.get("type").get("code").asString()).isEqualTo("MALADIE");

        mvc.perform(intervenante(get("/api/horaires/mon-horaire").param("semaine", aujourdHui.toString()), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervenant").value(INTERVENANTE))
                .andExpect(jsonPath("$.fuseau").value("America/Toronto"))
                .andExpect(jsonPath("$.portDAttache.libelle").value("CLSC de Gaspé"))
                .andExpect(jsonPath("$.versions[0].statut").value("EN_VIGUEUR"))
                .andExpect(jsonPath("$.versions[0].quarts[0].plage.pauses[0].debut").value("12:00"))
                .andExpect(jsonPath("$.exceptions.length()").value(1))
                .andExpect(jsonPath("$.absences.length()").value(1))
                .andExpect(jsonPath("$.jours.length()").value(7));
        DisponibiliteEffective jour = disponibilites.de(new ContexteAutorisation(PILOTE, ici, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE)), INTERVENANTE, apresDemain, apresDemain);
        assertThat(jour.dureeDisponible()).as("7 h 30 prévues, 2 h d'absence").isEqualTo(Duration.ofMinutes(330));
        Intervalle visite = new Intervalle(apresDemain.atTime(14, 0).atZone(FUSEAU).toInstant(),
                apresDemain.atTime(15, 0).atZone(FUSEAU).toInstant());
        assertThat(jour.couvre(visite)).as("une visite pendant l'absence est un conflit").isFalse();
        assertThat(disponibilites.de(new ContexteAutorisation(PILOTE, ici, Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE)),
                INTERVENANTE, aujourdHui.plusDays(1), aujourdHui.plusDays(1)).dureeDisponible())
                .as("l'exception remplace le quart du jour").isEqualTo(Duration.ofHours(4));

        mvc.perform(pilote(get("/api/horaires/equipes"), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identifiant").value(equipe.toString()));
        mvc.perform(pilote(get("/api/horaires/intervenants"), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identifiant").value(INTERVENANTE))
                .andExpect(jsonPath("$[0].portDAttache.code").value("CLSC-GASPE"));
        mvc.perform(pilote(get("/api/horaires/equipes/" + equipe + "/semaine"), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.jours.length()").value(7))
                .andExpect(jsonPath("$.jours[0].membres.length()").value(2));
        mvc.perform(pilote(get("/api/horaires/intervenants/" + INTERVENANTE), ici)).andExpect(status().isOk())
                .andExpect(jsonPath("$.intervenant").value(INTERVENANTE));

        String idAbsence = absence.get("identifiant").asString();
        String idException = exception.get("identifiant").asString();
        assertThatThrownBy(() -> jdbc.update("update horaire_type set date_effet = date_effet - 30 where intervenant = ?",
                INTERVENANTE)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from horaire_type_quart where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update horaire_exception_plage set fin = '11:00' where exception_id = ?",
                UUID.fromString(idException))).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update absence_intervenant set motif = 'falsifié' where identifiant = ?",
                UUID.fromString(idAbsence))).hasMessageContaining("une seule annulation");
        assertThatThrownBy(() -> jdbc.update("delete from absence_intervenant where identifiant = ?",
                UUID.fromString(idAbsence))).hasMessageContaining("une seule annulation");

        mvc.perform(intervenante(post("/api/horaires/absences/" + idAbsence + "/annulation"), ici)
                        .content("{\"motif\":\"Rendez-vous déplacé\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.annulee").value(true));
        mvc.perform(pilote(post("/api/horaires/exceptions/" + idException + "/annulation"), ici)
                        .content("{\"motif\":\"Formation reportée\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.motifAnnulation").value("Formation reportée"));
        assertThatThrownBy(() -> jdbc.update("update horaire_exception set motif_annulation = 'réécrite' "
                + "where identifiant = ?", UUID.fromString(idException))).hasMessageContaining("une seule annulation");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte in "
                + "('FIXER_UN_HORAIRE', 'PREVOIR_UNE_EXCEPTION_D_HORAIRE', 'DECLARER_UNE_ABSENCE', 'ANNULER_UNE_ABSENCE', "
                + "'ANNULER_UNE_EXCEPTION_D_HORAIRE') and reussi", Long.class, ici.code()))
                .as("chaque geste réussi est journalisé").isEqualTo(5);
    }

    @Test
    @DisplayName("5.1 — par défaut refusé : intervenant sans gestion, autre établissement, pilote d'une autre équipe")
    void refusParDefaut() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        organiser(ici);
        IdentifiantEtablissement voisin = nouvelEtablissement();
        LocalDate demain = LocalDate.now(FUSEAU).plusDays(1);

        mvc.perform(intervenante(post("/api/horaires/intervenants/" + INTERVENANTE + "/versions"), ici)
                        .content(JSON.writeValueAsString(horaireDeJour(demain))))
                .andExpect(status().isForbidden());
        mvc.perform(intervenante(get("/api/horaires/equipes"), ici)).andExpect(status().isForbidden());
        mvc.perform(comme(get("/api/horaires/mon-horaire"), ici, "essai.parc", "ROLE_TS_PARC"))
                .andExpect(status().isForbidden());
        mvc.perform(pilote(get("/api/horaires/intervenants/" + INTERVENANTE), voisin)).andExpect(status().isNotFound());
        mvc.perform(pilote(post("/api/horaires/absences/" + UUID.randomUUID() + "/annulation"), ici)
                .content("{\"motif\":\"m\"}")).andExpect(status().isNotFound());
        mvc.perform(pilote(get("/api/horaires/equipes/" + UUID.randomUUID() + "/semaine"), ici))
                .andExpect(status().isNotFound());
        mvc.perform(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/absences"), ici)
                .content(JSON.writeValueAsString(Map.of("type", maladie(ici), "debut", demain + "T10:00",
                        "fin", demain + "T09:00")))).andExpect(status().is4xxClientError());
        assertThat(lire(pilote(post("/api/horaires/intervenants/" + INTERVENANTE + "/absences"), ici)
                .content(JSON.writeValueAsString(Map.of("type", maladie(ici), "debut", demain + "T00:00",
                        "fin", demain.plusDays(1) + "T00:00")))).get("declareePar").asString()).isEqualTo(PILOTE);
    }
}
