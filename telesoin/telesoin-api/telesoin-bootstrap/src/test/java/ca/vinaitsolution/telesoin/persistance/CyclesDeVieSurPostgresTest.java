package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-08 sur la vraie base : versions publiées en ajout seul, cloisonnées, relues à l'identique; une
 * publication invalide est refusée avec sa raison.
 */
@AutoConfigureMockMvc
@DisplayName("Cycles de vie sur PostgreSQL (DYN-08)")
class CyclesDeVieSurPostgresTest extends SurPostgresReel {

    private static final String ADRESSE = "/api/administration/cycles-de-vie";

    @Autowired private MockMvc mvc;
    @Autowired private DepotCyclesDeVie depot;
    @Autowired private JdbcClient jdbc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static final String AVEC_VALIDATION = """
            {"etatInitial":"A_FAIRE",
             "etats":[{"code":"A_FAIRE","libelle":"À faire","nature":"A_FAIRE"},
                      {"code":"A_VALIDER","libelle":"À valider par le médecin","nature":"EN_COURS"},
                      {"code":"FAITE","libelle":"Faite","nature":"FAITE"}],
             "transitions":[{"code":"SOUMETTRE","libelle":"Soumettre","de":"A_FAIRE","vers":"A_VALIDER",
                             "permission":"telesurveillance.taches.gerer","motifExige":false},
                            {"code":"VALIDER","libelle":"Valider","de":"A_VALIDER","vers":"FAITE",
                             "permission":"dossier-sante.dossier.consigner","motifExige":false}]}""";

    @Test
    @DisplayName("consulter sème la version 1; publier ajoute la 2, relue à l'identique; jamais chez le voisin")
    void publication() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String administration = "ROLE_TS_ADMINISTRATION";
        mvc.perform(en(get(ADRESSE), etablissement, administration))
                // Les objets, par ordre alphabétique : les demandes de services (ADR-0029), puis les tâches.
                .andExpect(jsonPath("$", org.hamcrest.Matchers.contains("demande", CycleDeVieDesTaches.OBJET)));
        mvc.perform(en(get(ADRESSE + "/tache"), etablissement, administration))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versions.length()").value(1))
                .andExpect(jsonPath("$.versions[0].publiePar").value("plateforme"));

        mvc.perform(en(post(ADRESSE + "/tache/versions"), etablissement, administration).content(AVEC_VALIDATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2));

        DefinitionDeCycleDeVie relue = depot.version(etablissement, "tache", 2).orElseThrow();
        assertThat(relue.publiePar()).isEqualTo("admin.essai");
        assertThat(relue.contenu().etats()).extracting(etat -> etat.libelle())
                .containsExactly("À faire", "À valider par le médecin", "Faite");
        assertThat(relue.contenu().transitions().get(1).permission()).isEqualTo("dossier-sante.dossier.consigner");
        assertThat(depot.versions(nouvelEtablissement(), "tache")).isEmpty();
        assertThat(depot.publier(etablissement, relue)).as("un numéro déjà publié n'est pas réécrit").isFalse();
    }

    @Test
    @DisplayName("une publication invalide est refusée avec sa raison; sans la permission, refusée")
    void refus() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        mvc.perform(en(post(ADRESSE + "/tache/versions"), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content(AVEC_VALIDATION.replace("\"nature\":\"FAITE\"", "\"nature\":\"EN_COURS\"")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("Au moins un état doit clore")));
        mvc.perform(en(get(ADRESSE + "/tache"), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("l'écran lit lui-même les permissions qu'une transition peut exiger; refusées sans la permission")
    void permissionsExigibles() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        mvc.perform(en(get(ADRESSE + "/permissions-exigibles"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasItems(
                        "telesurveillance.taches.gerer", "dossier-sante.dossier.consigner")));
        mvc.perform(en(get(ADRESSE + "/permissions-exigibles"), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("la base refuse toute modification ou suppression d'une version publiée")
    void ajoutSeul() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        mvc.perform(en(get(ADRESSE + "/tache"), etablissement, "ROLE_TS_ADMINISTRATION")).andExpect(status().isOk());

        assertThatThrownBy(() -> jdbc.sql("update cycle_de_vie_version set publie_par = 'x' where etablissement = ?")
                .param(etablissement.code()).update()).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.sql("delete from cycle_de_vie_etat where version_id in "
                        + "(select id from cycle_de_vie_version where etablissement = ?)")
                .param(etablissement.code()).update()).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.sql("update cycle_de_vie_transition set libelle = 'x' where version_id in "
                        + "(select id from cycle_de_vie_version where etablissement = ?)")
                .param(etablissement.code()).update()).hasMessageContaining("immuable");
    }
}
