package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Socle des tests d'adaptateurs de persistance sur une <strong>vraie base PostgreSQL</strong>.
 *
 * <p>Un seul conteneur pour toute l'exécution, démarré au premier besoin et jamais arrêté avant la
 * fin de la JVM. Pourquoi pas {@code @Container} : un conteneur déclaré ainsi est arrêté à la fin
 * de chaque classe, alors que Spring garde en cache le contexte qui pointe vers lui — la classe
 * suivante hériterait d'une source de données morte. Un conteneur unique garde le cache utile :
 * toutes les classes qui étendent ce socle partagent le même contexte, démarré une fois.
 *
 * <p>Sans démon Docker, les classes sont ignorées plutôt qu'en échec, comme
 * {@link PersistanceSurPostgresTest}.
 */
@SpringBootTest
@EssaiDIntegration
@ActiveProfiles("test-postgres")
@EnabledIf("dockerDisponible")
@org.junit.jupiter.api.extension.ExtendWith(PrepareCommeLesMigrations.class)
public abstract class SurPostgresReel {

    private static PostgreSQLContainer<?> postgres;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @SuppressWarnings("resource") // conteneur de la JVM, arrêté par Testcontainers (Ryuk) à la sortie
    public static synchronized PostgreSQLContainer<?> conteneur() {
        if (postgres == null) {
            postgres = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("telesoin")
                    .withUsername("telesoin")
                    .withPassword("telesoin")
                    // Chaque essai aux réglages propres (flux HL7, SFTP, DCI…) garde son contexte Spring en cache, et
                    // son pool : la limite par défaut de 100 connexions ne suffit plus.
                    .withCommand("postgres", "-c", "max_connections=300");
            postgres.start();
        }
        return postgres;
    }

    @Autowired
    private CatalogueDesModules catalogue;

    @Autowired
    private DepotModulesDuTenant modulesDuTenant;

    @Autowired
    private DepotEtablissements etablissements;

    @Autowired
    private ca.vinaitsolution.telesoin.domain.usager.DepotUsagers usagers;

    private static final java.util.concurrent.atomic.AtomicInteger NUMEROS = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * Inscrit un usager au registre de l'établissement et rend son identifiant.
     *
     * <p>Toute écriture au dossier exige la preuve que l'usager y est inscrit (ADR-0155) : un identifiant tiré au
     * hasard reçoit 404, comme l'usager d'un autre établissement. Le numéro d'assurance maladie, unique par
     * établissement, change à chaque appel; son chiffre de contrôle est celui que la règle du domaine accepte.
     */
    protected ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager inscritAuRegistre(IdentifiantEtablissement ou) {
        ca.vinaitsolution.telesoin.domain.usager.Usager usager = ca.vinaitsolution.telesoin.domain.usager.Usager.inscrire(
                ou, new ca.vinaitsolution.telesoin.domain.usager.Usager.Identite(numeroDAssuranceMaladie(), "Essai",
                        "Lucie", java.time.LocalDate.of(1948, 3, 12), null, null),
                ca.vinaitsolution.telesoin.domain.usager.SourceUsager.SAISIE_MANUELLE, java.time.Instant.now(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    /** Quatre lettres tirées d'un compteur, puis le premier suffixe que la règle du chiffre de contrôle admet. */
    static ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie numeroDAssuranceMaladie() {
        int rang = NUMEROS.getAndIncrement();
        StringBuilder lettres = new StringBuilder();
        for (int position = 0; position < 4; position++) {
            lettres.append((char) ('A' + rang % 26));
            rang /= 26;
        }
        for (int suffixe = 0; suffixe < 100; suffixe++) {
            String candidat = lettres + "485312" + String.format("%02d", suffixe);
            if (ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie.estValide(candidat)) {
                return new ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie(candidat);
            }
        }
        throw new IllegalStateException("aucun numéro d'assurance maladie valide pour " + lettres);
    }

    /**
     * Inscrit un établissement neuf au registre et le rend.
     *
     * <p>Les tables cloisonnées portent une clé étrangère vers le registre : la base refuse une
     * donnée d'un établissement inconnu. Chaque essai crée donc le sien, avec un code unique, ce
     * qui l'isole aussi des autres essais qui partagent la même base.
     */
    protected IdentifiantEtablissement nouvelEtablissement() {
        return nouvelEtablissement("T-" + UUID.randomUUID().toString().substring(0, 8));
    }

    /** Un établissement d'essai sous ce code, quand la configuration doit le connaître avant l'essai. */
    protected IdentifiantEtablissement nouvelEtablissement(String codeChoisi) {
        IdentifiantEtablissement code = new IdentifiantEtablissement(codeChoisi);
        etablissements.enregistrer(Etablissement.inscrire(code, "Établissement d'essai " + code,
                "essai.integration", Instant.now()));
        // Établissement d'essai complet : tous les modules, depuis toujours. Les règles
        // d'activation (dépendances, dates) ont leurs propres essais; ici, elles ne sont pas l'objet.
        java.util.Map<CleDeModule, ActivationDeModule> tous = new java.util.TreeMap<>();
        catalogue.modules().stream().filter(module -> !module.socle()).forEach(module ->
                tous.put(module.cle(), new ActivationDeModule(module.cle(),
                        java.time.LocalDate.of(2000, 1, 1), null)));
        modulesDuTenant.enregistrer(new ModulesDuTenant(code, tous));
        return code;
    }

    @DynamicPropertySource
    static void configurerLaSource(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", () -> conteneur().getJdbcUrl());
        registre.add("spring.datasource.username", () -> conteneur().getUsername());
        registre.add("spring.datasource.password", () -> conteneur().getPassword());
        registre.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        // Un petit pool par contexte d'essai, sans connexion gardée au repos : les contextes en cache s'additionnent.
        registre.add("spring.datasource.hikari.maximum-pool-size", () -> "4");
        registre.add("spring.datasource.hikari.minimum-idle", () -> "0");
    }
}
