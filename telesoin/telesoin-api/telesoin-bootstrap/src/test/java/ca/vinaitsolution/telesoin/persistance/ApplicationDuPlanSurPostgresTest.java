package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 * Le plan de routes appliqué aux assignations, et les avis aux intervenants touchés, sur PostgreSQL (critère 6.5;
 * ADR-0069, Liquibase 113) : par l'API, de la version du plan jusqu'à la prise de connaissance; rien ne se réécrit.
 */
@AutoConfigureMockMvc
@DisplayName("Application du plan de routes sur PostgreSQL (critère 6.5; Liquibase 113)")
class ApplicationDuPlanSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String ABSENTE = "essai.routes.absente";
    private static final String RENFORT = "essai.routes.renfort";
    private static final String PILOTE = "essai.routes.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotRoutes routes;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String utilisateur, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private MockHttpServletResponse executer(MockHttpServletRequestBuilder requete) throws Exception {
        return mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse reponse = executer(requete);
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, PILOTE, "ROLE_TS_PILOTAGE"))) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    /** Une visite de demain, d'une heure, sans usager, tenue par l'intervenante absente. */
    private UUID visiteDeDemain(IdentifiantEtablissement ici, UUID equipe, LocalDate demain) throws Exception {
        Instant debut = demain.atTime(10, 0).atZone(FUSEAU).toInstant();
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values "
                + "(?, ?, ?, null, ?, ?, ?, '12, rue des Érables', 60, '08:00', '18:00', ?, ?, ?)", intervention,
                ici.code(), equipe, valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                valeur(ici, "priorite-d-intervention", "REGULIERE"), demain, PILOTE,
                LocalDateTime.now(ZoneOffset.UTC).minusDays(2));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, null, ?, ?, ?, false)", occurrence,
                intervention, ici.code(), equipe, demain, LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, null, ?, ?, ?)", UUID.randomUUID(), occurrence,
                ici.code(), ABSENTE, PILOTE, LocalDateTime.now(ZoneOffset.UTC).minusDays(1));
        return occurrence;
    }

    @Test
    @DisplayName("appliquer : l'intervention change de mains, retrait motivé; chacune est avisée et en prend connaissance")
    void appliquerEtAviser() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(ABSENTE, RENFORT, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        LocalDate demain = LocalDate.now(FUSEAU).plusDays(1);
        String application = "/api/planification/equipes/" + equipe + "/routes/application";
        UUID absence = valeur(ici, "motif-de-transfert", "ABSENCE_DE_L_INTERVENANT");
        String demande = JSON.writeValueAsString(Map.of("jour", demain.toString(), "motif", absence.toString(),
                "precision", "Grippe", "motifDAcceptation", "Plan validé par la coordination"));

        MockHttpServletResponse sansPlan = executer(comme(post(application), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(demande));
        assertThat(sansPlan.getStatus()).isEqualTo(422);
        assertThat(sansPlan.getContentAsString(StandardCharsets.UTF_8)).contains("optimisez d'abord les routes");

        UUID visite = visiteDeDemain(ici, equipe, demain);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, new IdentifiantEquipe(equipe), demain, 1,
                VersionDePlan.Origine.OPTIMISATION, PILOTE, Instant.now(), null, new PlanDeRoutes(List.of(
                        new PlanDeRoutes.Route(RENFORT, List.of(new PlanDeRoutes.Etape(visite, Instant.now(),
                                Instant.now(), 0, 0)), 0, 0)), List.of())));
        assertThat(executer(comme(post(application), ici, ABSENTE, "ROLE_TS_INTERVENANT").content(demande))
                .getStatus()).isEqualTo(403);

        JsonNode vue = lire(comme(post(application), ici, PILOTE, "ROLE_TS_PILOTAGE").content(demande));

        assertThat(vue.get("avisEmis").asInt()).isEqualTo(2);
        assertThat(vue.get("changements").get(0).get("sortant").asString()).isEqualTo(ABSENTE);
        assertThat(jdbc.queryForList("select intervenant from participant_occurrence where occurrence_id = ?",
                String.class, visite)).contains(RENFORT);
        assertThat(jdbc.queryForObject("select precision_motif from retrait_participant where occurrence_id = ? "
                + "and intervenant = ?", String.class, visite, ABSENTE)).isEqualTo("Grippe");
        assertThat(jdbc.queryForList("select destinataire || '/' || canal || '/' || etat from envoi_de_notification "
                + "where etablissement = ? and sujet = 'TOURNEE_MODIFIEE' order by 1", String.class, ici.code()))
                .as("ADR-0095 : les notifications sont déposées dans la transaction de l'application du plan")
                .containsExactly(ABSENTE + "/APPLICATION/EN_ATTENTE", ABSENTE + "/MOBILE/EN_ATTENTE",
                        RENFORT + "/APPLICATION/EN_ATTENTE", RENFORT + "/MOBILE/EN_ATTENTE");

        String mesAvis = "/api/planification/mes-avis-d-affectation";
        JsonNode duRenfort = lire(comme(get(mesAvis), ici, RENFORT, "ROLE_TS_INTERVENANT"));
        assertThat(duRenfort).hasSize(1);
        assertThat(duRenfort.get(0).get("nature").asString()).isEqualTo("CONFIEE");
        assertThat(duRenfort.get(0).get("motif").asString())
                .isEqualTo("Plan de routes — Absence de l'intervenant : Grippe");
        assertThat(duRenfort.get(0).get("debut").asString()).isEqualTo(demain + "T10:00");
        JsonNode deLAbsente = lire(comme(get(mesAvis), ici, ABSENTE, "ROLE_TS_INTERVENANT"));
        assertThat(deLAbsente.get(0).get("nature").asString()).isEqualTo("RETIREE");

        String avis = duRenfort.get(0).get("identifiant").asString();
        String connaissance = mesAvis + "/" + avis + "/prise-de-connaissance";
        assertThat(executer(comme(post(connaissance), ici, ABSENTE, "ROLE_TS_INTERVENANT")).getStatus())
                .isEqualTo(404);
        assertThat(lire(comme(post(connaissance), ici, RENFORT, "ROLE_TS_INTERVENANT"))
                .get("prisEnConnaissance").asBoolean()).isTrue();
        assertThat(lire(comme(post(connaissance), ici, RENFORT, "ROLE_TS_INTERVENANT"))
                .get("prisEnConnaissance").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from prise_de_connaissance_d_avis where avis_id = ?",
                Integer.class, UUID.fromString(avis))).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("update avis_d_affectation set motif = 'x' where identifiant = ?",
                UUID.fromString(avis))).hasMessageContaining("ajout seul");
    }
}
