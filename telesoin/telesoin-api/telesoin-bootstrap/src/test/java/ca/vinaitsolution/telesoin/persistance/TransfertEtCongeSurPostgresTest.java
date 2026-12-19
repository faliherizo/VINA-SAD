package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.ConfigurationDesInterfaces;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-621 (critère 19.9 réécrit par l'addenda no 3, ADR-0232, Liquibase 330) : transfert (A02), congé temporaire (A21,
 * A22) et leurs annulations reçus de bout en bout — un émetteur réel parle MLLP, la base est PostgreSQL, l'équipe lit
 * les alertes par l'API. Un établissement et un flux propres, pour ne rien compter dans les essais d'ADR-0063.
 */
@AutoConfigureMockMvc
@Import(InterfacesHl7SurPostgresTest.ClesDEssai.class)
@DisplayName("Transfert et congé temporaire par ADT sur MLLP et PostgreSQL (US-621, Liquibase 330)")
class TransfertEtCongeSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ICI = ("T-621" + UUID.randomUUID().toString().substring(0, 4)).toUpperCase();
    private static final String PILOTE = "ROLE_TS_PILOTAGE";

    @DynamicPropertySource
    static void flux(DynamicPropertyRegistry proprietes) {
        proprietes.add("telesoin.interfaces.hl7.ecoute", () -> "true");
        proprietes.add("telesoin.interfaces.hl7.taille-maximale", () -> "4096");
        proprietes.add("telesoin.interfaces.hl7.flux[0].code", () -> "adt-us621");
        proprietes.add("telesoin.interfaces.hl7.flux[0].etablissement", () -> ICI);
        proprietes.add("telesoin.interfaces.hl7.flux[0].port", () -> "0");
        proprietes.add("telesoin.interfaces.hl7.flux[0].sources[0]", () -> "DCI_CHU");
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConfigurationDesInterfaces.EcouteursHl7 ecouteurs;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ICI)
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private static String nam() {
        String debut = "HLTR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String systemeIclsc() throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/systeme-source"), "inf.essai",
                "ROLE_TS_INTERVENANT"))) {
            if ("ICLSC".equals(valeur.get("code").asString())) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("système source ICLSC absent des semences");
    }

    /** Un usager inscrit, qui porte cet identifiant I-CLSC à sa fiche. */
    private String usagerPortant(String identifiantIclsc) throws Exception {
        String usager = lire(comme(post("/api/registre-usagers"), "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asString();
        lire(comme(put("/api/registre-usagers/{id}/fiche", usager), "inf.essai", "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("version", 0, "identifiantsSources",
                        List.of(Map.of("systeme", systemeIclsc(), "valeur", identifiantIclsc))))));
        return usager;
    }

    /** Un ADT de ce patient : classe et type de patient (PV1-2, PV1-18), séjour (PV1-19). */
    private static String adt(String evenement, String identifiant, String patient, String type) {
        return "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|" + ICI + "|20261124083000||ADT^" + evenement + "|" + identifiant
                + "|P|2.5\rEVN|" + evenement + "|20261124083000\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|I"
                + "|".repeat(16) + type + "|V-1\r";
    }

    /** Envoie chaque message sur une même connexion MLLP et rend les accusés reçus. */
    private List<String> envoyer(String... messages) throws IOException {
        try (Socket connexion = new Socket("127.0.0.1", ecouteurs.ouverts().getFirst().port())) {
            connexion.setSoTimeout(20_000);
            OutputStream sortie = connexion.getOutputStream();
            InputStream entree = connexion.getInputStream();
            List<String> accuses = new ArrayList<>();
            for (String message : messages) {
                sortie.write(0x0B);
                sortie.write(message.getBytes(StandardCharsets.UTF_8));
                sortie.write(new byte[] {0x1C, 0x0D});
                sortie.flush();
                accuses.add(accuse(entree));
            }
            return accuses;
        }
    }

    private static String accuse(InputStream entree) throws IOException {
        assertThat(entree.read()).isEqualTo(0x0B);
        ByteArrayOutputStream lu = new ByteArrayOutputStream();
        for (int octet = entree.read(); octet != 0x1C; octet = entree.read()) {
            lu.write(octet);
        }
        assertThat(entree.read()).isEqualTo(0x0D);
        return lu.toString(StandardCharsets.UTF_8);
    }

    private List<String> natures(String usager) {
        return jdbc.queryForList("select nature from changement_de_situation where etablissement = ? and usager_id = ? "
                + "order by signale_le, nature", String.class, ICI, UUID.fromString(usager));
    }

    @Test
    @DisplayName("A01, A02 d'unité, A02 vers l'hébergement, A21, A22 puis A52 : accusés, alertes, annulation, refus")
    void deBoutEnBout() throws Exception {
        nouvelEtablissement(ICI);
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        String patient = "R-21-" + suffixe;
        String louise = usagerPortant(patient);

        List<String> accuses = envoyer(adt("A01", "T1-" + suffixe, patient, ""), adt("A02", "T2-" + suffixe, patient,
                ""), adt("A02", "T3-" + suffixe, patient, "CHSLD"), adt("A21", "T4-" + suffixe, patient, ""),
                adt("A22", "T5-" + suffixe, patient, ""), adt("A52", "T6-" + suffixe, patient, ""),
                adt("A53", "T7-" + suffixe, "R-99-" + suffixe, ""), adt("A05", "T8-" + suffixe, patient, ""));
        assertThat(accuses.subList(0, 6)).allSatisfy(accuse -> assertThat(accuse).contains("MSA|AA|"));
        assertThat(accuses.get(6)).contains("MSA|AE|T7-" + suffixe).contains("204^Unknown key identifier");
        assertThat(accuses.get(7)).contains("MSA|AR|T8-" + suffixe).contains("200^Unsupported message type");

        assertThat(natures(louise)).containsExactlyInAnyOrder("HOSPITALISATION", "HEBERGEMENT", "CONGE_TEMPORAIRE",
                "RETOUR_DE_CONGE");
        assertThat(jdbc.queryForObject("select description from traitement_de_message t join message_d_interface m "
                + "on m.identifiant = t.message_id where m.etablissement = ? and m.identifiant_de_message = ?",
                String.class, ICI, "T2-" + suffixe)).startsWith("Transfert sans nouvelle incidence");

        JsonNode aDecider = lire(comme(get("/api/interfaces/changements-de-situation"), "pil.essai", PILOTE));
        assertThat(aDecider).hasSize(4);
        JsonNode conge = trouver(aDecider, "CONGE_TEMPORAIRE");
        assertThat(conge.get("libelleNature").asString()).isEqualTo("Départ en congé temporaire");
        assertThat(conge.get("proposeUneSuspension").asBoolean()).isTrue();
        assertThat(conge.get("annulation").get("source").asString()).isEqualTo("DCI_CHU");
        JsonNode retour = trouver(aDecider, "RETOUR_DE_CONGE");
        assertThat(retour.get("libelleNature").asString()).isEqualTo("Retour de congé temporaire");
        assertThat(retour.get("proposeUneSuspension").asBoolean()).isFalse();
        assertThat(retour.path("annulation").isNull() || retour.path("annulation").isMissingNode()).isTrue();

        assertThatThrownBy(() -> jdbc.update("insert into changement_de_situation (identifiant, etablissement, "
                + "usager_id, nature, survenue, message_id, source, signale_le, sejour) select ?, etablissement, "
                + "usager_id, 'EN_VOYAGE', survenue, message_id, source, signale_le, sejour from "
                + "changement_de_situation where etablissement = ? limit 1", UUID.randomUUID(), ICI))
                .hasMessageContaining("ck_changement_de_situation_nature");
    }

    private static JsonNode trouver(JsonNode vues, String nature) {
        for (JsonNode vue : vues) {
            if (nature.equals(vue.get("nature").asString())) {
                return vue;
            }
        }
        throw new AssertionError("aucune alerte " + nature);
    }
}
