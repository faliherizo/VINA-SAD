package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements;
import ca.vinaitsolution.telesoin.domain.exploitation.AdministrateursDesEtablissements;
import ca.vinaitsolution.telesoin.domain.exploitation.FiltreDeLaVueDEnsemble;
import ca.vinaitsolution.telesoin.domain.exploitation.IncidentsDesEtablissements;
import ca.vinaitsolution.telesoin.domain.exploitation.LicencesDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-587 (Devis 13.8, 13.2, 13.9; ADR-0190) — la vue d'ensemble des établissements sur la vraie base, sous la sécurité
 * au niveau des lignes (ADR-0090) : l'exploitation passe d'un établissement à l'autre et lit chacun sous sa propre
 * portée; un non-opérateur est refusé à la chaîne de sécurité comme au cas d'utilisation; sous la portée d'un
 * établissement, les ports de lecture ne rendent rien d'un autre.
 */
@AutoConfigureMockMvc
@DisplayName("Vue d'ensemble des établissements sur PostgreSQL (US-587)")
class VueDEnsembleDesEtablissementsSurPostgresTest extends SurPostgresReel {

    private static final String VUE = "/api/exploitation/vue-d-ensemble";
    private static final String EXPLOITANT = "exploitant.us587";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate base;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private ConsulterLaVueDEnsembleDesEtablissements consulter;
    @Autowired private LicencesDesEtablissements licences;
    @Autowired private AdministrateursDesEtablissements administrateurs;
    @Autowired private IncidentsDesEtablissements incidents;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String utilisateur,
                                                    IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, EXPLOITANT, IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN");
    }

    /** A : contrat plafonné à 2 licences (seuil 50 %), un administrateur, une demande d'incident de service. */
    private IdentifiantEtablissement etablissementSuivi() throws Exception {
        IdentifiantEtablissement a = nouvelEtablissement();
        mvc.perform(exploitation(put("/api/exploitation/etablissements/" + a.code() + "/contrat")).content("""
                        {"lot":"Lot 1","debut":"2026-04-01","fin":"2030-03-31","optionsPrevues":1,
                         "plafondDeLicences":2,"seuilDAlerte":50,"regionDHebergement":"Canada — Québec"}"""))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + a.code() + "/administrateurs"))
                        .content("{\"identifiant\":\"admin." + a.code().toLowerCase(Locale.ROOT)
                                + "\",\"nomAffichage\":\"Administration\","
                                + "\"motDePasseProvisoire\":\"un-mot-de-passe-long\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/soutien/demandes"), "intervenante.us587", a, "ROLE_TS_INTERVENANT").content("""
                        {"categorie": "INCIDENT", "objet": "Visioconférence coupée",
                         "description": "Les appels se coupent après une minute.", "graviteDeclaree": "P2"}"""))
                .andExpect(status().isCreated());
        return a;
    }

    @Test
    @DisplayName("l'exploitation lit chaque établissement sous sa portée : état, licences, modules, administrateurs, "
            + "incident; la lecture est journalisée")
    void chaqueEtablissement() throws Exception {
        IdentifiantEtablissement a = etablissementSuivi();
        IdentifiantEtablissement b = nouvelEtablissement();
        long consultations = consultations();

        mvc.perform(exploitation(get(VUE).param("recherche", a.code())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.retenus").value(1))
                .andExpect(jsonPath("$.lignes[0].code").value(a.code()))
                .andExpect(jsonPath("$.lignes[0].etat").value("ACTIF"))
                .andExpect(jsonPath("$.lignes[0].licences.utilisees").value(1))
                .andExpect(jsonPath("$.lignes[0].licences.plafond").value(2))
                .andExpect(jsonPath("$.lignes[0].licences.seuilDAlerte").value(50))
                .andExpect(jsonPath("$.lignes[0].licences.enAlerte").value(true))
                .andExpect(jsonPath("$.lignes[0].licences.atteint").value(false))
                .andExpect(jsonPath("$.lignes[0].modulesActifs").isNotEmpty())
                .andExpect(jsonPath("$.lignes[0].administrateursActifs").value(1))
                .andExpect(jsonPath("$.lignes[0].dernierIncident.categorie").value("INCIDENT"))
                .andExpect(jsonPath("$.lignes[0].dernierIncident.resolu").value(false));
        mvc.perform(exploitation(get(VUE).param("recherche", b.code())))
                .andExpect(jsonPath("$.lignes[0].licences.utilisees").value(0))
                .andExpect(jsonPath("$.lignes[0].licences.plafond").doesNotExist())
                .andExpect(jsonPath("$.lignes[0].licences.seuilDAlerte").doesNotExist())
                .andExpect(jsonPath("$.lignes[0].administrateursActifs").value(0))
                .andExpect(jsonPath("$.lignes[0].dernierIncident").doesNotExist());
        mvc.perform(exploitation(get(VUE).param("sansAdministrateurActif", "true")))
                .andExpect(jsonPath("$.lignes[?(@.code == '" + b.code() + "')]").isNotEmpty())
                .andExpect(jsonPath("$.lignes[?(@.code == '" + a.code() + "')]").isEmpty());

        assertThat(consultations() - consultations).as("chaque lecture est journalisée").isEqualTo(3);
    }

    @Test
    @DisplayName("l'export CSV porte les mêmes filtres et ne montre aucun texte saisi par le demandeur")
    void export() throws Exception {
        IdentifiantEtablissement a = etablissementSuivi();

        String csv = mvc.perform(exploitation(get(VUE + "/export").param("recherche", a.code())))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv.split("\r\n")).hasSize(2);
        assertThat(csv).startsWith("code,nom,etat,licences_utilisees").contains(a.code() + ",")
                .contains(",ACTIF,1,2,50,true,").doesNotContain("Visioconférence");
    }

    @Test
    @DisplayName("un non-opérateur est refusé : à la chaîne de sécurité, et au cas d'utilisation s'il y arrivait")
    void nonOperateurRefuse() throws Exception {
        IdentifiantEtablissement a = etablissementSuivi();

        mvc.perform(en(get(VUE), "admin.us587", a, "ROLE_TS_ADMINISTRATION")).andExpect(status().isForbidden());
        mvc.perform(en(get(VUE + "/export"), "admin.us587", a, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(VUE), "intervenante.us587", a, "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        ContexteAutorisation administration = new ContexteAutorisation("admin.us587", a, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> consulter.consulter(administration, FiltreDeLaVueDEnsemble.aucun()))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("sous la portée d'un autre établissement, les ports de lecture ne rendent rien de A : la base le refuse")
    void etancheSousLaPorteeDUnAutre() throws Exception {
        IdentifiantEtablissement a = etablissementSuivi();
        IdentifiantEtablissement b = nouvelEtablissement();

        assertThat(cloisonnement.restreindreA(a, () -> administrateurs.actifsDe(a))).isOne();
        assertThat(cloisonnement.restreindreA(b, () -> administrateurs.actifsDe(a)))
                .as("la restriction ne fait jamais changer d'établissement").isZero();
        assertThat(cloisonnement.restreindreA(b, () -> licences.de(a).utilisees())).isZero();
        assertThat(cloisonnement.restreindreA(b, () -> licences.de(a).aUnPlafond())).isFalse();
        assertThat(cloisonnement.restreindreA(b, () -> incidents.dernierDe(a))).isEmpty();
    }

    private long consultations() {
        return base.queryForObject("select count(*) from journal_utilisation where auteur = ? and acte = "
                + "'CONSULTER_LA_VUE_D_ENSEMBLE_DES_ETABLISSEMENTS' and reussi", Long.class, EXPLOITANT);
    }
}
