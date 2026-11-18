package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-04, FONC-T01, DYN-09 (élément 4) — sur la vraie base, à travers HTTP : une fonction migrée
 * de rôle codé à permission s'ouvre à un rôle personnalisé qui porte la permission, et paraît dans
 * son menu; retirée, elle se referme. Un rôle limité à l'équipe ne traite que les alertes de ses
 * équipes, et ne voit dans ses listes — file d'alertes, cohorte, tâches — que les usagers de ses
 * équipes; l'adresse du dossier d'un autre lui est refusée, comme son dossier de santé, sa
 * chronologie, ses notes et son fil de messages, et sa messagerie ne compte que les fils de ses équipes.
 * Les lectures voisines — synthèses, rappels, appels, fiches remises — s'ouvrent par permission à un
 * compte sans rôle clinique, et se bornent de même.
 */
@AutoConfigureMockMvc
@DisplayName("Permissions migrées et portée sur PostgreSQL (DYN-04, FONC-T01, DYN-09)")
class PermissionsDynamiquesSurPostgresTest extends SurPostgresReel {

    private static final String ROLES = "/api/administration/roles";
    private static final String ADMIN = "ROLE_TS_ADMINISTRATION";
    private static final String PARC = "ROLE_TS_PARC";
    /* Rôle de départ qui ne lit aucune liste clinique : seul le rôle d'équipe les lui ouvre. */
    private static final String EXTRACTION = "ROLE_TS_EXTRACTION";
    private static final String NAVIGATION = "/api/navigation?surface=WEB";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotComptes comptes;
    @Autowired private DepotAlertes alertes;
    @Autowired private DepotOrganisation organisation;
    @Autowired private DepotEpisodesSuivi episodes;
    @Autowired private DepotCommunication communication;
    @Autowired private DepotSyntheses syntheses;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String compteDuParc(IdentifiantEtablissement etablissement, String prefixe) {
        return compte(etablissement, prefixe, Role.ROLE_TS_PARC);
    }

    private String compte(IdentifiantEtablissement etablissement, String prefixe, Role role) {
        String compte = prefixe + "." + etablissement.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(compte, null, etablissement,
                "Compte d'essai", Set.of(role), "empreinte", false), Instant.now()));
        return compte;
    }

    private String creerUnRole(IdentifiantEtablissement etablissement, String code, String permission)
            throws Exception {
        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", ADMIN).content("""
                        {"code":"%s","libelle":"Rôle %s","permissions":["%s"]}""".formatted(code, code, permission)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(cree).get("id").asText();
    }

    @Test
    @DisplayName("la cohorte, migrée à la permission : ouverte et au menu par un rôle personnalisé, refermée au retrait")
    void fonctionMigree() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String technicienne = compteDuParc(etablissement, "parc.cohorte");
        String cohorte = "/api/tableau-bord/cohorte";

        mvc.perform(en(get(cohorte), etablissement, technicienne, PARC)).andExpect(status().isForbidden());
        mvc.perform(en(get(NAVIGATION), etablissement, technicienne, PARC))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/cohorte"))));
        // Les rôles de départ gardent l'accès d'avant la migration.
        mvc.perform(en(get(cohorte), etablissement, "ins", "ROLE_TS_INSCRIPTION")).andExpect(status().isOk());
        mvc.perform(en(get(cohorte), etablissement, "ext", "ROLE_TS_EXTRACTION")).andExpect(status().isForbidden());

        String id = creerUnRole(etablissement, "SUIVI_PARC", "telesurveillance.cohorte.consulter");
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + technicienne), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());
        mvc.perform(en(get(cohorte), etablissement, technicienne, PARC)).andExpect(status().isOk());
        mvc.perform(en(get(NAVIGATION), etablissement, technicienne, PARC))
                .andExpect(jsonPath("$[*].chemin", hasItem("/cohorte")))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/tableau-bord"))));

        mvc.perform(en(delete(ROLES + "/" + id + "/comptes/" + technicienne), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());
        mvc.perform(en(get(cohorte), etablissement, technicienne, PARC)).andExpect(status().isForbidden());
        mvc.perform(en(get(NAVIGATION), etablissement, technicienne, PARC))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/cohorte"))));
    }

    @Test
    @DisplayName("portée d'équipe : l'alerte de son équipe se traite, celle d'une autre non — jusqu'à l'établissement entier")
    void porteeDEquipe() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String technicienne = compteDuParc(etablissement, "parc.equipe");
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(est, etablissement, "PS-EST", "Équipe Est", Set.of(technicienne)));
        organisation.enregistrerEquipe(Equipe.constituer(ouest, etablissement, "PS-OUEST", "Équipe Ouest", Set.of("autre")));
        UUID deSonEquipe = alerteDe(etablissement, est);
        UUID dUneAutre = alerteDe(etablissement, ouest);

        String id = creerUnRole(etablissement, "VEILLE_EST", "telesurveillance.alertes.traiter");
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.portee").value("EQUIPE"));
        mvc.perform(en(get(ROLES), etablissement, "admin", ADMIN))
                .andExpect(jsonPath("$[?(@.code == 'VEILLE_EST')].portee", hasItem("EQUIPE")))
                .andExpect(jsonPath("$[?(@.code == 'INTERVENANT')].portee", hasItem("ETABLISSEMENT")));
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + technicienne), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());

        mvc.perform(en(post("/api/alertes/" + deSonEquipe + "/consultation"), etablissement, technicienne, PARC))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(post("/api/alertes/" + dUneAutre + "/consultation"), etablissement, technicienne, PARC))
                .andExpect(status().isForbidden());
        // L'intervenante, rôle de départ, garde la portée de l'établissement entier.
        mvc.perform(en(post("/api/alertes/" + dUneAutre + "/consultation"), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().is2xxSuccessful());

        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"ETABLISSEMENT\"}"))
                .andExpect(jsonPath("$.portee").value("ETABLISSEMENT"));
        mvc.perform(en(post("/api/alertes/" + dUneAutre + "/consultation"), etablissement, technicienne, PARC))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("portée d'équipe sur les listes : file, cohorte et tâches ne montrent que son équipe, le dossier d'une autre est refusé")
    void porteeDesListes() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String analyste = compte(etablissement, "extraction.listes", Role.ROLE_TS_EXTRACTION);
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(est, etablissement, "PS-EST", "Équipe Est", Set.of(analyste)));
        organisation.enregistrerEquipe(Equipe.constituer(ouest, etablissement, "PS-OUEST", "Équipe Ouest", Set.of("autre")));
        IdentifiantUsager deLEst = suivi(etablissement, est);
        IdentifiantUsager deLOuest = suivi(etablissement, ouest);
        IdentifiantUsager sansEquipe = suivi(etablissement, null);
        for (IdentifiantUsager usager : List.of(deLEst, deLOuest, sansEquipe)) {
            mvc.perform(en(post("/api/taches"), etablissement, "inf", "ROLE_TS_INTERVENANT").content("""
                            {"usager":"%s","libelle":"Rappeler","echeance":"2099-01-01T00:00:00Z"}"""
                            .formatted(usager.valeur())))
                    .andExpect(status().isCreated());
        }

        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", ADMIN).content("""
                        {"code":"SUIVI_EST","libelle":"Suivi de l'Est","permissions":["telesurveillance.alertes.consulter",
                        "telesurveillance.cohorte.consulter","telesurveillance.taches.consulter",
                        "dossier-sante.dossier.consulter"]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk());
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + analyste), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());

        String deSonEquipe = deLEst.toString();
        mvc.perform(en(get("/api/tableau-bord/alertes"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.elements[*].usager").value(contains(deSonEquipe)))
                .andExpect(jsonPath("$.page.total").value(1))
                .andExpect(jsonPath("$.indicateurs.total").value(1));
        mvc.perform(en(get("/api/tableau-bord/cohorte"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[*].usager").value(contains(deSonEquipe)))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(en(get("/api/taches"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[*].usager").value(contains(deSonEquipe)))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(en(get("/api/usagers/" + deLEst + "/dossier"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/usagers/" + deLOuest + "/dossier"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/usagers/" + sansEquipe + "/dossier"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/tableau-bord/usagers/" + deLOuest + "/alertes"), etablissement, analyste, EXTRACTION))
                .andExpect(status().isForbidden());

        // L'intervenante, rôle de départ, garde la portée de l'établissement entier.
        mvc.perform(en(get("/api/tableau-bord/cohorte"), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(jsonPath("$.total").value(3));
        mvc.perform(en(get("/api/tableau-bord/alertes"), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(jsonPath("$.page.total").value(3));
        mvc.perform(en(get("/api/usagers/" + deLOuest + "/dossier"), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("portée d'équipe sur le dossier : santé, chronologie, notes, messagerie et interprétations de son équipe seulement")
    void porteeDuDossier() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        // L'inscription franchit la porte de lecture du dossier de santé sans en tenir la consultation :
        // seul le rôle d'équipe la lui donne.
        String agente = compte(etablissement, "inscription.dossier", Role.ROLE_TS_INSCRIPTION);
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(est, etablissement, "PS-EST", "Équipe Est", Set.of(agente)));
        organisation.enregistrerEquipe(Equipe.constituer(ouest, etablissement, "PS-OUEST", "Équipe Ouest", Set.of("autre")));
        IdentifiantUsager deLEst = suivi(etablissement, est);
        IdentifiantUsager deLOuest = suivi(etablissement, ouest);
        IdentifiantUsager sansEquipe = suivi(etablissement, null);
        for (IdentifiantUsager usager : List.of(deLEst, deLOuest, sansEquipe)) {
            communication.enregistrerMessage(Message.envoyer(usager, etablissement, usager.toString(),
                    Message.RoleAuteur.USAGER, "Bonjour", Instant.now()));
            aRelire(etablissement, usager);
        }
        UUID syntheseDeLOuest = aRelire(etablissement, deLOuest);

        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", ADMIN).content("""
                        {"code":"DOSSIER_EST","libelle":"Dossier de l'Est","permissions":["dossier-sante.dossier.consulter",
                        "dossier-sante.dossier.consigner","communication.messages.echanger"]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk());
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + agente), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());

        String inscription = "ROLE_TS_INSCRIPTION";
        for (String lecture : List.of("/sante", "/sante/chronologie")) {
            mvc.perform(en(get("/api/usagers/" + deLEst + lecture), etablissement, agente, inscription))
                    .andExpect(status().isOk());
            mvc.perform(en(get("/api/usagers/" + deLOuest + lecture), etablissement, agente, inscription))
                    .andExpect(status().isForbidden());
            mvc.perform(en(get("/api/usagers/" + sansEquipe + lecture), etablissement, agente, inscription))
                    .andExpect(status().isForbidden());
        }
        String probleme = """
                {"libelle":"Insuffisance cardiaque","constateA":"2026-01-01T00:00:00Z"}""";
        mvc.perform(en(post("/api/usagers/" + deLEst + "/sante/problemes"), etablissement, agente, inscription)
                        .content(probleme))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(post("/api/usagers/" + deLOuest + "/sante/problemes"), etablissement, agente, inscription)
                        .content(probleme))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/interventions/usagers/" + deLEst), etablissement, agente, inscription))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/interventions/usagers/" + deLOuest), etablissement, agente, inscription))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/communication/usagers/" + deLEst + "/messages"), etablissement, agente, inscription))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/communication/usagers/" + deLOuest + "/messages"), etablissement, agente, inscription))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/communication/mes-conversations"), etablissement, agente, inscription))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversations[*].usager").value(contains(deLEst.toString())))
                .andExpect(jsonPath("$.messagesNonLus").value(1));
        // Les adresses de l'aide à l'interprétation décident par permission depuis que la garde de rôle de
        // InterpretationController est levée : éprouvées par porteeDesLecturesVoisines.

        // L'intervenante, rôle de départ, garde la portée de l'établissement entier.
        String intervenante = "ROLE_TS_INTERVENANT";
        mvc.perform(en(get("/api/usagers/" + deLOuest + "/sante"), etablissement, "inf", intervenante))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/communication/mes-conversations"), etablissement, "inf", intervenante))
                .andExpect(jsonPath("$.messagesNonLus").value(3));
        mvc.perform(en(get("/api/interpretations/en-attente"), etablissement, "inf", intervenante))
                .andExpect(jsonPath("$.length()").value(4));
        mvc.perform(en(get("/api/interpretations/" + syntheseDeLOuest), etablissement, "inf", intervenante))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("portée d'équipe sur les lectures voisines : santé, synthèses, rappels, appels et fiches ouverts par permission")
    void porteeDesLecturesVoisines() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        // Le parc ne tient aucune lecture clinique : seules les permissions du rôle d'équipe les lui ouvrent,
        // ce que la porte du transport par rôle codé interdisait jusqu'ici.
        String technicienne = compteDuParc(etablissement, "parc.voisines");
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(est, etablissement, "PS-EST", "Équipe Est", Set.of(technicienne)));
        organisation.enregistrerEquipe(Equipe.constituer(ouest, etablissement, "PS-OUEST", "Équipe Ouest", Set.of("autre")));
        IdentifiantUsager deLEst = suivi(etablissement, est);
        IdentifiantUsager deLOuest = suivi(etablissement, ouest);
        IdentifiantUsager sansEquipe = suivi(etablissement, null);
        UUID syntheseDeLEst = aRelire(etablissement, deLEst);
        UUID syntheseDeLOuest = aRelire(etablissement, deLOuest);
        aRelire(etablissement, sansEquipe);

        mvc.perform(en(get("/api/interpretations/en-attente"), etablissement, technicienne, PARC))
                .andExpect(status().isForbidden());
        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", ADMIN).content("""
                        {"code":"LECTURES_EST","libelle":"Lectures de l'Est","permissions":["dossier-sante.dossier.consulter",
                        "dossier-sante.interpretations.consulter"]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk());
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + technicienne), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());

        for (String lecture : List.of("/api/usagers/%s/sante", "/api/usagers/%s/sante/chronologie",
                "/api/usagers/%s/interpretations", "/api/communication/usagers/%s/rappels", "/api/appels/usagers/%s",
                "/api/appels/usagers/%s/ouverts", "/api/education/usagers/%s/remises")) {
            mvc.perform(en(get(lecture.formatted(deLEst)), etablissement, technicienne, PARC))
                    .andExpect(status().isOk());
            for (IdentifiantUsager ailleurs : List.of(deLOuest, sansEquipe)) {
                mvc.perform(en(get(lecture.formatted(ailleurs)), etablissement, technicienne, PARC))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("vos équipes")));
            }
        }
        mvc.perform(en(get("/api/interpretations/en-attente"), etablissement, technicienne, PARC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].usager").value(contains(deLEst.toString())));
        mvc.perform(en(get("/api/interpretations/" + syntheseDeLEst), etablissement, technicienne, PARC))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/interpretations/" + syntheseDeLOuest), etablissement, technicienne, PARC))
                .andExpect(status().isForbidden());

        // La porte du soin tient sans rôle codé : l'usager lui-même ne lit ni la chronologie ni les synthèses
        // entières de l'équipe; l'inscription, sans la consultation du dossier, reste dehors.
        String usager = "ROLE_TS_USAGER";
        mvc.perform(en(get("/api/usagers/" + deLEst + "/sante/chronologie"), etablissement, deLEst.toString(), usager))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/usagers/" + deLEst + "/interpretations"), etablissement, deLEst.toString(), usager))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/usagers/" + deLEst + "/sante"), etablissement, "ins", "ROLE_TS_INSCRIPTION"))
                .andExpect(status().isForbidden());

        // Les rôles de départ gardent la portée de l'établissement entier.
        for (String lecture : List.of("/api/usagers/%s/sante", "/api/usagers/%s/sante/chronologie",
                "/api/usagers/%s/interpretations", "/api/communication/usagers/%s/rappels", "/api/appels/usagers/%s",
                "/api/education/usagers/%s/remises")) {
            mvc.perform(en(get(lecture.formatted(deLOuest)), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                    .andExpect(status().isOk());
        }
        mvc.perform(en(get("/api/usagers/" + sansEquipe + "/sante"), etablissement, "pil", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/interpretations/en-attente"), etablissement, "pil", "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    @DisplayName("actes de soin par permission : écrire, saisir, appeler et demander une synthèse sur son équipe seulement")
    void porteeDesActesDeSoin() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String technicien = compteDuParc(etablissement, "parc.actes");
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ouest = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(est, etablissement, "PS-EST", "Équipe Est", Set.of(technicien)));
        organisation.enregistrerEquipe(Equipe.constituer(ouest, etablissement, "PS-OUEST", "Équipe Ouest", Set.of("autre")));
        IdentifiantUsager deLEst = suivi(etablissement, est);
        IdentifiantUsager deLOuest = suivi(etablissement, ouest);
        IdentifiantUsager sansEquipe = suivi(etablissement, null);
        String message = "{\"contenu\":\"Bonjour, comment allez-vous ?\"}";
        String mesure = "{\"parametre\":\"SATURATION_OXYGENE\",\"valeur\":95}";
        String appel = "{\"usager\":\"%s\",\"nature\":\"" + UUID.randomUUID() + "\",\"avecVideo\":false}";

        // Sans la permission, le parc n'écrit pas au dossier.
        mvc.perform(en(post("/api/communication/usagers/" + deLEst + "/messages"), etablissement, technicien, PARC)
                        .content(message))
                .andExpect(status().isForbidden());

        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", ADMIN).content("""
                        {"code":"ACTES_EST","libelle":"Actes de l'Est","permissions":[
                        "communication.messages.ecrire-au-dossier","communication.appels.participer",
                        "telesurveillance.mesures.saisir-pour-autrui","dossier-sante.interpretations.demander"]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, "admin", ADMIN)
                        .content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk());
        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + technicien), etablissement, "admin", ADMIN))
                .andExpect(status().isOk());

        mvc.perform(en(post("/api/communication/usagers/" + deLEst + "/messages"), etablissement, technicien, PARC)
                        .content(message))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/espace-usager/" + deLEst + "/mesures"), etablissement, technicien, PARC)
                        .content(mesure))
                .andExpect(status().isCreated());
        // Le titre accordé, l'appel et la synthèse vont jusqu'à leurs propres règles (nature, consentement à l'aide).
        mvc.perform(en(post("/api/appels"), etablissement, technicien, PARC).content(appel.formatted(deLEst)))
                .andExpect(status().is(not(403)));
        mvc.perform(en(post("/api/usagers/" + deLEst + "/interpretation"), etablissement, technicien, PARC))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(
                        "consentement à l'aide automatisée")));

        for (IdentifiantUsager ailleurs : List.of(deLOuest, sansEquipe)) {
            for (MockHttpServletRequestBuilder acte : List.of(
                    post("/api/communication/usagers/" + ailleurs + "/messages").content(message),
                    post("/api/espace-usager/" + ailleurs + "/mesures").content(mesure),
                    post("/api/appels").content(appel.formatted(ailleurs)),
                    post("/api/usagers/" + ailleurs + "/interpretation"))) {
                mvc.perform(en(acte, etablissement, technicien, PARC))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("vos équipes")));
            }
        }

        // L'intervenante, rôle de départ, écrit et saisit partout; l'usager écrit et saisit à son propre titre.
        mvc.perform(en(post("/api/communication/usagers/" + deLOuest + "/messages"), etablissement, "inf",
                        "ROLE_TS_INTERVENANT").content(message))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/espace-usager/" + sansEquipe + "/mesures"), etablissement, "inf",
                        "ROLE_TS_INTERVENANT").content(mesure))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/communication/usagers/" + deLOuest + "/messages"), etablissement,
                        deLOuest.toString(), "ROLE_TS_USAGER").content(message))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/espace-usager/" + deLOuest + "/mesures"), etablissement, deLOuest.toString(),
                        "ROLE_TS_USAGER").content(mesure))
                .andExpect(status().isCreated());
        // Le pilotage lit et ne soigne pas : la porte ouverte ne lui donne pas l'acte.
        mvc.perform(en(post("/api/communication/usagers/" + deLEst + "/messages"), etablissement, "pil",
                        "ROLE_TS_PILOTAGE").content(message))
                .andExpect(status().isForbidden());
    }

    /** Une synthèse en attente de revue pour cet usager. */
    private UUID aRelire(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        Instant maintenant = Instant.now();
        SyntheseClinique synthese = new SyntheseClinique(UUID.randomUUID(), usager, etablissement,
                SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, maintenant, maintenant.minusSeconds(86_400),
                maintenant, 4, NiveauDePreoccupation.A_SURVEILLER, "Saturation en baisse.",
                "Vos mesures sont à surveiller.", List.of(new Observation("Saturation", "Baisse", "4 mesures")),
                List.of(), List.of(), "local-1", null);
        syntheses.enregistrer(synthese);
        return synthese.identifiant();
    }

    /** Un usager suivi par cette équipe, avec une alerte ouverte. */
    private IdentifiantUsager suivi(IdentifiantEtablissement etablissement, IdentifiantEquipe equipe) {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, etablissement, "MPOC-STD", 1, equipe),
                Instant.now().minusSeconds(3600), "pilote"));
        alertes.enregistrer(Alerte.generer(new SignalementAlerte(usager, etablissement, "SPO2-BAS", "Saturation basse",
                NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, new BigDecimal("87"), Seuil.auMoins(92), 1,
                UUID.randomUUID(), equipe), Instant.now()));
        return usager;
    }

    private UUID alerteDe(IdentifiantEtablissement etablissement, IdentifiantEquipe equipe) {
        Alerte alerte = Alerte.generer(new SignalementAlerte(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "SPO2-BAS", "Saturation basse", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE,
                new BigDecimal("87"), Seuil.auMoins(92), 1, UUID.randomUUID(), equipe), Instant.now());
        alertes.enregistrer(alerte);
        return alerte.identifiant();
    }
}
