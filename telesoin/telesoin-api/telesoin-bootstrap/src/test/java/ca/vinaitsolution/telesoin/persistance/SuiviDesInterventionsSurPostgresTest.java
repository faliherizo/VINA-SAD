package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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
 * Lot E5 — critères 5.6 et 3.5 du Devis, de bout en bout sur la vraie base (ADR-0051) : quatre visites d'hier —
 * réalisée et confirmée, sans participant, annulée, suspendue — se suivent chacune dans son état, avec le
 * décompte par état; la consigne de sécurité de Louise est signalée au suivi et à l'agenda de l'équipe, lue par le
 * port de la fiche usager.
 */
@AutoConfigureMockMvc
@DisplayName("Suivi des interventions et consignes à l'agenda sur PostgreSQL (critères 5.6, 3.5)")
class SuiviDesInterventionsSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.suivi.intervenante";
    private static final String PILOTE = "essai.suivi.pilote";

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

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(pilote(get("/api/referentiels/" + type), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private UUID usager(IdentifiantEtablissement ici) throws Exception {
        return UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString());
    }

    private static String nam() {
        String debut = "SUIV%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(candidat -> {
                    try {
                        new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie(candidat);
                        return true;
                    } catch (RuntimeException invalide) {
                        return false;
                    }
                }).findFirst().orElseThrow();
    }

    /** L'équipe, et les quatre occurrences d'hier, écrites comme la planification l'aurait fait. */
    private record Prevu(UUID equipe, LocalDate hier, Map<String, UUID> occurrences) {
    }

    private Prevu prevoir(IdentifiantEtablissement ici, UUID louise) throws Exception {
        String code = ici.code();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values "
                + "(?, ?, ?, ?, ?, ?, ?, '12, rue des Érables', 60, '08:00', '18:00', ?, ?, ?)", intervention, code,
                equipe, louise, valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                valeur(ici, "priorite-d-intervention", "REGULIERE"), hier, PILOTE, LocalDateTime.now().minusDays(7));
        Map<String, UUID> occurrences = new HashMap<>();
        occurrences.put("realisee", occurrence(ici, intervention, equipe, louise, hier, 9, INTERVENANTE));
        occurrences.put("sans-participant", occurrence(ici, intervention, equipe, louise, hier, 11, null));
        UUID annulee = occurrence(ici, intervention, equipe, louise, hier, 13, INTERVENANTE);
        jdbc.update("update occurrence_intervention set annulee_par = ?, annulee_a = ?, motif_annulation = "
                + "'Hospitalisation' where identifiant = ?", PILOTE, LocalDateTime.now(), annulee);
        UUID suspendue = occurrence(ici, intervention, equipe, louise, hier, 15, INTERVENANTE);
        jdbc.update("update occurrence_intervention set suspension_id = ? where identifiant = ?", UUID.randomUUID(),
                suspendue);
        return new Prevu(equipe, hier, occurrences);
    }

    private UUID occurrence(IdentifiantEtablissement ici, UUID intervention, UUID equipe, UUID louise, LocalDate jour,
                            int heure, String participant) {
        UUID occurrence = UUID.randomUUID();
        LocalDateTime debut = LocalDateTime.ofInstant(jour.atTime(heure, 0).atZone(FUSEAU).toInstant(),
                ZoneOffset.UTC);
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                intervention, ici.code(), equipe, louise, jour, debut, debut.plusHours(1));
        if (participant != null) {
            jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                    + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(),
                    occurrence, ici.code(), louise, participant, PILOTE, debut.minusDays(1));
        }
        return occurrence;
    }

    private void consigner(IdentifiantEtablissement ici, UUID louise) throws Exception {
        lire(comme(post("/api/registre-usagers/{id}/consignes-de-securite", louise), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of(
                "categorie", valeur(ici, "categorie-de-consigne-de-securite", "INTERVENTION_A_DEUX").toString(),
                "texte", "Chien non attaché", "debut", LocalDate.now(FUSEAU).minusDays(2).toString()))));
    }

    private void confirmer(IdentifiantEtablissement ici, UUID occurrence, LocalDate hier) throws Exception {
        Map<String, Object> confirmation = Map.of("mode", "PAR_L_INTERVENANT",
                "statut", valeur(ici, "statut-de-realisation", "REALISE").toString(),
                "debut", hier.atTime(9, 0).toString(), "fin", hier.atTime(9, 50).toString());
        mvc.perform(comme(post("/api/services-rendus/occurrences/" + occurrence), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(confirmation))).andExpect(status().isCreated());
    }

    private static long nombre(JsonNode suivi, String etat) {
        for (JsonNode ligne : suivi.get("decompte")) {
            if (ligne.get("etat").asString().equals(etat)) {
                return ligne.get("nombre").asLong();
            }
        }
        throw new AssertionError("état absent du décompte : " + etat);
    }

    @Test
    @DisplayName("5.6 — chaque intervention dans son état, le décompte par état, les filtres; 3.5 — la consigne")
    void suivi() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        consigner(ici, louise);
        Prevu prevu = prevoir(ici, louise);
        confirmer(ici, prevu.occurrences().get("realisee"), prevu.hier());
        String adresse = "/api/services-rendus/suivi-des-interventions?equipe=" + prevu.equipe() + "&du="
                + prevu.hier() + "&au=" + prevu.hier();

        JsonNode suivi = lire(pilote(get(adresse), ici));

        assertThat(suivi.get("total").asInt()).isEqualTo(4);
        assertThat(suivi.get("interventions").findValuesAsString("libelleEtat")).containsExactly("Réalisée",
                "Non assignée", "Annulée", "Suspendue avec les services de l'usager");
        assertThat(nombre(suivi, "REALISEE")).isEqualTo(1);
        assertThat(nombre(suivi, "NON_ASSIGNEE")).isEqualTo(1);
        assertThat(nombre(suivi, "ANNULEE")).isEqualTo(1);
        assertThat(nombre(suivi, "SUSPENDUE")).isEqualTo(1);
        assertThat(nombre(suivi, "REFUSEE")).isZero();
        JsonNode realisee = suivi.get("interventions").get(0);
        assertThat(realisee.get("statut").asString()).isEqualTo("Réalisé");
        assertThat(realisee.get("mode").get("libelle").asString()).isEqualTo("Visite à domicile");
        assertThat(realisee.get("usager").get("nom").asString()).contains("Tremblay");
        assertThat(realisee.get("consignes").get(0).get("categorie").asString()).isEqualTo("Intervention à deux");
        assertThat(realisee.get("consignes").get(0).get("texte").asString()).isEqualTo("Chien non attaché");

        assertThat(lire(pilote(get(adresse + "&etat=NON_ASSIGNEE"), ici)).get("interventions")).hasSize(1);
        assertThat(lire(pilote(get(adresse + "&intervenant=" + INTERVENANTE), ici)).get("total").asInt())
                .isEqualTo(3);
        mvc.perform(pilote(get(adresse + "&etat=PAS_UN_ETAT"), ici)).andExpect(status().isUnprocessableEntity());
        mvc.perform(pilote(get("/api/services-rendus/suivi-des-interventions?equipe=" + UUID.randomUUID()), ici))
                .andExpect(status().isNotFound());
        mvc.perform(comme(get(adresse), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        mvc.perform(pilote(get(adresse), nouvelEtablissement())).andExpect(status().isNotFound());

        UUID calme = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Équipe sans visite', true)", calme, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", calme, PILOTE);
        JsonNode vide = lire(pilote(get("/api/services-rendus/suivi-des-interventions?equipe=" + calme + "&du="
                + prevu.hier() + "&au=" + prevu.hier()), ici));
        assertThat(vide.get("interventions")).isEmpty();
        assertThat(nombre(vide, "PLANIFIEE")).isZero();
    }

    @Test
    @DisplayName("3.5 — l'occurrence de l'agenda signale les consignes en vigueur de son usager")
    void consignesALAgenda() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        consigner(ici, louise);
        Prevu prevu = prevoir(ici, louise);

        JsonNode agenda = lire(pilote(get("/api/planification/equipes/" + prevu.equipe() + "/agenda?vue=JOUR&jour="
                + prevu.hier()), ici));

        JsonNode occurrences = agenda.get("jours").get(0).get("occurrences");
        assertThat(occurrences).isNotEmpty();
        for (JsonNode occurrence : occurrences) {
            assertThat(occurrence.get("consignes").get(0).get("texte").asString()).isEqualTo("Chien non attaché");
        }
        JsonNode leSien = lire(comme(get("/api/planification/agenda?vue=JOUR&jour=" + prevu.hier()), ici,
                INTERVENANTE, "ROLE_TS_INTERVENANT"));
        assertThat(leSien.get("jours").get(0).get("occurrences").get(0).get("consignes").get(0).get("categorie")
                .asString()).isEqualTo("Intervention à deux");
    }
}
