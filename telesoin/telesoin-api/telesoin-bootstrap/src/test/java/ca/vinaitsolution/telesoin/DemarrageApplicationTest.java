package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Démarrage complet de l'application sur le profil {@code dev} : migrations Flyway appliquées,
 * schéma validé par Hibernate, jeu de démonstration chargé, API interrogeable.
 *
 * <p>Ce test vaut vérification de bout en bout du câblage : si une entité diverge du schéma ou si un
 * cas d'utilisation n'est pas câblé, il échoue.
 */
@EssaiDIntegration
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("Démarrage de l'application")
class DemarrageApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConsulterFileAlertes consulterFileAlertes;

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("test.integration", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @Test
    @DisplayName("le jeu de démonstration produit des alertes cloisonnées par établissement")
    void produitDesAlertesCloisonnees() {
        List<ConsulterFileAlertes.LigneFile> capitale = consulterFileAlertes
                .executer(contexte(IdentifiantEtablissement.capitaleNationale()), java.util.Set.of(), Pagination.premiere())
                .page().elements();
        List<ConsulterFileAlertes.LigneFile> abitibi = consulterFileAlertes
                .executer(contexte(IdentifiantEtablissement.abitibiTemiscamingue()), java.util.Set.of(), Pagination.premiere())
                .page().elements();

        assertThat(capitale).isNotEmpty();
        assertThat(abitibi).isNotEmpty();

        // Aucune alerte n'apparaît dans les deux files : le cloisonnement tient jusqu'en base.
        assertThat(capitale).extracting(ConsulterFileAlertes.LigneFile::identifiant)
                .doesNotContainAnyElementsOf(
                        abitibi.stream().map(ConsulterFileAlertes.LigneFile::identifiant).toList());
    }

    @Test
    @DisplayName("l'API expose la file d'alertes de l'établissement du contexte")
    void exposeLaFile() throws Exception {
        mockMvc.perform(get("/api/tableau-bord/alertes")
                        .header("X-Telesoin-Utilisateur", "inf.tremblay")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.elements[0].niveau").exists())
                .andExpect(jsonPath("$.page.elements[0].motif").exists());
    }

    @Test
    @DisplayName("répond 401 sans identité : la requête n'est pas authentifiée, pas seulement interdite")
    void refuseSansIdentite() throws Exception {
        mockMvc.perform(get("/api/tableau-bord/alertes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("répond 403 à un utilisateur authentifié mais dépourvu du rôle requis")
    void refuseSansRole() throws Exception {
        mockMvc.perform(get("/api/tableau-bord/alertes")
                        .header("X-Telesoin-Utilisateur", "magasin.parc")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_PARC"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("refuse un établissement mal formé plutôt que de l'accepter par défaut")
    void refuseUnEtablissementMalForme() throws Exception {
        mockMvc.perform(get("/api/tableau-bord/alertes")
                        .header("X-Telesoin-Utilisateur", "inf.tremblay")
                        .header("X-Telesoin-Etablissement", "  ")
                        .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("la sonde de disponibilité reste ouverte : l'orchestrateur ne s'authentifie pas")
    void laSondeResteOuverte() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("refuse une mesure ingérée dont la valeur est négative, avec un message par champ")
    void refuseUneMesureInvalide() throws Exception {
        mockMvc.perform(post("/api/ingestion/mesures")
                        .header("X-Telesoin-Utilisateur", "passerelle.demo")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{
                                  "usager": "11111111-1111-4111-8111-111111111111",
                                  "parametre": "SATURATION_OXYGENE",
                                  "valeur": -5,
                                  "priseA": "2027-01-01T08:00:00Z",
                                  "modeCollecte": "AUTOMATIQUE"
                                }]
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Paramètre invalide"));
    }

    @Test
    @DisplayName("l'espace usager est fermé à un intervenant d'un autre établissement")
    void espaceUsagerCloisonne() throws Exception {
        mockMvc.perform(get("/api/espace-usager/11111111-1111-4111-8111-111111111111")
                        .header("X-Telesoin-Utilisateur", "inf.abitibi")
                        .header("X-Telesoin-Etablissement", "SQ-AT")
                        .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("l'usager accède à son propre espace, chargé depuis la base")
    void lUsagerAccedeASonEspace() throws Exception {
        mockMvc.perform(get("/api/espace-usager/11111111-1111-4111-8111-111111111111")
                        .header("X-Telesoin-Utilisateur", "11111111-1111-4111-8111-111111111111")
                        .header("X-Telesoin-Etablissement", "SQ-CN")
                        .header("X-Telesoin-Roles", "ROLE_TS_USAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codeProtocole").value("MPOC"))
                .andExpect(jsonPath("$.questionnaires[0].code").value("MPOC-SYMPTOMES"));
    }
}
