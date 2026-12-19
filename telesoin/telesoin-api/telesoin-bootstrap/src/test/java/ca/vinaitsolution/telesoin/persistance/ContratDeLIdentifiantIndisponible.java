package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-648 (E10, ADR-0244) — contrat joué sur chaque SGBD, par la voie HTTP : l'identifiant de connexion est unique sur
 * toute la plateforme, et l'administration qui en demande un déjà pris reçoit <strong>le même refus</strong>, octet
 * pour octet, que le doublon soit dans son établissement ou dans un autre. Le refus ne cite pas la valeur saisie.
 */
public interface ContratDeLIdentifiantIndisponible {

    ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    String MOT_DE_PASSE = "MotDePasseAssezLong648!";

    MockMvc mvc();

    /** L'établissement où l'identifiant est déjà pris. */
    String etablissement();

    /** Un autre établissement de la base essayée, qui ne voit pas les comptes du premier. */
    String autreEtablissement();

    private MockHttpServletResponse ouvrir(String etablissement, String identifiant, String langue) throws Exception {
        return mvc().perform(post("/api/administration/comptes")
                        .header("X-Telesoin-Utilisateur", "admin.essai.648")
                        .header("X-Telesoin-Etablissement", etablissement)
                        .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                        .header("Accept-Language", langue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("identifiant", identifiant,
                                "nomAffichage", "Essai US-648", "roles", List.of("ROLE_TS_INSCRIPTION"),
                                "motDePasseInitial", MOT_DE_PASSE))))
                .andReturn().getResponse();
    }

    private static String corps(MockHttpServletResponse reponse) throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }

    private String pris() throws Exception {
        String identifiant = "pris.648." + UUID.randomUUID().toString().substring(0, 8);
        MockHttpServletResponse ouvert = ouvrir(etablissement(), identifiant, "fr-CA");
        assertThat(ouvert.getStatus()).as(corps(ouvert)).isEqualTo(201);
        return identifiant;
    }

    @Test
    @DisplayName("pris ici ou dans un autre établissement : 422, même corps octet pour octet, sans la valeur saisie")
    default void memeRefusIciEtAilleurs() throws Exception {
        String identifiant = pris();

        MockHttpServletResponse ici = ouvrir(etablissement(), identifiant, "fr-CA");
        MockHttpServletResponse ailleurs = ouvrir(autreEtablissement(), identifiant.toUpperCase(), "fr-CA");

        assertThat(ici.getStatus()).isEqualTo(422);
        assertThat(ailleurs.getStatus()).isEqualTo(422);
        assertThat(corps(ailleurs)).isEqualTo(corps(ici));
        assertThat(JSON.readTree(corps(ici)).get("detail").asString())
                .isEqualTo("Identifiant indisponible : choisissez-en un autre.");
        assertThat(corps(ici).toLowerCase()).doesNotContain(identifiant);
    }

    @Test
    @DisplayName("en anglais aussi, le refus est neutre et identique d'un établissement à l'autre")
    default void memeRefusEnAnglais() throws Exception {
        String identifiant = pris();

        MockHttpServletResponse ici = ouvrir(etablissement(), identifiant, "en-CA");
        MockHttpServletResponse ailleurs = ouvrir(autreEtablissement(), identifiant, "en-CA");

        assertThat(corps(ailleurs)).isEqualTo(corps(ici));
        JsonNode refus = JSON.readTree(corps(ailleurs));
        assertThat(refus.get("detail").asString()).isEqualTo("Identifier unavailable: choose another one.");
        assertThat(refus.get("langue").asString()).isEqualTo("en");
        assertThat(corps(ailleurs).toLowerCase()).doesNotContain(identifiant);
    }

    private MockHttpServletResponse desactiver(String etablissement, String identifiant) throws Exception {
        return mvc().perform(post("/api/administration/comptes/" + identifiant + "/desactivation")
                        .header("X-Telesoin-Utilisateur", "admin.essai.648")
                        .header("X-Telesoin-Etablissement", etablissement)
                        .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                        .header("Accept-Language", "fr-CA"))
                .andReturn().getResponse();
    }

    @Test
    @DisplayName("désactiver un compte d'un autre établissement répond comme pour un compte inexistant : 404, même corps")
    default void gesteSurUnCompteDAilleurs() throws Exception {
        String identifiant = pris();

        MockHttpServletResponse ailleurs = desactiver(autreEtablissement(), identifiant);
        MockHttpServletResponse inexistant = desactiver(autreEtablissement(), "inexistant.648." + UUID.randomUUID());

        assertThat(ailleurs.getStatus()).isEqualTo(404).isEqualTo(inexistant.getStatus());
        assertThat(JSON.readTree(corps(ailleurs)).get("detail")).isEqualTo(JSON.readTree(corps(inexistant)).get("detail"));
        // « instance » reprend le chemin demandé par l'appelant lui-même; le refus, lui, ne cite rien.
        assertThat(JSON.readTree(corps(ailleurs)).get("detail").asString().toLowerCase()).doesNotContain(identifiant);
    }

    private MockHttpServletResponse seConnecter(String identifiant, String motDePasse) throws Exception {
        return mvc().perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                        .header("Accept-Language", "fr-CA")
                        .content(JSON.writeValueAsString(Map.of("identifiant", identifiant, "motDePasse", motDePasse)))
                        .with(demande -> {
                            demande.setRemoteAddr("10.64.8." + (1 + Math.floorMod(UUID.randomUUID().hashCode(), 250)));
                            return demande;
                        }))
                .andReturn().getResponse();
    }

    @Test
    @DisplayName("à la connexion, un identifiant inconnu et un mot de passe faux reçoivent le même refus")
    default void connexionSansOracle() throws Exception {
        String identifiant = pris();

        MockHttpServletResponse inconnu = seConnecter("inconnu.648." + UUID.randomUUID(), "MauvaisMotDePasse648!");
        MockHttpServletResponse faux = seConnecter(identifiant, "MauvaisMotDePasse648!");

        assertThat(inconnu.getStatus()).isEqualTo(faux.getStatus()).isBetween(400, 499);
        assertThat(corps(inconnu)).isEqualTo(corps(faux));
    }
}
