package ca.vinaitsolution.telesoin.persistance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-05 — un paramètre fixé par l'établissement change réellement la règle appliquée, pour cet
 * établissement seul, sur la vraie base.
 */
@AutoConfigureMockMvc
@DisplayName("Paramètres d'établissement sur PostgreSQL (DYN-05)")
class ParametresSurPostgresTest extends SurPostgresReel {

    private static final String PARAMETRE = "/api/administration/parametres/identite/motDePasseLongueurMinimale";

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String compte(String identifiant, String motDePasse) {
        return """
                {"identifiant":"%s","nomAffichage":"Essai","roles":["ROLE_TS_INTERVENANT"],"motDePasseInitial":"%s"}
                """.formatted(identifiant, motDePasse);
    }

    @Test
    @DisplayName("exiger 16 caractères refuse un mot de passe de 13 ici, et seulement ici")
    void politiqueParEtablissement() throws Exception {
        IdentifiantEtablissement exigeant = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String suffixe = exigeant.code().toLowerCase();

        mvc.perform(en(get("/api/administration/parametres"), exigeant, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.module == 'identite')].enVigueur.motDePasseLongueurMinimale").value("12"));

        mvc.perform(en(put(PARAMETRE), exigeant, "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"16\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auteur").value("admin"));

        mvc.perform(en(post("/api/administration/comptes"), exigeant, "ROLE_TS_ADMINISTRATION")
                        .content(compte("inf.a." + suffixe, "treize-signes")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("16 caractères")));
        mvc.perform(en(post("/api/administration/comptes"), voisin, "ROLE_TS_ADMINISTRATION")
                        .content(compte("inf.b." + suffixe, "treize-signes")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("une valeur future est « à venir »; le passé, le hors-bornes et un autre rôle sont refusés")
    void datesEtRefus() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String demain = LocalDate.now().plusDays(2).toString();

        mvc.perform(en(put(PARAMETRE), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"valeur\":\"20\",\"effectifDu\":\"" + demain + "\"}"))
                .andExpect(jsonPath("$.effectifDu").value(demain));
        mvc.perform(en(get("/api/administration/parametres"), etablissement, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$[?(@.module == 'identite')].enVigueur.motDePasseLongueurMinimale").value("12"))
                .andExpect(jsonPath("$[?(@.module == 'identite')].aVenir[0].valeur").value("20"));

        mvc.perform(en(put(PARAMETRE), etablissement, "ROLE_TS_ADMINISTRATION")
                        .content("{\"valeur\":\"20\",\"effectifDu\":\"2001-01-01\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(put(PARAMETRE), etablissement, "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"8\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get("/api/administration/parametres"), etablissement, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
    }
}
