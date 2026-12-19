package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DelaisDesDemandesJpa;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot C1 — critères 2.1 à 2.5 du Devis, de bout en bout sur la vraie base : réception, file filtrée et
 * comptée, cycle de vie configuré avec motifs, historique en ajout seul imposé par la base, orientation
 * répondue une fois, listes d'attente rangées par priorité, rapport des délais, et rien qui franchisse
 * l'établissement.
 */
@AutoConfigureMockMvc
@DisplayName("Demandes de services sur PostgreSQL (critères 2.1 à 2.5)")
class DemandesDeServicesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final AtomicInteger NAMS = new AtomicInteger();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String COLLEGUE_DU_SUD = "essai.sud";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DelaisDesDemandesJpa delais;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                              IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, INTERVENANTE, "ROLE_TS_INTERVENANT");
    }

    private static String nam() {
        int rang = NAMS.getAndIncrement();
        String debut = "DEMS5003%02d%d".formatted(1 + rang % 28, rang / 28 % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        for (JsonNode valeur : lire(intervenante(get("/api/referentiels/" + type), etablissement))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private record Reseau(IdentifiantEtablissement ici, String usager, UUID nord, UUID sud) {
    }

    private Reseau reseau() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String usager = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        return new Reseau(ici, usager, equipe(ici, "Soutien à domicile Nord", INTERVENANTE),
                equipe(ici, "Soutien à domicile Sud", COLLEGUE_DU_SUD));
    }

    private UUID equipe(IdentifiantEtablissement ici, String libelle, String membre) {
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', ?, true)", equipe, ici.code(), libelle);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        return equipe;
    }

    private JsonNode recevoir(Reseau reseau, String priorite, Instant recueA, Instant echeance) throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("usager", reseau.usager(),
                "service", valeur(reseau.ici(), "service-offert", "SOINS_INFIRMIERS"),
                "programme", valeur(reseau.ici(), "programme", "SAPA"), "territoire", "GASPE",
                "provenance", valeur(reseau.ici(), "provenance-de-demande", "CENTRE_HOSPITALIER"),
                "priorite", valeur(reseau.ici(), "priorite-de-demande", priorite), "objet", "Soins de plaie",
                "equipe", reseau.nord().toString(), "recueA", recueA.toString()));
        if (echeance != null) {
            commande.put("echeance", echeance.toString());
        }
        return lire(comme(post("/api/demandes"), reseau.ici(), "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(commande)));
    }

    private JsonNode poster(Reseau reseau, String adresse, Map<String, Object> corps) throws Exception {
        return lire(intervenante(post(adresse), reseau.ici()).content(JSON.writeValueAsString(corps)));
    }

    @Test
    @DisplayName("2.1 à 2.3 — reçue, filée, comptée, assignée, priorisée, prise en charge; historique imposé en ajout seul")
    void receptionFileEtTraitement() throws Exception {
        Reseau reseau = reseau();
        Instant maintenant = Instant.now();
        JsonNode urgente = recevoir(reseau, "URGENTE", maintenant.minus(Duration.ofDays(2)), null);
        JsonNode echue = recevoir(reseau, "REGULIERE", maintenant.minus(Duration.ofDays(3)),
                maintenant.minus(Duration.ofHours(1)));
        String id = echue.get("identifiant").asString();

        mvc.perform(intervenante(get("/api/demandes"), reseau.ici())).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.elements[0].identifiant").value(urgente.get("identifiant").asString()))
                .andExpect(jsonPath("$.elements[0].urgente").value(true))
                .andExpect(jsonPath("$.elements[1].echue").value(true));
        mvc.perform(intervenante(get("/api/demandes").param("categorie", "ECHUES"), reseau.ici()))
                .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.elements[0].identifiant").value(id));
        mvc.perform(intervenante(get("/api/demandes/compteurs"), reseau.ici()))
                .andExpect(jsonPath("$.OUVERTES").value(2)).andExpect(jsonPath("$.URGENTES").value(1))
                .andExpect(jsonPath("$.ECHUES").value(1)).andExpect(jsonPath("$.NOUVELLES").value(2))
                .andExpect(jsonPath("$.ASSIGNEES").value(0));

        poster(reseau, "/api/demandes/" + id + "/assignation", Map.of("intervenant", INTERVENANTE));
        poster(reseau, "/api/demandes/" + id + "/completude", Map.of("elementsManquants", "Ordonnance"));
        poster(reseau, "/api/demandes/" + id + "/priorite", Map.of("priorite",
                valeur(reseau.ici(), "priorite-de-demande", "PRIORITAIRE"), "motif", "Plaie infectée"));
        poster(reseau, "/api/demandes/" + id + "/echeance", Map.of("echeance",
                maintenant.plus(Duration.ofDays(1)).toString(), "motif", "Délai du programme"));
        poster(reseau, "/api/demandes/" + id + "/transitions", Map.of("transition", "PRENDRE_EN_CHARGE"));
        poster(reseau, "/api/demandes/" + id + "/premiere-intervention", Map.of("le",
                maintenant.minus(Duration.ofDays(1)).toString()));
        mvc.perform(intervenante(post("/api/demandes/" + id + "/transitions"), reseau.ici())
                        .content(JSON.writeValueAsString(Map.of("transition", "FERMER"))))
                .andExpect(status().is4xxClientError());

        mvc.perform(intervenante(get("/api/demandes/" + id), reseau.ici())).andExpect(status().isOk())
                .andExpect(jsonPath("$.demande.libelleEtat").value("Prise en charge"))
                .andExpect(jsonPath("$.demande.territoire").value("GASPE"))
                .andExpect(jsonPath("$.demande.programme.code").value("SAPA"))
                .andExpect(jsonPath("$.demande.priorite.code").value("PRIORITAIRE"))
                .andExpect(jsonPath("$.demande.elementsManquants").value("Ordonnance"))
                .andExpect(jsonPath("$.historique.length()").value(7))
                .andExpect(jsonPath("$.historique[3].avant").value("Régulière"))
                .andExpect(jsonPath("$.jalons.minutesAvantPremiereIntervention").value(2 * 24 * 60));
        mvc.perform(intervenante(get("/api/demandes").param("categorie", "INCOMPLETES"), reseau.ici()))
                .andExpect(jsonPath("$.total").value(1));

        assertThat(jdbc.queryForList("select rang from demande_evenement where demande_id = ? order by rang",
                Integer.class, UUID.fromString(id))).containsExactly(1, 2, 3, 4, 5, 6, 7);
        assertThatThrownBy(() -> jdbc.update("update demande_evenement set motif = 'falsifié' where demande_id = ?",
                UUID.fromString(id))).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from demande_evenement where demande_id = ?", UUID.fromString(id)))
                .hasMessageContaining("ajout seul");

        // Lot B2 (ADR-0042) : les demandes de l'usager, lues par usager, entrent dans la chronologie de son
        // dossier avec leurs pas; chaque pas est une ligne de l'historique.
        mvc.perform(intervenante(get("/api/registre-usagers/" + reseau.usager() + "/dossier/chronologie")
                        .param("rubriques", "DEMANDE_DE_SERVICES"), reseau.ici())).andExpect(status().isOk())
                .andExpect(jsonPath("$.page.total").value(2))
                .andExpect(jsonPath("$.page.elements[0].identifiant").value(urgente.get("identifiant").asString()))
                .andExpect(jsonPath("$.page.elements[1].complements.length()").value(7));
        mvc.perform(intervenante(get("/api/registre-usagers/" + reseau.usager() + "/dossier/historique")
                        .param("rubriques", "DEMANDE_DE_SERVICES"), reseau.ici())).andExpect(status().isOk())
                .andExpect(jsonPath("$.page.total").value(8));

        IdentifiantEtablissement voisin = nouvelEtablissement();
        mvc.perform(intervenante(get("/api/demandes/" + id), voisin)).andExpect(status().isNotFound());
        mvc.perform(intervenante(get("/api/demandes"), voisin)).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    @DisplayName("US-574 (Q-E02-1) — la file se filtre en base par territoire, requête paramétrée; un code inconnu est refusé")
    void fileParTerritoire() throws Exception {
        Reseau reseau = reseau();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('ROCHER', ?, 'RLS Rocher', true)",
                reseau.ici().code());
        String gaspe = recevoir(reseau, "REGULIERE", Instant.now().minus(Duration.ofDays(1)), null).get("identifiant")
                .asString();

        mvc.perform(intervenante(get("/api/demandes").param("territoire", " gaspe "), reseau.ici()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elements[0].identifiant").value(gaspe));
        mvc.perform(intervenante(get("/api/demandes").param("territoire", "ROCHER").param("categorie", "NOUVELLES"),
                reseau.ici())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(intervenante(get("/api/demandes").param("territoire", "x' or '1'='1"), reseau.ici()))
                .andExpect(status().isUnprocessableEntity());
        // Cloisonnement : le territoire d'un autre établissement n'y est pas connu.
        mvc.perform(intervenante(get("/api/demandes").param("territoire", "GASPE"), nouvelEtablissement()))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("2.4 — orientée vers une équipe, commentée, acceptée une fois : la demande lui est confiée")
    void orientation() throws Exception {
        Reseau reseau = reseau();
        String id = recevoir(reseau, "REGULIERE", Instant.now().minus(Duration.ofHours(5)), null).get("identifiant")
                .asString();
        JsonNode orientation = poster(reseau, "/api/demandes/" + id + "/orientations",
                Map.of("equipe", reseau.sud().toString(), "motif", "Réside dans le secteur Sud"));
        String orientationId = orientation.get("identifiant").asString();

        JsonNode aRepondre = lire(comme(get("/api/demandes/orientations/a-repondre"), reseau.ici(), COLLEGUE_DU_SUD,
                "ROLE_TS_INTERVENANT"));
        assertThat(aRepondre.findValuesAsString("identifiant")).contains(orientationId);
        lire(comme(post("/api/demandes/orientations/" + orientationId + "/commentaires"), reseau.ici(),
                COLLEGUE_DU_SUD, "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of("texte", "Jeudi"))));
        mvc.perform(comme(post("/api/demandes/orientations/" + orientationId + "/reponse"), reseau.ici(),
                        COLLEGUE_DU_SUD, "ROLE_TS_INTERVENANT")
                        .content(JSON.writeValueAsString(Map.of("statut", "ACCEPTEE"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ACCEPTEE"))
                .andExpect(jsonPath("$.commentaires[0].texte").value("Jeudi"));

        mvc.perform(intervenante(get("/api/demandes/" + id + "/orientations"), reseau.ici()))
                .andExpect(jsonPath("$[0].libelleStatut").value("Acceptée"));
        mvc.perform(intervenante(get("/api/demandes/" + id), reseau.ici()))
                .andExpect(jsonPath("$.demande.equipe.libelle").value("Soutien à domicile Sud"));
        assertThatThrownBy(() -> jdbc.update("update demande_orientation set statut = 'REFUSEE', motif_reponse = 'x' "
                + "where identifiant = ?", UUID.fromString(orientationId))).hasMessageContaining("une seule réponse");
        assertThatThrownBy(() -> jdbc.update("update demande_orientation_commentaire set texte = 'x' "
                + "where orientation_id = ?", UUID.fromString(orientationId))).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("2.5 — liste d'attente par service rangée par priorité, priorité changée avec motif, historique en ajout seul")
    void listeDAttente() throws Exception {
        Reseau reseau = reseau();
        String reguliere = recevoir(reseau, "REGULIERE", Instant.now().minus(Duration.ofDays(9)), null)
                .get("identifiant").asString();
        String urgente = recevoir(reseau, "URGENTE", Instant.now().minus(Duration.ofDays(1)), null)
                .get("identifiant").asString();
        String inscription = poster(reseau, "/api/demandes/" + reguliere + "/liste-d-attente", Map.of())
                .get("identifiant").asString();
        poster(reseau, "/api/demandes/" + urgente + "/liste-d-attente", Map.of());
        String soins = valeur(reseau.ici(), "service-offert", "SOINS_INFIRMIERS");

        mvc.perform(comme(get("/api/demandes/listes-d-attente").param("service", soins), reseau.ici(),
                        "essai.inscription", "ROLE_TS_INSCRIPTION"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.elements[0].demande").value(urgente))
                .andExpect(jsonPath("$.elements[1].demande").value(reguliere));
        poster(reseau, "/api/demandes/listes-d-attente/" + inscription + "/priorite", Map.of("priorite",
                valeur(reseau.ici(), "priorite-de-demande", "URGENTE"), "motif", "Proche aidant épuisé"));
        mvc.perform(intervenante(get("/api/demandes/listes-d-attente").param("service", soins), reseau.ici()))
                .andExpect(jsonPath("$.elements[0].demande").value(reguliere))
                .andExpect(jsonPath("$.elements[0].urgente").value(true));
        mvc.perform(intervenante(get("/api/demandes/listes-d-attente/" + inscription + "/historique"), reseau.ici()))
                .andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[1].motif").value("Proche aidant épuisé"))
                .andExpect(jsonPath("$[1].avant.code").value("REGULIERE"));
        poster(reseau, "/api/demandes/listes-d-attente/" + inscription + "/sortie", Map.of("motif", "Prise en charge"));
        mvc.perform(intervenante(get("/api/demandes/listes-d-attente").param("service", soins), reseau.ici()))
                .andExpect(jsonPath("$.total").value(1));

        assertThatThrownBy(() -> jdbc.update("update liste_attente_priorite set motif = 'x' where inscription_id = ?",
                UUID.fromString(inscription))).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("2.3 — rapport des délais par service et par territoire : moyenne, médiane et percentiles des jalons atteints")
    void rapportDesDelais() throws Exception {
        Reseau reseau = reseau();
        Instant maintenant = Instant.now();
        for (int heures : List.of(2, 4, 10)) {
            String id = recevoir(reseau, "REGULIERE", maintenant.minus(Duration.ofDays(1)), null)
                    .get("identifiant").asString();
            poster(reseau, "/api/demandes/" + id + "/premiere-intervention", Map.of("le",
                    maintenant.minus(Duration.ofDays(1)).plus(Duration.ofHours(heures)).toString()));
        }

        mvc.perform(comme(get("/api/rapports/delais_des_demandes").param("jours", "7"), reseau.ici(), "essai.pilote",
                        "ROLE_TS_PILOTAGE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(3))
                .andExpect(jsonPath("$.lignes[1][0]").value("Soins infirmiers"))
                .andExpect(jsonPath("$.lignes[1][1]").value("GASPE"))
                .andExpect(jsonPath("$.lignes[1][2]").value("RECEPTION_PREMIERE_INTERVENTION"))
                .andExpect(jsonPath("$.lignes[1][3]").value("3"))
                .andExpect(jsonPath("$.lignes[1][4]").value("5.3"))
                .andExpect(jsonPath("$.lignes[1][5]").value("4.0"))
                .andExpect(jsonPath("$.lignes[0][3]").value("0"));

        PortefeuilleRapport ailleurs = new PortefeuilleRapport(maintenant.minus(Duration.ofDays(7)), maintenant,
                "AILLEURS", null);
        assertThat(delais.lignes(reseau.ici().code(), ailleurs))
                .as("un autre territoire n'a aucune demande").isEmpty();
    }
}
