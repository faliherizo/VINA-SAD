package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S13 (Contrat 10.26, ADR-0016) — sur la vraie base, à travers HTTP : le registre s'inscrit en
 * ajout seul, l'activation de l'IA l'exige, son retrait fait cesser l'usage, et l'établissement le
 * consulte sans pouvoir l'écrire.
 */
@AutoConfigureMockMvc
@DisplayName("Gouvernance de l'IA sur PostgreSQL (FONC-S13)")
class GouvernanceIaSurPostgresTest extends SurPostgresReel {

    private static final String SUPER_ADMIN = "ROLE_TS_SUPER_ADMIN";
    private static final IdentifiantEtablissement EXPLOITATION = IdentifiantEtablissement.capitaleNationale();

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String registre(IdentifiantEtablissement etablissement) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/autorisations-ia";
    }

    private static String module(IdentifiantEtablissement etablissement, String suite) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/modules/ia-assistance/" + suite;
    }

    private static String aujourdHui() {
        return LocalDate.now(ZoneId.of("America/Toronto")).toString();
    }

    private static String autorisation(String valideDu) {
        return """
                {"reference":"CISSS-ESSAI/2027-014","dateDeLEcrit":"%s","valideDu":"%s","valideAu":null,
                 "natureEtFinalites":"Assistant du domicile et guide d'usage",
                 "typesDeDonnees":"Questions de l'usager, prochaines mesures",
                 "categories":["RENSEIGNEMENTS_PERSONNELS","RENSEIGNEMENTS_DE_SANTE"],
                 "mesures":"Moteur local; revue humaine","tiers":"Aucun",
                 "lieuDeTraitement":"Québec, parc de l'établissement","conditions":"Moteur local seulement"}
                """.formatted(valideDu, valideDu);
    }

    /** Inscrit une autorisation en vigueur dès aujourd'hui; rend son identifiant. */
    private String inscrire(IdentifiantEtablissement etablissement) throws Exception {
        String reponse = mvc.perform(en(post(registre(etablissement)), EXPLOITATION, SUPER_ADMIN)
                        .content(autorisation(aujourdHui())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.etat").value("EN_VIGUEUR"))
                .andExpect(jsonPath("$.inscritePar").value("exploitation.essai"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("identifiant").asText();
    }

    private void guide(IdentifiantEtablissement etablissement, ResultMatcher attendu)
            throws Exception {
        mvc.perform(en(post("/api/aide/questions"), etablissement, "ROLE_TS_INTERVENANT")
                        .content("{\"question\":\"Comment changer mon mot de passe ?\"}"))
                .andExpect(attendu);
    }

    @Test
    @DisplayName("continuité signalée, inscription, retrait : l'usage cesse et l'historique demeure")
    void registreEtRetrait() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();

        mvc.perform(en(get(registre(concerne)), EXPLOITATION, SUPER_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situation").value("ACTIVE_SANS_AUTORISATION_ENREGISTREE"))
                .andExpect(jsonPath("$.autorisations").isEmpty())
                .andExpect(jsonPath("$.usages[?(@.cle == 'assistant')].soumisALAutorisation").value(true))
                .andExpect(jsonPath("$.usages[?(@.cle == 'interpretation')].module").value("telesurveillance"));
        guide(concerne, status().isOk());

        String identifiant = inscrire(concerne);
        mvc.perform(en(get(registre(concerne)), EXPLOITATION, SUPER_ADMIN))
                .andExpect(jsonPath("$.situation").value("AUTORISEE"))
                .andExpect(jsonPath("$.autorisations[0].categories[1]").value("RENSEIGNEMENTS_DE_SANTE"))
                .andExpect(jsonPath("$.autorisations[0].conditionsEnVigueur[0]").value("Moteur local seulement"));

        mvc.perform(en(post(registre(concerne) + "/" + identifiant + "/decisions"), EXPLOITATION, SUPER_ADMIN)
                        .content("""
                                {"nature":"RETRAIT","reference":"CISSS-ESSAI/2027-031","dateDeLEcrit":"%s",
                                 "texte":"Risque pour la confidentialité (10.26.03 a)"}
                                """.formatted(aujourdHui())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("RETIREE"))
                .andExpect(jsonPath("$.decisions[0].effectifDu").value(aujourdHui()));

        guide(concerne, status().isNotFound());
        guide(concerne, jsonPath("$.code").value("erreur.module-indisponible"));
        mvc.perform(en(get(registre(concerne)), EXPLOITATION, SUPER_ADMIN))
                .andExpect(jsonPath("$.situation").value("SUSPENDUE"))
                .andExpect(jsonPath("$.autorisations[0].natureEtFinalites")
                        .value("Assistant du domicile et guide d'usage"));
        mvc.perform(en(get("/api/exploitation/etablissements/" + concerne.code() + "/modules"), EXPLOITATION,
                        SUPER_ADMIN))
                .andExpect(jsonPath("$[?(@.cle == 'ia-assistance')].actif").value(false));
    }

    @Test
    @DisplayName("activer l'IA est refusé sans autorisation en vigueur, accepté une fois inscrite")
    void activationGardee() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        mvc.perform(en(post(module(concerne, "desactivation")), EXPLOITATION, SUPER_ADMIN))
                .andExpect(status().isNoContent());

        mvc.perform(en(post(module(concerne, "activation")), EXPLOITATION, SUPER_ADMIN))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("10.26")));
        mvc.perform(en(get(registre(concerne)), EXPLOITATION, SUPER_ADMIN))
                .andExpect(jsonPath("$.situation").value("NON_AUTORISEE"));

        inscrire(concerne);
        mvc.perform(en(post(module(concerne, "activation")), EXPLOITATION, SUPER_ADMIN))
                .andExpect(status().isNoContent());
        guide(concerne, status().isOk());
    }

    @Test
    @DisplayName("l'établissement consulte sans écrire; refus de l'incomplet, du rétroactif et de l'inconnu")
    void consultationEtRefus() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        String identifiant = inscrire(concerne);

        mvc.perform(en(get("/api/gouvernance-ia"), concerne, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etablissement").value(concerne.code()))
                .andExpect(jsonPath("$.autorisations[0].reference").value("CISSS-ESSAI/2027-014"));
        mvc.perform(en(get("/api/gouvernance-ia"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(en(post(registre(concerne)), concerne, "ROLE_TS_ADMINISTRATION")
                        .content(autorisation(aujourdHui())))
                .andExpect(status().isForbidden());

        mvc.perform(en(post(registre(concerne)), EXPLOITATION, SUPER_ADMIN)
                        .content(autorisation(aujourdHui()).replace("\"tiers\":\"Aucun\"", "\"tiers\":\" \"")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("d) les tiers")));
        mvc.perform(en(post(registre(concerne) + "/" + identifiant + "/decisions"), EXPLOITATION, SUPER_ADMIN)
                        .content("""
                                {"nature":"RESTRICTION","reference":"R-1","dateDeLEcrit":"2001-01-01",
                                 "effectifDu":"2001-01-01","texte":"Usagers majeurs seulement"}
                                """))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(registre(concerne) + "/00000000-0000-0000-0000-000000000000/decisions"), EXPLOITATION,
                        SUPER_ADMIN)
                        .content("""
                                {"nature":"RETRAIT","reference":"R-1","dateDeLEcrit":"2027-01-01","texte":"m"}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(en(get("/api/exploitation/etablissements/T-INCONNU/autorisations-ia"), EXPLOITATION, SUPER_ADMIN))
                .andExpect(status().isNotFound());
        mvc.perform(en(get(registre(concerne)), EXPLOITATION, SUPER_ADMIN))
                .andExpect(jsonPath("$.autorisations[0].decisions").isEmpty())
                .andExpect(jsonPath("$.autorisations[*].reference", not(hasItem("R-1"))));

        // Une IA qui ne lit que le mode d'emploi ne touche aucune catégorie de renseignements.
        mvc.perform(en(post(registre(concerne)), EXPLOITATION, SUPER_ADMIN).content(autorisation(aujourdHui())
                        .replace("[\"RENSEIGNEMENTS_PERSONNELS\",\"RENSEIGNEMENTS_DE_SANTE\"]", "[]")))
                .andExpect(status().isCreated());
        mvc.perform(en(get("/api/gouvernance-ia"), concerne, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.autorisations.length()").value(2))
                .andExpect(jsonPath("$.autorisations[0].categories").isEmpty());
    }
}
