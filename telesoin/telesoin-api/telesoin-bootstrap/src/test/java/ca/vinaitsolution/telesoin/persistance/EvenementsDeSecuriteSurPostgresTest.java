package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-S08 (Contrat 10.23.05) — sur la vraie base, à travers HTTP : l'exploitation tient le registre
 * (signalement, suites, rapport), l'établissement ne lit que ses événements et y observe, la base
 * refuse toute réécriture, et la détection relit le journal, les comptes et les trames.
 */
@AutoConfigureMockMvc
@DisplayName("Événements de sécurité sur PostgreSQL (FONC-S08)")
class EvenementsDeSecuriteSurPostgresTest extends SurPostgresReel {

    private static final String SUPER_ADMIN = "ROLE_TS_SUPER_ADMIN";
    private static final String ADMINISTRATION = "ROLE_TS_ADMINISTRATION";
    private static final IdentifiantEtablissement EXPLOITATION = IdentifiantEtablissement.capitaleNationale();

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate base;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String utilisateur,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, "exploitation.essai", EXPLOITATION, SUPER_ADMIN);
    }

    private static String registre(IdentifiantEtablissement etablissement) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/evenements-de-securite";
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return json.readTree(mvc.perform(requete).andReturn().getResponse().getContentAsString());
    }

    private String ouvrir(IdentifiantEtablissement etablissement) throws Exception {
        String reponse = mvc.perform(exploitation(post(registre(etablissement)))
                        .content("{\"titre\":\"ESSAI — accès inhabituel\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.etape").value("A_SIGNALER"))
                .andExpect(jsonPath("$.origine").value("SAISIE"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("identifiant").asString();
    }

    @Test
    @DisplayName("signalement, mesures, compte rendu, preuve, complément et rapport, en ajout seul")
    void cycleComplet() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        String evenement = ouvrir(concerne);
        String chemin = registre(concerne) + "/" + evenement;

        JsonNode signale = lire(exploitation(post(chemin + "/signalement")).content("""
                {"renseignementsVises":null,"raisonSiInconnus":"Journal en cours d'analyse",
                 "circonstances":"Refus répétés d'un compte","cause":null,"survenuDu":"2027-03-15",
                 "survenuAu":null,"periodeApproximative":true,"personnes":4,"personnesAuQuebec":4,
                 "nombresApproximatifs":true,
                 "mesures":[{"description":"Compte suspendu","etat":"PRISE","date":"2027-03-16"}]}
                """));
        assertThat(signale.get("etape").asString()).isEqualTo("SIGNALE");
        assertThat(signale.get("signale").asBoolean()).isTrue();
        String mesure = signale.get("inscriptions").get(0).get("identifiant").asString();

        mvc.perform(exploitation(post(chemin + "/comptes-rendus"))
                        .content("{\"mesure\":\"%s\",\"texte\":\"Aucun accès depuis\"}".formatted(mesure)))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post(chemin + "/preuves"))
                        .content("{\"description\":\"Export du journal\",\"conservation\":\"Coffre ESSAI\"}"))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post(chemin + "/complements"))
                        .content("{\"rubrique\":\"PERSONNES_CONCERNEES\",\"texte\":\"5 personnes, non 4\"}"))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post(chemin + "/mesures"))
                        .content("{\"description\":\"Second facteur exigé\",\"etat\":\"ENVISAGEE\",\"date\":\"2027-04-01\"}"))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post(chemin + "/rapport")).content("""
                        {"causes":"Mot de passe partagé","actions":"Compte suspendu","mesuresDePrevention":"Second facteur"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etape").value("RAPPORT_PRODUIT"));
        mvc.perform(exploitation(post(chemin + "/signalement")).content("{\"circonstances\":\"x\"}"))
                .andExpect(status().isUnprocessableEntity());

        JsonNode lu = null;
        for (JsonNode candidat : lire(exploitation(get("/api/exploitation/evenements-de-securite")))) {
            if (candidat.get("identifiant").asString().equals(evenement)) {
                lu = candidat;
            }
        }
        assertThat(lu).isNotNull();
        assertThat(lu.get("inscriptions")).hasSize(5);
        assertThat(lu.get("signalement").get("personnes").asInt()).isEqualTo(4);
        assertThat(lu.get("rapport").get("causes").asString()).isEqualTo("Mot de passe partagé");

        assertThatThrownBy(() -> base.update("update evenement_securite set titre = 'réécrit' where identifiant = ?::uuid",
                evenement)).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> base.update("delete from inscription_evenement_securite where evenement = ?::uuid",
                evenement)).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("l'établissement lit ses événements et y observe; ni ceux d'un autre, ni sans permission")
    void cloisonnement() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement autre = nouvelEtablissement();
        String chezConcerne = ouvrir(concerne);
        String chezAutre = ouvrir(autre);

        mvc.perform(en(get("/api/evenements-de-securite"), "admin.essai", concerne, ADMINISTRATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].identifiant").value(hasItem(chezConcerne)))
                .andExpect(jsonPath("$[*].identifiant", not(hasItem(chezAutre))));
        mvc.perform(en(post("/api/evenements-de-securite/" + chezConcerne + "/observations"), "admin.essai", concerne,
                        ADMINISTRATION).content("{\"texte\":\"Qui a été avisé ?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inscriptions[0].nature").value("OBSERVATION"))
                .andExpect(jsonPath("$.inscriptions[0].auteur").value("admin.essai"));
        mvc.perform(en(get("/api/evenements-de-securite"), "admin.essai", concerne, ADMINISTRATION))
                .andExpect(jsonPath("$[0].inscriptions[0].nature").value("OBSERVATION"))
                .andExpect(jsonPath("$[0].inscriptions[0].texte").value("Qui a été avisé ?"));
        mvc.perform(en(post("/api/evenements-de-securite/" + chezAutre + "/observations"), "admin.essai", concerne,
                        ADMINISTRATION).content("{\"texte\":\"Intrusion\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(en(get("/api/evenements-de-securite"), "pilote.essai", concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
        mvc.perform(en(post(registre(concerne)), "admin.essai", concerne, ADMINISTRATION)
                        .content("{\"titre\":\"Ouverture par l'organisme\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(exploitation(post(registre(autre) + "/" + chezConcerne + "/preuves"))
                        .content("{\"description\":\"p\",\"conservation\":\"c\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("la détection relit refus, verrous et trames; une personne ouvre ou écarte")
    void detectionEtQualification() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        for (int essai = 0; essai < 5; essai++) {
            mvc.perform(en(get("/api/evenements-de-securite"), "pilote.curieux", concerne, "ROLE_TS_PILOTAGE"))
                    .andExpect(status().isForbidden());
        }
        base.update("""
                insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage,
                    empreinte_mot_de_passe, echecs_consecutifs, verrouille_jusqua, creee_a)
                values (?, ?, ?, 'Compte ESSAI', 'x', 0, (now() at time zone 'UTC') + interval '10 minutes',
                    now() at time zone 'UTC')
                """, "verrou." + concerne.code(), "verrou." + concerne.code(), concerne.code());
        String serie = "SN-ESSAI-" + concerne.code();
        base.update("""
                insert into appairage_appareil (identifiant, numero_de_serie, code_modele, usager_id, etablissement,
                    appaire_par, appaire_a, termine_a, motif_de_fin)
                values (?, ?, 'ESSAI', ?, ?, 'essai', (now() at time zone 'UTC') - interval '30 days',
                    (now() at time zone 'UTC') - interval '1 day', 'Appareil rendu')
                """, UUID.randomUUID(), serie, UUID.randomUUID(), concerne.code());
        for (int trame = 1; trame <= 3; trame++) {
            base.update("""
                    insert into trame_objet_connecte (identifiant, numero_de_serie, code_modele, etablissement, charge,
                        recue_a, resultat)
                    values (?, ?, 'ESSAI', 'INCONNU', null, (now() at time zone 'UTC') - (? * interval '1 minute'),
                        'APPAREIL_NON_APPAIRE')
                    """, UUID.randomUUID(), serie, trame);
        }

        mvc.perform(exploitation(post("/api/exploitation/detections-de-securite/passage"))).andExpect(status().isOk());
        JsonNode aQualifier = lire(exploitation(get("/api/exploitation/detections-de-securite")));
        List<String> regles = new ArrayList<>();
        String refus = null;
        for (JsonNode detection : aQualifier) {
            if (detection.get("etablissement").asString().equals(concerne.code())) {
                regles.add(detection.get("regle").asString() + ":" + detection.get("sujet").asString());
                if (detection.get("regle").asString().equals("REFUS_REPETES")) {
                    refus = detection.get("identifiant").asString();
                }
            }
        }
        assertThat(regles).containsExactlyInAnyOrder("REFUS_REPETES:pilote.curieux",
                "VERROUILLAGE_DE_COMPTE:verrou." + concerne.code(), "TRAME_D_APPAREIL_INCONNU:" + serie);

        String qualification = "/api/exploitation/etablissements/" + concerne.code() + "/detections-de-securite/"
                + refus + "/qualification";
        mvc.perform(en(post(qualification), "admin.essai", concerne, ADMINISTRATION)
                        .content("{\"decision\":\"ECARTEE\",\"motif\":\"m\"}"))
                .andExpect(status().isForbidden());
        JsonNode ouverte = lire(exploitation(post(qualification)).content("""
                {"decision":"OUVERTE","motif":"Accès répétés hors relation de soins","titre":"ESSAI — refus répétés"}
                """));
        assertThat(ouverte.get("decision").asString()).isEqualTo("OUVERTE");
        mvc.perform(exploitation(post(qualification)).content("{\"decision\":\"ECARTEE\",\"motif\":\"m\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get("/api/evenements-de-securite"), "admin.essai", concerne, ADMINISTRATION))
                .andExpect(jsonPath("$[0].identifiant").value(ouverte.get("evenement").asString()))
                .andExpect(jsonPath("$[0].origine").value("DETECTION"));
        mvc.perform(exploitation(post("/api/exploitation/detections-de-securite/passage")))
                .andExpect(jsonPath("$.aQualifier[*].sujet", not(hasItem("pilote.curieux"))));
    }
}
