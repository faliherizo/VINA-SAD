package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.application.interpretation.RedacteurSousAutorisation;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S13 (ADR-0020) — l'aide à l'interprétation sous l'autorisation d'IA, sur la vraie base : le
 * registre que l'exploitation tient par HTTP est celui que lit la garde de la rédaction, au jour de
 * l'établissement; le registre des usages dit, du rédacteur déployé, s'il est de l'IA.
 */
@AutoConfigureMockMvc
@DisplayName("Aide à l'interprétation sous autorisation d'IA, sur PostgreSQL (FONC-S13)")
class InterpretationSousAutorisationSurPostgresTest extends SurPostgresReel {

    private static final String SUPER_ADMIN = "ROLE_TS_SUPER_ADMIN";
    private static final IdentifiantEtablissement EXPLOITATION = IdentifiantEtablissement.capitaleNationale();

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotAutorisationsIa autorisations;
    @Autowired private CalendrierDesEtablissements calendrier;

    /** Un modèle d'essai : il ne doit jamais être sollicité ici, seule la garde est éprouvée. */
    private static final class ModeleDEssai implements InterpreteClinique {
        @Override
        public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
            throw new AssertionError("la garde ne sollicite jamais le rédacteur");
        }

        @Override
        public String signature() {
            return "Modèle d'essai";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return true;
        }

        @Override
        public boolean estFondeSurUnModele() {
            return true;
        }
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation.essai")
                .header("X-Telesoin-Etablissement", EXPLOITATION.code())
                .header("X-Telesoin-Roles", SUPER_ADMIN)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String registre(IdentifiantEtablissement etablissement) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/autorisations-ia";
    }

    private String inscrire(IdentifiantEtablissement etablissement, LocalDate jour) throws Exception {
        String reponse = mvc.perform(exploitation(post(registre(etablissement))).content("""
                        {"reference":"CISSS-ESSAI/2027-040","dateDeLEcrit":"%1$s","valideDu":"%1$s","valideAu":null,
                         "natureEtFinalites":"Aide à l'interprétation rédigée par un modèle",
                         "typesDeDonnees":"Mesures et questionnaires d'une période bornée",
                         "categories":["RENSEIGNEMENTS_DE_SANTE"],"mesures":"Revue professionnelle obligatoire",
                         "tiers":"Fournisseur du modèle","lieuDeTraitement":"Canada","conditions":null}
                        """.formatted(jour)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("identifiant").asText();
    }

    @Test
    @DisplayName("un modèle rédige : refusé sans autorisation, permis une fois inscrite, refusé dès le retrait")
    void gardeSurLeRegistreReel() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        RedacteurSousAutorisation redacteur =
                new RedacteurSousAutorisation(new ModeleDEssai(), autorisations, calendrier);
        LocalDate aujourdHui = calendrier.aujourdHui(concerne);

        assertThat(redacteur.empechementPour(concerne))
                .contains("aucune autorisation écrite de l'organisme n'est inscrite au registre");
        assertThatThrownBy(() -> redacteur.exigerPour(concerne)).isInstanceOf(AutorisationIaRequise.class);

        String identifiant = inscrire(concerne, aujourdHui);
        assertThat(redacteur.empechementPour(concerne)).isEmpty();
        assertThatCode(() -> redacteur.exigerPour(concerne)).doesNotThrowAnyException();
        assertThat(redacteur.empechementPour(nouvelEtablissement()))
                .as("l'autorisation d'un établissement n'en couvre aucun autre").isPresent();

        mvc.perform(exploitation(post(registre(concerne) + "/" + identifiant + "/decisions")).content("""
                        {"nature":"RETRAIT","reference":"CISSS-ESSAI/2027-041","dateDeLEcrit":"%s",
                         "texte":"Retrait de l'aide rédigée par un modèle"}
                        """.formatted(aujourdHui)))
                .andExpect(status().isOk());

        assertThatThrownBy(() -> redacteur.exigerPour(concerne))
                .isInstanceOf(AutorisationIaRequise.class)
                .hasMessageContaining("« CISSS-ESSAI/2027-040 » a été retirée");
    }

    @Test
    @DisplayName("le rédacteur déployé (règles locales) figure au registre des usages comme n'étant pas de l'IA")
    void registreDesUsagesQualifieLeRedacteur() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();

        mvc.perform(exploitation(get(registre(concerne))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usages[?(@.cle == 'interpretation')].assujettissement")
                        .value("AUCUN_REGLES_DETERMINISTES"))
                .andExpect(jsonPath("$.usages[?(@.cle == 'interpretation')].soumisALAutorisation").value(false))
                .andExpect(jsonPath("$.usages[?(@.cle == 'assistant')].assujettissement").value("PAR_SON_MODULE"));
    }
}
