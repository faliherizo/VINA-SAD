package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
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
 * US-102 — de l'inscription d'un établissement à son premier compte soignant, sans intervention
 * de l'exploitant dans l'établissement lui-même.
 *
 * <p>Le parcours complet sur PostgreSQL réel : l'exploitant inscrit, ouvre l'administration;
 * l'administration se connecte (mot de passe à changer) et ouvre à son tour les comptes de son
 * personnel. C'est la seule façon de prouver que la porte ouverte en US-102 mène quelque part.
 */
@AutoConfigureMockMvc
@DisplayName("Administrateurs des établissements sur PostgreSQL (US-102)")
class AdministrateursDesEtablissementsSurPostgresTest extends SurPostgresReel {

    private static final String MOT_DE_PASSE = "ProvisoireAssezLong1";

    @Autowired private MockMvc mvc;
    @Autowired private GererLesEtablissements registre;
    @Autowired private OuvrirUneSession ouvrirUneSession;
    @Autowired private GererLesComptes comptes;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   String roles) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation")
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String inscrit() {
        String code = "SQ-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        registre.inscrire(new ContexteAutorisation("exploitation",
                        IdentifiantEtablissement.capitaleNationale(), Set.of(),
                        EnumSet.of(Role.ROLE_TS_SUPER_ADMIN)),
                new GererLesEtablissements.Inscription(code, "Santé Québec " + code));
        return code;
    }

    private static String ouverture(String identifiant) {
        return """
                {"identifiant":"%s","nomAffichage":"Administration","motDePasseProvisoire":"%s"}
                """.formatted(identifiant, MOT_DE_PASSE);
    }

    @Test
    @DisplayName("l'administration ouverte par l'exploitant se connecte et ouvre les comptes de son personnel")
    void parcoursComplet() throws Exception {
        String code = inscrit();
        String admin = "admin." + code.toLowerCase();

        mvc.perform(en(post("/api/exploitation/etablissements/" + code + "/administrateurs"),
                        "ROLE_TS_SUPER_ADMIN").content(ouverture(admin)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.identifiant").value(admin))
                .andExpect(jsonPath("$.motDePasseAChanger").value(true));

        var session = ouvrirUneSession.executer(new OuvrirUneSession.Identifiants(admin, MOT_DE_PASSE));
        assertThat(session.session().etablissement()).isEqualTo(code);
        assertThat(session.session().motDePasseAChanger()).isTrue();

        ContexteAutorisation administration = new ContexteAutorisation(admin,
                new IdentifiantEtablissement(code), Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        comptes.creer(administration, new GererLesComptes.Creation("inf." + code.toLowerCase(),
                "Infirmière", Set.of(Role.ROLE_TS_INTERVENANT.name()), MOT_DE_PASSE));

        mvc.perform(en(get("/api/exploitation/etablissements/" + code + "/administrateurs"),
                        "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].identifiant").value(admin));
    }

    @Test
    @DisplayName("refuse l'administration d'un établissement, un établissement suspendu ou inconnu, un champ vide")
    void refus() throws Exception {
        String code = inscrit();
        String chemin = "/api/exploitation/etablissements/" + code + "/administrateurs";

        mvc.perform(en(post(chemin), "ROLE_TS_ADMINISTRATION").content(ouverture("admin.refus")))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(chemin), "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
        mvc.perform(en(post(chemin), "ROLE_TS_SUPER_ADMIN").content("""
                        {"identifiant":" ","nomAffichage":"X","motDePasseProvisoire":"%s"}
                        """.formatted(MOT_DE_PASSE)))
                .andExpect(status().isBadRequest());
        mvc.perform(en(get("/api/exploitation/etablissements/SQ-INCONNU/administrateurs"),
                        "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isNotFound());

        mvc.perform(en(post("/api/exploitation/etablissements/" + code + "/suspension"),
                        "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isNoContent());
        mvc.perform(en(post(chemin), "ROLE_TS_SUPER_ADMIN").content(ouverture("admin.suspendu")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get(chemin), "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
