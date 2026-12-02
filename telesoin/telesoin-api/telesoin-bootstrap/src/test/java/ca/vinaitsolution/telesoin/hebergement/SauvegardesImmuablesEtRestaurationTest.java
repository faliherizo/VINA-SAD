package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import liquibase.Scope;
import liquibase.command.CommandScope;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Sauvegardes immuables et restauration éprouvée (Devis 13.7, 17.2, 17.3, 17.4 — ADR-0107, US-459).
 *
 * <p>La base de la pile (PostgreSQL 16 + pgBackRest, {@code outils/sauvegarde}) archive ses journaux de transactions
 * vers un coffre MinIO à verrou d'objet en mode conformité, joint en TLS. Le scénario, joué une fois :
 *
 * <ol>
 *   <li>schéma complet par les migrations Liquibase et cohorte de démonstration (contexte {@code demo});</li>
 *   <li>sauvegarde complète par le script livré ({@code sauvegarder.sh});</li>
 *   <li>activité après la sauvegarde, puis empreintes de chaque table à l'instant T1;</li>
 *   <li>corruption logique après T1 (lignes effacées par erreur);</li>
 *   <li>écritures continues, puis perte brutale du serveur ({@code docker kill}), sans arrêt propre.</li>
 * </ol>
 *
 * <p>Chaque essai restaure alors dans une base vierge : à T1 (corruption logique, empreintes identiques table par
 * table) ou au plus loin (perte du serveur, perte de données mesurée). L'empreinte d'une table est celle du moteur de
 * destruction ({@code EffaceurDeDonneesJdbc}) : SHA-256 des lignes en texte, triées, précédé du nombre de lignes.
 *
 * <p>Les cibles comparées sont celles des documents, aucune n'est inventée : RPO 1 h et RTO 4 h (Devis 17.2, 17.3);
 * corruption logique RTO 2 h, RPO 15 min ({@code 08_disponibilite_continuite_slo.md §8.3}). Le RTO mesuré est la part
 * technique — restaurer, rejouer, vérifier — sans la détection ni la décision (§8.4).
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Sauvegardes immuables et restauration éprouvée (Devis 13.7, 17.2 à 17.4, ADR-0107)")
class SauvegardesImmuablesEtRestaurationTest {

    private static final Duration RPO_DU_DEVIS = Duration.ofHours(1);
    private static final Duration RTO_DU_DEVIS = Duration.ofHours(4);
    private static final Duration RPO_CORRUPTION_LOGIQUE = Duration.ofMinutes(15);
    private static final Duration RTO_CORRUPTION_LOGIQUE = Duration.ofHours(2);
    /** Le délai d'archivage de la pile ({@code TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE}) : la borne attendue du RPO. */
    private static final int DELAI_ARCHIVAGE_SECONDES = 60;
    private static final Duration ECRITURES_AVANT_LA_PANNE = Duration.ofSeconds(DELAI_ARCHIVAGE_SECONDES + 25);
    private static final String UTILISATEUR = "telesoin";
    private static final String MOT_DE_PASSE = "telesoin-essai";
    private static final String SEAU = "telesoin-sauvegardes";
    private static final String EMPREINTE = "select count(*) || ':' || encode(sha256(convert_to(coalesce("
            + "string_agg(ligne::text, E'\\n' order by ligne::text), ''), 'UTF8')), 'hex') from %s ligne";

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> coffre;
    private GenericContainer<?> primaire;
    private CertificatsDEssai certificats;
    private final Map<String, String> reglages = new HashMap<>();
    private SortedMap<String, String> empreintesAT1;
    private String t1;
    private OffsetDateTime derniereEcritureConfirmee;
    private Duration dureeDeLaSauvegarde;

    @BeforeAll
    void sauvegarderPuisPerdreLeServeur() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        certificats = BacASableDHebergement.certificats(outillage, "coffre");
        demarrerLeCoffre();
        preparerLeCoffre();

        primaire = base("primaire").withEnv("TELESOIN_SAUVEGARDE_ARCHIVAGE", "actif")
                .withEnv("TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE", String.valueOf(DELAI_ARCHIVAGE_SECONDES))
                .withEnv("POSTGRES_DB", UTILISATEUR).withEnv("POSTGRES_USER", UTILISATEUR)
                .withEnv("POSTGRES_PASSWORD", MOT_DE_PASSE)
                // Une base neuve démarre deux fois : le serveur provisoire de l'initialisation, puis le vrai.
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2)
                        .withStartupTimeout(DEMARRAGE));
        primaire.start();
        migrerEtPeupler();

        long debut = System.nanoTime();
        ExecResult sauvegarde = primaire.execInContainer("sauvegarder.sh", "full");
        dureeDeLaSauvegarde = Duration.ofNanos(System.nanoTime() - debut);
        assertThat(sauvegarde.getExitCode()).as(sauvegarde.getStderr() + sauvegarde.getStdout()).isZero();
        // pgBackRest date la fin de la sauvegarde à la seconde : T1 lu dans la même seconde pouvait la précéder, et la
        // restauration à T1 ne trouvait aucune sauvegarde achevée avant (erreur 075, sous charge, final34).
        Thread.sleep(1500);

        try (Connection connexion = connexion(primaire)) {
            executer(connexion, "create table activite_apres_sauvegarde (rang int primary key, note text not null)",
                    "insert into activite_apres_sauvegarde select rang, 'note ' || rang "
                            + "from generate_series(1, 500) rang",
                    "create table battement (horodatage timestamptz primary key default clock_timestamp())");
            empreintesAT1 = empreintes(connexion);
            t1 = lireUneValeur(connexion, "select clock_timestamp()::text");
            Thread.sleep(1500);
            executer(connexion, "delete from activite_apres_sauvegarde where rang > 100");
            ecrireJusquALaPanne(connexion);
        }
        DockerClientFactory.instance().client().killContainerCmd(primaire.getContainerId()).exec();
        System.out.printf("MESURE sauvegarde complète (base peuplée, %d tables) : %d s%n", empreintesAT1.size(),
                dureeDeLaSauvegarde.toSeconds());
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {primaire, coffre, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("restauration à un instant donné : chaque table identique à T1, au nombre de lignes et à l'empreinte près")
    void restaurationAUnInstantDonne() throws Exception {
        long debut = System.nanoTime();
        try (GenericContainer<?> restauree = restaurer(t1)) {
            SortedMap<String, String> restaurees;
            try (Connection connexion = connexion(restauree)) {
                restaurees = empreintes(connexion);
            }
            Duration rto = Duration.ofNanos(System.nanoTime() - debut);
            System.out.printf("MESURE RTO technique, restauration à T1 + vérification de %d tables : %d s%n",
                    restaurees.size(), rto.toSeconds());

            assertThat(restaurees).isEqualTo(empreintesAT1);
            assertThat(empreintesAT1.get("activite_apres_sauvegarde")).startsWith("500:");
            assertThat(empreintesAT1).hasSizeGreaterThan(100);
            assertThat(rto).isLessThan(RTO_CORRUPTION_LOGIQUE).isLessThan(RTO_DU_DEVIS);
        }
    }

    @Test
    @Order(2)
    @DisplayName("perte du serveur : restauration au plus loin, perte de données bornée par le délai d'archivage")
    void restaurationApresPerteDuServeur() throws Exception {
        long debut = System.nanoTime();
        try (GenericContainer<?> restauree = restaurer("derniere")) {
            OffsetDateTime derniereRecuperee;
            String activite;
            try (Connection connexion = connexion(restauree)) {
                derniereRecuperee = OffsetDateTime.parse(lireUneValeur(connexion,
                        "select to_char(max(horodatage) at time zone 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS.USZ') "
                                + "from battement"));
                activite = lireUneValeur(connexion, "select count(*)::text from activite_apres_sauvegarde");
            }
            Duration rto = Duration.ofNanos(System.nanoTime() - debut);
            Duration rpo = Duration.between(derniereRecuperee, derniereEcritureConfirmee);
            System.out.printf("MESURE RPO, perte brutale du serveur (archivage toutes les %d s au plus) : %d s%n",
                    DELAI_ARCHIVAGE_SECONDES, rpo.toSeconds());
            System.out.printf("MESURE RTO technique, restauration au plus loin : %d s%n", rto.toSeconds());

            assertThat(activite).as("la corruption, postérieure à T1, est rejouée elle aussi").isEqualTo("100");
            // Au pire, un segment vient d'être fermé et n'a pas fini de partir quand le serveur tombe : deux délais.
            assertThat(rpo.isNegative()).isFalse();
            assertThat(rpo).isLessThanOrEqualTo(Duration.ofSeconds(2L * DELAI_ARCHIVAGE_SECONDES))
                    .isLessThan(RPO_CORRUPTION_LOGIQUE).isLessThan(RPO_DU_DEVIS);
            assertThat(rto).isLessThan(RTO_DU_DEVIS);
        }
    }

    @Test
    @Order(3)
    @DisplayName("le coffre est immuable : ni suppression, ni levée du verrou, ni écrasement d'une sauvegarde réelle")
    void coffreImmuable() throws Exception {
        ExecResult preuve = avecLeCoffre("eprouver-l-immuabilite.sh");

        assertThat(preuve.getExitCode()).as(preuve.getStderr()).isZero();
        assertThat(preuve.getStdout())
                .contains("PREUVE 1 réussie : verrou COMPLIANCE", "PREUVE 2 réussie : contenu chiffré",
                        "PREUVE 3 réussie : refus par le verrou — la suppression de la version",
                        "PREUVE 3 réussie : refus par le verrou — la suppression avec contournement du verrou",
                        "PREUVE 4 réussie : refus par le verrou — la levée du verrou",
                        "PREUVE 4 réussie : refus par le verrou — le passage en mode gouvernance",
                        "PREUVE 5 réussie : l'écrasement ajoute la version",
                        "PREUVE 6 réussie : refus par le verrou — la suppression du seau")
                .doesNotContain("ÉCHEC");
    }

    @Test
    @Order(4)
    @DisplayName("sans phrase de chiffrement, la base refuse d'archiver plutôt que d'écrire des données en clair")
    void archivageEnClairRefuse() {
        try (GenericContainer<?> sansChiffrement = base("sans-chiffrement")
                .withEnv("TELESOIN_SAUVEGARDE_ARCHIVAGE", "actif")
                .withEnv("PGBACKREST_REPO1_CIPHER_PASS", "")
                .withEnv("POSTGRES_PASSWORD", MOT_DE_PASSE)
                .withCreateContainerCmdModifier(commande -> commande.withEntrypoint("sh", "-c",
                        "demarrer-la-base.sh postgres; echo \"code de sortie $?\"; sleep 600"))
                .waitingFor(Wait.forLogMessage(".*code de sortie.*", 1).withStartupTimeout(DEMARRAGE))) {
            sansChiffrement.start();

            assertThat(sansChiffrement.getLogs()).contains("Sauvegarde refusée : le dépôt doit être chiffré")
                    .contains("code de sortie 64").doesNotContain("database system is ready");
        }
    }

    @SuppressWarnings("resource") // arrêté en fin de classe
    private void demarrerLeCoffre() {
        coffre = new GenericContainer<>(BacASableDHebergement.IMAGE_COFFRE)
                .withNetwork(reseau).withNetworkAliases("coffre")
                .withEnv("MINIO_ROOT_USER", "racine").withEnv("MINIO_ROOT_PASSWORD", "racine-secret-essai")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withCommand("server", "/data", "--address", ":9000", "--certs-dir", "/certificats")
                .waitingFor(Wait.forLogMessage(".*API: https://.*", 1).withStartupTimeout(DEMARRAGE));
        coffre.start();
    }

    private void preparerLeCoffre() throws Exception {
        ExecResult preparation = avecLeCoffre("preparer-le-coffre.sh");
        assertThat(preparation.getExitCode()).as(preparation.getStderr()).isZero();
        assertThat(preparation.getStdout()).contains("COMPLIANCE");

        reglages.putAll(Map.of("PGBACKREST_STANZA", "telesoin", "PGBACKREST_PG1_PATH", "/var/lib/postgresql/data",
                "PGBACKREST_PG1_USER", UTILISATEUR, "PGBACKREST_REPO1_TYPE", "s3", "PGBACKREST_REPO1_PATH", "/telesoin",
                "PGBACKREST_REPO1_S3_BUCKET", SEAU, "PGBACKREST_REPO1_S3_ENDPOINT", "coffre",
                "PGBACKREST_REPO1_STORAGE_PORT", "9000", "PGBACKREST_REPO1_S3_REGION", "us-east-1",
                "PGBACKREST_REPO1_S3_URI_STYLE", "path"));
        reglages.putAll(Map.of("PGBACKREST_REPO1_S3_KEY", "sauvegarde",
                "PGBACKREST_REPO1_S3_KEY_SECRET", "sauvegarde-secret-essai",
                "PGBACKREST_REPO1_STORAGE_CA_FILE", "/certificats/ca.crt",
                "PGBACKREST_REPO1_CIPHER_TYPE", "aes-256-cbc",
                "PGBACKREST_REPO1_CIPHER_PASS", "phrase-de-chiffrement-d-essai",
                "PGBACKREST_REPO1_RETENTION_FULL_TYPE", "time", "PGBACKREST_REPO1_RETENTION_FULL", "1",
                "PGBACKREST_START_FAST", "y", "PGBACKREST_LOG_LEVEL_FILE", "off"));
    }

    /** Un script de l'outillage, avec les réglages du coffre que la pile lui donne. */
    private ExecResult avecLeCoffre(String script) throws Exception {
        return outillage.execInContainer("env", "SSL_CERT_FILE=/tmp/certificats/ca.crt",
                "TELESOIN_COFFRE_ADRESSE=https://coffre:9000", "TELESOIN_COFFRE_RACINE_CLE=racine",
                "TELESOIN_COFFRE_RACINE_SECRET=racine-secret-essai", "TELESOIN_COFFRE_SEAU=" + SEAU,
                "TELESOIN_COFFRE_VERROU_JOURS=1", "TELESOIN_COFFRE_SAUVEGARDE_CLE=sauvegarde",
                "TELESOIN_COFFRE_SAUVEGARDE_SECRET=sauvegarde-secret-essai", "PGBACKREST_REPO1_PATH=/telesoin",
                script);
    }

    @SuppressWarnings("resource") // arrêté par l'appelant
    private GenericContainer<?> base(String nom) {
        return new GenericContainer<>(BacASableDHebergement.imageDeLaBase())
                .withNetwork(reseau).withNetworkAliases(nom)
                .withEnv(reglages)
                .withCopyToContainer(Transferable.of(certificats.autorite(), 0644), "/certificats/ca.crt")
                .withExposedPorts(5432);
    }

    /** Une base vierge, restaurée depuis le coffre avant son premier démarrage. */
    @SuppressWarnings("resource") // fermée par l'appelant
    private GenericContainer<?> restaurer(String cible) {
        GenericContainer<?> restauree = base("restauree").withEnv("TELESOIN_RESTAURATION", cible)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 1)
                        .withStartupTimeout(DEMARRAGE));
        restauree.start();
        return restauree;
    }

    private void migrerEtPeupler() throws Exception {
        String adresse = adresse(primaire);
        Map<String, Object> portee = Map.of(Scope.Attr.resourceAccessor.name(), new ClassLoaderResourceAccessor());
        Scope.child(portee, () ->
                new CommandScope("update")
                        .addArgumentValue("url", adresse)
                        .addArgumentValue("username", UTILISATEUR)
                        .addArgumentValue("password", MOT_DE_PASSE)
                        .addArgumentValue("changelogFile", "db/changelog/db.changelog-master.yaml")
                        .addArgumentValue("contexts", "demo")
                        .execute());
    }

    /** Écrit un battement toutes les demi-secondes, chacun confirmé, jusqu'à la perte du serveur. */
    private void ecrireJusquALaPanne(Connection connexion) throws Exception {
        long fin = System.nanoTime() + ECRITURES_AVANT_LA_PANNE.toNanos();
        try (PreparedStatement battement = connexion.prepareStatement(
                "insert into battement default values returning to_char(horodatage at time zone 'UTC', "
                        + "'YYYY-MM-DD\"T\"HH24:MI:SS.USZ')")) {
            while (System.nanoTime() < fin) {
                try (ResultSet resultat = battement.executeQuery()) {
                    resultat.next();
                    derniereEcritureConfirmee = OffsetDateTime.parse(resultat.getString(1));
                }
                Thread.sleep(500);
            }
        }
    }

    private static SortedMap<String, String> empreintes(Connection connexion) throws SQLException {
        List<String> tables = new ArrayList<>();
        try (Statement requete = connexion.createStatement();
             ResultSet resultat = requete.executeQuery(
                     "select tablename from pg_tables where schemaname = current_schema() order by 1")) {
            while (resultat.next()) {
                tables.add(resultat.getString(1));
            }
        }
        SortedMap<String, String> empreintes = new TreeMap<>();
        for (String table : tables) {
            empreintes.put(table, lireUneValeur(connexion,
                    EMPREINTE.formatted("\"" + table.replace("\"", "\"\"") + "\"")));
        }
        return empreintes;
    }

    private static void executer(Connection connexion, String... instructions) throws SQLException {
        try (Statement requete = connexion.createStatement()) {
            for (String instruction : instructions) {
                requete.execute(instruction);
            }
        }
    }

    private static String lireUneValeur(Connection connexion, String sql) throws SQLException {
        try (Statement requete = connexion.createStatement(); ResultSet resultat = requete.executeQuery(sql)) {
            resultat.next();
            return resultat.getString(1);
        }
    }

    private static Connection connexion(GenericContainer<?> base) throws SQLException {
        return DriverManager.getConnection(adresse(base), UTILISATEUR, MOT_DE_PASSE);
    }

    private static String adresse(GenericContainer<?> base) {
        return "jdbc:postgresql://" + base.getHost() + ":" + base.getMappedPort(5432) + "/" + UTILISATEUR;
    }
}
