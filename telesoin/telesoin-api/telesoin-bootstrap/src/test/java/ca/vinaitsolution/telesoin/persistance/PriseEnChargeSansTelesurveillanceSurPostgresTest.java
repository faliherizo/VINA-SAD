package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Un établissement sans télésurveillance ni objets connectés, hors du périmètre de l'appel d'offres (addenda no 1,
 * réponse 14; ADR-0166) : la prise en charge s'ouvre sans protocole, le dossier de santé et sa chronologie se lisent,
 * et ce qui relève des modules désactivés est introuvable. La migration 204 a laissé aucune clé déplacée derrière elle.
 */
@AutoConfigureMockMvc
@DisplayName("Prise en charge sans télésurveillance, sur PostgreSQL (ADR-0166)")
class PriseEnChargeSansTelesurveillanceSurPostgresTest extends SurPostgresReel {

    private static final Set<String> HORS_PERIMETRE =
            Set.of("telesurveillance", "objets-connectes", "espace-usager", "ia-assistance");

    @Autowired private MockMvc mvc;
    @Autowired private DepotModulesDuTenant modules;
    @Autowired private DepotOrganisation organisation;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ou) {
        return en(requete, ou, "ROLE_TS_INTERVENANT");
    }

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ou,
                                                    String role) {
        return requete.header("X-Telesoin-Utilisateur", "inf.tremblay")
                .header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /** L'établissement d'essai, privé des modules hors du périmètre. */
    private IdentifiantEtablissement sansTelesurveillance() {
        IdentifiantEtablissement ou = nouvelEtablissement();
        ModulesDuTenant tous = modules.de(ou);
        Map<CleDeModule, ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule> retenus = new TreeMap<>();
        tous.activations().forEach((cle, activation) -> {
            if (!HORS_PERIMETRE.contains(cle.valeur())) {
                retenus.put(cle, activation);
            }
        });
        modules.enregistrer(new ModulesDuTenant(ou, retenus));
        return ou;
    }

    @Test
    @DisplayName("la prise en charge s'ouvre et se lit; le dossier de santé aussi; la télésurveillance est introuvable")
    void soutienADomicileSeul() throws Exception {
        IdentifiantEtablissement ou = sansTelesurveillance();
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(equipe, ou, "PS-NORD", "Soutien à domicile Nord",
                Set.of("inf.tremblay")));
        IdentifiantUsager usager = inscritAuRegistre(ou);
        String adresse = "/api/suivis/" + usager.valeur() + "/prise-en-charge";

        mvc.perform(en(get(adresse), ou)).andExpect(status().isNoContent());
        mvc.perform(en(post(adresse), ou).content("{\"equipe\":\"" + equipe.valeur() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.episode").isNotEmpty());
        mvc.perform(en(get(adresse), ou))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipe").value(equipe.valeur().toString()))
                .andExpect(jsonPath("$.libelleEquipe").value("Soutien à domicile Nord"));
        mvc.perform(en(post(adresse), ou).content("{\"equipe\":\"" + equipe.valeur() + "\"}"))
                .andExpect(status().isUnprocessableEntity());

        assertThat(jdbc.queryForObject("select count(*) from episode_suivi where usager_id = ? "
                + "and code_protocole is null and version_protocole is null", Integer.class, usager.valeur()))
                .isEqualTo(1);

        mvc.perform(en(get("/api/usagers/" + usager.valeur() + "/sante/chronologie"), ou))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/usagers/" + usager.valeur() + "/interpretations"), ou))
                .andExpect(status().isNotFound());
        mvc.perform(en(get("/api/rapports/parc"), ou, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("migration 204 : aucune permission déplacée ne reste sous son ancienne clé")
    void migration() {
        assertThat(jdbc.queryForObject("""
                select count(*) from role_permission
                where permission in ('telesurveillance.taches.gerer', 'telesurveillance.taches.consulter',
                                     'telesurveillance.suivis.gerer', 'telesurveillance.demarrage.importer',
                                     'dossier-sante.interpretations.consulter', 'communication.rappels.consulter')
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from cycle_de_vie_transition "
                + "where permission like 'telesurveillance.taches.%'", Integer.class)).isZero();
    }
}
