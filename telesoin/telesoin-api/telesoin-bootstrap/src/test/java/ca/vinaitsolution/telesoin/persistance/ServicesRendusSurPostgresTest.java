package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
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
 * Lot G — critères 7.1 à 7.5 et 2.3 du Devis, de bout en bout sur la vraie base (ADR-0043) : l'occurrence
 * d'hier, planifiée d'après une demande et un plan, est confirmée par l'intervenante assignée, corrigée,
 * puis la correction est tranchée par le pilotage; la demande reçoit sa première intervention; la file des
 * écarts rapproche autorisé, planifié et rendu; la base refuse toute réécriture.
 */
@AutoConfigureMockMvc
@DisplayName("Services rendus sur PostgreSQL (critères 7.1 à 7.5, 2.3)")
class ServicesRendusSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.services.intervenante";
    private static final String PILOTE = "essai.services.pilote";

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

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                              IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, INTERVENANTE, "ROLE_TS_INTERVENANT");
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

    private UUID premiere(IdentifiantEtablissement ici, String type) throws Exception {
        return UUID.fromString(lire(pilote(get("/api/referentiels/" + type), ici)).get(0).get("id").asString());
    }

    private UUID usager(IdentifiantEtablissement ici) throws Exception {
        return UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString());
    }

    private static String nam() {
        String debut = "SERV%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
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

    /** L'occurrence d'hier, d'une heure, d'après une demande et un plan, assignée à l'intervenante. */
    private record Prevu(UUID equipe, UUID demande, UUID occurrence, Instant debut) {
    }

    private Prevu prevoir(IdentifiantEtablissement ici, UUID louise) throws Exception {
        String code = ici.code();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        // Uniquement des valeurs semées, avec leurs libellés : l'écran du service rendu liste les services.
        UUID soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        UUID visite = valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE");
        UUID reguliere = valeur(ici, "priorite-d-intervention", "REGULIERE");
        UUID demande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, version_du_cycle) "
                + "values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)", demande, code, louise, soins,
                premiere(ici, "provenance-de-demande"), premiere(ici, "priorite-de-demande"),
                LocalDateTime.now(ZoneOffset.UTC).minusDays(20), equipe);
        UUID plan = UUID.randomUUID();
        UUID type = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-de-plan', ?, null, 99, true)", type, code,
                // Un code par plan : un même établissement peut prévoir plusieurs occurrences (ADR-0103).
                "TYPE-SERVICES-" + type.toString().substring(0, 8));
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre, "
                + "demande_service_id) values (?, ?, ?, ?, 'Plan de soins', ?)", plan, code, louise, type, demande);
        // Un plan complet — libellé de type, une problématique avec objectif et moyens : la chronologie du dossier
        // le relit comme le domaine l'exige (critère 3.6).
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', 'Plan de services')",
                type);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, 'auteur', ?)", version, plan,
                code, louise, LocalDate.now(FUSEAU).minusDays(30), LocalDateTime.now(ZoneOffset.UTC).minusDays(30));
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 1, ?, 'Plaie', 'Cicatriser', 'Pansement', "
                + "'ACTIF')", version, code, louise, UUID.randomUUID());

        Instant debut = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, demande_service_id, plan_intervention_id, creee_par, creee_a) values "
                + "(?, ?, ?, ?, ?, ?, ?, '12, rue des Érables', 60, '08:00', '18:00', ?, ?, ?, ?, ?)", intervention, code,
                equipe, louise, soins, visite, reguliere, LocalDate.ofInstant(debut, FUSEAU), demande, plan,
                PILOTE, LocalDateTime.ofInstant(debut.minus(7, ChronoUnit.DAYS), ZoneOffset.UTC));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence, intervention,
                code, equipe, louise, LocalDate.ofInstant(debut, FUSEAU), LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), occurrence, code,
                louise, INTERVENANTE, PILOTE, LocalDateTime.ofInstant(debut.minus(1, ChronoUnit.DAYS), ZoneOffset.UTC));
        return new Prevu(equipe, demande, occurrence, debut);
    }

    @Test
    @DisplayName("7.1 à 7.5, 2.3 — confirmé, corrigé, approuvé; première intervention constatée; écarts; ajout seul")
    void confirmeCorrigeApprouve() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Prevu prevu = prevoir(ici, louise);
        String occurrence = "/api/services-rendus/occurrences/" + prevu.occurrence();

        // La tâche existe avant la première lecture : les référentiels se gardent en cache par établissement.
        UUID pansement = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'tache-realisee', 'PANSEMENT', null, 1, true)", pansement, ici.code());
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', 'Pansement')",
                pansement);
        JsonNode avant = lire(intervenante(get(occurrence), ici));
        assertThat(avant.get("mecanismes").get(0).asString()).isEqualTo("PAR_L_INTERVENANT");
        assertThat(avant.get("usager").asString()).isEqualTo("Tremblay, Louise");

        LocalDateTime debutLocal = LocalDateTime.ofInstant(prevu.debut(), FUSEAU);
        Map<String, Object> confirmation = new HashMap<>(Map.of("mode", "PAR_L_INTERVENANT", "taches",
                List.of(pansement.toString()),
                "statut", valeur(ici, "statut-de-realisation", "REALISE").toString(),
                "debut", debutLocal.toString(), "fin", debutLocal.plusMinutes(50).toString()));
        mvc.perform(intervenante(post(occurrence), ici).content(JSON.writeValueAsString(confirmation)))
                .andExpect(status().isCreated());
        mvc.perform(intervenante(post(occurrence), ici).content(JSON.writeValueAsString(confirmation)))
                .andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("select premiere_intervention_a from demande_service where identifiant = ?",
                LocalDateTime.class, prevu.demande())).isEqualTo(LocalDateTime.ofInstant(prevu.debut(), ZoneOffset.UTC));

        JsonNode confirme = lire(intervenante(get(occurrence), ici));
        String service = confirme.get("serviceRendu").get("identifiant").asString();
        assertThat(confirme.get("serviceRendu").get("versions").get(0).get("dureeMinutes").asInt()).isEqualTo(50);
        assertThat(confirme.get("serviceRendu").get("versions").get(0).get("taches").get(0).get("libelle").asString())
                .isEqualTo("Pansement");

        // Critère 3.6 (ADR-0042) : le service rendu entre dans la chronologie du dossier avec ses tâches
        // réalisées, lues par usager; le filtre « acte réalisé » le retrouve, et lui seul.
        String dossier = "/api/registre-usagers/" + louise + "/dossier/chronologie";
        JsonNode chronologie = lire(pilote(get(dossier), ici));
        assertThat(chronologie.get("actes").findValuesAsString("libelle")).containsExactly("Pansement");
        assertThat(chronologie.get("services").findValuesAsString("libelle")).isNotEmpty();
        JsonNode parActe = lire(pilote(get(dossier).param("acte", pansement.toString()), ici));
        assertThat(parActe.get("page").get("elements").findValuesAsString("rubrique")).containsExactly("SERVICE_RENDU");
        assertThat(parActe.get("page").get("elements").get(0).get("actes").get(0).get("libelle").asString())
                .isEqualTo("Pansement");
        assertThat(parActe.get("page").get("elements").get(0).get("auteur").asString()).isEqualTo(INTERVENANTE);
        String duService = parActe.get("page").get("elements").get(0).get("service").get("identifiant").asString();
        assertThat(lire(pilote(get(dossier).param("service", duService), ici)).get("page").get("elements")
                .findValuesAsString("rubrique")).contains("SERVICE_RENDU", "INTERVENTION_PLANIFIEE");

        Map<String, Object> correction = Map.of("motif", "L'usager était absent", "constat", Map.of(
                "mode", "PAR_L_INTERVENANT", "statut", valeur(ici, "statut-de-realisation", "NON_REALISE").toString(),
                "motif", valeur(ici, "motif-de-non-realisation", "USAGER_ABSENT").toString()));
        mvc.perform(intervenante(post("/api/services-rendus/" + service + "/corrections"), ici)
                        .content(JSON.writeValueAsString(correction)))
                .andExpect(status().isCreated());

        JsonNode file = lire(pilote(get("/api/services-rendus/corrections"), ici));
        assertThat(file).hasSize(1);
        assertThat(file.get(0).get("peutDecider").asBoolean()).isTrue();

        mvc.perform(intervenante(post("/api/services-rendus/" + service + "/corrections/2/decision"), ici)
                        .content(JSON.writeValueAsString(Map.of("approuver", true))))
                .andExpect(status().isForbidden());
        JsonNode decide = lire(pilote(post("/api/services-rendus/" + service + "/corrections/2/decision"), ici)
                .content(JSON.writeValueAsString(Map.of("approuver", true))));
        assertThat(decide.get("serviceRendu").get("versions").get(1).get("situation").asString()).isEqualTo("EN_VIGUEUR");
        assertThat(decide.get("serviceRendu").get("versions").get(1).get("motif").get("libelle").asString())
                .isEqualTo("Usager absent");

        LocalDate hier = LocalDate.ofInstant(prevu.debut(), FUSEAU);
        JsonNode ecarts = lire(pilote(get("/api/services-rendus/ecarts?du=" + hier + "&au=" + hier + "&equipe="
                + prevu.equipe()), ici));
        assertThat(ecarts.get("occurrencesRapprochees").asInt()).isEqualTo(1);
        assertThat(ecarts.get("lignes").get(0).get("ecarts").findValuesAsString("nature"))
                .contains("NON_ENTIEREMENT_REALISE");

        assertThatThrownBy(() -> jdbc.update("update service_rendu_version set lieu = 'réécrit' where service_rendu_id = ?",
                UUID.fromString(service))).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from decision_correction_service where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("7.6 (ADR-0103) — signature de l'usager scellée, position minimisée, appel consigné; activés par "
            + "l'établissement, conservés en ajout seul")
    void confirmationsAvecPreuve() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Prevu signee = prevoir(ici, louise);
        Prevu situee = prevoir(ici, louise);
        Prevu appelee = prevoir(ici, louise);
        assertThat(lire(intervenante(get("/api/services-rendus/occurrences/" + signee.occurrence()), ici))
                .get("mecanismes").toString()).isEqualTo("[\"PAR_L_INTERVENANT\"]");

        for (Map.Entry<String, String> parametre : Map.of("signatureDeLUsager", "true", "geolocalisationDeLIntervenant",
                "true", "appelDeConfirmation", "true", "toleranceDeGeolocalisationEnMetres", "200",
                "arrondiDeLaDistanceEnMetres", "200").entrySet()) {
            lire(comme(put("/api/administration/parametres/services-rendus/" + parametre.getKey()), ici, "essai.admin",
                    "ROLE_TS_ADMINISTRATION").content(JSON.writeValueAsString(Map.of("valeur", parametre.getValue()))));
        }
        jdbc.update("insert into lieu_localise (etablissement, adresse, latitude, longitude, localise_le) values "
                + "(?, '12, rue des érables', 46.8139, -71.2080, ?)", ici.code(), LocalDateTime.now(ZoneOffset.UTC));
        assertThat(lire(intervenante(get("/api/services-rendus/occurrences/" + signee.occurrence()), ici))
                .get("mecanismes").toString())
                .isEqualTo("[\"PAR_L_INTERVENANT\",\"SIGNATURE_DE_L_USAGER\",\"GEOLOCALISATION\"]");
        assertThat(lire(pilote(get("/api/services-rendus/occurrences/" + appelee.occurrence()), ici))
                .get("mecanismes").toString()).contains("APPEL_DE_CONFIRMATION");

        String trace = "M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35";
        JsonNode parSignature = lire(intervenante(post("/api/services-rendus/occurrences/" + signee.occurrence()), ici)
                .content(JSON.writeValueAsString(constat(ici, signee, "SIGNATURE_DE_L_USAGER", Map.of("signature",
                        Map.of("signataire", "Louise Tremblay", "qualite", "USAGER", "trace", trace))))));
        JsonNode signature = parSignature.get("serviceRendu").get("versions").get(0).get("preuve").get("signature");
        assertThat(signature.get("fournisseur").asString()).isEqualTo("interne");
        assertThat(signature.get("integre").asBoolean()).isTrue();
        assertThat(signature.get("trace").asString()).isEqualTo(trace);
        assertThat(signature.get("recapitulatif").asString()).contains("Usager : Tremblay, Louise", "Lieu : 12, rue des");

        JsonNode parPosition = lire(intervenante(post("/api/services-rendus/occurrences/" + situee.occurrence()), ici)
                .content(JSON.writeValueAsString(constat(ici, situee, "GEOLOCALISATION", Map.of("position",
                        Map.of("latitude", 46.8139 + 0.00108, "longitude", -71.2080, "precisionMetres", 12))))));
        JsonNode position = parPosition.get("serviceRendu").get("versions").get(0).get("preuve").get("position");
        assertThat(position.get("constat").asString()).isEqualTo("DANS_LA_ZONE");
        assertThat(position.get("distanceMetres").asInt()).as("120 m, au pas de 200 m réglé").isEqualTo(200);
        assertThat(position.get("toleranceMetres").asInt()).isEqualTo(200);

        Map<String, Object> appel = new HashMap<>(constat(ici, appelee, "APPEL_DE_CONFIRMATION", Map.of("appel", Map.of(
                "appeleLe", LocalDateTime.ofInstant(appelee.debut(), FUSEAU).plusHours(3).toString(), "joint", false,
                "issue", "Boîte vocale, message laissé"))));
        JsonNode parAppel = lire(pilote(post("/api/services-rendus/occurrences/" + appelee.occurrence()), ici)
                .content(JSON.writeValueAsString(appel)));
        assertThat(parAppel.get("serviceRendu").get("versions").get(0).get("preuve").get("appel").get("joint")
                .asBoolean()).isFalse();

        assertThat(jdbc.queryForList("select mecanisme from preuve_de_confirmation where etablissement = ? order by "
                + "mecanisme", String.class, ici.code())).containsExactly("APPEL_DE_CONFIRMATION", "GEOLOCALISATION",
                "SIGNATURE_DE_L_USAGER");
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_name = "
                + "'preuve_de_confirmation' and (column_name like '%latitude%' or column_name like '%longitude%')",
                Integer.class)).as("aucune coordonnée de l'intervenant n'a de colonne où s'écrire").isZero();
        assertThatThrownBy(() -> jdbc.update("update preuve_de_confirmation set issue = 'réécrite' where "
                + "etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("insert into preuve_de_confirmation (version_id, etablissement, mecanisme, "
                + "constat_de_position, distance_metres, tolerance_metres) values (?, ?, 'GEOLOCALISATION', "
                + "'DANS_LA_ZONE', 120, 250)", UUID.randomUUID(), ici.code())).as("distance non arrondie")
                .hasMessageContaining("ck_preuve_de_confirmation_position");
        assertThat(jdbc.queryForObject("select arrondi_metres from preuve_de_confirmation where etablissement = ? and "
                + "mecanisme = 'GEOLOCALISATION'", Integer.class, ici.code())).isEqualTo(200);
        assertThatThrownBy(() -> jdbc.update("insert into preuve_de_confirmation (version_id, etablissement, mecanisme, "
                + "constat_de_position, distance_metres, tolerance_metres, arrondi_metres) values (?, ?, "
                + "'GEOLOCALISATION', 'DANS_LA_ZONE', 20, 250, 10)", UUID.randomUUID(), ici.code()))
                .as("pas plus fin que la minimisation évaluée")
                .hasMessageContaining("ck_preuve_de_confirmation_position");
        signatureSurPlace(ici, signee);
    }

    /**
     * ADR-0209 : sans fournisseur retenu pour signer sur place, l'établissement ne l'offre pas et refuse d'en ouvrir
     * une session; la colonne de l'enveloppe ne s'écrit que pour une signature de l'usager sans tracé.
     */
    private void signatureSurPlace(IdentifiantEtablissement ici, Prevu prevu) throws Exception {
        JsonNode offre = lire(intervenante(get("/api/services-rendus/occurrences/" + prevu.occurrence()), ici))
                .path("signatureSurPlace");
        assertThat(offre.isNull() || offre.isMissingNode()).as("aucune offre : " + offre).isTrue();
        var refus = mvc.perform(intervenante(post("/api/services-rendus/occurrences/" + prevu.occurrence()
                        + "/signature-sur-place"), ici).content(JSON.writeValueAsString(constat(ici, prevu,
                        "SIGNATURE_DE_L_USAGER", Map.of("signature", Map.of("signataire", "Louise Tremblay", "qualite",
                                "USAGER"))))))
                .andReturn().getResponse();
        assertThat(refus.getStatus()).as(refus.getContentAsString(StandardCharsets.UTF_8)).isBetween(400, 499);
        assertThat(jdbc.queryForObject("select count(*) from preuve_de_confirmation where etablissement = ? and "
                + "enveloppe is not null", Integer.class, ici.code())).isZero();
        assertThatThrownBy(() -> jdbc.update("insert into preuve_de_confirmation (version_id, etablissement, mecanisme, "
                + "constat_de_position, distance_metres, tolerance_metres, arrondi_metres, enveloppe) values (?, ?, "
                + "'GEOLOCALISATION', 'DANS_LA_ZONE', 200, 200, 200, 'env-1')", UUID.randomUUID(), ici.code()))
                .as("une enveloppe hors d'une signature de l'usager")
                .hasMessageContaining("ck_preuve_de_confirmation_enveloppe");
    }

    private Map<String, Object> constat(IdentifiantEtablissement ici, Prevu prevu, String mode, Map<String, Object> preuve)
            throws Exception {
        LocalDateTime debut = LocalDateTime.ofInstant(prevu.debut(), FUSEAU);
        return Map.of("mode", mode, "statut", valeur(ici, "statut-de-realisation", "REALISE").toString(),
                "debut", debut.toString(), "fin", debut.plusMinutes(50).toString(), "preuve", preuve);
    }

    @Test
    @DisplayName("hors de l'établissement ou sans permission, rien ne se lit ni ne se confirme")
    void cloisonne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Prevu prevu = prevoir(ici, louise);
        IdentifiantEtablissement ailleurs = nouvelEtablissement();

        // Une intervention qui cite une demande et un plan introuvables : rien ne l'autorise.
        UUID intervention = UUID.randomUUID();
        LocalDateTime debut = LocalDateTime.ofInstant(prevu.debut(), ZoneOffset.UTC).plusHours(3);
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, demande_service_id, plan_intervention_id, creee_par, creee_a) select ?, "
                + "etablissement, equipe_id, usager_id, service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, "
                + "duree_minutes, fenetre_debut, fenetre_fin, premier_jour, ?, ?, creee_par, creee_a "
                + "from intervention_planifiee where etablissement = ?", intervention, UUID.randomUUID(),
                UUID.randomUUID(), ici.code());
        UUID orpheline = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", orpheline,
                intervention, ici.code(), prevu.equipe(), louise, debut.toLocalDate(), debut, debut.plusHours(1));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), orpheline,
                ici.code(), louise, INTERVENANTE, PILOTE, debut.minusDays(1));
        assertThat(lire(intervenante(get("/api/services-rendus/occurrences/" + orpheline), ici)).get("ecarts")
                .findValuesAsString("nature")).contains("SANS_AUTORISATION");

        mvc.perform(intervenante(get("/api/services-rendus/occurrences/" + prevu.occurrence()), ailleurs))
                .andExpect(status().isNotFound());
        mvc.perform(comme(get("/api/services-rendus/occurrences/" + prevu.occurrence()), ici, "essai.parc",
                "ROLE_TS_PARC")).andExpect(status().isForbidden());
        mvc.perform(intervenante(get("/api/services-rendus/ecarts"), ici)).andExpect(status().isForbidden());
        mvc.perform(pilote(get("/api/services-rendus/ecarts?du=2027-01-10&au=2027-01-01"), ici))
                .andExpect(status().isUnprocessableEntity());
    }
}
