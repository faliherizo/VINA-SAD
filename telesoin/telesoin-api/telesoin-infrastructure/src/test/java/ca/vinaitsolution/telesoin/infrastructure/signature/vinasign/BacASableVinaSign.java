package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import com.github.dockerjava.api.exception.NotFoundException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Assumptions;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.Container;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * Le vrai serveur VinaSign et ses dépendances de bac à sable, en conteneurs (ADR-0093) : PostgreSQL 16 avec le compte
 * applicatif soumis à la RLS (infra/base de VinaSign), l'ICP d'essai de VinaSign (autorité racine, cachet PKCS#12,
 * horodatage RFC 3161) et le serveur, configurés comme le fait la chaîne de VinaSign (ci.sh) en environnement
 * « bac-a-sable ». L'application cliente Télésoin y est enregistrée comme l'exploitation de VinaSign le fait (VS-011) :
 * organisation active au plan par défaut, JWKS public, portée {@code empreintes-signer}.
 *
 * <p>Images construites depuis les sources de VinaSign par {@code telesoin/outils/vinasign/preparer-images.sh}.
 * Absentes, les essais sont ignorés en le disant, sauf si {@code -Dvinasign.exige=true} les rend obligatoires.
 *
 * <p>Le stockage objet (Azurite) et l'antivirus ne servent qu'au mode « document » de VinaSign : une chaîne de
 * connexion bien formée, sans service derrière, suffit au démarrage. La connexion à la base désignée par
 * {@code VINASIGN_DB_URL} est fournie par VinaSign lui-même ({@code ConnexionBaseEnvironnement}) : le harnais n'y ajoute
 * plus rien, un second {@code JdbcConnectionDetails} empêcherait le serveur de démarrer.
 */
final class BacASableVinaSign implements AutoCloseable {

    static final String IMAGE_SERVEUR = System.getProperty("vinasign.image", "vinasign-serveur:telesoin");
    /**
     * Le serveur qui a la route d'horodatage (VS-165). Distinct tant que la signature sur place n'est que sur la branche
     * « correctifs-telesoin » de VinaSign : après sa fusion, une seule image suffira.
     */
    static final String IMAGE_HORODATAGE = System.getProperty("vinasign.image-horodatage",
            "vinasign-serveur:telesoin-horodatage");
    static final String IMAGE_ICP = System.getProperty("vinasign.image-icp", "vinasign-icp:telesoin");
    static final String EMETTEUR = "http://vinasign.essai";
    /** L'origine de Télésoin déclarée par l'application cliente : seule autorisée à intégrer ses sessions (VS-055). */
    static final String ORIGINE_TELESOIN = "https://telesoin.essai";
    /** L'interface du signataire de VinaSign (VS-046) : l'adresse des sessions intégrées commence par elle. */
    static final String URL_SIGNATAIRE = "https://signer.vinasign.essai";

    private final Network reseau = Network.newNetwork();
    private final GenericContainer<?> base;
    private final GenericContainer<?> icp;
    private final GenericContainer<?> serveur;

    private BacASableVinaSign(String image, String motDePasse, String motDePasseApplicatif) throws Exception {
        base = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine")).withNetwork(reseau)
                .withNetworkAliases("base")
                .withEnv(Map.of("POSTGRES_DB", "vinasign", "POSTGRES_USER", "vinasign", "POSTGRES_PASSWORD", motDePasse))
                .withCopyToContainer(Transferable.of("create role vinasign_application login nosuperuser nobypassrls "
                        + "nocreaterole nocreatedb password '" + motDePasseApplicatif + "';\n"),
                        "/docker-entrypoint-initdb.d/01-compte-applicatif.sql")
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2)
                        .withStartupTimeout(Duration.ofMinutes(2)));
        icp = new GenericContainer<>(DockerImageName.parse(IMAGE_ICP)).withNetwork(reseau).withNetworkAliases("icp")
                .withCommand("sh", "/icp/lancer.sh").withTmpFs(Map.of("/etat", "rw,mode=1777"))
                .withEnv(Map.of("ICP_PORT", "28090", "ICP_URL_PUBLIQUE", "http://icp:28090", "VALIDATION_PORT", "28093"))
                .waitingFor(Wait.forLogMessage(".*ICP initialisée.*", 1).withStartupTimeout(Duration.ofMinutes(4)));
        base.start();
        icp.start();
        byte[] cachet = Base64.getDecoder().decode(executer(icp, "base64", "-w0", "/etat/cachet.p12").trim());
        String motDePasseDuCachet = executer(icp, "cat", "/etat/mot-de-passe.txt").trim();
        // VS-ADR-015 : VinaSign ne reçoit un jeton d'horodatage que d'une autorité dont la racine est une ancre
        // déclarée; hors ligne, celle de l'ICP d'essai, comme le fait ci.sh de VinaSign.
        String racine = executer(icp, "cat", "/etat/ac/ac.pem");
        serveur = new GenericContainer<>(DockerImageName.parse(image)).withNetwork(reseau).withExposedPorts(8300)
                .withEnv(environnement(motDePasse, motDePasseApplicatif, motDePasseDuCachet))
                .withCopyToContainer(Transferable.of(cachet, 0644), "/tmp/cachet.p12")
                .withCopyToContainer(Transferable.of(racine.getBytes(StandardCharsets.UTF_8), 0644), "/tmp/ancre.pem")
                .waitingFor(Wait.forHttp("/actuator/health").forStatusCode(200)
                        .withStartupTimeout(Duration.ofMinutes(6)));
        serveur.start();
    }

    private static Map<String, String> environnement(String motDePasse, String motDePasseApplicatif,
                                                     String motDePasseDuCachet) {
        return Map.ofEntries(Map.entry("VINASIGN_DB_URL", "jdbc:postgresql://base:5432/vinasign"),
                Map.entry("VINASIGN_DB_UTILISATEUR", "vinasign"), Map.entry("VINASIGN_DB_MDP", motDePasse),
                Map.entry("VINASIGN_DB_MDP_APPLICATIF", motDePasseApplicatif),
                Map.entry("VINASIGN_JETONS_EMETTEUR", EMETTEUR),
                Map.entry("VINASIGN_JETONS_AUDIENCE", EMETTEUR + "/api"),
                Map.entry("VINASIGN_JETONS_CLE_EPHEMERE", "true"),
                Map.entry("VINASIGN_CLE_CODES", aleatoire()), Map.entry("VINASIGN_CLE_CHIFFREMENT", aleatoire()),
                Map.entry("VINASIGN_STOCKAGE_CONNEXION", "DefaultEndpointsProtocol=http;AccountName=vinasign;AccountKey="
                        + aleatoire() + ";BlobEndpoint=http://stockage:10000/vinasign"),
                Map.entry("VINASIGN_CACHET_FOURNISSEUR", "pkcs12"),
                Map.entry("VINASIGN_CACHET_MAGASIN", "/tmp/cachet.p12"),
                Map.entry("VINASIGN_CACHET_MOT_DE_PASSE", motDePasseDuCachet),
                Map.entry("VINASIGN_ENVIRONNEMENT", "bac-a-sable"),
                Map.entry("VINASIGN_SIGNATAIRE_URL", URL_SIGNATAIRE),
                Map.entry("VINASIGN_HORODATAGE_URL", "http://icp:28090/tsa"),
                Map.entry("VINASIGN_HORODATAGE_ANCRES", "file:/tmp/ancre.pem"));
    }

    /** Démarre le bac à sable; ignore l'essai si les images de VinaSign ne sont pas construites ici. */
    static BacASableVinaSign demarrer() throws Exception {
        return demarrer(IMAGE_SERVEUR);
    }

    static BacASableVinaSign demarrer(String image) throws Exception {
        exigerLesImages(image);
        return new BacASableVinaSign(image, aleatoireHex(), aleatoireHex());
    }

    private static void exigerLesImages(String image) {
        boolean exige = Boolean.getBoolean("vinasign.exige");
        boolean presentes;
        try {
            DockerClientFactory.instance().client().inspectImageCmd(image).exec();
            DockerClientFactory.instance().client().inspectImageCmd(IMAGE_ICP).exec();
            presentes = true;
        } catch (NotFoundException | IllegalStateException absente) {
            presentes = false;
        }
        if (!presentes && !exige) {
            Assumptions.abort("Images de VinaSign absentes (" + image + ", " + IMAGE_ICP + ") : lancer "
                    + "telesoin/outils/vinasign/preparer-images.sh.");
        }
    }

    /**
     * Enregistre l'application cliente Télésoin, comme l'exploitation de VinaSign le fait (VS-011) : une organisation
     * active au plan par défaut, puis l'application de bac à sable avec sa clé publique, les portées de la signature
     * d'empreinte et de la signature personnelle (ADR-0126), et l'origine de Télésoin.
     */
    AccesVinaSign enregistrer(KeyPair cles) throws IOException, InterruptedException {
        String organisation = UUID.randomUUID().toString();
        String client = "telesoin-" + UUID.randomUUID();
        String kid = UUID.randomUUID().toString();
        String jwks = "{\"keys\":[" + new RSAKey.Builder((RSAPublicKey) cles.getPublic()).keyID(kid)
                .keyUse(KeyUse.SIGNATURE).algorithm(JWSAlgorithm.RS256).build().toJSONString() + "]}";
        executer(base, "psql", "-v", "ON_ERROR_STOP=1", "-U", "vinasign", "-d", "vinasign", "-c", """
                insert into organisation (id, nom, statut, plan, cree_le, modifie_le)
                  select '%1$s', 'Télésoin (essais)', 'active', v.code, now(), now() from referentiel_valeur v
                  join referentiel_type t on t.id = v.type_id
                  where t.code = 'plan' and v.attributs ->> 'parDefaut' = 'true' and v.tenant_id is null;
                insert into application_cliente (tenant_id, client_id, nom, environnement, jwks, portees, origines_integration)
                  select '%1$s', '%2$s', 'Télésoin', (select v.code from referentiel_valeur v
                    join referentiel_type t on t.id = v.type_id where t.code = 'environnement-application'
                    and v.tenant_id is null and v.actif order by v.ordre limit 1), '%3$s'::jsonb,
                    array['empreintes-signer', 'enveloppes-creer', 'signataires-gerer', 'enveloppes-envoyer',
                    'enveloppes-lire', 'sessions-creer', 'horodatage'], array['%4$s']::text[];
                """.formatted(organisation, client, jwks, ORIGINE_TELESOIN));
        return new AccesVinaSign(adresse(), EMETTEUR, client, (RSAPrivateKey) cles.getPrivate(), Optional.of(kid));
    }

    /** La racine de l'autorité d'horodatage du bac à sable, en PEM (US-653). */
    String ancre() throws IOException, InterruptedException {
        return executer(icp, "cat", "/etat/ac/ac.pem");
    }

    URI adresse() {
        return URI.create("http://" + serveur.getHost() + ":" + serveur.getMappedPort(8300));
    }

    private static String executer(GenericContainer<?> conteneur, String... commande)
            throws IOException, InterruptedException {
        Container.ExecResult resultat = conteneur.execInContainer(StandardCharsets.UTF_8, commande);
        if (resultat.getExitCode() != 0) {
            throw new IllegalStateException(String.join(" ", commande[0]) + " : " + resultat.getStderr());
        }
        return resultat.getStdout();
    }

    private static String aleatoire() {
        byte[] octets = new byte[32];
        new SecureRandom().nextBytes(octets);
        return Base64.getEncoder().encodeToString(octets);
    }

    private static String aleatoireHex() {
        byte[] octets = new byte[16];
        new SecureRandom().nextBytes(octets);
        return HexFormat.of().formatHex(octets);
    }

    @Override
    public void close() {
        serveur.stop();
        icp.stop();
        base.stop();
        reseau.close();
    }
}
