package ca.vinaitsolution.telesoin.persistance;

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
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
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
 * équipes.
 */
@AutoConfigureMockMvc
@DisplayName("Permissions migrées et portée sur PostgreSQL (DYN-04, FONC-T01, DYN-09)")
class PermissionsDynamiquesSurPostgresTest extends SurPostgresReel {

    private static final String ROLES = "/api/administration/roles";
    private static final String ADMIN = "ROLE_TS_ADMINISTRATION";
    private static final String PARC = "ROLE_TS_PARC";
    private static final String NAVIGATION = "/api/navigation?surface=WEB";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotComptes comptes;
    @Autowired private DepotAlertes alertes;
    @Autowired private DepotOrganisation organisation;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String compteDuParc(IdentifiantEtablissement etablissement, String prefixe) {
        String compte = prefixe + "." + etablissement.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(compte, null, etablissement,
                "Technicienne du parc", Set.of(Role.ROLE_TS_PARC), "empreinte", false), Instant.now()));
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

    private UUID alerteDe(IdentifiantEtablissement etablissement, IdentifiantEquipe equipe) {
        Alerte alerte = Alerte.generer(new SignalementAlerte(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "SPO2-BAS", "Saturation basse", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE,
                new BigDecimal("87"), Seuil.auMoins(92), 1, UUID.randomUUID(), equipe), Instant.now());
        alertes.enregistrer(alerte);
        return alerte.identifiant();
    }
}
