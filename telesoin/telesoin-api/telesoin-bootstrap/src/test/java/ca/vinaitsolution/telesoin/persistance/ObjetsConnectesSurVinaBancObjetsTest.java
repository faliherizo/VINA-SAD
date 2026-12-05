package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.startupcheck.OneShotStartupCheckStrategy;
import org.testcontainers.utility.DockerImageName;

/**
 * Preuve d'acceptation de VINA Banc d'objets connectés (document 16, C2) : le produit, programme séparé écrit dans
 * un autre langage que le décodeur, ouvre une session sur Télésoin démarré, sur PostgreSQL, puis confronte chaque
 * valeur que le <strong>décodeur de production</strong> rend (banc d'essai du récepteur) à la valeur qu'il a émise,
 * pour tout le catalogue. Une valeur décodée fausse, un appareil refusé ou une trame altérée acceptée font sortir le
 * banc en erreur (VBO-ADR-006, VBO-ADR-007) : son code de sortie est la décision de l'essai.
 *
 * <p>L'image se construit dans ~/project/vina-banc-objets ({@code docker build -t vina-banc-objets:0.1.1 .});
 * absente (CI), l'essai ne s'exécute pas.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIf("imageDisponible")
@DisplayName("Objets connectés : VINA Banc d'objets éprouve le décodeur de production de Télésoin démarré")
class ObjetsConnectesSurVinaBancObjetsTest extends SurPostgresReel {

    static final String IMAGE = "vina-banc-objets:0.1.1";
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";
    /* Graine et horloge simulée : l'exécution se rejoue à l'octet près. */
    private static final String[] REJEU = {"--graine", "7", "--depart", "2026-08-18T09:30:00+00:00"};

    private static final Pattern SORTIE = Pattern.compile("sortie=(\\d+)");

    @LocalServerPort private int port;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;

    private String identifiant;

    static boolean imageDisponible() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            return false;
        }
        try {
            DockerClientFactory.instance().client().inspectImageCmd(IMAGE).exec();
            return true;
        } catch (RuntimeException absente) {
            return false;
        }
    }

    @DynamicPropertySource
    static void ecouteJoignableDuBanc(DynamicPropertyRegistry registre) {
        EcouteJoignableDesConteneurs.inscrire(registre);
    }

    @BeforeEach
    void ouvrirUnCompte() {
        identifiant = "banc-" + UUID.randomUUID().toString().substring(0, 8);
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null,
                IdentifiantEtablissement.capitaleNationale(), "Banc d'objets " + identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer(MOT_DE_PASSE), false), Instant.now()));
    }

    /** Exécute le banc contre l'API démarrée et rend son code de sortie, journal joint au message d'échec. */
    private Execution executer(String... options) {
        List<String> commande = new ArrayList<>(List.of("sh", "-c", "vina-banc-objets \"$@\"; echo \"sortie=$?\"",
                "banc", "executer", "--cible", "telesoin-verification", "--adresse",
                "http://host.docker.internal:%d/api".formatted(port)));
        commande.addAll(List.of(options));
        commande.addAll(List.of(REJEU));
        try (GenericContainer<?> banc = new GenericContainer<>(DockerImageName.parse(IMAGE))
                // L'hôte est joint par la passerelle de Docker, comme pour Alertmanager : exposeHostPorts est global
                // à la JVM et empêcherait ensuite tout conteneur à espace réseau partagé.
                .withExtraHost("host.docker.internal", "host-gateway")
                .withEnv("VBO_IDENTIFIANT", identifiant).withEnv("VBO_MOT_DE_PASSE", MOT_DE_PASSE)
                // Le code de sortie du banc est écrit au journal : le conteneur sort toujours à 0, sans quoi
                // Testcontainers le retire avant qu'on puisse le lire.
                .withCreateContainerCmdModifier(creation -> creation.withEntrypoint(commande.toArray(String[]::new)))
                .withStartupCheckStrategy(new OneShotStartupCheckStrategy().withTimeout(Duration.ofMinutes(3)))) {
            banc.start();
            String journal = banc.getLogs();
            Matcher sortie = SORTIE.matcher(journal);
            assertThat(sortie.find()).as(journal).isTrue();
            return new Execution(Integer.parseInt(sortie.group(1)), journal);
        }
    }

    private record Execution(int code, String journal) {
    }

    @Test
    @DisplayName("tout le catalogue, huit cycles : chaque valeur décodée par la production est celle émise (sortie 0)")
    void decodageJusteDeToutLeCatalogue() {
        Execution execution = executer("--tout", "--cycles", "8");

        assertThat(execution.code()).as(execution.journal()).isZero();
    }

    @Test
    @DisplayName("trames tronquées : chacune est refusée par le décodeur de production (sortie 0, refus attendu)")
    void tramesAltereesRefusees() {
        Execution execution = executer("--tout", "--cycles", "1", "--alteration", "tronquee");

        assertThat(execution.code()).as(execution.journal()).isZero();
    }

    @Test
    @DisplayName("identifiants refusés : le banc s'arrête en le disant (sortie 3), sans rien vérifier")
    void identifiantsRefuses() {
        identifiant = "inconnu-" + UUID.randomUUID().toString().substring(0, 8);

        Execution execution = executer("--tout", "--cycles", "1");

        assertThat(execution.code()).as(execution.journal()).isEqualTo(3);
    }
}
