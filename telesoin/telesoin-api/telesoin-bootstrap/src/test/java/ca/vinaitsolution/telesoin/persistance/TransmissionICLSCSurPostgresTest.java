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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
 * Échanges avec I-CLSC de bout en bout (critère 2.6; addenda 1, Q6, Q7, Q22, Q23; ADR-0064, ADR-0112, ADR-0170) : la
 * vraie base, un engin d'intégration simulé (écouteur MLLP réel, qui accuse AA ou se tait) et un serveur SFTP réel
 * (Apache MINA SSHD embarqué, bac à sable du serveur de fichiers). Aucun système réel n'est joint : Mirth et I-CLSC
 * sont simulés par du code.
 */
@AutoConfigureMockMvc
@DisplayName("Échanges avec I-CLSC sur PostgreSQL, MLLP et SFTP (ADR-0064, ADR-0112, ADR-0170)")
class TransmissionICLSCSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Path RACINE;
    private static final SshServer SERVEUR;
    private static final String EMPREINTE;
    /** Les messages que l'engin Mirth simulé a reçus. */
    private static final List<String> RECUS_PAR_MIRTH = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Faux, l'engin simulé ne répond pas dans le délai : le canal MLLP est indisponible. */
    private static volatile boolean mirthRepond = true;
    private static final ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp MIRTH;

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
            MIRTH = new ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp(
                    new ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7("mirth-simule",
                            IdentifiantEtablissement.capitaleNationale(), java.util.Set.of("TELESOIN"), null),
                    new ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp.Reglage(0,
                            StandardCharsets.UTF_8, 1_048_576, javax.net.ServerSocketFactory.getDefault(),
                            (flux, taille) -> "trop"), (flux, recu) -> accuserCommeMirth(recu)).demarrer();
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
        proprietes.add("telesoin.interfaces.iclsc.mllp.hote", () -> "127.0.0.1");
        proprietes.add("telesoin.interfaces.iclsc.mllp.port", MIRTH::port);
        proprietes.add("telesoin.interfaces.iclsc.mllp.delai-secondes", () -> "1");
    }

    /** L'accusé AA de l'engin simulé, qui reprend MSH-10; muet au-delà du délai quand il est « en panne ». */
    private static String accuserCommeMirth(String recu) {
        if (!mirthRepond) {
            try {
                Thread.sleep(2_500);
            } catch (InterruptedException interrompu) {
                Thread.currentThread().interrupt();
            }
            return "";
        }
        RECUS_PAR_MIRTH.add(recu);
        String controle = ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7.analyser(recu).exiger("MSH")
                .champ(10);
        return "MSH|^~\\&|MIRTH|ICLSC|TELESOIN||20270301||ACK^P03^ACK|A-" + controle + "|P|2.5\rMSA|AA|"
                + controle + "\r";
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
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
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
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asString();
        if (identifiantICLSC != null) {
            lire(comme(put("/api/registre-usagers/{id}/fiche", usager), ici, "inf.essai", "ROLE_TS_INTERVENANT")
                    .content(JSON.writeValueAsString(Map.of("version", 0, "identifiantsSources", List.of(Map.of(
                            "systeme", valeur(ici, "systeme-source", "ICLSC"), "valeur", identifiantICLSC))))));
        }
        return usager;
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
        assertThat(recevoir.executer(ici, java.util.Set.of(ici))).isEqualTo(
                new ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC.Bilan(1, 2));
        assertThat(RACINE.resolve("sortant").resolve(numero + ".tsi")).doesNotExist();
        assertThat(RACINE.resolve("sortant/recus").resolve(numero + ".tsi")).exists();
        Files.copy(RACINE.resolve("sortant/recus").resolve(numero + ".tsi"),
                RACINE.resolve("sortant").resolve(numero + ".tsi"));
        assertThat(recevoir.executer(ici, java.util.Set.of(ici)).faits()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from message_d_interface where etablissement = ? and flux = "
                + "'iclsc-entrant'", Long.class, ici.code())).isEqualTo(1);
        JsonNode faits = lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"));
        assertThat(faits).hasSize(2);
        assertThat(faits.get(0).get("usager").asString()).isEqualTo(usager);
        String fait = faits.get(0).get("identifiant").asString();
        assertThat(mvc.perform(comme(post("/api/interfaces/iclsc/faits/" + fait + "/ecart"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content("{\"motif\":\" \"}")).andReturn().getResponse().getStatus())
                .isEqualTo(422);
        assertThat(lire(comme(post("/api/interfaces/iclsc/faits/" + fait + "/acceptation"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE").content("{}")).get("issue").asString()).isEqualTo("ACCEPTE");
        JsonNode restant = lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"));
        assertThat(restant).hasSize(1);
        JsonNode ecarte = lire(comme(post("/api/interfaces/iclsc/faits/" + restant.get(0).get("identifiant").asString()
                + "/ecart"), ici, "pil.essai", "ROLE_TS_PILOTAGE").content("{\"motif\":\"Doublon du lot L-0\"}"));
        assertThat(ecarte.get("issue").asString()).isEqualTo("ECARTE");
        assertThat(ecarte.get("motif").asString()).isEqualTo("Doublon du lot L-0");
        assertThat(lire(comme(get("/api/interfaces/iclsc/faits"), ici, "pil.essai", "ROLE_TS_PILOTAGE"))).isEmpty();
        assertThat(lire(comme(get("/api/interfaces/iclsc/faits").param("aDecider", "false"), ici, "pil.essai",
                "ROLE_TS_PILOTAGE"))).extracting(vue -> vue.get("issue").asString())
                .containsExactlyInAnyOrder("ACCEPTE", "ECARTE");
        assertThat(lire(comme(get("/api/interfaces/suivi"), ici, "pil.essai", "ROLE_TS_PILOTAGE")).get("flux")
                .toString()).contains("iclsc-entrant");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "delete from decision_sur_fait_iclsc where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("Q6/Q7 : une intervention SAD part en HL7 par MLLP; l'engin muet, la suivante part par fichier")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        StatistiquesICLSCDEssai dossier = new StatistiquesICLSCDEssai(jdbc, ici);
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        UUID louise = dossier.usager("ICLSC-" + suffixe);
        dossier.demandeRecue(louise);
        UUID rendu = dossier.intervention(louise, StatistiquesICLSCDEssai.Intervention.realiseeParUnAssigne());
        dossier.intervention(dossier.usager(null), StatistiquesICLSCDEssai.Intervention.realiseeParUnAssigne());
        RECUS_PAR_MIRTH.clear();

        assertThat(transmettre.executer(ici)).isEqualTo(new TransmettreAICLSC.Bilan(1, 0, 0));
        assertThat(RECUS_PAR_MIRTH).singleElement().satisfies(message -> assertThat(message)
                .startsWith("MSH|^~\\&|TELESOIN|" + ici.code() + "|ICLSC|MIRTH|").contains("DFT^P03^DFT_P03")
                .contains("\rPID|1||ICLSC-" + suffixe + "^^^ICLSC^PI\r").contains("|" + rendu + "\r")
                .contains("\rZIC|1|DIRECTE|INTERVENTION|REALISE|NON_PRECISE\r"));
        assertThat(transmettre.executer(ici)).isEqualTo(new TransmettreAICLSC.Bilan(0, 0, 0));

        mirthRepond = false;
        try {
            dossier.intervention(louise, StatistiquesICLSCDEssai.Intervention.realiseeParUnAssigne().indirecte());
            assertThat(transmettre.executer(ici)).isEqualTo(new TransmettreAICLSC.Bilan(1, 0, 1));
        } finally {
            mirthRepond = true;
        }
        String lot = jdbc.queryForObject("select identifiant_de_message from message_d_interface where etablissement = ? "
                + "and flux = 'iclsc' order by recu_le desc, identifiant_de_message limit 1", String.class, ici.code());
        try (java.util.stream.Stream<Path> deposes = Files.list(RACINE.resolve("entrant"))) {
            String contenu = deposes.filter(chemin -> chemin.getFileName().toString().startsWith("ICLSC-" + ici.code()))
                    .map(chemin -> fichier(chemin.getFileName().toString())).filter(texte -> texte.contains(lot))
                    .findFirst().orElseThrow();
            assertThat(contenu).startsWith("FHS|^~\\&|TELESOIN|" + ici.code() + "|ICLSC|MIRTH|")
                    .contains("\rZIC|1|INDIRECTE|INTERVENTION|REALISE|NON_PRECISE\r").endsWith("\rBTS|1\rFTS|1\r");
        }
        assertThat(jdbc.queryForObject("select count(*) from fait_de_lot_iclsc where etablissement = ?", Long.class,
                ici.code())).isEqualTo(2);

        JsonNode flux = lire(comme(get("/api/interfaces/suivi"), ici, "pil.essai", "ROLE_TS_PILOTAGE")).get("flux");
        assertThat(flux).anySatisfy(vue -> {
            assertThat(vue.get("code").asString()).isEqualTo("iclsc");
            assertThat(vue.get("direction").asString()).isEqualTo("SORTANT");
            assertThat(vue.get("traites").asLong()).isEqualTo(2);
        });
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbc.update(
                "delete from fait_de_lot_iclsc where etablissement = ?", ici.code())).hasMessageContaining("ajout seul");
    }
}
