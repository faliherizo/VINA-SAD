package ca.vinaitsolution.telesoin.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.apiexterne.PortailDEssai;
import ca.vinaitsolution.telesoin.bdd.ContexteDesScenarios;
import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Relevé quotidien des horaires par l'API externe » (US-622, CE-01 à CE-10), sur la vraie base
 * PostgreSQL et la vraie chaîne de sécurité de l'API externe.
 *
 * <p>Le portail d'essai d'US-447 prépare l'établissement, son compte de service et Louise; la fiche de Louise passe
 * par son point d'entrée; l'intervention planifiée, son occurrence et les tâches s'écrivent en base, comme la
 * planification les aurait écrites.
 */
public class EtapesDuReleveDesHorairesHttp {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String RELEVE = "/api/externe/v1/releve/horaires";
    private static final String ADRESSE = "12, rue des Érables";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final String client = "releve-" + UUID.randomUUID();
    private PortailDEssai portail;
    private PortailDEssai.Situation situation;
    private UUID visiteAilleurs;
    private MockHttpServletResponse reponse;

    public EtapesDuReleveDesHorairesHttp(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                         DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où demain Louise reçoit à 09:00 une visite assignée à Julie Tremblay")
    public void etablissement() throws Exception {
        IdentifiantEtablissement ici = etablissements.nouveau();
        portail = new PortailDEssai(mvc, jdbc, ici);
        situation = portail.preparer();
        UUID louise = UUID.fromString(situation.usager());
        ficheDeLouise();
        String julie = "inf." + ici.code().toLowerCase();
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, 'Julie Tremblay', 'empreinte', ?)", julie, julie,
                ici.code(), LocalDateTime.now(ZoneOffset.UTC));
        UUID visite = visite(ici, louise, LocalTime.of(9, 0));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, intervenant, "
                + "assigne_par, assigne_a) values (?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), visite, ici.code(),
                julie, LocalDateTime.now(ZoneOffset.UTC));
        tache(ici, louise, "Rappeler la pharmacie", "A_FAIRE");
        tache(ici, louise, "Tâche déjà faite", "FAITE");
    }

    @Et("un autre établissement où une visite est aussi planifiée demain")
    public void ailleurs() throws Exception {
        visiteAilleurs = visite(etablissements.nouveau(), null, LocalTime.of(10, 0));
    }

    @Etantdonné("le client du relevé enregistré avec les scopes {string}")
    public void clientEnregistre(String scopes) throws Exception {
        executer(portail.comme(post("/api/administration/clients-externes"), PortailDEssai.ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content(JSON.writeValueAsString(Map.of("identifiantDeClient", client,
                "compte", situation.compteDeService(), "scopes", List.of(scopes.split(" ")),
                "liaisonAuCertificat", false))));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
    }

    @Quand("l'administration consulte le catalogue des clients externes")
    public void catalogue() throws Exception {
        executer(portail.comme(get("/api/administration/clients-externes"), PortailDEssai.ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION"));
    }

    @Quand("le système de l'organisme relève les horaires en JSON avec un jeton au scope {string}")
    public void releverEnJson(String scopes) throws Exception {
        executer(avecJeton(get(RELEVE), scopes));
    }

    @Quand("le système de l'organisme relève les horaires en CSV avec un jeton au scope {string}")
    public void releverEnCsv(String scopes) throws Exception {
        executer(avecJeton(get(RELEVE + ".csv"), scopes));
    }

    @Quand("le système de l'organisme lit le schéma du relevé avec un jeton au scope {string}")
    public void schema(String scopes) throws Exception {
        executer(avecJeton(get(RELEVE + "/schema"), scopes));
    }

    @Quand("le système de l'organisme relève les horaires sans jeton")
    public void sansJeton() throws Exception {
        executer(get(RELEVE));
    }

    @Quand("le système de l'organisme relève les horaires du {string} au {string} avec un jeton au scope {string}")
    public void releverSur(String du, String au, String scopes) throws Exception {
        executer(avecJeton(get(RELEVE).param("du", du).param("au", au), scopes));
    }

    @Alors("le relevé répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
    }

    @Et("le relevé contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(corps()).contains(texte);
    }

    @Et("le relevé est au format {string} en version {string}")
    public void format(String format, String version) throws Exception {
        JsonNode releve = JSON.readTree(corps());
        assertThat(releve.get("format").asString()).isEqualTo(format);
        assertThat(releve.get("version").asString()).isEqualTo(version);
        assertThat(releve.get("client").asString()).isEqualTo(client);
    }

    @Et("le relevé porte la visite de Louise à 09:00 avec Julie Tremblay, au 12, rue des Érables, et sa seule tâche ouverte")
    public void visiteDeLouise() throws Exception {
        JsonNode rendezVous = JSON.readTree(corps()).get("rendezVous");
        assertThat(rendezVous).hasSize(1);
        JsonNode visite = rendezVous.get(0);
        assertThat(visite.get("date").asString()).isEqualTo(demain().toString());
        assertThat(visite.get("debut").asString()).isEqualTo("09:00");
        assertThat(visite.get("affectations").get(0).get("nom").asString()).isEqualTo("Julie Tremblay");
        assertThat(visite.get("usager").get("prenom").asString()).isEqualTo("Louise");
        assertThat(visite.get("usager").get("adresse").get("adresseCivique").asString()).isEqualTo(ADRESSE);
        assertThat(visite.get("taches")).hasSize(1);
        assertThat(visite.get("taches").get(0).get("libelle").asString()).isEqualTo("Rappeler la pharmacie");
    }

    @Et("le relevé ne porte aucune visite de l'autre établissement")
    public void cloisonne() throws Exception {
        assertThat(corps()).doesNotContain(visiteAilleurs.toString());
    }

    @Et("le relevé est un CSV dont une ligne porte {string}")
    public void csv(String texte) throws Exception {
        assertThat(reponse.getContentType()).startsWith("text/csv");
        String[] lignes = corps().split("\r\n");
        assertThat(lignes).hasSize(2);
        assertThat(lignes[1]).contains(texte);
    }

    @Et("l'en-tête {string} du relevé vaut {string}")
    public void entete(String nom, String valeur) {
        assertThat(reponse.getHeader(nom)).isEqualTo(valeur);
    }

    @Et("le relevé dit que le scope est insuffisant")
    public void scopeInsuffisant() {
        assertThat(reponse.getHeader("WWW-Authenticate")).contains("insufficient_scope");
    }

    @Et("le relevé demande un jeton porteur")
    public void demandeUnJeton() {
        assertThat(reponse.getHeader("WWW-Authenticate")).startsWith("Bearer");
    }

    @Alors("le journal de l'établissement consigne le relevé du client, sa fenêtre et son volume")
    public void journal() {
        List<String> precisions = jdbc.queryForList("select precision_de_l_acte from journal_utilisation "
                + "where etablissement = ? and acte = 'RELEVER_LES_HORAIRES' and reussi = true", String.class,
                situation.etablissement().code());
        assertThat(precisions).containsExactly("client " + client + " · du " + demain().minusDays(2) + " au "
                + demain().plusDays(13) + " · page 1 sur 1 · 1 rendez-vous sur 1");
    }

    private void ficheDeLouise() throws Exception {
        executer(portail.comme(put("/api/registre-usagers/" + situation.usager() + "/fiche"),
                PortailDEssai.INTERVENANTE, "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of(
                "version", 0, "adresses", List.of(Map.of("type", valeur("type-d-adresse", "DOMICILE"),
                        "adresseCivique", ADRESSE, "municipalite", "Gaspé", "codePostal", "G4X 1A1",
                        "lieuDePrestation", true))))));
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(200);
    }

    /** Une intervention et son occurrence de demain, à cette heure de l'établissement, pour 45 minutes. */
    private UUID visite(IdentifiantEtablissement ou, UUID usager, LocalTime heure) throws Exception {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'UNITE-1', 'Secteur Nord', true)", equipe, ou.code());
        UUID intervention = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        LocalDateTime debut = demain().atTime(heure).atZone(TORONTO).withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, 'Domicile', 45, "
                + "'08:00', '18:00', ?, 'essai', ?)", intervention, ou.code(), equipe, usager,
                premiere(ou, "service-offert"), premiere(ou, "mode-d-intervention"),
                premiere(ou, "priorite-d-intervention"), demain(), debut);
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                intervention, ou.code(), equipe, usager, demain(), debut, debut.plusMinutes(45));
        return occurrence;
    }

    private void tache(IdentifiantEtablissement ici, UUID usager, String libelle, String etat) {
        jdbc.update("insert into tache (identifiant, usager_id, etablissement, libelle, echeance, etat, origine, "
                + "cree_par, creee_a, etat_du_cycle, version_du_cycle) values (?, ?, ?, ?, ?, ?, 'MANUELLE', 'essai', "
                + "?, ?, 1)", UUID.randomUUID(), usager, ici.code(), libelle, demain().atStartOfDay(), etat,
                LocalDateTime.now(ZoneOffset.UTC), etat);
    }

    private UUID premiere(IdentifiantEtablissement ou, String type) throws Exception {
        MockHttpServletRequestBuilder requete = get("/api/referentiels/" + type)
                .header("X-Telesoin-Utilisateur", PortailDEssai.PILOTE).header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", "ROLE_TS_PILOTAGE");
        executer(requete);
        return UUID.fromString(JSON.readTree(corps()).get(0).get("id").asString());
    }

    private String valeur(String type, String code) throws Exception {
        executer(portail.comme(get("/api/referentiels/" + type), PortailDEssai.PILOTE, "ROLE_TS_PILOTAGE"));
        for (JsonNode valeur : JSON.readTree(corps())) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private MockHttpServletRequestBuilder avecJeton(MockHttpServletRequestBuilder requete, String scopes) {
        return requete.header("Authorization", "Bearer "
                + ContexteDesScenarios.EMETTEUR.jeton(client, scopes));
    }

    private static LocalDate demain() {
        return LocalDate.now(TORONTO).plusDays(1);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private String corps() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }
}
