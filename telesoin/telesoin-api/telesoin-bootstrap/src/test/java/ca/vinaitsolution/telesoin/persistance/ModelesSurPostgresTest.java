package ca.vinaitsolution.telesoin.persistance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-06 — un modèle capturé d'un établissement pilote s'applique à un autre, sur la vraie base,
 * et une seconde application ne change rien.
 */
@AutoConfigureMockMvc
@DisplayName("Modèles de paramétrage sur PostgreSQL (DYN-06)")
class ModelesSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN");
    }

    @Test
    @DisplayName("capture le paramétrage du pilote, l'applique à la cible, puis rien de plus à la seconde application")
    void captureEtApplication() throws Exception {
        IdentifiantEtablissement pilote = nouvelEtablissement();
        IdentifiantEtablissement cible = nouvelEtablissement();
        String code = "modele-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(en(post("/api/administration/referentiels/type-d-intervention/valeurs"), pilote, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"VISITE_CONJOINTE\",\"libelleFrancais\":\"Visite conjointe\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/administration/roles"), pilote, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"COORDINATION\",\"libelle\":\"Coordination\",\"permissions\":[\"plateforme.journal.consulter\"]}"))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/administration/parametres/identite/motDePasseLongueurMinimale"), pilote,
                        "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"16\"}"))
                .andExpect(status().isOk());

        mvc.perform(exploitation(post("/api/exploitation/modeles-de-parametrage"))
                        .content("{\"code\":\"" + code + "\",\"libelle\":\"Est-du-Québec\",\"depuis\":\"" + pilote.code() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0].code").value("COORDINATION"))
                .andExpect(jsonPath("$.parametres[0].valeur").value("16"));
        mvc.perform(exploitation(get("/api/exploitation/modeles-de-parametrage")))
                // 9 valeurs avant FONC-T03, puis celles des référentiels issus des énumérations migrées :
                // 9 voies d'administration, 5 types de consultation, 5 voies de mesure, 3 sources de la
                // médication, 4 catégories et 4 criticités d'allergie, 5 niveaux d'urgence, 4 natures d'appel,
                // 12 professions, 8 motifs de fermeture d'alerte, 2 types de bénéficiaire; puis la structure
                // SAD (ADR-0024) : 3 programmes, 6 services offerts, 3 types d'unité administrative; puis la fiche
                // usager (ADR-0026) : 2 langues, 3 types d'adresse, 6 liens, 3 rôles de personne-ressource,
                // 2 systèmes sources, 3 catégories de consigne de sécurité; enfin les consentements par finalité
                // (ADR-0028) : 5 finalités, 3 moyens de recueil; puis les demandes de services
                // (ADR-0029) : 3 priorités, 6 provenances; puis les plans d'intervention (ADR-0030) :
                // 5 types de plan; puis les catégories de conservation (ADR-0036) : 2;
                // puis les horaires (ADR-0033) : 4 types d'absence; puis le dictionnaire des interventions
                // et des services (ADR-0034) : 3 unités de mesure, 2 nomenclatures externes;
                // puis les formulaires enrichis (ADR-0032) : 4 contextes d'intervention;
                // puis la planification (ADR-0040) : 6 modes, 3 priorités, 2 compétences;
                // puis les services rendus (ADR-0043) : 7 statuts de réalisation, 3 motifs, aucune tâche;
                // puis les charges de cas (ADR-0045) : 2 rôles auprès de l'usager;
                // puis les partenaires (ADR-0047) : 5 types de prestataires, 2 natures de signalement;
                // puis la continuité (ADR-0044) : 4 motifs de transfert, 3 motifs de suspension;
                // puis les pièces jointes (ADR-0061) : 4 catégories;
                // puis les routes (ADR-0070) : 5 motifs d'écart de route;
                // puis le moyen de recueil « depuis son espace » (US-472, Liquibase 154) : 1;
                // puis le cadre normatif du SAD (US-564, ADR-0169) : 4 programmes et 2 types de prestataires de plus;
                // puis le milieu de vie (US-558, ADR-0172) : 6 milieux;
                // puis l'adhésion à la médication (US-561, ADR-0176) : 5 adhésions;
                // puis le système source RSIPA (US-557, ADR-0177) : 1;
                // puis les modes de réalisation (US-623, ADR-0233) : 4;
                // puis le moyen de recueil « demande d'accès au portail » (US-650, Liquibase 378) : 1;
                // enfin les qualités du représentant (US-646, ADR-0263) : 4.
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].valeurs[*]", org.hamcrest.Matchers.hasSize(212)));

        String application = "/api/exploitation/etablissements/" + cible.code() + "/modeles-de-parametrage/" + code
                + "/application";
        mvc.perform(exploitation(post(application)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[?(@.issue == 'AJOUTE')]", org.hamcrest.Matchers.hasSize(3)));
        mvc.perform(exploitation(post(application)))
                .andExpect(jsonPath("$.lignes[?(@.issue == 'AJOUTE')]").isEmpty());
        mvc.perform(exploitation(get("/api/exploitation/etablissements/" + cible.code() + "/modeles-de-parametrage/rapports")))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)));

        mvc.perform(en(get("/api/administration/parametres"), cible, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$[?(@.module == 'identite')].enVigueur.motDePasseLongueurMinimale").value("16"));
        mvc.perform(en(get("/api/exploitation/modeles-de-parametrage"), cible, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
    }

    private static final String CYCLE_AVEC_VALIDATION = """
            {"etatInitial":"A_FAIRE",
             "etats":[{"code":"A_FAIRE","libelle":"À faire","nature":"A_FAIRE"},
                      {"code":"A_VALIDER","libelle":"À valider par le médecin","nature":"EN_COURS"},
                      {"code":"FAITE","libelle":"Faite","nature":"FAITE"}],
             "transitions":[{"code":"SOUMETTRE","libelle":"Soumettre","de":"A_FAIRE","vers":"A_VALIDER",
                             "permission":"prise-en-charge.taches.gerer","motifExige":false},
                            {"code":"VALIDER","libelle":"Valider","de":"A_VALIDER","vers":"FAITE",
                             "permission":"dossier-sante.dossier.consigner","motifExige":false}]}""";

    /** Le pilote publie un formulaire de l'intervenant, déclare sa provenance et configure le cycle des tâches. */
    private void configurerFormulaireEtCycle(IdentifiantEtablissement pilote) throws Exception {
        mvc.perform(en(post("/api/questionnaires"), pilote, "ROLE_TS_PILOTAGE")
                        .content("{\"code\":\"SUIVI-CHUTES\",\"titre\":\"Suivi des chutes\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/questionnaires/SUIVI-CHUTES"), pilote, "ROLE_TS_PILOTAGE").content("""
                        {"titre":"Suivi des chutes","questions":[
                          {"code":"CHUTE","libelle":"Chute depuis la dernière visite?","type":"OUI_NON","choix":[],
                           "obligatoire":true},
                          {"code":"GRAVITE","libelle":"Gravité","type":"CHOIX_UNIQUE","obligatoire":false,
                           "choix":[{"code":"LEGERE","libelle":"Légère"},{"code":"GRAVE","libelle":"Grave"}],
                           "condition":{"codeQuestion":"CHUTE","valeursAttendues":["OUI"]}}]}"""))
                .andExpect(status().isNoContent());
        mvc.perform(en(put("/api/questionnaires/SUIVI-CHUTES/destination"), pilote, "ROLE_TS_PILOTAGE")
                        .content("{\"destination\":\"INTERVENANT\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(put("/api/questionnaires/SUIVI-CHUTES/provenance"), pilote, "ROLE_TS_PILOTAGE")
                        .content("{\"licence\":\"LIBRE\"}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(post("/api/questionnaires/SUIVI-CHUTES/publication"), pilote, "ROLE_TS_PILOTAGE"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(en(post("/api/administration/cycles-de-vie/tache/versions"), pilote, "ROLE_TS_ADMINISTRATION")
                        .content(CYCLE_AVEC_VALIDATION))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("formulaire et cycle du pilote : capturés, relus de la base, appliqués à un établissement inscrit selon le modèle")
    void formulairesCyclesEtInscription() throws Exception {
        IdentifiantEtablissement pilote = nouvelEtablissement();
        configurerFormulaireEtCycle(pilote);
        String code = "modele-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(exploitation(post("/api/exploitation/modeles-de-parametrage"))
                        .content("{\"code\":\"" + code + "\",\"libelle\":\"Complet\",\"depuis\":\"" + pilote.code() + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(exploitation(get("/api/exploitation/modeles-de-parametrage")))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].formulaires[0].destination").value("INTERVENANT"))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].formulaires[0].questions[1].condition.valeurs[0]")
                        .value("OUI"))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].cycles[0].contenu.etats[1].code").value("A_VALIDER"));

        String nouveau = "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        mvc.perform(exploitation(post("/api/exploitation/modeles-de-parametrage/" + code + "/inscriptions"))
                        .content("{\"code\":\"" + nouveau + "\",\"nom\":\"Inscrit selon un modèle\",\"enPreparation\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.etablissement.etat").value("EN_PREPARATION"))
                .andExpect(jsonPath("$.rapport.lignes[?(@.categorie == 'formulaire')].issue").value("AJOUTE"))
                .andExpect(jsonPath("$.rapport.lignes[?(@.categorie == 'cycle de vie')].issue").value("AJOUTE"))
                .andExpect(jsonPath("$.rapport.lignes[?(@.issue == 'REFUSE')]").isEmpty());
        mvc.perform(exploitation(get("/api/exploitation/etablissements/" + nouveau + "/modeles-de-parametrage/rapports")))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
        mvc.perform(exploitation(post("/api/exploitation/modeles-de-parametrage/inconnu/inscriptions"))
                        .content("{\"code\":\"" + nouveau + "-X\",\"nom\":\"Jamais inscrit\"}"))
                .andExpect(status().isNotFound());
    }
}
