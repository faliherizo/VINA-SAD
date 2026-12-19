package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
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
 * Lot E2 — critères 5.2, 5.3 et 5.8 du Devis, de bout en bout sur la vraie base : une série récurrente
 * d'un usager, rattachée à rien, ses occurrences matérialisées; l'assignation bloquée faute de compétence,
 * puis acceptée avec un motif sur toute la série; l'agenda de l'intervenante et celui de l'équipe;
 * déplacement et annulation; ajout seul imposé par la base, actes journalisés, cloisonnement. Lot E7 (critère
 * 3.5, ADR-0055) : la consigne « intervention à deux » contrôlée à l'assignation, selon le paramètre de
 * l'établissement, et l'attribut de catégorie semé par la migration 098.
 */
@AutoConfigureMockMvc
@DisplayName("Planification des interventions et agenda sur PostgreSQL (critères 5.2, 5.3, 5.8)")
class PlanificationSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.planification.intervenante";
    private static final String PILOTE = "essai.planification.pilote";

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
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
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

    private String usager(IdentifiantEtablissement ici) throws Exception {
        return lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
    }

    @Test
    @DisplayName("5.2, 5.3, 5.8 — série planifiée, assignation contrôlée puis acceptée, agendas, exception, ajout seul")
    void serieAssigneeEtAgendas() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        String louise = usager(ici);
        String permis = valeur(ici, "competence", "PERMIS_DE_CONDUIRE");
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(), "usager", louise,
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                "priorite", valeur(ici, "priorite-d-intervention", "PRIORITAIRE"), "lieu", "12, rue des Érables",
                "dureeMinutes", 45, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        commande.put("recurrence", Map.of("frequence", "QUOTIDIENNE", "intervalle", 7, "nombre", 3));
        commande.put("competences", List.of(permis));

        JsonNode serie = lire(pilote(post("/api/planification/interventions"), ici)
                .content(JSON.writeValueAsString(commande)));
        assertThat(serie.get("regleRfc5545").asString()).isEqualTo("FREQ=DAILY;INTERVAL=7;COUNT=3");
        assertThat(serie.get("occurrences")).hasSize(3);
        String premiere = serie.get("occurrences").get(0).get("identifiant").asString();
        assertThat(serie.get("occurrences").get(0).get("usager").get("nom").asString()).isEqualTo("Tremblay, Louise");
        assertThat(serie.get("occurrences").get(0).get("competencesRequises").get(0).asString())
                .isEqualTo("Permis de conduire valide");

        Map<String, Object> assignation = Map.of("intervenants", List.of(INTERVENANTE),
                "toutesLesOccurrencesAVenir", true, "motifDAcceptation", "Compte fédéré");
        mvc.perform(pilote(post("/api/planification/occurrences/" + premiere + "/assignation"), ici)
                        .content(JSON.writeValueAsString(assignation)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.conflits[0].nature").value("COMPETENCE_MANQUANTE"));
        lire(pilote(post("/api/planification/intervenants/" + INTERVENANTE + "/competences"), ici)
                .content(JSON.writeValueAsString(Map.of("competence", permis))));
        JsonNode assignee = lire(pilote(post("/api/planification/occurrences/" + premiere + "/assignation"), ici)
                .content(JSON.writeValueAsString(assignation)));
        assertThat(assignee.get("occurrences")).hasSize(3);
        assertThat(assignee.get("avertissementsAcceptes").get(0).get("nature").asString())
                .as("compte connu par son seul jeton : ses rôles sont inconnus ici").isEqualTo("PERMISSION_MANQUANTE");

        JsonNode agenda = lire(comme(get("/api/planification/agenda").param("vue", "JOUR")
                .param("jour", jour.toString()), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"));
        JsonNode lue = agenda.get("jours").get(0).get("occurrences").get(0);
        assertThat(lue.get("debut").asString()).isEqualTo("09:00");
        assertThat(lue.get("participants").get(0).get("motifDAcceptation").asString()).isEqualTo("Compte fédéré");
        assertThat(lue.get("participants").get(0).get("avertissementsAcceptes").get(0).asString())
                .contains("Permission");
        assertThat(lue.get("recurrence").asString()).isEqualTo("Tous les 7 jours, 3 occurrence(s)");

        String deuxieme = serie.get("occurrences").get(1).get("identifiant").asString();
        mvc.perform(pilote(post("/api/planification/occurrences/" + deuxieme + "/deplacement"), ici)
                        .content(JSON.writeValueAsString(Map.of("debut", jour.plusDays(7) + "T10:00",
                                "motifDAcceptation", "Compte fédéré"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("DEPLACEE"))
                .andExpect(jsonPath("$.debut").value("10:00"));
        String troisieme = serie.get("occurrences").get(2).get("identifiant").asString();
        mvc.perform(pilote(post("/api/planification/occurrences/" + troisieme + "/annulation"), ici)
                        .content("{\"motif\":\"Usagère hospitalisée\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        JsonNode semaineDEquipe = lire(pilote(get("/api/planification/equipes/" + equipe + "/agenda")
                .param("vue", "JOUR").param("jour", jour.plusDays(14).toString()), ici));
        assertThat(semaineDEquipe.get("jours").get(0).get("occurrences").get(0).get("motifAnnulation").asString())
                .isEqualTo("Usagère hospitalisée");

        assertThatThrownBy(() -> jdbc.update("update participant_occurrence set motif_acceptation = 'réécrit' "
                + "where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from avertissement_accepte where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update intervention_planifiee set lieu = 'ailleurs' where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte in "
                        + "('PLANIFIER_UNE_INTERVENTION', 'ASSIGNER_UNE_INTERVENTION', 'DEPLACER_UNE_OCCURRENCE', "
                        + "'ANNULER_UNE_OCCURRENCE', 'CONSULTER_L_AGENDA', 'GERER_LES_COMPETENCES')", Long.class,
                ici.code())).as("chaque geste est journalisé, refus compris").isGreaterThanOrEqualTo(7);

        // Lot B2 (ADR-0042) : les occurrences de l'usager, lues par usager dans leur table, entrent dans la
        // chronologie de son dossier — déplacée et annulée comprises — et la série et l'annulation dans son
        // historique.
        JsonNode chronologie = lire(pilote(get("/api/registre-usagers/" + louise + "/dossier/chronologie")
                .param("rubriques", "INTERVENTION_PLANIFIEE"), ici));
        assertThat(chronologie.get("page").get("total").asInt()).isEqualTo(3);
        assertThat(chronologie.get("page").get("elements").findValuesAsString("titre")).containsExactly(
                "Soins infirmiers — Annulée", "Soins infirmiers — Déplacée", "Soins infirmiers — Prévue");
        assertThat(chronologie.get("page").get("elements").get(0).get("equipe").asString()).isEqualTo(equipe.toString());
        JsonNode historique = lire(pilote(get("/api/registre-usagers/" + louise + "/dossier/historique")
                .param("rubriques", "INTERVENTION_PLANIFIEE"), ici));
        assertThat(historique.get("page").get("total").asInt()).isEqualTo(2);
        assertThat(historique.get("page").get("elements").findValuesAsString("auteur")).containsOnly(PILOTE);

        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(pilote(get("/api/registre-usagers/" + louise + "/dossier/chronologie"), ailleurs))
                .andExpect(status().isNotFound());
        mvc.perform(pilote(post("/api/planification/occurrences/" + premiere + "/annulation"), ailleurs)
                .content("{\"motif\":\"x\"}")).andExpect(status().isNotFound());
        mvc.perform(pilote(get("/api/planification/equipes/" + equipe + "/agenda"), ailleurs))
                .andExpect(status().isNotFound());
    }

    private String visite(IdentifiantEtablissement ici, UUID equipe, String usager, LocalDate jour) throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(), "usager", usager,
                "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                "priorite", valeur(ici, "priorite-d-intervention", "REGULIERE"), "lieu", "12, rue des Érables",
                "dureeMinutes", 45, "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", jour.toString()));
        return lire(pilote(post("/api/planification/interventions"), ici).content(JSON.writeValueAsString(commande)))
                .get("occurrences").get(0).get("identifiant").asString();
    }

    private MockHttpServletRequestBuilder assigner(IdentifiantEtablissement ici, String occurrence, String motif,
                                                   String... intervenants) throws Exception {
        Map<String, Object> assignation = new HashMap<>(Map.of("intervenants", List.of(intervenants),
                "toutesLesOccurrencesAVenir", false));
        assignation.put("motifDAcceptation", motif);
        return pilote(post("/api/planification/occurrences/" + occurrence + "/assignation"), ici)
                .content(JSON.writeValueAsString(assignation));
    }

    @Test
    @DisplayName("3.5 — consigne « à deux » : seul refusé (422) ou averti (409) selon le paramètre, à deux accepté, "
            + "retirée plus de conflit")
    void interventionADeux() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID equipe = organiser(ici);
        String louise = usager(ici);
        JsonNode categories = lire(pilote(get("/api/referentiels/categorie-de-consigne-de-securite"), ici));
        Map<String, String> exigeDeux = new HashMap<>();
        categories.forEach(categorie -> exigeDeux.put(categorie.get("code").asString(),
                categorie.get("attributs").get("exigeDeuxIntervenants").asString()));
        assertThat(exigeDeux).as("semé à vrai sur la seule « intervention à deux »").containsExactlyInAnyOrderEntriesOf(
                Map.of("RISQUE_AU_DOMICILE", "false", "CONSIGNE_DE_DEPLACEMENT", "false", "INTERVENTION_A_DEUX", "true"));
        String texte = "Chien agressif; entrer à deux";
        JsonNode consigne = lire(pilote(post("/api/registre-usagers/" + louise + "/consignes-de-securite"), ici)
                .content(JSON.writeValueAsString(Map.of("categorie", valeur(ici, "categorie-de-consigne-de-securite",
                        "INTERVENTION_A_DEUX"), "texte", texte, "debut", LocalDate.now(FUSEAU).toString()))));
        String enClair = "Intervention à deux : " + texte;
        LocalDate jour = LocalDate.now(FUSEAU).plusDays(7);

        String seule = visite(ici, equipe, louise, jour);
        mvc.perform(assigner(ici, seule, "Urgence", INTERVENANTE)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.conflits[?(@.nature == 'DEUX_INTERVENANTS_REQUIS')].gravite").value("BLOCAGE"))
                .andExpect(jsonPath("$.conflits[?(@.nature == 'DEUX_INTERVENANTS_REQUIS')].detail").value(enClair));
        JsonNode aDeux = lire(assigner(ici, seule, "Visite à deux", INTERVENANTE, PILOTE));
        assertThat(aDeux.get("occurrences").get(0).get("participants")).hasSize(2);
        assertThat(aDeux.get("avertissementsAcceptes").findValuesAsString("nature"))
                .doesNotContain("DEUX_INTERVENANTS_REQUIS");

        mvc.perform(comme(put("/api/administration/parametres/planification/conflitDeuxIntervenants"), ici, "admin",
                "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"AVERTISSEMENT\"}")).andExpect(status().isOk());
        String avertie = visite(ici, equipe, louise, jour.plusDays(1));
        mvc.perform(assigner(ici, avertie, null, INTERVENANTE)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.conflits[?(@.nature == 'DEUX_INTERVENANTS_REQUIS')].gravite")
                        .value("AVERTISSEMENT"));
        lire(assigner(ici, avertie, "Collègue en route", INTERVENANTE));
        assertThat(jdbc.queryForObject("select consignes from avertissement_accepte where etablissement = ? "
                + "and nature = 'DEUX_INTERVENANTS_REQUIS'", String.class, ici.code())).isEqualTo(enClair);
        JsonNode agenda = lire(comme(get("/api/planification/agenda").param("vue", "JOUR")
                .param("jour", jour.plusDays(1).toString()), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"));
        assertThat(agenda.get("jours").get(0).get("occurrences").get(0).get("participants").get(0)
                .get("avertissementsAcceptes").toString()).as("relu de la base, la consigne dite").contains(enClair);

        mvc.perform(pilote(post("/api/registre-usagers/" + louise + "/consignes-de-securite/"
                        + consigne.get("identifiant").asString() + "/retrait"), ici).content("{\"motif\":\"Chien donné\"}"))
                .andExpect(status().isNoContent());
        String retiree = visite(ici, equipe, louise, jour.plusDays(2));
        JsonNode sansConsigne = lire(assigner(ici, retiree, "Compte fédéré", INTERVENANTE));
        assertThat(sansConsigne.get("avertissementsAcceptes").findValuesAsString("nature"))
                .doesNotContain("DEUX_INTERVENANTS_REQUIS");
    }

    @Test
    @DisplayName("3.5 — la migration 098 sème l'attribut sur les catégories déjà semées, une seule fois")
    void attributSemeParLaMigration() throws Exception {
        IdentifiantEtablissement ancien = nouvelEtablissement();
        UUID aDeux = UUID.randomUUID();
        UUID risque = UUID.randomUUID();
        for (Object[] valeur : List.of(new Object[]{aDeux, "INTERVENTION_A_DEUX", 0}, new Object[]{risque,
                "RISQUE_AU_DOMICILE", 1})) {
            jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                    + "values (?, ?, 'categorie-de-consigne-de-securite', ?, null, ?, true)", valeur[0], ancien.code(),
                    valeur[1], valeur[2]);
        }
        String semence = semenceDeLaMigration();
        jdbc.update(semence);
        jdbc.update(semence);
        String lecture = "select valeur from attribut_referentiel where valeur_id = ? and cle = 'exigeDeuxIntervenants'";
        assertThat(jdbc.queryForList(lecture, String.class, aDeux)).containsExactly("true");
        assertThat(jdbc.queryForList(lecture, String.class, risque)).containsExactly("false");
    }

    /** L'insertion de l'attribut, telle que la migration 098 l'exécute. */
    private static String semenceDeLaMigration() throws IOException {
        try (InputStream source = PlanificationSurPostgresTest.class
                .getResourceAsStream("/db/changelog/098-intervention-a-deux.sql")) {
            String migration = new String(source.readAllBytes(), StandardCharsets.UTF_8);
            String semence = migration.substring(migration.indexOf("insert into attribut_referentiel"));
            return semence.substring(0, semence.indexOf(';'));
        }
    }

    /** Un NAM valide et propre à l'essai : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "PLAN%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
