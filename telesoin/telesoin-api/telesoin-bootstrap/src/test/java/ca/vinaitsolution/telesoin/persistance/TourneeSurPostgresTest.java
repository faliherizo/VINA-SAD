package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.application.tournee.ContratDuDepotDesAttestationsHorsLigne;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.NoteSigneeHorsLigne;
import ca.vinaitsolution.telesoin.domain.tournee.SignatureHorsLigne;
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
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot F — critères 6.4, 6.8, 6.9, 16.11 et 23.9 du Devis, de bout en bout sur la vraie base (ADR-0050) : le
 * paquet de tournée de l'intervenante emporte sa visite du jour, l'adresse du lieu de prestation, la consigne
 * en vigueur et le plan en vigueur, et rien de l'identité au-delà du nom; la synchronisation rejoue une
 * confirmation, la rend idempotente, fait d'une confirmation devancée et d'une note refusée des conflits
 * conservés avec leur tâche de réconciliation, et la base refuse toute réécriture du journal des saisies.
 */
@AutoConfigureMockMvc
@DisplayName("Tournée hors ligne sur PostgreSQL (critères 6.4, 6.8, 6.9, 16.11)")
class TourneeSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.terrain.intervenante";
    private static final String PILOTE = "essai.terrain.pilote";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotConflitsDeTerrain conflitsDeTerrain;
    @Autowired private DepotRoutes routes;
    @Autowired private DepotAttestationsDeSignatureHorsLigne attestations;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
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

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, PILOTE, "ROLE_TS_PILOTAGE"))) {
            if (code == null || valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private static String nam() {
        String debut = "TERR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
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

    /** Louise, son lieu de prestation, une consigne en vigueur et un plan en vigueur. */
    private UUID louise(IdentifiantEtablissement ici) throws Exception {
        UUID louise = UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString());
        lire(comme(put("/api/registre-usagers/" + louise + "/fiche"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("version", 0, "adresses", List.of(Map.of(
                        "type", valeur(ici, "type-d-adresse", null), "adresseCivique", "12, rue des Érables",
                        "municipalite", "Gaspé", "codePostal", "G4X 1A1", "lieuDePrestation", true,
                        "indications", "Sonner deux fois")), "personnesRessources", List.of(),
                        "identifiantsSources", List.of()))));
        lire(intervenante(post("/api/registre-usagers/" + louise + "/consignes-de-securite"), ici)
                .content(JSON.writeValueAsString(Map.of("categorie", valeur(ici, "categorie-de-consigne-de-securite",
                        "INTERVENTION_A_DEUX"), "texte", "Chien en liberté dans la cour",
                        "debut", LocalDate.now(FUSEAU).minusDays(1).toString()))));
        String code = ici.code();
        UUID type = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-de-plan', 'TYPE-TERRAIN', null, 99, true)", type, code);
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', 'Plan de terrain')",
                type);
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre) "
                + "values (?, ?, ?, ?, 'Maintien à domicile')", plan, code, louise, type);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, 'auteur', ?)", version, plan, code,
                louise, LocalDate.now(FUSEAU).minusDays(30), LocalDateTime.now(ZoneOffset.UTC).minusDays(30));
        UUID element = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 1, ?, 'Hygiène', 'Bain assisté', "
                + "'Deux fois par semaine', 'ACTIF')", version, code, louise, element);
        jdbc.update("insert into plan_intervention_responsable (version_id, etablissement, usager_id, element_cle, rang, "
                + "nature, reference, libelle) values (?, ?, ?, ?, 1, 'PARTENAIRE', null, 'Aide à domicile')", version,
                code, louise, element);
        return louise;
    }

    /** Une occurrence de 9 h à 10 h, au jour dit, chez Louise, assignée à l'intervenante. */
    private UUID visite(IdentifiantEtablissement ici, UUID equipe, UUID louise, LocalDate jour) throws Exception {
        String code = ici.code();
        LocalDateTime debut = LocalDateTime.ofInstant(jour.atTime(9, 0).atZone(FUSEAU).toInstant(), ZoneOffset.UTC);
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, 'Domicile', 60, '09:00', "
                + "'10:00', ?, ?, ?)", intervention, code, equipe, louise,
                UUID.fromString(valeur(ici, "service-offert", "SOINS_INFIRMIERS")),
                UUID.fromString(valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE")),
                UUID.fromString(valeur(ici, "priorite-d-intervention", "REGULIERE")), jour, PILOTE, debut.minusDays(7));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                intervention, code, equipe, louise, jour, debut, debut.plusHours(1));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), occurrence,
                code, louise, INTERVENANTE, PILOTE, debut.minusDays(1));
        return occurrence;
    }

    private UUID equipe(IdentifiantEtablissement ici) {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        return equipe;
    }

    private static Map<String, Object> confirmation(UUID client, UUID occurrence, int version, String statut,
                                                    LocalDate jour) {
        return Map.of("identifiantClient", client.toString(), "nature", "CONFIRMATION_DE_SERVICE",
                "occurrence", occurrence.toString(), "versionAttendue", version,
                "saisieA", Instant.now().minusSeconds(600).toString(),
                "confirmation", Map.of("statut", statut, "debut", jour + "T09:00", "fin", jour + "T09:50"));
    }

    private JsonNode synchroniser(IdentifiantEtablissement ici, List<Map<String, Object>> saisies) throws Exception {
        return lire(intervenante(post("/api/terrain/synchronisations"), ici)
                .content(JSON.writeValueAsString(Map.of("saisies", saisies)))).get("resultats");
    }

    @Test
    @DisplayName("6.4, 16.11 — le paquet emporte la visite du jour et, de l'usager, seulement ce qu'exige la visite")
    void paquet() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID aujourdHui = visite(ici, equipe(ici), louise, LocalDate.now(FUSEAU));

        JsonNode paquet = lire(intervenante(get("/api/terrain/tournee"), ici));

        assertThat(paquet.get("visites")).singleElement().satisfies(visite -> {
            assertThat(visite.get("occurrence").asString()).isEqualTo(aujourdHui.toString());
            assertThat(visite.get("debut").asString()).isEqualTo("09:00");
            assertThat(visite.get("versionDuService").asInt()).isZero();
        });
        JsonNode dossier = paquet.get("dossiers").get(0);
        assertThat(dossier.get("usager").asString()).isEqualTo(louise.toString());
        assertThat(dossier.get("adresse").asString()).contains("12, rue des Érables", "Gaspé", "Sonner deux fois");
        assertThat(dossier.get("consignes").get(0).asString()).contains("Chien en liberté dans la cour");
        assertThat(dossier.get("plansALire").get(0).get("type").asString()).isEqualTo("Plan de terrain");
        assertThat(dossier.get("plansALire").get(0).get("elements")).hasSize(1);
        assertThat(dossier.get("plans").get(0).asString()).isEqualTo("Maintien à domicile — Bain assisté (Deux fois "
                + "par semaine)");
        assertThat(paquet.toString()).as("ni NAM, ni date de naissance, ni téléphone").doesNotContain("TERR",
                "1948-03-12", "418-555-0148");
        assertThat(paquet.get("listes").get("statuts")).isNotEmpty();
        assertThat(Instant.parse(paquet.get("expireA").asString()))
                .isEqualTo(Instant.parse(paquet.get("telechargeA").asString()).plusSeconds(24 * 3600));
        mvc.perform(comme(get("/api/terrain/tournee"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("6.4, ADR-0104 — la route planifiée du jour part avec le paquet : départ, visites numérotées, tracé; "
            + "une visite non emportée retire le tracé")
    void trajet() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID equipe = equipe(ici);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        UUID visite = visite(ici, equipe, louise, aujourdHui);
        Coordonnees clsc = new Coordonnees(48.4489, -68.523);
        Coordonnees erables = new Coordonnees(48.43, -68.54);
        Instant neufHeures = aujourdHui.atTime(9, 0).atZone(FUSEAU).toInstant();
        PlanDeRoutes.Etape etape = new PlanDeRoutes.Etape(visite, neufHeures, neufHeures.plusSeconds(3600), 600, 2500);
        List<Coordonnees> passages = List.of(clsc, erables, clsc);
        TraceDeRoute trace = new TraceDeRoute(Polyligne.encoder(passages), passages);
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, new IdentifiantEquipe(equipe), aujourdHui, 1,
                VersionDePlan.Origine.OPTIMISATION, PILOTE, le, null, new PlanDeRoutes(List.of(
                new PlanDeRoutes.Route(INTERVENANTE, List.of(etape), 600, 2500).avecTrace(trace)), List.of())));

        JsonNode trajet = lire(intervenante(get("/api/terrain/tournee"), ici)).get("trajet");

        assertThat(trajet.get("jour").asString()).isEqualTo(aujourdHui.toString());
        assertThat(trajet.get("departLatitude").asDouble()).isEqualTo(48.4489);
        assertThat(trajet.get("arrets")).singleElement().satisfies(arret -> {
            assertThat(arret.get("occurrence").asString()).isEqualTo(visite.toString());
            assertThat(arret.get("rang").asInt()).isEqualTo(1);
            assertThat(arret.get("latitude").asDouble()).isEqualTo(48.43);
            assertThat(arret.get("longitude").asDouble()).isEqualTo(-68.54);
        });
        assertThat(trajet.get("trace").asString()).isEqualTo(trace.polyligne());

        UUID ailleurs = UUID.randomUUID();
        List<Coordonnees> parAilleurs = List.of(clsc, erables, new Coordonnees(48.37, -68.69), clsc);
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, new IdentifiantEquipe(equipe), aujourdHui, 2,
                VersionDePlan.Origine.RELANCE, PILOTE, le.plusSeconds(60), null, new PlanDeRoutes(List.of(
                new PlanDeRoutes.Route(INTERVENANTE, List.of(etape, new PlanDeRoutes.Etape(ailleurs, neufHeures,
                        neufHeures, 0, 0)), 600, 2500).avecTrace(new TraceDeRoute(Polyligne.encoder(parAilleurs),
                        parAilleurs))), List.of())));
        JsonNode minimise = lire(intervenante(get("/api/terrain/tournee"), ici)).get("trajet");
        assertThat(minimise.get("arrets")).extracting(arret -> arret.get("occurrence").asString())
                .containsExactly(visite.toString());
        assertThat(minimise.hasNonNull("trace")).as("le tracé mènerait chez un usager non emporté").isFalse();
        assertThat(minimise.toString()).doesNotContain(ailleurs.toString());

        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ici, new IdentifiantEquipe(equipe), aujourdHui, 3,
                VersionDePlan.Origine.RELANCE, PILOTE, le.plusSeconds(120), null, new PlanDeRoutes(List.of(
                new PlanDeRoutes.Route(INTERVENANTE, List.of(etape), 600, 2500)), List.of())));
        assertThat(lire(intervenante(get("/api/terrain/tournee"), ici)).hasNonNull("trajet"))
                .as("une route sans tracé n'a pas de carte").isFalse();
    }

    @Test
    @DisplayName("6.9 — rejouée, idempotente, sans écrasement : conflits conservés avec leur tâche, journal en ajout seul")
    void synchronisation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID equipe = equipe(ici);
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);
        UUID visiteDHier = visite(ici, equipe, louise, hier);
        String realise = valeur(ici, "statut-de-realisation", "REALISE");
        UUID premiere = UUID.randomUUID();
        UUID devancee = UUID.randomUUID();
        UUID note = UUID.randomUUID();

        JsonNode appliquee = synchroniser(ici, List.of(confirmation(premiere, visiteDHier, 0, realise, hier)));
        JsonNode renvoyee = synchroniser(ici, List.of(confirmation(premiere, visiteDHier, 0, realise, hier)));
        JsonNode conflits = synchroniser(ici, List.of(confirmation(devancee, visiteDHier, 0, realise, hier),
                Map.of("identifiantClient", note.toString(), "nature", "NOTE_D_INTERVENTION",
                        "occurrence", visiteDHier.toString(), "versionAttendue", 0,
                        "saisieA", Instant.now().minusSeconds(600).toString(),
                        "note", Map.of("type", valeur(ici, "type-d-intervention", null), "resume",
                                "Bain donné, peau intacte.", "dureeMinutes", 45,
                                "realiseeA", Instant.now().minusSeconds(86_400).toString()))));

        assertThat(appliquee.get(0).get("issue").asString()).isEqualTo("APPLIQUEE");
        assertThat(renvoyee.get(0).get("dejaRecue").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from service_rendu_version v join service_rendu s on "
                + "s.identifiant = v.service_rendu_id where s.occurrence_id = ?", Integer.class, visiteDHier))
                .as("rejouée une fois seulement").isOne();
        assertThat(conflits).allSatisfy(resultat -> {
            assertThat(resultat.get("issue").asString()).isEqualTo("EN_CONFLIT");
            assertThat(resultat.get("tache").asString()).isNotBlank();
        });
        assertThat(conflits.get(0).get("motif").asString()).contains("version 0 attendue, 1 trouvée");
        assertThat(jdbc.queryForList("select origine from tache where etablissement = ? and usager_id = ?",
                String.class, ici.code(), louise)).containsExactly("SYNCHRONISATION", "SYNCHRONISATION");
        assertThat(jdbc.queryForList("select contenu from operation_de_terrain where etablissement = ? "
                + "order by recue_a, issue", String.class, ici.code()))
                .as("seul un conflit garde la saisie").filteredOn(java.util.Objects::nonNull).hasSize(2)
                .anySatisfy(contenu -> assertThat(contenu).contains("Bain donné"));

        var reemploye = mvc.perform(intervenante(post("/api/terrain/synchronisations"), ici)
                .content(JSON.writeValueAsString(Map.of("saisies", List.of(confirmation(premiere, UUID.randomUUID(),
                        0, realise, hier)))))).andReturn().getResponse();
        assertThat(reemploye.getStatus()).isEqualTo(409);
        assertThatThrownBy(() -> jdbc.update("update operation_de_terrain set motif = 'réécrit' where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from operation_de_terrain where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
    }

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                        IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, PILOTE, "ROLE_TS_PILOTAGE");
    }

    private int statut(MockHttpServletRequestBuilder requete) throws Exception {
        return mvc.perform(requete).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("6.9 (ADR-0084) — l'équipe lit le conflit, applique sous la version lue ou écarte motivé; la tâche est achevée")
    void reconciliation() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);
        UUID visiteDHier = visite(ici, equipe(ici), louise, hier);
        String realise = valeur(ici, "statut-de-realisation", "REALISE");
        synchroniser(ici, List.of(confirmation(UUID.randomUUID(), visiteDHier, 0, realise, hier)));
        Map<String, Object> plusCourte = new java.util.HashMap<>(confirmation(UUID.randomUUID(), visiteDHier, 0, realise,
                hier));
        plusCourte.put("confirmation", Map.of("statut", realise, "debut", hier + "T09:00", "fin", hier + "T09:35"));
        JsonNode conflits = synchroniser(ici, List.of(plusCourte,
                Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "NOTE_D_INTERVENTION",
                        "occurrence", visiteDHier.toString(), "versionAttendue", 0,
                        "saisieA", Instant.now().minusSeconds(600).toString(),
                        "note", Map.of("type", valeur(ici, "type-d-intervention", null), "resume",
                                "Bain donné, peau intacte.", "dureeMinutes", 45,
                                "realiseeA", Instant.now().minusSeconds(86_400).toString()))));
        String devancee = conflits.get(0).get("tache").asString();
        String note = conflits.get(1).get("tache").asString();
        String adresse = "/api/terrain/reconciliations/";

        JsonNode vue = lire(pilote(get(adresse + devancee), ici));

        assertThat(vue.get("intervenant").asString()).isEqualTo(INTERVENANTE);
        assertThat(vue.get("versionAttendue").asInt()).isZero();
        assertThat(vue.get("versionActuelle").asInt()).isOne();
        assertThat(vue.get("rejouable").asBoolean()).isTrue();
        assertThat(vue.get("saisie").toString()).contains("Statut", "Début", hier + " 09:00");
        assertThat(vue.get("serveur").toString()).contains("Version", "1 (en vigueur)", "Confirmé par");
        assertThat(statut(pilote(post(adresse + devancee + "/application"), ici).content("{\"versionLue\":0}")))
                .as("le service a changé depuis la lecture").isEqualTo(409);
        assertThat(jdbc.queryForObject("select count(*) from reconciliation_de_terrain where etablissement = ?",
                Integer.class, ici.code())).isZero();

        JsonNode appliquee = lire(pilote(post(adresse + devancee + "/application"), ici).content("{\"versionLue\":1}"));

        assertThat(appliquee.get("decision").get("sens").asString()).isEqualTo("APPLIQUEE");
        assertThat(appliquee.get("decision").get("versionDuService").asInt()).isOne();
        assertThat(appliquee.get("tacheAchevee").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from service_rendu_version v join service_rendu s on "
                + "s.identifiant = v.service_rendu_id where s.occurrence_id = ?", Integer.class, visiteDHier))
                .as("versée comme une correction à approuver, sans rien écraser").isEqualTo(2);
        assertThat(jdbc.queryForObject("select etat from tache where identifiant = ?::uuid", String.class, devancee))
                .isEqualTo("FAITE");
        assertThat(statut(pilote(post(adresse + devancee + "/application"), ici).content("{\"versionLue\":2}")))
                .as("une seule décision").isEqualTo(422);

        assertThat(statut(pilote(post(adresse + note + "/ecart"), ici).content("{\"motif\":\" \"}")))
                .as("écarter exige un motif").isEqualTo(422);
        JsonNode ecartee = lire(pilote(post(adresse + note + "/ecart"), ici)
                .content("{\"motif\":\"Doublon de la note du matin\"}"));

        assertThat(ecartee.get("decision").get("motif").asString()).isEqualTo("Doublon de la note du matin");
        assertThat(jdbc.queryForList("select sens from reconciliation_de_terrain where etablissement = ? "
                + "order by decide_le", String.class, ici.code())).containsExactly("APPLIQUEE", "ECARTEE");
        assertThat(jdbc.queryForObject("select count(*) from operation_de_terrain where etablissement = ? and "
                + "issue = 'EN_CONFLIT' and saisie_rejouable is not null", Integer.class, ici.code()))
                .as("aucune saisie n'est perdue").isEqualTo(2);
        assertThat(statut(comme(get(adresse + note), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")))
                .isEqualTo(403);
        assertThat(statut(pilote(get(adresse + note), nouvelEtablissement()))).isEqualTo(404);
        assertThatThrownBy(() -> jdbc.update("update reconciliation_de_terrain set motif = 'réécrit' where "
                + "etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("insert into reconciliation_de_terrain (operation_id, etablissement, "
                + "usager_id, sens, decide_par, decide_le) select identifiant, etablissement, usager_id, 'ECARTEE', "
                + "'x', now() from operation_de_terrain where etablissement = ? and issue = 'APPLIQUEE'", ici.code()))
                .as("écart sans motif").hasMessageContaining("ck_reconciliation_de_terrain_motif");
        ConflitDeTerrain decide = conflitsDeTerrain.deLaTache(ici, UUID.fromString(note)).orElseThrow();
        assertThatThrownBy(() -> conflitsDeTerrain.decider(decide.decision().orElseThrow()))
                .as("deux décisions simultanées : la seconde est refusée par la base")
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("quelqu'un d'autre");
    }

    private Map<String, Object> confirmationAvecPreuve(UUID occurrence, String realise, LocalDate jour,
                                                       Map<String, Object> preuve) {
        return Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "CONFIRMATION_DE_SERVICE",
                "occurrence", occurrence.toString(), "versionAttendue", 0,
                "saisieA", Instant.now().minusSeconds(600).toString(),
                "confirmation", Map.of("statut", realise, "debut", jour + "T09:00", "fin", jour + "T09:50",
                        "preuve", preuve));
    }

    @Test
    @DisplayName("6.8, 7.6 (ADR-0118) — la preuve recueillie hors ligne désigne le mécanisme au rejeu : la signature "
            + "se scelle, la position se constate; sans coordonnée gardée")
    void preuvesHorsLigne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID equipe = equipe(ici);
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);
        UUID signee = visite(ici, equipe, louise, hier);
        UUID situee = visite(ici, equipe, louise, hier);
        String realise = valeur(ici, "statut-de-realisation", "REALISE");
        for (String mecanisme : List.of("signatureDeLUsager", "geolocalisationDeLIntervenant")) {
            lire(comme(put("/api/administration/parametres/services-rendus/" + mecanisme), ici, "essai.admin",
                    "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"true\"}"));
        }
        String trace = "M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35";

        JsonNode resultats = synchroniser(ici, List.of(
                confirmationAvecPreuve(signee, realise, hier, Map.of("signature", Map.of("signataire",
                        "Louise Tremblay", "qualite", "USAGER", "trace", trace))),
                confirmationAvecPreuve(situee, realise, hier, Map.of("position", Map.of("indisponible",
                        "PERMISSION_REFUSEE")))));

        assertThat(resultats).extracting(resultat -> resultat.get("issue").asString())
                .containsExactly("APPLIQUEE", "APPLIQUEE");
        assertThat(jdbc.queryForList("select p.mecanisme from preuve_de_confirmation p join service_rendu_version v on "
                + "v.identifiant = p.version_id join service_rendu s on s.identifiant = v.service_rendu_id where "
                + "s.occurrence_id = ?", String.class, signee)).containsExactly("SIGNATURE_DE_L_USAGER");
        assertThat(jdbc.queryForList("select p.mecanisme from preuve_de_confirmation p join service_rendu_version v on "
                + "v.identifiant = p.version_id join service_rendu s on s.identifiant = v.service_rendu_id where "
                + "s.occurrence_id = ?", String.class, situee)).containsExactly("GEOLOCALISATION");
    }

    /** Une tâche réalisée de l'établissement : le référentiel n'en sème aucune. */
    private UUID tache(IdentifiantEtablissement ici, String code, String libelle) {
        UUID tache = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'tache-realisee', ?, null, 1, true)", tache, ici.code(), code);
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) values (?, 'fr-CA', ?)", tache,
                libelle);
        return tache;
    }

    @Test
    @DisplayName("7.1 (US-620) — le paquet emporte services et tâches; la confirmation hors ligne verse le service, le "
            + "lieu et les tâches saisis, ou ceux du planifié")
    void serviceLieuEtTachesHorsLigne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID equipe = equipe(ici);
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);
        UUID precisee = visite(ici, equipe, louise, hier);
        UUID planifiee = visite(ici, equipe, louise, hier);
        UUID bain = tache(ici, "BAIN", "Bain assisté");
        UUID repas = tache(ici, "REPAS", "Préparation du repas");
        String aide = valeur(ici, "service-offert", "AIDE_A_DOMICILE");
        String realise = valeur(ici, "statut-de-realisation", "REALISE");

        JsonNode listes = lire(intervenante(get("/api/terrain/tournee"), ici)).get("listes");
        assertThat(listes.get("services")).extracting(choix -> choix.get("id").asString()).contains(aide);
        assertThat(listes.get("taches")).extracting(choix -> choix.get("libelle").asString())
                .containsExactlyInAnyOrder("Bain assisté", "Préparation du repas");

        JsonNode resultats = synchroniser(ici, List.of(
                Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "CONFIRMATION_DE_SERVICE",
                        "occurrence", precisee.toString(), "versionAttendue", 0,
                        "saisieA", Instant.now().minusSeconds(600).toString(),
                        "confirmation", Map.of("statut", realise, "debut", hier + "T09:00", "fin", hier + "T09:50",
                                "service", aide, "lieu", "Chez sa fille, 4 rue du Quai",
                                "taches", List.of(bain.toString(), repas.toString()))),
                confirmation(UUID.randomUUID(), planifiee, 0, realise, hier)));

        assertThat(resultats).extracting(resultat -> resultat.get("issue").asString())
                .containsExactly("APPLIQUEE", "APPLIQUEE");
        String version = "select v.identifiant from service_rendu_version v join service_rendu s on s.identifiant = "
                + "v.service_rendu_id where s.occurrence_id = ?";
        assertThat(jdbc.queryForMap("select service_valeur_id, lieu from service_rendu_version where identifiant = ("
                + version + ")", precisee)).containsEntry("service_valeur_id", UUID.fromString(aide))
                .containsEntry("lieu", "Chez sa fille, 4 rue du Quai");
        assertThat(jdbc.queryForList("select tache_valeur_id from service_rendu_tache where version_id = (" + version
                + ")", UUID.class, precisee)).containsExactlyInAnyOrder(bain, repas);
        assertThat(jdbc.queryForMap("select service_valeur_id, lieu from service_rendu_version where identifiant = ("
                + version + ")", planifiee))
                .as("sans service ni lieu, ceux du planifié")
                .containsEntry("service_valeur_id", UUID.fromString(valeur(ici, "service-offert", "SOINS_INFIRMIERS")))
                .containsEntry("lieu", "Domicile");
        assertThat(jdbc.queryForObject("select count(*) from service_rendu_tache where version_id = (" + version + ")",
                Integer.class, planifiee)).isZero();
    }

    @Test
    @DisplayName("6.8 (ADR-0118) — un formulaire rempli hors ligne se verse au dossier sur la version emportée, avec "
            + "le moteur des formulaires")
    void formulaireHorsLigne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID visite = visite(ici, equipe(ici), louise, LocalDate.now(FUSEAU).minusDays(1));
        for (MockHttpServletRequestBuilder etape : List.of(
                post("/api/questionnaires").content("{\"code\":\"TERRAIN-CONTACT\",\"titre\":\"Contact à domicile\"}"),
                post("/api/questionnaires/TERRAIN-CONTACT/champs-referentiel").content("{\"codeQuestion\":\"MODALITE\","
                        + "\"libelle\":\"Modalité\",\"typeDeReferentiel\":\"type-d-intervention\",\"obligatoire\":true}"),
                put("/api/questionnaires/TERRAIN-CONTACT/destination").content("{\"destination\":\"INTERVENANT\"}"),
                post("/api/questionnaires/TERRAIN-CONTACT/publication"))) {
            assertThat(statut(pilote(etape, ici))).isBetween(200, 299);
        }
        Map<String, Object> fiche = Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "FORMULAIRE",
                "occurrence", visite.toString(), "versionAttendue", 0, "saisieA", Instant.now().toString(),
                "formulaire", Map.of("code", "TERRAIN-CONTACT", "numeroVersion", 1,
                        "reponses", Map.of("MODALITE", "ENSEIGNEMENT")));

        JsonNode resultat = synchroniser(ici, List.of(fiche)).get(0);

        assertThat(resultat.get("issue").asString()).as(resultat.toString()).isEqualTo("APPLIQUEE");
        JsonNode fiches = lire(intervenante(get("/api/formulaires/usagers/" + louise + "/fiches"), ici));
        assertThat(fiches).singleElement().satisfies(versee -> {
            assertThat(versee.get("codeFormulaire").asString()).isEqualTo("TERRAIN-CONTACT");
            assertThat(versee.get("numeroVersion").asInt()).isOne();
            assertThat(versee.get("auteur").asString()).isEqualTo(INTERVENANTE);
            assertThat(versee.get("reponses").get("MODALITE").asString()).isEqualTo("ENSEIGNEMENT");
        });
    }

    @Test
    @DisplayName("6.8 (ADR-0143) — la valeur du dossier qui préremplit un formulaire part au paquet, datée, sa lecture "
            + "journalisée; reprise au rejeu, elle est comparée à la valeur courante")
    void preremplissageHorsLigne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID visite = visite(ici, equipe(ici), louise, LocalDate.now(FUSEAU));
        Map<String, Object> telephone = new java.util.LinkedHashMap<>();
        telephone.put("code", "TEL");
        telephone.put("libelle", "Téléphone");
        telephone.put("type", "TEXTE");
        telephone.put("obligatoire", false);
        telephone.put("source", "USAGER.TELEPHONE");
        for (MockHttpServletRequestBuilder etape : List.of(
                post("/api/questionnaires").content("{\"code\":\"TERRAIN-JOINDRE\",\"titre\":\"Joindre l'usager\"}"),
                put("/api/questionnaires/TERRAIN-JOINDRE").content(JSON.writeValueAsString(Map.of(
                        "titre", "Joindre l'usager", "questions", List.of(telephone)))),
                put("/api/questionnaires/TERRAIN-JOINDRE/destination").content("{\"destination\":\"INTERVENANT\"}"),
                post("/api/questionnaires/TERRAIN-JOINDRE/publication"))) {
            assertThat(statut(pilote(etape, ici))).isBetween(200, 299);
        }

        JsonNode paquet = lire(intervenante(get("/api/terrain/tournee?langage=1"), ici));

        JsonNode emportee = paquet.get("dossiers").get(0).get("preremplissages");
        assertThat(emportee).singleElement().satisfies(valeur -> {
            assertThat(valeur.get("formulaire").asString()).isEqualTo("TERRAIN-JOINDRE");
            assertThat(valeur.get("question").asString()).isEqualTo("TEL");
            assertThat(valeur.get("valeur").asString()).isEqualTo("418-555-0148");
            assertThat(valeur.get("lueA").asString()).isEqualTo(paquet.get("telechargeA").asString());
        });
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where usager_id = ? and acte = "
                + "'PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE'", Integer.class, louise)).isOne();

        String lueA = emportee.get(0).get("lueA").asString();
        JsonNode resultats = synchroniser(ici, List.of(fiche(visite, "418-555-0148", lueA),
                fiche(visite, "418-555-0000", lueA)));

        assertThat(resultats.get(0).get("issue").asString()).as(resultats.toString()).isEqualTo("APPLIQUEE");
        assertThat(resultats.get(1).get("issue").asString()).isEqualTo("EN_CONFLIT");
        assertThat(resultats.get(1).get("motif").asString()).contains("« 418-555-0000 »", "« 418-555-0148 »");
        assertThat(lire(intervenante(get("/api/formulaires/usagers/" + louise + "/fiches"), ici))).hasSize(1);
    }

    /** Une fiche « TERRAIN-JOINDRE » dont la réponse reprend la valeur du dossier emportée. */
    private static Map<String, Object> fiche(UUID visite, String telephone, String lueA) {
        return Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "FORMULAIRE",
                "occurrence", visite.toString(), "versionAttendue", 0, "saisieA", Instant.now().toString(),
                "formulaire", Map.of("code", "TERRAIN-JOINDRE", "numeroVersion", 1,
                        "reponses", Map.of("TEL", telephone),
                        "preremplissages", Map.of("TEL", Map.of("valeur", telephone, "lueA", lueA))));
    }

    @Test
    @DisplayName("6.9 — une saisie hors de la tournée est refusée et rien n'en est gardé; un lot vide ou mal formé")
    void refus() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String realise = valeur(ici, "statut-de-realisation", "REALISE");
        LocalDate hier = LocalDate.now(FUSEAU).minusDays(1);

        JsonNode refusee = synchroniser(ici, List.of(confirmation(UUID.randomUUID(), UUID.randomUUID(), 0, realise,
                hier)));

        assertThat(refusee.get(0).get("issue").asString()).isEqualTo("REFUSEE");
        assertThat(jdbc.queryForObject("select count(*) from operation_de_terrain where etablissement = ? and "
                + "contenu is null and usager_id is null", Integer.class, ici.code())).isOne();
        mvc.perform(intervenante(post("/api/terrain/synchronisations"), ici).content("{\"saisies\":[]}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(intervenante(post("/api/terrain/synchronisations"), ici).content("{\"saisies\":[{}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(comme(post("/api/terrain/synchronisations"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("saisies", List.of(confirmation(UUID.randomUUID(),
                        UUID.randomUUID(), 0, realise, hier)))))).andExpect(status().isForbidden());
    }

    /** Louise suivie par l'équipe : une note ne s'écrit qu'à un dossier dont un suivi est ouvert. */
    private void suivie(IdentifiantEtablissement ici, UUID louise, UUID equipe) {
        UUID episode = UUID.randomUUID();
        jdbc.update("insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, "
                + "equipe_id, etat, active_a) values (?, ?, ?, 'MPOC', 1, ?, 'ACTIF', now())", episode, louise,
                ici.code(), equipe);
    }

    /** Une note de la visite signée comme l'appareil la signe (ADR-0171) : l'empreinte couvre le texte donné. */
    private static Map<String, Object> noteSignee(UUID visite, String type, String texteSigne, String texteEnvoye) {
        Instant realiseeA = Instant.now().minusSeconds(86_400).truncatedTo(ChronoUnit.MILLIS);
        Instant signeeA = Instant.now().minusSeconds(600).truncatedTo(ChronoUnit.MILLIS);
        String empreinte = EmpreinteDuContenu.de(new NoteSigneeHorsLigne(visite, UUID.fromString(type), 45, realiseeA,
                texteSigne, SignatureHorsLigne.de(INTERVENANTE, signeeA, "0".repeat(64))).contenuCanonique()).hex();
        return Map.of("identifiantClient", UUID.randomUUID().toString(), "nature", "NOTE_D_INTERVENTION",
                "occurrence", visite.toString(), "versionAttendue", 0, "saisieA", signeeA.toString(),
                "note", Map.of("type", type, "resume", texteEnvoye, "dureeMinutes", 45, "realiseeA",
                        realiseeA.toString(), "signature", Map.of("signataire", INTERVENANTE, "signeeA",
                                signeeA.toString(), "empreinte", empreinte)));
    }

    @Test
    @DisplayName("Q24, 4.8, 6.9 (ADR-0171) — la note signée hors ligne est vérifiée, consignée avec son attestation et "
            + "journalisée; un contenu altéré refuse le lot sous sa clé, dans la langue choisie")
    void noteSigneeHorsLigne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = louise(ici);
        UUID equipe = equipe(ici);
        suivie(ici, louise, equipe);
        UUID visiteDHier = visite(ici, equipe, louise, LocalDate.now(FUSEAU).minusDays(1));
        String type = valeur(ici, "type-d-intervention", null);
        Map<String, Object> signee = noteSignee(visiteDHier, type, "Bain donné, peau intacte.",
                "Bain donné, peau intacte.");

        JsonNode resultat = synchroniser(ici, List.of(signee)).get(0);

        assertThat(resultat.get("issue").asString()).as(resultat.toString()).isEqualTo("APPLIQUEE");
        Map<String, Object> attestation = jdbc.queryForMap("select a.note_id, a.signataire, a.empreinte, a.signee_a, "
                + "a.recue_a, n.resume from signature_de_note_hors_ligne a join note_intervention n on "
                + "n.identifiant = a.note_id where a.etablissement = ? and a.usager_id = ?", ici.code(), louise);
        assertThat(attestation.get("signataire")).isEqualTo(INTERVENANTE);
        assertThat(attestation.get("resume")).isEqualTo("Bain donné, peau intacte.");
        assertThat(attestation.get("empreinte")).isEqualTo(((Map<?, ?>) ((Map<?, ?>) signee.get("note"))
                .get("signature")).get("empreinte"));
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and "
                + "usager_id = ? and acte = 'CONSERVER_UNE_SIGNATURE_HORS_LIGNE' and reussi", Integer.class,
                ici.code(), louise)).isOne();
        assertThat(synchroniser(ici, List.of(signee)).get(0).get("dejaRecue").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from signature_de_note_hors_ligne where etablissement = ?",
                Integer.class, ici.code())).as("renvoyée, sans seconde attestation").isOne();

        var alteree = mvc.perform(intervenante(post("/api/terrain/synchronisations"), ici)
                .header("Accept-Language", "en").content(JSON.writeValueAsString(Map.of("saisies", List.of(
                        noteSignee(visiteDHier, type, "Bain donné.", "Bain donné, plaie au talon."))))))
                .andReturn().getResponse();
        assertThat(alteree.getStatus()).isEqualTo(422);
        assertThat(alteree.getContentAsString(StandardCharsets.UTF_8))
                .contains("The content received does not match the fingerprint signed on the device");
        assertThat(jdbc.queryForObject("select count(*) from note_intervention where etablissement = ? and "
                + "usager_id = ?", Integer.class, ici.code(), louise)).as("rien du lot n'est consigné").isOne();
        assertThatThrownBy(() -> jdbc.update("update signature_de_note_hors_ligne set signataire = 'autre' where "
                + "etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from signature_de_note_hors_ligne where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
    }

    @Nested
    @DisplayName("Contrat du dépôt des attestations hors ligne (ADR-0171)")
    class ContratDesAttestations extends ContratDuDepotDesAttestationsHorsLigne {

        @Override
        protected DepotAttestationsDeSignatureHorsLigne depot() {
            return attestations;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }
    }
}
