package ca.vinaitsolution.telesoin.intrusion;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.intrusion.ClientDIntrusion.Reponse;
import ca.vinaitsolution.telesoin.intrusion.ClientDIntrusion.Session;
import ca.vinaitsolution.telesoin.intrusion.ComposeurDeRequetes.Requete;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.startupcheck.OneShotStartupCheckStrategy;
import org.testcontainers.utility.DockerImageName;

/**
 * OWASP ZAP, balayage <strong>actif et authentifié</strong> de l'API démarrée par l'essai (US-543; plan TI-HDR-02,
 * PT-F01; ADR-0145) : un regard indépendant de nos propres charges.
 *
 * <p>L'API tourne en configuration de production sur PostgreSQL réel; ZAP (image épinglée de la porte de sécurité,
 * ADR-0106) lit sa description OpenAPI et attaque chaque opération avec la session d'un compte tout-habilité, que son
 * « replacer » ajoute à chaque requête (témoin de session et jeton anti-rejeu). Les adresses de la session et des
 * secrets du compte en sont retirées, pour la même raison que dans le balayage maison : une déconnexion au milieu du
 * balayage rendrait le reste anonyme.
 *
 * <p>Réussite : aucune alerte de risque <strong>moyen ou élevé</strong> qui ne soit abaissée, avec sa justification,
 * dans {@code telesoin/outils/securite/zap-regles.tsv} — les mêmes règles que la porte de la chaîne de livraison.
 *
 * <p>Sur demande seulement ({@code -Dintrusion.zap=true}, durée {@code -Dintrusion.zap.minutes}, 20 par défaut) : le
 * balayage actif dure de quinze à quarante minutes, hors du budget d'une chaîne de PR.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.securite.entetes-de-developpement=false")
@EnabledIfSystemProperty(named = "intrusion.zap", matches = "true")
@DisplayName("OWASP ZAP actif et authentifié contre l'API démarrée par l'essai (US-543)")
class BalayageZapSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String IMAGE = "zaproxy/zap-stable:2.16.1";
    private static final String MOT_DE_PASSE = "Telesoin2026!";
    private static final List<String> RETIREES = List.of("/api/session", "/api/second-facteur",
            "/api/questions-de-recuperation", "/api/mon-compte/mot-de-passe");

    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @LocalServerPort private int port;

    @Test
    @DisplayName("aucune alerte de risque moyen ou élevé non justifiée")
    void balayageActifAuthentifie() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String identifiant = "zap." + ici.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ici, "ZAP",
                Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_PARC,
                        Role.ROLE_TS_EXTRACTION, Role.ROLE_TS_ADMINISTRATION), empreintes.calculer(MOT_DE_PASSE),
                false), Instant.now()));
        ClientDIntrusion client = new ClientDIntrusion(port);
        Session session = client.ouvrir(identifiant, MOT_DE_PASSE);
        Path travail = dossierDeTravail();
        ecrireLaDescription(client, session, travail.resolve("openapi.json"));
        Files.copy(Path.of("..", "..", "outils", "securite", "zap-regles.tsv"), travail.resolve("zap-regles.tsv"),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        lancerZap(session, travail);

        JsonNode rapport = JSON.readTree(travail.resolve("zap-api-auth.json").toFile());
        List<String> abaissees = abaissees(travail.resolve("zap-regles.tsv"));
        List<String> bloquantes = new ArrayList<>();
        StringBuilder resume = new StringBuilder("# ZAP actif authentifié — " + Instant.now() + "\n\n");
        for (JsonNode site : rapport.path("site")) {
            for (JsonNode alerte : site.path("alerts")) {
                String ligne = "- [" + alerte.path("riskdesc").asString() + "] " + alerte.path("pluginid").asString()
                        + " " + alerte.path("alert").asString() + " — " + alerte.path("count").asString() + " instance(s)";
                resume.append(ligne).append('\n');
                if (alerte.path("riskcode").asInt() >= 2 && !abaissees.contains(alerte.path("pluginid").asString())) {
                    bloquantes.add(ligne);
                }
            }
        }
        Files.writeString(travail.resolve("zap-resume.md"), resume, StandardCharsets.UTF_8);
        assertThat(bloquantes).as(resume.toString()).isEmpty();
    }

    private static Path dossierDeTravail() throws IOException {
        Path travail = Path.of("target", "intrusion", "zap").toAbsolutePath();
        Files.createDirectories(travail);
        // ZAP écrit sous un compte non privilégié (uid 1000) dans le dossier monté.
        Files.setPosixFilePermissions(travail, PosixFilePermissions.fromString("rwxrwxrwx"));
        return travail;
    }

    private void ecrireLaDescription(ClientDIntrusion client, Session session, Path fichier) throws IOException {
        // La première génération de la description dépasse le délai d'un échange ordinaire.
        Reponse lue = new ClientDIntrusion(port, Duration.ofMinutes(5)).envoyer(HttpMethod.GET,
                new Requete(URI.create("/api/openapi"), new HttpHeaders(), null), session);
        assertThat(lue.code()).isEqualTo(200);
        ObjectNode description = (ObjectNode) JSON.readTree(lue.corps());
        ObjectNode chemins = (ObjectNode) description.path("paths");
        List<String> aRetirer = new ArrayList<>();
        chemins.propertyNames().forEach(chemin -> {
            if (RETIREES.stream().anyMatch(chemin::startsWith)) {
                aRetirer.add(chemin);
            }
        });
        chemins.remove(aRetirer);
        description.remove("servers");
        Files.writeString(fichier, description.toString(), StandardCharsets.UTF_8);
    }

    @SuppressWarnings("resource") // conteneur à usage unique, arrêté à la sortie du bloc
    private void lancerZap(Session session, Path travail) {
        int minutes = Integer.getInteger("intrusion.zap.minutes", 20);
        String remplacements = String.join(" ",
                remplacement(0, "Cookie", session.temoins()),
                remplacement(1, "X-XSRF-TOKEN", session.jeton()),
                "-config scanner.maxScanDurationInMins=" + minutes,
                "-config scanner.maxRuleDurationInMins=3",
                "-config scanner.threadPerHost=2");
        try (GenericContainer<?> zap = new GenericContainer<>(DockerImageName.parse(IMAGE))
                .withExtraHost("host.docker.internal", "host-gateway")
                .withFileSystemBind(travail.toString(), "/zap/wrk", BindMode.READ_WRITE)
                .withEnv("_JAVA_OPTIONS", "-Xmx1536m")
                .withCommand("zap-api-scan.py", "-t", "/zap/wrk/openapi.json", "-f", "openapi",
                        "-O", "http://host.docker.internal:" + port, "-c", "zap-regles.tsv",
                        "-J", "zap-api-auth.json", "-r", "zap-api-auth.html", "-I", "-z", remplacements)
                .withStartupCheckStrategy(new OneShotStartupCheckStrategy()
                        .withTimeout(Duration.ofMinutes(minutes + 25L)))) {
            zap.start();
            Files.writeString(travail.resolve("zap-journal.txt"), zap.getLogs(), StandardCharsets.UTF_8);
        } catch (IOException ecriture) {
            throw new IllegalStateException(ecriture);
        }
    }

    private static String remplacement(int rang, String entete, String valeur) {
        String prefixe = "-config replacer.full_list(" + rang + ").";
        return prefixe + "description=telesoin" + rang + " " + prefixe + "enabled=true " + prefixe
                + "matchtype=REQ_HEADER " + prefixe + "matchstr=" + entete + " " + prefixe + "regex=false "
                + prefixe + "replacement=" + valeur.replace(" ", "");
    }

    /** Règles abaissées (IGNORE, INFO) par la porte de sécurité, chacune justifiée dans le fichier. */
    private static List<String> abaissees(Path regles) throws IOException {
        return Files.readAllLines(regles, StandardCharsets.UTF_8).stream()
                .filter(ligne -> !ligne.startsWith("#") && !ligne.isBlank())
                .map(ligne -> ligne.split("\t"))
                .filter(colonnes -> colonnes.length >= 2 && Set.of("IGNORE", "INFO").contains(colonnes[1]))
                .map(colonnes -> colonnes[0]).collect(Collectors.toList());
    }
}
