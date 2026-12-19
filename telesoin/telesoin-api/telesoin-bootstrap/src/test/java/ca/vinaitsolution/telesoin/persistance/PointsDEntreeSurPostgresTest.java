package ca.vinaitsolution.telesoin.persistance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/**
 * Points d'entrée HTTP qu'aucun essai n'appelait, sur PostgreSQL réel.
 *
 * <p>Chaque essai passe par la chaîne complète : contrôleur, garde de rôle, cas d'utilisation,
 * adaptateur, base. L'identité vient des en-têtes de développement, actifs sous le profil d'essai
 * seulement (un essai d'architecture vérifie qu'ils n'authentifient rien ailleurs).
 */
@AutoConfigureMockMvc
@DisplayName("Points d'entrée HTTP sur PostgreSQL")
class PointsDEntreeSurPostgresTest extends SurPostgresReel {

    /** Louise Tremblay, usagère de démonstration de la Capitale-Nationale. */
    private static final String LOUISE = "11111111-1111-4111-8111-111111111111";

    @Autowired
    private MockMvc mvc;

    private static AbstractMockHttpServletRequestBuilder<?> en(AbstractMockHttpServletRequestBuilder<?> requete,
                                                   String utilisateur, String roles) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    @Nested
    @DisplayName("Espace de l'usager")
    class EspaceUsager {

        @Test
        @DisplayName("l'usager répond à son questionnaire et reçoit un accusé")
        void repondreAuQuestionnaire() throws Exception {
            mvc.perform(en(post("/api/espace-usager/" + LOUISE + "/questionnaires/MPOC-SYMPTOMES"),
                            LOUISE, "ROLE_TS_USAGER")
                            .content("""
                                    {"reponses":{"essoufflement":"COMME_DHABITUDE",
                                                 "expectorations":"NON"}}
                                    """))
                    .andExpect(status().is2xxSuccessful())
                    .andExpect(jsonPath("$.identifiant").isNotEmpty());
        }

        @Test
        @DisplayName("une réponse vide est refusée à la frontière")
        void reponsesVides() throws Exception {
            mvc.perform(en(post("/api/espace-usager/" + LOUISE + "/questionnaires/MPOC-SYMPTOMES"),
                            LOUISE, "ROLE_TS_USAGER").content("{\"reponses\":{}}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("l'assistant répond à une question de l'usager, moteur local")
        void questionALAssistant() throws Exception {
            mvc.perform(en(post("/api/assistant/usagers/" + LOUISE + "/questions"),
                            LOUISE, "ROLE_TS_USAGER")
                            .content("{\"question\":\"Quand est ma prochaine mesure ?\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.texte").isNotEmpty());
        }
    }

    @Nested
    @DisplayName("Communication")
    class Communication {

        private static final String PILOTE = "ROLE_TS_PILOTAGE";

        @Test
        @DisplayName("le pilotage consulte puis règle les rappels de son établissement")
        void reglageDesRappels() throws Exception {
            mvc.perform(en(get("/api/communication/reglage-des-rappels"), "dr.gagnon", PILOTE))
                    .andExpect(status().isOk());
            mvc.perform(en(put("/api/communication/reglage-des-rappels"), "dr.gagnon", PILOTE)
                            .content("""
                                    {"debutDeLaJournee":"08:00","finDeLaJournee":"20:00",
                                     "avanceEnMinutes":30,"graceEnMinutes":120,
                                     "fuseau":"America/Toronto"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("120")));
        }

        @Test
        @DisplayName("sans fuseau saisi, l'horaire suit celui de l'établissement (colonne NULL, 064)")
        void reglageAuFuseauDeLEtablissement() throws Exception {
            mvc.perform(en(put("/api/communication/reglage-des-rappels"), "dr.gagnon", PILOTE)
                            .content("""
                                    {"debutDeLaJournee":"07:00","finDeLaJournee":"19:00",
                                     "avanceEnMinutes":30,"graceEnMinutes":120}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.fuseauImpose").value(false));
            mvc.perform(en(get("/api/communication/reglage-des-rappels"), "dr.gagnon", PILOTE))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.debutDeLaJournee").value("07:00"))
                    .andExpect(jsonPath("$.fuseau").value("America/Toronto"))
                    .andExpect(jsonPath("$.fuseauImpose").value(false))
                    .andExpect(jsonPath("$.parDefaut").value(false));
        }

        @Test
        @DisplayName("une avance hors bornes est refusée à la frontière")
        void reglageHorsBornes() throws Exception {
            mvc.perform(en(put("/api/communication/reglage-des-rappels"), "dr.gagnon", PILOTE)
                            .content("""
                                    {"debutDeLaJournee":"08:00","finDeLaJournee":"20:00",
                                     "avanceEnMinutes":0,"graceEnMinutes":120,
                                     "fuseau":"America/Toronto"}
                                    """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("un intervenant consulte ses conversations")
        void mesConversations() throws Exception {
            mvc.perform(en(get("/api/communication/mes-conversations"), "inf.tremblay",
                            "ROLE_TS_INTERVENANT"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Provenance des questionnaires")
    class Provenance {

        private static final String PILOTE = "ROLE_TS_PILOTAGE";

        @Test
        @DisplayName("le pilotage déclare, confirme puis retire un droit d'usage")
        void cycleDuDroitDUsage() throws Exception {
            // La provenance se rattache à un questionnaire rédigé dans l'établissement.
            mvc.perform(en(post("/api/questionnaires"), "dr.gagnon", PILOTE)
                            .content("{\"code\":\"PROV-HTTP\",\"titre\":\"Sous licence\"}"))
                    .andExpect(status().is2xxSuccessful());
            mvc.perform(en(put("/api/questionnaires/PROV-HTTP/provenance"), "dr.gagnon", PILOTE)
                            .content("""
                                    {"licence":"SOUS_LICENCE","source":"Détenteur","reference":"L-1"}
                                    """))
                    .andExpect(status().isOk());
            mvc.perform(en(post("/api/questionnaires/PROV-HTTP/provenance/droit-d-usage"),
                            "dr.gagnon", PILOTE))
                    .andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("dr.gagnon")));
            mvc.perform(en(delete("/api/questionnaires/PROV-HTTP/provenance/droit-d-usage"),
                            "dr.gagnon", PILOTE))
                    .andExpect(status().isOk());
            mvc.perform(en(get("/api/questionnaires/provenances"), "dr.gagnon", PILOTE))
                    .andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("PROV-HTTP")));
        }

        @Test
        @DisplayName("un brouillon avec une question conditionnelle garde sa condition par HTTP")
        void questionConditionnelle() throws Exception {
            mvc.perform(en(post("/api/questionnaires"), "dr.gagnon", PILOTE)
                            .content("{\"code\":\"COND-HTTP\",\"titre\":\"Conditionnel\"}"))
                    .andExpect(status().is2xxSuccessful());
            mvc.perform(en(put("/api/questionnaires/COND-HTTP"), "dr.gagnon", PILOTE)
                            .content("""
                                    {"titre":"Conditionnel","questions":[
                                      {"code":"ESSOUFFLE","libelle":"Essoufflé ?","type":"OUI_NON",
                                       "obligatoire":true},
                                      {"code":"DEPUIS","libelle":"Depuis quand ?","type":"TEXTE",
                                       "obligatoire":false,
                                       "condition":{"codeQuestion":"ESSOUFFLE","valeursAttendues":["OUI"]}}]}
                                    """))
                    .andExpect(status().is2xxSuccessful());
            mvc.perform(en(get("/api/questionnaires/COND-HTTP"), "dr.gagnon", PILOTE))
                    .andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("ESSOUFFLE")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("valeursAttendues")));
        }
    }

    @Nested
    @DisplayName("Compte de la personne connectée")
    class MonCompte {

        @Test
        @DisplayName("la personne consulte son compte")
        void consulter() throws Exception {
            mvc.perform(en(get("/api/mon-compte"), "inf.tremblay", "ROLE_TS_INTERVENANT"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("un changement de mot de passe sans ancien mot de passe est refusé")
        void changementIncomplet() throws Exception {
            mvc.perform(en(post("/api/session/mot-de-passe"), "inf.tremblay", "ROLE_TS_INTERVENANT")
                            .content("{\"ancien\":\"\",\"nouveau\":\"NouveauMotDePasse1\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("un ancien mot de passe erroné est refusé, sans changer le mot de passe")
        void ancienErrone() throws Exception {
            mvc.perform(en(post("/api/session/mot-de-passe"), "inf.tremblay", "ROLE_TS_INTERVENANT")
                            .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                            .content("{\"ancien\":\"Faux1234567\",\"nouveau\":\"NouveauMotDePasse1\"}"))
                    .andExpect(status().is4xxClientError());
        }
    }

    @Nested
    @DisplayName("Téléversements")
    class Televersements {

        @Autowired
        private jakarta.servlet.MultipartConfigElement multipart;

        @Test
        @DisplayName("le plafond global laisse passer une photo de téléphone (au-delà de 1 Mo)")
        void plafondGlobal() {
            org.assertj.core.api.Assertions.assertThat(multipart.getMaxFileSize())
                    .isEqualTo(9L * 1024 * 1024);
            org.assertj.core.api.Assertions.assertThat(multipart.getMaxRequestSize())
                    .isEqualTo(9L * 1024 * 1024);
        }

        @Test
        @DisplayName("un import de plus de 4 Mo reçoit le message de l'application, non une erreur générique")
        void importTropGros() throws Exception {
            var fichier = new org.springframework.mock.web.MockMultipartFile("fichier",
                    "registre.csv", "text/csv", new byte[4 * 1024 * 1024 + 1]);

            mvc.perform(en(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                    .multipart("/api/registre-usagers/import").file(fichier),
                            "agent.inscription", "ROLE_TS_INSCRIPTION")
                            .contentType(MediaType.MULTIPART_FORM_DATA))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("4 Mo")));
        }
    }
}
