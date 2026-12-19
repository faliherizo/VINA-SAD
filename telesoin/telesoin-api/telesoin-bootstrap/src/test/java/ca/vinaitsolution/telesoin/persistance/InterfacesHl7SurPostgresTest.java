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
 * Le moteur d'interface HL7 v2 de bout en bout (critères 19.3 à 19.6, 19.12 et 5.4, ADR-0063, Liquibase 107) : un
 * émetteur réel parle MLLP sur un port ouvert par l'application, la base est PostgreSQL. Un ADT d'hospitalisation
 * devient une alerte; le même message réémis est un doublon; un usager inconnu se reprend une fois porté à la fiche;
 * l'équipe décide; le journal est en ajout seul et son contenu chiffré.
 */
@AutoConfigureMockMvc
@DisplayName("Interfaces HL7 v2 sur MLLP et PostgreSQL (ADR-0063, Liquibase 107)")
class InterfacesHl7SurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ICI = ("T-HL7" + UUID.randomUUID().toString().substring(0, 4)).toUpperCase();

    @DynamicPropertySource
    static void flux(DynamicPropertyRegistry proprietes) {
        proprietes.add("telesoin.interfaces.hl7.ecoute", () -> "true");
        proprietes.add("telesoin.interfaces.hl7.taille-maximale", () -> "4096");
        proprietes.add("telesoin.interfaces.hl7.flux[0].code", () -> "adt-essai");
        proprietes.add("telesoin.interfaces.hl7.flux[0].etablissement", () -> ICI);
        proprietes.add("telesoin.interfaces.hl7.flux[0].port", () -> "0");
        proprietes.add("telesoin.interfaces.hl7.flux[0].sources[0]", () -> "DCI_CHU");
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

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), "inf.essai", "ROLE_TS_INTERVENANT"))) {
            if (code == null || valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + " " + code);
    }

    /** Un usager inscrit, qui porte cet identifiant I-CLSC à sa fiche. */
    private String usagerPortant(String nom, String identifiantIclsc) throws Exception {
        String usager = lire(comme(post("/api/registre-usagers"), "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", nom, "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asString();
        lire(comme(put("/api/registre-usagers/{id}/fiche", usager), "inf.essai", "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("version", 0, "identifiantsSources",
                        List.of(Map.of("systeme", valeur("systeme-source", "ICLSC"), "valeur", identifiantIclsc))))));
        return usager;
    }

    private static String adt(String evenement, String identifiant, String patient, String pv1) {
        return "MSH|^~\\&|DCI_CHU|CHU|TELESOIN|" + ICI + "|20261124083000||ADT^" + evenement + "|" + identifiant
                + "|P|2.5\rEVN|" + evenement + "|20261124083000\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|" + pv1 + "\r";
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

    @Test
    @DisplayName("hospitalisation signalée, doublon déjoué, usager inconnu repris, décision de l'équipe, journal figé")
    void deBoutEnBout() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        String louise = usagerPortant("Tremblay", "R-77-" + suffixe);
        String hospitalisation = adt("A01", "M1-" + suffixe, "R-77-" + suffixe, "I");
        String inconnu = adt("A03", "M2-" + suffixe, "R-99-" + suffixe,
                "I||||||||||||||||||||||||||||||||||01");

        List<String> accuses = envoyer("bruit avant la trame".getBytes(StandardCharsets.UTF_8), hospitalisation,
                hospitalisation, inconnu);
        assertThat(accuses.get(0)).contains("MSA|AA|M1-" + suffixe);
        assertThat(accuses.get(1)).contains("MSA|AA|M1-" + suffixe);
        assertThat(accuses.get(2)).contains("MSA|AE|M2-" + suffixe).contains("204^Unknown key identifier");

        assertThat(jdbc.queryForObject("select count(*) from changement_de_situation where etablissement = ? and "
                + "usager_id = ?", Long.class, ICI, UUID.fromString(louise))).isEqualTo(1);
        byte[] contenu = jdbc.queryForObject("select contenu from message_d_interface where etablissement = ? and "
                + "identifiant_de_message = ?", byte[].class, ICI, "M1-" + suffixe);
        assertThat(new String(contenu, StandardCharsets.ISO_8859_1)).startsWith("TSC1").doesNotContain("R-77");

        JsonNode tableau = lire(comme(get("/api/interfaces/suivi"), "pil.essai", "ROLE_TS_PILOTAGE"));
        JsonNode flux = tableau.get("flux").get(0);
        assertThat(flux.get("code").asString()).isEqualTo("adt-essai");
        // Les rejets de l'autre essai, sur le même flux, peuvent s'ajouter aux reçus : on compte ce qui est propre ici.
        // L'essai des annulations (US-465) ajoute ses messages traités au même flux, selon l'ordre des essais.
        assertThat(List.of(flux.get("enErreur").asLong(), flux.get("doublons").asLong())).containsExactly(1L, 1L);
        assertThat(flux.get("traites").asLong()).isIn(1L, 3L);
        assertThat(flux.get("recus").asLong()).isGreaterThanOrEqualTo(2L);
        assertThat(tableau.get("alertes").get(0).get("nature").asString()).isEqualTo("ERREURS");

        JsonNode enErreur = lire(comme(get("/api/interfaces/messages?statut=EN_ERREUR"), "pil.essai",
                "ROLE_TS_PILOTAGE")).get(0);
        String message = enErreur.get("identifiant").asString();
        assertThat(lire(comme(get("/api/interfaces/messages/" + message + "/contenu"), "pil.essai",
                "ROLE_TS_PILOTAGE")).get("segments").get(0).asString()).startsWith("MSH|");
        assertThat(lire(comme(get("/api/interfaces/messages/" + message), "pil.essai", "ROLE_TS_PILOTAGE"))
                .get("traitements").get(0).get("codeDErreur").asString()).isEqualTo("204");
        usagerPortant("Gagnon", "R-99-" + suffixe);
        JsonNode repris = lire(comme(post("/api/interfaces/messages/" + message + "/reprise"), "pil.essai",
                "ROLE_TS_PILOTAGE"));
        assertThat(repris.get("message").get("statut").asString()).isEqualTo("TRAITE");
        assertThat(repris.get("traitements")).hasSize(2);

        JsonNode changements = lire(comme(get("/api/interfaces/changements-de-situation"), "pil.essai",
                "ROLE_TS_PILOTAGE"));
        assertThat(changements).hasSize(2);
        String hospitalise = changements.get(0).get("identifiant").asString();
        String retour = changements.get(1).get("identifiant").asString();
        JsonNode suspendu = lire(comme(post("/api/interfaces/changements-de-situation/" + hospitalise + "/suspension"),
                "pil.essai", "ROLE_TS_PILOTAGE").content(JSON.writeValueAsString(Map.of("motif",
                valeur("motif-de-suspension", null), "precision", "Hospitalisé au CHU", "du",
                java.time.LocalDate.now().plusDays(1).toString()))));
        assertThat(suspendu.get("issue").asString()).isEqualTo("SUSPENDU");
        assertThat(jdbc.queryForObject("select count(*) from suspension_de_services where identifiant = ?", Long.class,
                UUID.fromString(suspendu.get("suspension").asString()))).isEqualTo(1);
        assertThat(lire(comme(post("/api/interfaces/changements-de-situation/" + retour + "/ecart"), "pil.essai",
                "ROLE_TS_PILOTAGE").content("{\"motif\":\"Services déjà repris\"}")).get("issue").asString())
                .isEqualTo("ECARTE");
        assertThat(lire(comme(get("/api/interfaces/changements-de-situation"), "pil.essai", "ROLE_TS_PILOTAGE")))
                .isEmpty();

        assertThatThrownBy(() -> jdbc.update("update message_d_interface set source = 'x' where etablissement = ?",
                ICI)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from decision_sur_changement where etablissement = ?", ICI))
                .hasMessageContaining("ajout seul");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = "
                + "'LIRE_UN_MESSAGE_D_INTERFACE'", Long.class, ICI)).isEqualTo(1);
    }

    @Test
    @DisplayName("une admission annulée (A11) reste à traiter; la prise en acte, par l'équipe, est figée (US-465)")
    void annulationDeBoutEnBout() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        String louise = usagerPortant("Tremblay", "R-88-" + suffixe);
        assertThat(envoyer(new byte[0], adt("A01", "A1-" + suffixe, "R-88-" + suffixe, "I"),
                adt("A11", "A2-" + suffixe, "R-88-" + suffixe, "I"))).allSatisfy(accuse ->
                assertThat(accuse).contains("MSA|AA|"));
        JsonNode annule = lire(comme(get("/api/interfaces/changements-de-situation"), "pil.essai", "ROLE_TS_PILOTAGE"));
        assertThat(annule).anySatisfy(vue -> {
            assertThat(vue.get("usager").asString()).isEqualTo(louise);
            assertThat(vue.get("annulation").get("source").asString()).isEqualTo("DCI_CHU");
        });
        String changement = jdbc.queryForObject("select identifiant from changement_de_situation where usager_id = ?",
                UUID.class, UUID.fromString(louise)).toString();
        assertThat(mvc.perform(comme(post("/api/interfaces/changements-de-situation/" + changement + "/prise-en-acte"),
                "pil.essai", "ROLE_TS_PILOTAGE").content("{\"motif\":\"\"}")).andReturn().getResponse().getStatus())
                .isEqualTo(400);
        assertThat(lire(comme(post("/api/interfaces/changements-de-situation/" + changement + "/prise-en-acte"),
                "pil.essai", "ROLE_TS_PILOTAGE").content("{\"motif\":\"Services maintenus\"}")).get("annulation")
                .get("motif").asString()).isEqualTo("Services maintenus");
        for (String table : List.of("annulation_de_changement", "prise_en_acte_d_annulation")) {
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ICI))
                    .hasMessageContaining("ajout seul");
        }
    }

    @Test
    @DisplayName("un message trop grand est rejeté sans être lu; un illisible est rejeté et consigné")
    void tropGrandEtIllisible() throws Exception {
        List<String> accuses = envoyer(new byte[0], "MSH|" + "x".repeat(5000), "pas un message HL7");
        assertThat(accuses.get(0)).contains("MSA|AR||Message de plus de 4096 octets");
        assertThat(accuses.get(1)).contains("MSA|AR||Le message doit commencer par un segment MSH");
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where flux = 'adt-essai' and source = "
                + "'inconnue'", Long.class)).isPositive();
    }

    @Test
    @DisplayName("sans permission, le suivi des interfaces est refusé")
    void refus() throws Exception {
        assertThat(mvc.perform(comme(get("/api/interfaces/suivi"), "inf.essai", "ROLE_TS_INTERVENANT"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
