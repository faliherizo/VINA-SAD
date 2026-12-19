package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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
 * Lot I — critères 2.4 et 8.1 à 8.6 du Devis, de bout en bout sur la vraie base (ADR-0047) : le pilotage inscrit
 * une EÉSAD et son entente, l'administration y rattache le compte de Julie, l'équipe oriente la demande de Louise,
 * Julie l'accepte, échange, signale et confirme le service rendu; l'équipe suit et met fin au mandat. Un autre
 * partenaire ne voit rien; la base refuse toute réécriture.
 */
@AutoConfigureMockMvc
@DisplayName("Partenaires, portail et mandats sur PostgreSQL (critères 2.4, 8.1 à 8.6)")
class PartenairesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.partenaires.intervenante";
    private static final String PILOTE = "essai.partenaires.pilote";
    private static final String ADMINISTRATION = "essai.partenaires.admin";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        var reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, PILOTE, "ROLE_TS_PILOTAGE"))) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private UUID premiere(IdentifiantEtablissement ici, String type) throws Exception {
        return UUID.fromString(lire(comme(get("/api/referentiels/" + type), ici, PILOTE, "ROLE_TS_PILOTAGE")).get(0)
                .get("id").asString());
    }

    private UUID usager(IdentifiantEtablissement ici) throws Exception {
        return UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString());
    }

    private static String nam() {
        String debut = "PART%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(candidat -> {
                    try {
                        new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie(candidat);
                        return true;
                    } catch (RuntimeException invalide) {
                        return false;
                    }
                }).findFirst().orElseThrow();
    }

    private void comptePartenaire(IdentifiantEtablissement ici, String compte) {
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", compte, compte, ici.code(),
                compte, LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, 'ROLE_TS_PARTENAIRE')", compte);
    }

    private Map<String, Object> fiche(IdentifiantEtablissement ici, String nom) throws Exception {
        Map<String, Object> fiche = new HashMap<>();
        fiche.put("nom", nom);
        fiche.put("type", valeur(ici, "type-de-partenaire", "EESAD").toString());
        fiche.put("telephone", "418-555-0101");
        fiche.put("courriel", "accueil@eesad.ca");
        fiche.put("territoires", List.of("GASPE"));
        fiche.put("services", List.of(valeur(ici, "service-offert", "SOINS_INFIRMIERS").toString()));
        fiche.put("capacite", 10);
        fiche.put("responsables", List.of(Map.of("nom", "Julie Cyr", "fonction", "Directrice",
                "courriel", "julie@eesad.ca")));
        return fiche;
    }

    /** Une demande de Louise sur les soins infirmiers, portée par l'équipe de l'intervenante. */
    private record Contexte(UUID equipe, UUID demande, UUID soins) {
    }

    private Contexte preparer(IdentifiantEtablissement ici, UUID louise) throws Exception {
        String code = ici.code();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, INTERVENANTE);
        jdbc.update("insert into territoire (code, etablissement, libelle) values ('GASPE', ?, 'RLS de La Côte-de-Gaspé')",
                code);
        UUID soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        UUID demande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, echeance, equipe_id, etat, nature, "
                + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Aide au bain', ?, ?, ?, 'RECUE', 'NOUVELLE', 1)", demande,
                code, louise, soins, premiere(ici, "provenance-de-demande"), premiere(ici, "priorite-de-demande"),
                LocalDateTime.now(ZoneOffset.UTC).minusDays(3), LocalDateTime.now(ZoneOffset.UTC).plusDays(2), equipe);
        return new Contexte(equipe, demande, soins);
    }

    /** Une occurrence planifiée pour demain sur la demande, puis passée d'une heure. */
    private UUID occurrence(IdentifiantEtablissement ici, UUID louise, Contexte contexte, Instant debut) throws Exception {
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, demande_service_id, creee_par, creee_a) values "
                + "(?, ?, ?, ?, ?, ?, ?, '12, rue des Érables', 60, '00:00', '23:59', ?, ?, ?, ?)", intervention,
                ici.code(), contexte.equipe(), louise, contexte.soins(),
                valeur(ici, "mode-d-intervention", "VISITE_A_DOMICILE"),
                valeur(ici, "priorite-d-intervention", "REGULIERE"), LocalDate.ofInstant(debut, FUSEAU),
                contexte.demande(), PILOTE, LocalDateTime.ofInstant(debut.minus(7, ChronoUnit.DAYS), ZoneOffset.UTC));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence, intervention,
                ici.code(), contexte.equipe(), louise, LocalDate.ofInstant(debut, FUSEAU),
                LocalDateTime.ofInstant(debut, ZoneOffset.UTC),
                LocalDateTime.ofInstant(debut.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        return occurrence;
    }

    @Test
    @DisplayName("8.1 à 8.6, 2.4 — répertoire, orientation, mandat, échanges, confirmation, fin; ajout seul")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Contexte contexte = preparer(ici, louise);
        comptePartenaire(ici, "essai.julie");
        comptePartenaire(ici, "essai.autre");

        // 8.1 : le pilotage inscrit le partenaire et son entente.
        JsonNode inscrit = lire(comme(post("/api/partenaires"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, "EÉSAD de la Côte"))));
        String eesad = inscrit.get("partenaire").get("identifiant").asString();
        assertThat(inscrit.get("partenaire").get("fiche").get("territoires").get(0).get("libelle").asString())
                .isEqualTo("RLS de La Côte-de-Gaspé");
        Map<String, Object> entente = Map.of("reference", "C-2027-01", "services",
                List.of(contexte.soins().toString()), "debut", LocalDate.now(FUSEAU).minusDays(30).toString());
        mvc.perform(comme(post("/api/partenaires/" + eesad + "/ententes"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(entente))).andExpect(status().isCreated());
        Map<String, Object> suspendu = fiche(ici, "EÉSAD de la Côte");
        suspendu.put("statut", "SUSPENDU");
        suspendu.put("motif", "Vérification");
        lire(comme(post("/api/partenaires/" + eesad + "/versions"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(suspendu)));
        JsonNode reactive = lire(comme(post("/api/partenaires/" + eesad + "/versions"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, "EÉSAD de la Côte"))));
        assertThat(reactive.get("versions")).hasSize(3);
        assertThat(reactive.get("partenaire").get("servicesCouverts")).hasSize(1);

        // 8.3 (ADR-0141) : un type non réglé refuse tout compte; l'administration ouvre le type EÉSAD.
        mvc.perform(comme(post("/api/partenaires/" + eesad + "/comptes"), ici, ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content("{\"compte\":\"essai.julie\"}")).andExpect(status().isUnprocessableEntity());
        lire(comme(post(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.ADRESSE.formatted(valeur(ici,
                "type-de-partenaire", "EESAD"))), ici, ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.corps(jdbc, ici.code())));

        // 8.2 : l'administration rattache Julie; un second partenaire reçoit l'autre compte.
        mvc.perform(comme(post("/api/partenaires/" + eesad + "/comptes"), ici, ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content("{\"compte\":\"essai.julie\"}")).andExpect(status().isCreated());
        String autre = lire(comme(post("/api/partenaires"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, "Autre EÉSAD")))).get("partenaire").get("identifiant").asString();
        mvc.perform(comme(post("/api/partenaires/" + autre + "/comptes"), ici, ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content("{\"compte\":\"essai.autre\"}")).andExpect(status().isCreated());
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, "essai.julie");
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, "essai.autre");

        // 2.4 : l'équipe oriente la demande vers l'EÉSAD; Julie l'accepte.
        JsonNode orientee = lire(comme(post("/api/demandes/" + contexte.demande() + "/orientations"), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of("partenaire", eesad,
                "motif", "Aide au bain par l'EÉSAD"))));
        assertThat(orientee.get("typeDeDestinataire").asString()).isEqualTo("PARTENAIRE");
        assertThat(orientee.get("partenaire").get("nom").asString()).isEqualTo("EÉSAD de la Côte");
        String orientation = orientee.get("identifiant").asString();
        JsonNode portail = lire(comme(get("/api/portail-partenaire"), ici, "essai.julie", "ROLE_TS_PARTENAIRE"));
        assertThat(portail.get("orientations").get(0).get("nomUsager").asString()).contains("Tremblay");
        assertThat(portail.get("avis").get(0).get("nature").asString()).isEqualTo("NOUVELLE_DEMANDE");
        mvc.perform(comme(post("/api/portail-partenaire/orientations/" + orientation + "/reponse"), ici, "essai.autre",
                "ROLE_TS_PARTENAIRE").content("{\"statut\":\"ACCEPTEE\"}")).andExpect(status().isNotFound());
        JsonNode accepte = lire(comme(post("/api/portail-partenaire/orientations/" + orientation + "/reponse"), ici,
                "essai.julie", "ROLE_TS_PARTENAIRE").content("{\"statut\":\"ACCEPTEE\"}"));
        String mandat = accepte.get("mandats").get(0).get("identifiant").asString();

        // 8.4, 8.5 : échanges, signalement, prise en charge.
        lire(comme(post("/api/portail-partenaire/orientations/" + orientation + "/commentaires"), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE").content("{\"texte\":\"Nous commençons lundi.\"}"));
        lire(comme(post("/api/portail-partenaire/mandats/" + mandat + "/messages"), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE").content("{\"texte\":\"Première visite faite.\"}"));
        mvc.perform(comme(post("/api/portail-partenaire/mandats/" + mandat + "/signalements"), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE").content(JSON.writeValueAsString(Map.of("nature",
                valeur(ici, "nature-de-signalement-partenaire", "ECART").toString(), "description", "Usager absent"))))
                .andExpect(status().isCreated());
        JsonNode suivis = lire(comme(get("/api/mandats-partenaires"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT"));
        assertThat(suivis).hasSize(1);
        assertThat(suivis.get(0).get("messages").get(0).get("cote").asString()).isEqualTo("PARTENAIRE");
        String signalement = suivis.get(0).get("signalements").get(0).get("identifiant").asString();
        lire(comme(post("/api/mandats-partenaires/signalements/" + signalement + "/prise-en-charge"), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content("{\"suite\":\"Appel à la fille\"}"));
        lire(comme(post("/api/mandats-partenaires/" + mandat + "/messages"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")
                .content("{\"texte\":\"Merci.\"}"));
        mvc.perform(comme(get("/api/portail-partenaire"), ici, "essai.autre", "ROLE_TS_PARTENAIRE"))
                .andExpect(status().isOk());
        assertThat(lire(comme(get("/api/portail-partenaire"), ici, "essai.autre", "ROLE_TS_PARTENAIRE"))
                .get("mandats")).isEmpty();

        // 8.5 : Julie confirme le service rendu sur une occurrence de la demande mandatée. Le mandat accepté à
        // l'instant ne couvre que ce qui vient; un mandat confié hier, écrit comme l'acceptation l'aurait fait,
        // couvre la visite d'il y a deux heures.
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, "
                + "orientation_id, demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) "
                + "select ?, etablissement, partenaire_id, entente_id, ?, demande_id, usager_id, equipe_id, "
                + "service_valeur_id, accepte_par, ? from mandat_partenaire where identifiant = ?", UUID.randomUUID(),
                UUID.randomUUID(), LocalDateTime.now(ZoneOffset.UTC).minusDays(1), UUID.fromString(mandat));
        Instant debut = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        UUID occurrence = occurrence(ici, louise, contexte, debut);
        JsonNode aConfirmer = lire(comme(get("/api/services-rendus/partenaire/occurrences"), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE"));
        assertThat(aConfirmer.findValuesAsString("occurrence")).contains(occurrence.toString());
        LocalDateTime local = LocalDateTime.ofInstant(debut, FUSEAU);
        Map<String, Object> constat = new HashMap<>(Map.of("mode", "PAR_LE_PARTENAIRE",
                "statut", valeur(ici, "statut-de-realisation", "REALISE").toString(),
                "debut", local.toString(), "fin", local.plusMinutes(50).toString()));
        mvc.perform(comme(post("/api/services-rendus/occurrences/" + occurrence), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE").content(JSON.writeValueAsString(constat))).andExpect(status().isCreated());
        mvc.perform(comme(get("/api/services-rendus/occurrences/" + occurrence), ici, "essai.autre",
                "ROLE_TS_PARTENAIRE")).andExpect(status().isNotFound());

        // Fin du mandat; plus rien ne s'y écrit.
        lire(comme(post("/api/mandats-partenaires/" + mandat + "/fin"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")
                .content("{\"motif\":\"Service terminé\"}"));
        mvc.perform(comme(post("/api/portail-partenaire/mandats/" + mandat + "/messages"), ici, "essai.julie",
                "ROLE_TS_PARTENAIRE").content("{\"texte\":\"x\"}")).andExpect(status().isUnprocessableEntity());
        String rattachement = lire(comme(get("/api/partenaires/" + eesad), ici, PILOTE, "ROLE_TS_PILOTAGE"))
                .get("comptes").get(0).get("identifiant").asString();
        lire(comme(post("/api/partenaires/" + eesad + "/comptes/" + rattachement + "/retrait"), ici, ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content("{\"motif\":\"Départ\"}"));
        mvc.perform(comme(get("/api/portail-partenaire"), ici, "essai.julie", "ROLE_TS_PARTENAIRE"))
                .andExpect(status().isForbidden());

        // La base refuse toute réécriture.
        assertThatThrownBy(() -> jdbc.update("update partenaire_version set nom = 'réécrit' where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from mandat_message where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update mandat_partenaire set motif_fin = 'autre' where etablissement = ?",
                ici.code())).hasMessageContaining("une seule fois");
        assertThatThrownBy(() -> jdbc.update("update demande_orientation set destinataire_partenaire = ? "
                + "where identifiant = ?", UUID.randomUUID(), UUID.fromString(orientation)))
                .hasMessageContaining("une seule réponse");
    }

    /** Inscrit un partenaire EÉSAD et son entente, y rattache ce compte; rend son identifiant. */
    private String partenaireRattache(IdentifiantEtablissement ici, Contexte contexte, String nom, String compte)
            throws Exception {
        String partenaire = lire(comme(post("/api/partenaires"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, nom)))).get("partenaire").get("identifiant").asString();
        mvc.perform(comme(post("/api/partenaires/" + partenaire + "/ententes"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("reference", "C-" + compte, "services",
                        List.of(contexte.soins().toString()), "debut", LocalDate.now(FUSEAU).minusDays(30).toString()))))
                .andExpect(status().isCreated());
        mvc.perform(comme(post("/api/partenaires/" + partenaire + "/comptes"), ici, ADMINISTRATION,
                "ROLE_TS_ADMINISTRATION").content(JSON.writeValueAsString(Map.of("compte", compte))))
                .andExpect(status().isCreated());
        ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.secondFacteurActif(jdbc, compte);
        return partenaire;
    }

    /** L'équipe oriente la demande vers le partenaire, dont le compte accepte; rend le mandat confié. */
    private String confier(IdentifiantEtablissement ici, UUID demande, String partenaire, String compte)
            throws Exception {
        String orientation = lire(comme(post("/api/demandes/" + demande + "/orientations"), ici, INTERVENANTE,
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of("partenaire", partenaire,
                "motif", "Aide au bain")))).get("identifiant").asString();
        return lire(comme(post("/api/portail-partenaire/orientations/" + orientation + "/reponse"), ici, compte,
                "ROLE_TS_PARTENAIRE").content("{\"statut\":\"ACCEPTEE\"}")).get("mandats").get(0).get("identifiant")
                .asString();
    }

    private void prioriser(IdentifiantEtablissement ici, UUID demande, UUID priorite) throws Exception {
        lire(comme(post("/api/demandes/" + demande + "/priorite"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("priorite", priorite.toString(), "motif", "Chute"))));
    }

    /** Les avis du portail de ce compte, hors fins d'entente et échéances à venir : les modifications seules. */
    private List<JsonNode> modifications(IdentifiantEtablissement ici, String compte) throws Exception {
        List<JsonNode> avis = new java.util.ArrayList<>();
        lire(comme(get("/api/portail-partenaire"), ici, compte, "ROLE_TS_PARTENAIRE")).get("avis").forEach(avis::add);
        return avis.stream().filter(un -> !List.of("FIN_D_ENTENTE", "ECHEANCE_DE_LA_DEMANDE")
                .contains(un.get("nature").asString())).toList();
    }

    @Test
    @DisplayName("US-617, 8.6 et 8.3 — chaque partenaire est avisé des modifications de ses mandats, et d'elles seules")
    void avisDesModifications() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = usager(ici);
        Contexte contexte = preparer(ici, louise);
        comptePartenaire(ici, "essai.avis.julie");
        comptePartenaire(ici, "essai.avis.autre");
        lire(comme(post(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.ADRESSE.formatted(valeur(ici,
                "type-de-partenaire", "EESAD"))), ici, ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content(ca.vinaitsolution.telesoin.ReglesOuvertesDEssai.corps(jdbc, ici.code())));
        String eesad = partenaireRattache(ici, contexte, "EÉSAD de la Côte", "essai.avis.julie");
        String autre = partenaireRattache(ici, contexte, "Autre EÉSAD", "essai.avis.autre");
        UUID autreDemande = UUID.randomUUID();
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, version_du_cycle) "
                + "select ?, etablissement, usager_id, service_valeur_id, provenance_valeur_id, priorite_valeur_id, "
                + "'Repas', recue_a, equipe_id, etat, nature, version_du_cycle from demande_service where identifiant = ?",
                autreDemande, contexte.demande());
        String mandat = confier(ici, contexte.demande(), eesad, "essai.avis.julie");
        String mandatDeLAutre = confier(ici, autreDemande, autre, "essai.avis.autre");
        JsonNode priorites = lire(comme(get("/api/referentiels/priorite-de-demande"), ici, PILOTE, "ROLE_TS_PILOTAGE"));
        UUID autrePriorite = UUID.fromString(priorites.get(1).get("id").asString());

        prioriser(ici, contexte.demande(), autrePriorite);
        prioriser(ici, autreDemande, autrePriorite);
        String service = lire(comme(post("/api/portail-partenaire/mandats/" + mandat + "/services-declares"), ici,
                "essai.avis.julie", "ROLE_TS_PARTENAIRE").content(JSON.writeValueAsString(Map.of("rendu",
                LocalDate.now(FUSEAU).toString(), "dureeEnMinutes", 30, "description", "Aide au bain"))))
                .get(0).get("identifiant").asString();
        lire(comme(post("/api/mandats-partenaires/" + mandat + "/services-declares/" + service + "/decision"), ici,
                INTERVENANTE, "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of("reconnu", false,
                "motif", "Aucune visite ce jour-là"))));

        List<JsonNode> deJulie = modifications(ici, "essai.avis.julie");
        assertThat(deJulie).extracting(un -> un.get("nature").asString()).containsExactly("SERVICE_DECLARE_CONTESTE",
                "PRIORITE_DE_LA_DEMANDE_MODIFIEE");
        assertThat(deJulie).extracting(un -> un.get("reference").asString()).containsOnly(mandat);
        assertThat(deJulie.getFirst().get("libelle").asString()).isEqualTo("Service déclaré contesté par l'établissement");
        List<JsonNode> deLAutre = modifications(ici, "essai.avis.autre");
        assertThat(deLAutre).extracting(un -> un.get("nature").asString())
                .containsExactly("PRIORITE_DE_LA_DEMANDE_MODIFIEE");
        assertThat(deLAutre).extracting(un -> un.get("reference").asString()).containsOnly(mandatDeLAutre);
    }

    @Test
    @DisplayName("hors de l'établissement, sans permission ou sans rattachement, rien ne se lit ni ne s'écrit")
    void cloisonne() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        preparer(ici, usager(ici));
        String eesad = lire(comme(post("/api/partenaires"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche(ici, "EÉSAD")))).get("partenaire").get("identifiant").asString();

        mvc.perform(comme(get("/api/partenaires/" + eesad), ailleurs, PILOTE, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound());
        mvc.perform(comme(post("/api/partenaires"), ici, INTERVENANTE, "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(fiche(ici, "X")))).andExpect(status().isForbidden());
        mvc.perform(comme(get("/api/portail-partenaire"), ici, "essai.inconnu", "ROLE_TS_PARTENAIRE"))
                .andExpect(status().isForbidden());
        mvc.perform(comme(get("/api/mandats-partenaires"), ici, "essai.julie", "ROLE_TS_PARTENAIRE"))
                .andExpect(status().isForbidden());
        Map<String, Object> sansTerritoire = fiche(ici, "Y");
        sansTerritoire.put("territoires", List.of());
        mvc.perform(comme(post("/api/partenaires"), ici, PILOTE, "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(sansTerritoire))).andExpect(status().isUnprocessableEntity());
    }
}
