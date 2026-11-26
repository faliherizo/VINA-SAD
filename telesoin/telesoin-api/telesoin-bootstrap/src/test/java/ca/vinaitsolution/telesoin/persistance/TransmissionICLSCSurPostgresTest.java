package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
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
 * Transmission à I-CLSC de bout en bout (critère 2.6, ADR-0064, Liquibase 108) : une demande réelle, la vraie base, un
 * serveur SFTP réel (Apache MINA SSHD embarqué, bac à sable du serveur d'I-CLSC). Le lot déposé porte l'ouverture de la
 * demande sous l'identifiant I-CLSC de l'usager; un usager sans cet identifiant n'est pas transmis; un second passage
 * ne redépose rien; le lot paraît au suivi des interfaces, flux sortant.
 */
@AutoConfigureMockMvc
@DisplayName("Transmission à I-CLSC sur PostgreSQL et SFTP (ADR-0064, Liquibase 108)")
class TransmissionICLSCSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path RACINE;
    private static final SshServer SERVEUR;
    private static final String EMPREINTE;

    static {
        try {
            RACINE = Files.createTempDirectory("iclsc-sftp");
            Files.createDirectories(RACINE.resolve("entrant"));
            Files.createDirectories(RACINE.resolve("sortant"));
            SERVEUR = SshServer.setUpDefaultServer();
            SERVEUR.setPort(0);
            SimpleGeneratorHostKeyProvider hote = new SimpleGeneratorHostKeyProvider(
                    Files.createTempDirectory("iclsc-hote").resolve("hote.ser"));
            SERVEUR.setKeyPairProvider(hote);
            SERVEUR.setPasswordAuthenticator((utilisateur, mot, session) -> "telesoin".equals(utilisateur)
                    && "essai-seulement".equals(mot));
            SERVEUR.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
            SERVEUR.setFileSystemFactory(new VirtualFileSystemFactory(RACINE));
            SERVEUR.start();
            EMPREINTE = KeyUtils.getFingerPrint(BuiltinDigests.sha256, hote.loadKeys(null).iterator().next()
                    .getPublic());
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @DynamicPropertySource
    static void sftp(DynamicPropertyRegistry proprietes) {
        proprietes.add("telesoin.interfaces.iclsc.hote", () -> "127.0.0.1");
        proprietes.add("telesoin.interfaces.iclsc.port", SERVEUR::getPort);
        proprietes.add("telesoin.interfaces.iclsc.utilisateur", () -> "telesoin");
        proprietes.add("telesoin.interfaces.iclsc.mot-de-passe", () -> "essai-seulement");
        proprietes.add("telesoin.interfaces.iclsc.empreinte-hote", () -> EMPREINTE);
        proprietes.add("telesoin.interfaces.iclsc.repertoire", () -> "/entrant");
        proprietes.add("telesoin.interfaces.iclsc.repertoire-entrant", () -> "/sortant");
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
    @Autowired private TransmettreAICLSC transmettre;
    @Autowired private ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC recevoir;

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

    private String valeur(IdentifiantEtablissement ici, String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, "inf.essai", "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asText().equals(code)) {
                return valeur.get("id").asText();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private static String nam() {
        String debut = "ICTR%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String usager(IdentifiantEtablissement ici, String identifiantICLSC) throws Exception {
        String usager = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asText();
        if (identifiantICLSC != null) {
            lire(comme(put("/api/registre-usagers/{id}/fiche", usager), ici, "inf.essai", "ROLE_TS_INTERVENANT")
                    .content(JSON.writeValueAsString(Map.of("version", 0, "identifiantsSources", List.of(Map.of(
                            "systeme", valeur(ici, "systeme-source", "ICLSC"), "valeur", identifiantICLSC))))));
        }
        return usager;
    }

    private void demande(IdentifiantEtablissement ici, String usager, UUID equipe) throws Exception {
        lire(comme(post("/api/demandes"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION").content(
                JSON.writeValueAsString(Map.of("usager", usager,
                        "service", valeur(ici, "service-offert", "SOINS_INFIRMIERS"),
                        "programme", valeur(ici, "programme", "SAPA"), "territoire", "GASPE",
                        "provenance", valeur(ici, "provenance-de-demande", "CENTRE_HOSPITALIER"),
                        "priorite", valeur(ici, "priorite-de-demande", "REGULIERE"), "objet", "Soins de plaie",
                        "equipe", equipe.toString(), "recueA", Instant.now().minusSeconds(3600).toString()))));
    }

    private static String fichier(String nom) {
        try {
            return Files.readString(RACINE.resolve("entrant").resolve(nom));
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    /** Un lot TSI1 entrant, tel qu'I-CLSC le déposerait (ADR-0112). */
    private static String lotEntrant(String numero, IdentifiantEtablissement ici, String identifiant) throws Exception {
        String corps = "FA|DEMANDE|" + numero + "-1|" + identifiant + "|D-1|2026-11-24T14:00:00Z|SAD-01|OUVERTE\n"
                + "FA|STATUT|" + numero + "-2|" + identifiant + "|D-1|2026-11-24T15:00:00Z|SAD-01|EN_COURS\n";
        String empreinte = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(corps.getBytes(StandardCharsets.UTF_8)));
        return "EN|TSI1|" + ici.code() + "|" + numero + "|2026-11-25T07:00:00Z|2\n" + corps + "FIN|2|" + empreinte
                + "\n";
    }

    @Test
    @DisplayName("un lot déposé par I-CLSC est reçu, consigné, ses faits proposés et le fichier classé (US-467)")
    void reception() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String suffixe = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String usager = usager(ici, "ICLSC-R" + suffixe);
        String numero = "L-" + suffixe;
        Files.writeString(RACINE.resolve("sortant").resolve(numero + ".tsi"), lotEntrant(numero, ici,
                "ICLSC-R" + suffixe));
        assertThat(recevoir.executer(ici)).isEqualTo(
                new ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC.Bilan(1, 2));
        assertThat(RACINE.resolve("sortant").resolve(numero + ".tsi")).doesNotExist();
        assertThat(RACINE.resolve("sortant/recus").resolve(numero + ".tsi")).exists();
        Files.copy(RACINE.resolve("sortant/recus").resolve(numero + ".tsi"),
                RACINE.resolve("sortant").resolve(numero + ".tsi"));
        assertThat(recevoir.executer(ici).faits()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where etablissement = ? and flux = "
                + "'iclsc-entrant'", Long.class, ici.code())).isEqualTo(1);
        JsonNode faits = lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"));
        assertThat(faits).hasSize(2);
        assertThat(faits.get(0).get("usager").asText()).isEqualTo(usager);
        String fait = faits.get(0).get("identifiant").asText();
        assertThat(mvc.perform(comme(post("/api/interfaces/iclsc/faits/" + fait + "/ecart"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content("{\"motif\":\" \"}")).andReturn().getResponse().getStatus())
                .isEqualTo(422);
        assertThat(lire(comme(post("/api/interfaces/iclsc/faits/" + fait + "/acceptation"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content("{}")).get("issue").asText()).isEqualTo("ACCEPTE");
        JsonNode restant = lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"));
        assertThat(restant).hasSize(1);
        JsonNode ecarte = lire(comme(post("/api/interfaces/iclsc/faits/" + restant.get(0).get("identifiant").asText()
                + "/ecart"), ici, "pil.essai", "ROLE_TS_PILOTAGE").content("{\"motif\":\"Doublon du lot L-0\"}"));
        assertThat(ecarte.get("issue").asText()).isEqualTo("ECARTE");
        assertThat(ecarte.get("motif").asText()).isEqualTo("Doublon du lot L-0");
        assertThat(lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"))).isEmpty();
        assertThat(lire(comme(get("/api/interfaces/iclsc/faits").param("aDecider", "false"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).extracting(vue -> vue.get("issue").asText())
                .containsExactlyInAnyOrder("ACCEPTE", "ECARTE");
        assertThat(lire(comme(get("/api/interfaces/suivi"), ici, "pil.essai", "ROLE_TS_PILOTAGE")).get("flux")
                .toString()).contains("iclsc-entrant");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "delete from decision_sur_fait_iclsc where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("l'ouverture d'une demande part sous l'identifiant I-CLSC; un usager sans identifiant attend")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values ('GASPE', ?, 'RLS Gaspé', true)",
                ici.code());
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'SAD', true)", equipe, ici.code());
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        demande(ici, usager(ici, "ICLSC-" + suffixe), equipe);
        demande(ici, usager(ici, null), equipe);

        TransmettreAICLSC.Bilan bilan = transmettre.executer(ici);
        assertThat(bilan.faits()).isEqualTo(1);
        String lot = jdbc.queryForObject("select identifiant_de_message from message_d_interface where etablissement = ? "
                + "and flux = 'iclsc'", String.class, ici.code());
        String contenu = fichier(lot + ".tsi");
        assertThat(contenu).startsWith("EN|TSI1|" + ici.code() + "|" + lot + "|").contains("|1\nFA|OUVERTURE|DEM-EVT:")
                .contains("|ICLSC-" + suffixe + "|").contains("FIN|1|");
        assertThat(jdbc.queryForObject("select count(*) from fait_de_lot_iclsc where etablissement = ?", Long.class,
                ici.code())).isEqualTo(1);
        assertThat(transmettre.executer(ici)).isEqualTo(new TransmettreAICLSC.Bilan(0, 0));

        JsonNode flux = lire(comme(get("/api/interfaces/suivi"), ici, "pil.essai", "ROLE_TS_PILOTAGE")).get("flux");
        assertThat(flux).anySatisfy(vue -> {
            assertThat(vue.get("code").asText()).isEqualTo("iclsc");
            assertThat(vue.get("direction").asText()).isEqualTo("SORTANT");
            assertThat(vue.get("traites").asLong()).isEqualTo(1);
        });
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "delete from fait_de_lot_iclsc where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
    }
}
