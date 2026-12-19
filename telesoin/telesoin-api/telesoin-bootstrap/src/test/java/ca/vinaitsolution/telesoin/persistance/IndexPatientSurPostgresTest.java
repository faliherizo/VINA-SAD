package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.ConfigurationDesInterfaces;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * L'index patient maître de bout en bout (critères 3.1, 19.7 et 19.9, ADR-0065, Liquibase 109) : un émetteur réel parle
 * MLLP sur le port d'un flux dont le traitement est « index-patient », la base est PostgreSQL. A28 crée le dossier et
 * porte l'identifiant de l'index; A31 met l'identité à jour; A40 propose un doublon que l'équipe fusionne puis défusionne.
 */
@AutoConfigureMockMvc
@DisplayName("Index patient maître sur MLLP et PostgreSQL (ADR-0065, Liquibase 109)")
class IndexPatientSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ICI = ("T-IPM" + UUID.randomUUID().toString().substring(0, 4)).toUpperCase();

    @DynamicPropertySource
    static void flux(DynamicPropertyRegistry proprietes) {
        proprietes.add("telesoin.interfaces.hl7.ecoute", () -> "true");
        proprietes.add("telesoin.interfaces.hl7.taille-maximale", () -> "4096");
        proprietes.add("telesoin.interfaces.hl7.flux[0].code", () -> "ipm-essai");
        proprietes.add("telesoin.interfaces.hl7.flux[0].traitement", () -> "index-patient");
        proprietes.add("telesoin.interfaces.hl7.flux[0].etablissement", () -> ICI);
        proprietes.add("telesoin.interfaces.hl7.flux[0].port", () -> "0");
        proprietes.add("telesoin.interfaces.hl7.flux[0].sources[0]", () -> "IPM_RSS");
        proprietes.add("telesoin.interfaces.index-patient.hote", () -> "127.0.0.1");
        proprietes.add("telesoin.interfaces.index-patient.port", () -> INDEX.port.getLocalPort());
        proprietes.add("telesoin.interfaces.index-patient.delai-secondes", () -> "1");
    }

    /** Un service de clés qui n'enveloppe pas : l'enveloppe est éprouvée sur son bac à sable. */
    @TestConfiguration
    static class ClesDEssai {
        @Bean
        @Primary
        ServiceDeCles serviceDeClesDEssai() {
            return new ServiceDeCles() {
                @Override
                public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
                    return new CleEnveloppee("essai/" + etablissement.code(), cleDeDonnees);
                }

                @Override
                public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
                    return cle.octets();
                }

                @Override
                public String pivoter(IdentifiantEtablissement etablissement) {
                    return "essai/" + etablissement.code();
                }

                @Override
                public void detruire(IdentifiantEtablissement etablissement) {
                    // Rien à détruire : aucune clé n'est créée.
                }
            };
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConfigurationDesInterfaces.EcouteursHl7 ecouteurs;
    private static boolean etablissementInscrit;

    @org.junit.jupiter.api.BeforeEach
    void inscrireLEtablissement() {
        if (!etablissementInscrit) {
            nouvelEtablissement(ICI);
            etablissementInscrit = true;
        }
    }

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

    private static String adt(String evenement, String identifiant, String segments) {
        return "MSH|^~\\&|IPM_RSS|RSS|TELESOIN|" + ICI + "|20270301100000||ADT^" + evenement + "|" + identifiant
                + "|P|2.5\r" + segments;
    }

    private static String pid(String ipm, String nam, String nom) {
        return "PID|1||" + ipm + "^^^IPM^PI" + (nam == null ? "" : "~" + nam + "^^^RAMQ^JHN") + "||" + nom
                + "^Louise||19480312\r";
    }

    /** Envoie chaque message sur une même connexion MLLP et rend les accusés reçus. */
    private List<String> envoyer(byte[] prefixe, String... messages) throws IOException {
        try (Socket connexion = new Socket("127.0.0.1", ecouteurs.ouverts().getFirst().port())) {
            connexion.setSoTimeout(20_000);
            OutputStream sortie = connexion.getOutputStream();
            InputStream entree = connexion.getInputStream();
            sortie.write(prefixe);
            java.util.ArrayList<String> accuses = new java.util.ArrayList<>();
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

    /** Un index simulé : il répond à chaque QBP^Q22 reçu par MLLP, ou se tait si l'identifiant cherché est « MUET ». */
    private static final class IndexSimule implements Runnable {

        private final java.net.ServerSocket port;
        private volatile String pid = "";

        IndexSimule() {
            try {
                port = new java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress());
            } catch (IOException occupe) {
                throw new java.io.UncheckedIOException(occupe);
            }
            Thread.ofVirtual().start(this);
        }

        @Override
        public void run() {
            while (!port.isClosed()) {
                try (Socket connexion = port.accept()) {
                    String recu = accuse(connexion.getInputStream());
                    if (recu.contains("MUET")) {
                        Thread.sleep(3000);
                        continue;
                    }
                    String id = ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7.analyser(recu).entete()
                            .identifiant();
                    String reponse = "MSH|^~\\&|IPM|RSS|TELESOIN||20270301100000||RSP^K22^RSP_K21|R1|P|2.5\rMSA|AA|" + id
                            + "\rQAK|" + id + "|" + (pid.isEmpty() ? "NF" : "OK") + "\r" + pid;
                    connexion.getOutputStream().write(("\u000b" + reponse + "\u001c\r").getBytes(
                            StandardCharsets.UTF_8));
                } catch (IOException | InterruptedException close) {
                    // L'essai suivant rouvre une connexion.
                }
            }
        }
    }

    private static final IndexSimule INDEX = new IndexSimule();

    @Test
    @DisplayName("interrogé à l'inscription : réponse, aucune, muet; la personne retenue est créée une seule fois (US-466)")
    void interroger() throws Exception {
        String nam = nam();
        String ipm = "Q-" + UUID.randomUUID().toString().substring(0, 6);
        String recherche = "{\"nom\":\"Roy\",\"prenom\":\"Jeanne\"}";
        MockHttpServletRequestBuilder chercher = comme(post("/api/registre-usagers/index-patient/recherche"),
                "commis.essai", "ROLE_TS_INSCRIPTION").content(recherche);
        assertThat(lire(chercher).get("personnes")).isEmpty();
        INDEX.pid = pid(ipm, nam, "Roy");
        JsonNode personne = lire(chercher).get("personnes").get(0);
        assertThat(personne.get("issue").asString()).isEqualTo("NOUVEAU");
        String retenue = "{\"identifiant\":\"" + ipm + "\"}";
        assertThat(lire(comme(post("/api/registre-usagers/index-patient/retenue"), "commis.essai",
                "ROLE_TS_INSCRIPTION").content(retenue)).get("creee").asBoolean()).isTrue();
        assertThat(lire(comme(post("/api/registre-usagers/index-patient/retenue"), "commis.essai",
                "ROLE_TS_INSCRIPTION").content(retenue)).get("creee").asBoolean()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from usager where etablissement = ? and nam = ?", Long.class,
                ICI, nam)).isEqualTo(1);
        MockHttpServletResponse muet = mvc.perform(comme(post("/api/registre-usagers/index-patient/recherche"),
                "commis.essai", "ROLE_TS_INSCRIPTION").content("{\"nom\":\"MUET\",\"prenom\":\"X\"}")).andReturn()
                .getResponse();
        assertThat(muet.getStatus()).isEqualTo(503);
        assertThat(muet.getContentAsString(StandardCharsets.UTF_8)).contains("ne répond pas");
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where etablissement = ? and flux = "
                + "'index-patient-interrogation'", Long.class, ICI)).isEqualTo(5);
        assertThat(mvc.perform(comme(post("/api/registre-usagers/index-patient/recherche"), "inf.essai",
                "ROLE_TS_INTERVENANT").content(recherche)).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("A28 crée, A31 met à jour, A40 propose un doublon que l'équipe fusionne puis défusionne")
    void deBoutEnBout() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        String louise = nam();
        String paul = nam();
        List<String> accuses = envoyer(new byte[0],
                adt("A28", "M1-" + suffixe, pid("P1-" + suffixe, louise, "Tremblay")),
                adt("A31", "M2-" + suffixe, pid("P1-" + suffixe, louise, "Tremblay-Côté")),
                adt("A28", "M3-" + suffixe, pid("P2-" + suffixe, paul, "Gagnon")),
                adt("A40", "M4-" + suffixe, pid("P1-" + suffixe, null, "Tremblay-Côté") + "MRG|P2-" + suffixe
                        + "^^^IPM\r"));
        assertThat(accuses).allSatisfy(accuse -> assertThat(accuse).contains("\rMSA|AA|"));
        assertThat(jdbc.queryForObject("select nom from usager where etablissement = ? and nam = ?", String.class, ICI,
                louise)).isEqualTo("Tremblay-Côté");
        assertThat(jdbc.queryForObject("select count(*) from fiche_usager_identifiant_source where etablissement = ? "
                + "and valeur in (?, ?)", Long.class, ICI, "P1-" + suffixe, "P2-" + suffixe)).isEqualTo(2);

        JsonNode doublon = lire(comme(get("/api/registre-usagers/doublons"), "commis.essai", "ROLE_TS_INSCRIPTION"))
                .get(0);
        assertThat(doublon.get("origine").asString()).isEqualTo("FUSION_A40");
        assertThat(doublon.get("conserve").get("nom").asString()).isEqualTo("Tremblay-Côté, Louise");
        String id = doublon.get("identifiant").asString();
        assertThat(lire(comme(post("/api/registre-usagers/doublons/" + id + "/fusion"), "commis.essai",
                "ROLE_TS_INSCRIPTION").content("{\"motif\":\"Même personne à l'index\"}")).get("etat").asString())
                .isEqualTo("FUSIONNE");
        assertThat(lire(comme(post("/api/registre-usagers/doublons/" + id + "/annulation"), "commis.essai",
                "ROLE_TS_INSCRIPTION").content("{\"motif\":\"Jumelles\"}")).get("decisions")).hasSize(2);
        assertThat(lire(comme(get("/api/registre-usagers/doublons?aDecider=false"), "commis.essai",
                "ROLE_TS_INSCRIPTION")).get(0).get("etat").asString()).isEqualTo("ANNULE");
        assertThat(mvc.perform(comme(post("/api/registre-usagers/doublons/" + id + "/ecart"), "commis.essai",
                "ROLE_TS_INSCRIPTION").content("{\"motif\":\"x\"}")).andReturn().getResponse().getStatus())
                .isEqualTo(422);
        assertThatThrownBy(() -> jdbc.update("delete from decision_sur_doublon where etablissement = ?", ICI))
                .hasMessageContaining("ajout seul");
        assertThat(mvc.perform(comme(get("/api/registre-usagers/doublons"), "inf.essai", "ROLE_TS_INTERVENANT"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
