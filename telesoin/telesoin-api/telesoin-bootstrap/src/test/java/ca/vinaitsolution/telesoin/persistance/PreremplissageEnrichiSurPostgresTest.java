package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-614 (critère 4.4, ADR-0217) de bout en bout sur la vraie base et à travers HTTP : la fiche SAD, le milieu de vie,
 * le plan en vigueur et la dernière note, saisis par leurs écrans, préremplissent un formulaire publié, chaque champ
 * avec sa provenance; chaque famille lit par les adaptateurs réels des ports de son module.
 */
@AutoConfigureMockMvc
@DisplayName("Préremplissage enrichi des formulaires sur PostgreSQL (US-614)")
class PreremplissageEnrichiSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String PILOTE = "ROLE_TS_PILOTAGE";
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";

    @Autowired private MockMvc mvc;
    @Autowired private DepotInterventions notes;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "inf.roy")
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "PREM4003%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return corps.isBlank() ? JSON.nullNode() : JSON.readTree(corps);
    }

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, PILOTE))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private String typeDePlan(IdentifiantEtablissement ici) throws Exception {
        for (JsonNode type : lire(comme(get("/api/plans-d-intervention/types"), ici, INTERVENANT))) {
            if (type.get("libelle").asString().startsWith("Plan thérapeutique infirmier")) {
                return type.get("identifiant").asString();
            }
        }
        throw new AssertionError("type de plan absent");
    }

    /** L'usagère, sa fiche SAD, son milieu de vie, son plan et sa dernière note, saisis par leurs écrans. */
    private String dossierDeRita(IdentifiantEtablissement ici, LocalDate aujourdHui, String nam) throws Exception {
        String rita = lire(comme(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", "Tremblay", "prenom", "Rita",
                        "dateDeNaissance", "1948-05-31", "telephone", "418-555-0101")))).get("identifiant").asString();
        lire(comme(put("/api/registre-usagers/{id}/fiche", rita), ici, INTERVENANT).content(JSON.writeValueAsString(
                Map.of("version", 0, "langue", valeur(ici, "langue", "FR"),
                        "adresses", List.of(Map.of("type", valeur(ici, "type-d-adresse", "DOMICILE"),
                                "adresseCivique", "12, rue des Érables", "municipalite", "Gaspé", "codePostal",
                                "g4x1a1", "lieuDePrestation", true)),
                        "personnesRessources", List.of(Map.of("nom", "Paul Tremblay",
                                "lien", valeur(ici, "lien-avec-l-usager", "ENFANT"),
                                "role", valeur(ici, "role-de-personne-ressource", "PERSONNE_A_JOINDRE"),
                                "telephone", "418-555-0199")),
                        "identifiantsSources", List.of()))));
        lire(comme(post("/api/registre-usagers/" + rita + "/milieux-de-vie"), ici, INTERVENANT)
                .content(JSON.writeValueAsString(Map.of("type", valeur(ici, "milieu-de-vie", "DOMICILE"),
                        "adresse", "12, rue des Érables, Gaspé", "depuis", aujourdHui.minusMonths(2).toString()))));
        lire(comme(post("/api/plans-d-intervention/usagers/{usager}", rita), ici, INTERVENANT).content("""
                {"type":"%s","titre":"PTI de Mme Tremblay","contenu":{"enVigueurLe":"%s","elements":[
                  {"problematique":"Risque de chute","objectif":"Se déplacer sans chute","moyens":"Marchette",
                   "etat":"ACTIF","responsables":[]}]}}
                """.formatted(typeDePlan(ici), aujourdHui.minusDays(10))));
        // La note s'écrit par l'adaptateur réel : la consigner par HTTP exigerait un suivi ouvert, hors de l'objet.
        Instant realisee = aujourdHui.minusDays(1).atTime(12, 0).atZone(FUSEAU).toInstant();
        notes.consigner(NoteIntervention.consigner(new IdentifiantUsager(UUID.fromString(rita)), ici,
                new IdentifiantValeur(UUID.fromString(valeur(ici, "type-d-intervention", "APPEL_TELEPHONIQUE"))),
                "Pansement refait, plaie propre.", Duration.ofMinutes(30), null, "inf.roy", realisee,
                realisee.plusSeconds(60)));
        return rita;
    }

    private void publierLEvaluation(IdentifiantEtablissement ici) throws Exception {
        lire(comme(post("/api/questionnaires"), ici, PILOTE)
                .content("{\"code\":\"EVAL-SAD\",\"titre\":\"Évaluation SAD\"}"));
        lire(comme(put("/api/questionnaires/EVAL-SAD/destination"), ici, PILOTE)
                .content("{\"destination\":\"INTERVENANT\"}"));
        lire(comme(put("/api/questionnaires/EVAL-SAD"), ici, PILOTE).content("""
                {"titre":"Évaluation SAD","questions":[
                  {"code":"PRENOM","libelle":"Prénom","type":"TEXTE","obligatoire":false,"source":"USAGER.PRENOM"},
                  {"code":"NAM","libelle":"NAM","type":"TEXTE","obligatoire":false,"source":"USAGER.NAM"},
                  {"code":"LANGUE","libelle":"Langue","type":"TEXTE","obligatoire":false,"source":"USAGER.LANGUE"},
                  {"code":"LIEU","libelle":"Lieu de prestation","type":"TEXTE","obligatoire":false,
                   "source":"USAGER.LIEU_DE_PRESTATION"},
                  {"code":"PERSONNES","libelle":"Personnes-ressources","type":"TEXTE","obligatoire":false,
                   "source":"USAGER.PERSONNES_RESSOURCES"},
                  {"code":"MILIEU","libelle":"Milieu de vie","type":"TEXTE","obligatoire":false,
                   "source":"USAGER.MILIEU_DE_VIE"},
                  {"code":"PROBLEMATIQUES","libelle":"Problématiques","type":"TEXTE","obligatoire":false,
                   "source":"PLAN.PROBLEMATIQUES"},
                  {"code":"NOTE","libelle":"Dernière note","type":"TEXTE","obligatoire":false,
                   "source":"NOTE.DERNIERE"},
                  {"code":"JOUR_NOTE","libelle":"Jour de la dernière note","type":"DATE","obligatoire":false,
                   "source":"NOTE.JOUR_DE_LA_DERNIERE"}]}"""));
        lire(comme(post("/api/questionnaires/EVAL-SAD/publication"), ici, PILOTE));
    }

    @Test
    @DisplayName("la fiche SAD, le milieu, le plan et la dernière note préremplissent une saisie, avec leur provenance")
    void preremplit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        LocalDate aujourdHui = LocalDate.now(FUSEAU);
        String nam = nam();
        String rita = dossierDeRita(ici, aujourdHui, nam);
        publierLEvaluation(ici);

        mvc.perform(comme(get("/api/questionnaires/sources-de-preremplissage"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", hasItems("USAGER.PRENOM", "USAGER.NAM", "USAGER.LANGUE",
                        "USAGER.LIEU_DE_PRESTATION", "USAGER.ADRESSES", "USAGER.PERSONNES_RESSOURCES",
                        "USAGER.MILIEU_DE_VIE", "USAGER.ADRESSE_DU_MILIEU_DE_VIE", "PLAN.PROBLEMATIQUES",
                        "PLAN.OBJECTIFS", "NOTE.DERNIERE", "NOTE.JOUR_DE_LA_DERNIERE")));
        mvc.perform(comme(post("/api/formulaires/EVAL-SAD/usagers/" + rita + "/saisies"), ici, INTERVENANT)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reponses.PRENOM").value("Rita"))
                .andExpect(jsonPath("$.reponses.NAM").value(
                        nam.substring(0, 4) + "-" + nam.substring(4, 8) + "-" + nam.substring(8)))
                .andExpect(jsonPath("$.reponses.LANGUE").value("Français"))
                .andExpect(jsonPath("$.reponses.LIEU").value("12, rue des Érables, Gaspé, G4X 1A1"))
                .andExpect(jsonPath("$.reponses.PERSONNES").value(
                        "Paul Tremblay (Enfant, Personne à joindre en cas d'urgence) : 418-555-0199"))
                .andExpect(jsonPath("$.reponses.MILIEU").value("Domicile"))
                .andExpect(jsonPath("$.reponses.PROBLEMATIQUES").value("Risque de chute"))
                .andExpect(jsonPath("$.reponses.NOTE").value("Pansement refait, plaie propre."))
                .andExpect(jsonPath("$.reponses.JOUR_NOTE").value(aujourdHui.minusDays(1).toString()))
                .andExpect(jsonPath("$.origines.LANGUE.source").value("USAGER.LANGUE"))
                .andExpect(jsonPath("$.origines.MILIEU.source").value("USAGER.MILIEU_DE_VIE"))
                .andExpect(jsonPath("$.origines.PROBLEMATIQUES.source").value("PLAN.PROBLEMATIQUES"))
                .andExpect(jsonPath("$.origines.NOTE.source").value("NOTE.DERNIERE"));
    }
}
