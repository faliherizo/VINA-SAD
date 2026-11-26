package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * La facturation des prestataires de bout en bout (critère 9.1, ADR-0067, Liquibase 111), sur PostgreSQL : un tarif
 * d'entente, un mandat et un service réalisé; une facture importée dont une ligne concorde et une autre n'a pas été
 * réalisée; sa contestation motivée; une seconde facture qui refacture la même ligne est en double; tout en ajout seul.
 */
@AutoConfigureMockMvc
@DisplayName("Facturation des prestataires sur PostgreSQL (critère 9.1, Liquibase 111)")
class FacturationSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures servicesFactures;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private UUID valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, "pil.essai", "ROLE_TS_PILOTAGE"))) {
            if (valeur.get("code").asText().equals(code)) {
                return UUID.fromString(valeur.get("id").asText());
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private static String nam() {
        String debut = "FATR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("US-469 : grille CSV essayée à blanc, refus ligne par ligne, versions datées en ajout seul")
    void grilles() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        UUID soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        Map<String, Object> fiche = new HashMap<>(Map.of("nom", "EÉSAD des Monts", "type",
                valeur(ici, "type-de-partenaire", "EESAD").toString(), "telephone", "418-555-0102", "courriel",
                "accueil@eesad.ca", "territoires", List.of("GASPE"), "services", List.of(soins.toString()),
                "capacite", 10, "responsables", List.of(Map.of("nom", "Julie Cyr", "fonction", "Directrice",
                        "courriel", "julie@eesad.ca"))));
        UUID eesad = UUID.fromString(lire(comme(post("/api/partenaires"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche))).get("partenaire").get("identifiant").asText());
        lire(comme(post("/api/partenaires/" + eesad + "/ententes"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("reference", "E-2027", "services", List.of(soins.toString()),
                        "debut", "2027-01-01"))));
        String adresse = "/api/facturation/partenaires/" + eesad + "/grilles";
        String fautive = "reference;service;unite;prix;du;au\nE-2027;SOINS_INFIRMIERS;HEURE;45;2027-01-01;\n"
                + "E-9;SOINS_INFIRMIERS;JOUR;0;hier;\n";
        JsonNode essai = lire(comme(post(adresse + "/essai"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("contenu", fautive))));
        assertThat(essai.get("acceptees").asInt()).isEqualTo(1);
        assertThat(essai.get("refus").get(0).get("ligne").asInt()).isEqualTo(3);
        assertThat(mvc.perform(comme(post(adresse), ici, "pil.essai", "ROLE_TS_PILOTAGE").content(
                JSON.writeValueAsString(Map.of("contenu", fautive, "motif", "Grille 2027")))).andReturn()
                .getResponse().getStatus()).isEqualTo(422);
        String bonne = "reference;service;unite;prix;du;au\nE-2027;SOINS_INFIRMIERS;HEURE;45;2027-01-01;\n";
        assertThat(lire(comme(post(adresse), ici, "pil.essai", "ROLE_TS_PILOTAGE").content(JSON.writeValueAsString(
                Map.of("contenu", bonne, "motif", "Grille 2027")))).get("numero").asInt()).isEqualTo(1);
        assertThat(lire(comme(post(adresse), ici, "pil.essai", "ROLE_TS_PILOTAGE").content(JSON.writeValueAsString(
                Map.of("contenu", bonne.replace(";45;2027-01-01", ";50;2027-03-01"), "motif", "Indexation"))))
                .get("numero").asInt()).isEqualTo(2);
        assertThat(lire(comme(get(adresse), ici, "pil.essai", "ROLE_TS_PILOTAGE"))).hasSize(2);
        assertThat(lire(comme(get("/api/facturation/partenaires/" + eesad + "/tarifs"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).hasSize(2);
        assertThat(jdbc.queryForObject("select count(*) from tarif_de_grille where etablissement = ?", Long.class,
                ici.code())).isEqualTo(2);
        assertThatThrownBy(() -> jdbc.update("delete from grille_tarifaire where etablissement = ?", ici.code()))
                .hasMessageContaining("immuable");
        assertThat(mvc.perform(comme(get(adresse), ici, "inf.essai", "ROLE_TS_INTERVENANT")).andReturn().getResponse()
                .getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("tarif, import, rapprochement ligne à ligne, contestation, doublon d'une facture à l'autre")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        String nam = nam();
        UUID louise = UUID.fromString(lire(comme(post("/api/registre-usagers"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("nam", nam, "nom", "Tremblay",
                "prenom", "Louise", "dateDeNaissance", "1948-03-12")))).get("identifiant").asText());
        UUID soins = valeur(ici, "service-offert", "SOINS_INFIRMIERS");
        Map<String, Object> fiche = new HashMap<>(Map.of("nom", "EÉSAD de la Côte", "type",
                valeur(ici, "type-de-partenaire", "EESAD").toString(), "telephone", "418-555-0101", "courriel",
                "accueil@eesad.ca", "territoires", List.of("GASPE"), "services", List.of(soins.toString()),
                "capacite", 10, "responsables", List.of(Map.of("nom", "Julie Cyr", "fonction", "Directrice",
                        "courriel", "julie@eesad.ca"))));
        UUID eesad = UUID.fromString(lire(comme(post("/api/partenaires"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(fiche))).get("partenaire").get("identifiant").asText());
        LocalDate jour = LocalDate.now(FUSEAU).minusDays(3);
        lire(comme(post("/api/partenaires/" + eesad + "/ententes"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("reference", "E-2027", "services", List.of(soins.toString()),
                        "debut", jour.minusDays(30).toString()))));
        UUID entente = jdbc.queryForObject("select identifiant from entente_partenaire where partenaire_id = ?",
                UUID.class, eesad);
        JsonNode tarif = lire(comme(post("/api/facturation/partenaires/" + eesad + "/tarifs"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content(JSON.writeValueAsString(Map.of("entente", entente.toString(), "service",
                soins.toString(), "unite", "HEURE", "prixEnCents", 4_000, "du", jour.minusDays(30).toString()))));
        assertThat(tarif.get("prixEnCents").asLong()).isEqualTo(4_000);
        assertThat(lire(comme(get("/api/facturation/partenaires/" + eesad + "/tarifs"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).hasSize(1);

        Timestamp confie = Timestamp.from(jour.minusDays(10).atStartOfDay(FUSEAU).toInstant());
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, orientation_id, "
                + "demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) values (?, ?, ?, ?, ?, ?, "
                + "?, ?, ?, 'julie', ?)", UUID.randomUUID(), ici.code(), eesad, entente, UUID.randomUUID(),
                UUID.randomUUID(), louise, UUID.randomUUID(), soins, confie);
        UUID service = UUID.randomUUID();
        jdbc.update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, occurrence_id, "
                + "intervention_id) values (?, ?, ?, ?, ?, ?)", service, ici.code(), louise, UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID());
        Timestamp debut = Timestamp.valueOf(jour.atTime(9, 0));
        jdbc.update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, usager_id, numero, "
                + "statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, lieu, auteur, signee_a, "
                + "mecanisme) values (?, ?, ?, ?, 1, ?, 'REALISE', ?, ?, ?, 90, 'Domicile', 'julie', ?, "
                + "'PAR_L_INTERVENANT')", UUID.randomUUID(), service, ici.code(), louise,
                valeur(ici, "statut-de-realisation", "REALISE"), soins, debut, Timestamp.valueOf(jour.atTime(10, 30)),
                debut);

        String lignes = "nam;date;service;quantite;montant\n" + nam + ";" + jour + ";SOINS_INFIRMIERS;1,5;60,00\n"
                + nam + ";" + jour.plusDays(1) + ";SOINS_INFIRMIERS;1;40\n";
        JsonNode facture = lire(comme(post("/api/facturation/factures"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("partenaire", eesad.toString(), "numero", "F-1", "du",
                        jour.minusDays(1).toString(), "au", jour.plusDays(2).toString(), "fichier", lignes.getBytes(StandardCharsets.UTF_8)))));
        assertThat(facture.get("montantEnCents").asLong()).isEqualTo(10_000);
        assertThat(facture.get("detail").get(0).get("ecarts")).isEmpty();
        assertThat(facture.get("detail").get(1).get("ecarts").get(0).asText()).isEqualTo("NON_REALISE");
        String id = facture.get("identifiant").asText();
        assertThat(lire(comme(post("/api/facturation/factures/" + id + "/decision"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content("{\"issue\":\"CONTESTEE\",\"motif\":\"Visite non réalisée\"}"))
                .get("decision").asText()).isEqualTo("CONTESTEE");
        assertThat(lire(comme(get("/api/facturation/factures/" + id), ici, "pil.essai", "ROLE_TS_PILOTAGE"))
                .get("motif").asText()).isEqualTo("Visite non réalisée");

        JsonNode seconde = lire(comme(post("/api/facturation/factures"), ici, "pil.essai", "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("partenaire", eesad.toString(), "numero", "F-2", "du",
                        jour.minusDays(1).toString(), "au", jour.plusDays(2).toString(), "fichier",
                        ("nam;date;service;quantite;montant\n" + nam + ";" + jour + ";SOINS_INFIRMIERS;1,5;60\n")
                                .getBytes(StandardCharsets.UTF_8)))));
        assertThat(seconde.get("detail").get(0).get("ecarts").get(0).asText()).isEqualTo("EN_DOUBLE");
        assertThat(lire(comme(get("/api/facturation/factures?partenaire=" + eesad), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).hasSize(2);
        List<ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture> facturees = servicesFactures.du(
                new ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation("pil.essai", ici, java.util.Set.of(),
                        java.util.Set.of()), jour, jour.plusDays(1));
        assertThat(facturees).as("lignes lues pour la file des écarts (critère 7.4, ADR-0071)").hasSize(3);
        assertThat(facturees.getFirst()).satisfies(premiere -> {
            assertThat(premiere.facture()).isEqualTo("F-1");
            assertThat(premiere.prestataire()).isEqualTo("EÉSAD de la Côte");
            assertThat(premiere.usager()).map(usager -> usager.valeur()).contains(louise);
            assertThat(premiere.service()).map(valeur -> valeur.valeur()).contains(soins);
            assertThat(premiere.concorde()).isTrue();
        });
        assertThat(facturees.get(1).ecarts()).containsExactly("Service déjà facturé pour cet usager et ce jour");
        assertThat(facturees.get(2).jour()).isEqualTo(jour.plusDays(1));
        assertThat(facturees.get(2).ecarts()).containsExactly("Aucun service réalisé pour cet usager, ce service et ce jour");
        assertThat(servicesFactures.du(new ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation("autre",
                nouvelEtablissement(), java.util.Set.of(), java.util.Set.of()), jour, jour.plusDays(1))).isEmpty();
        assertThatThrownBy(() -> jdbc.update("update ligne_de_facture set montant_en_cents = 1 where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThat(mvc.perform(comme(get("/api/facturation/factures"), ici, "inf.essai", "ROLE_TS_INTERVENANT"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
