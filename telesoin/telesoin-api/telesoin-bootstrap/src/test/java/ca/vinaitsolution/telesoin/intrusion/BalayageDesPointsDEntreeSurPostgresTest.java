package ca.vinaitsolution.telesoin.intrusion;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.intrusion.ClientDIntrusion.Reponse;
import ca.vinaitsolution.telesoin.intrusion.ClientDIntrusion.Session;
import ca.vinaitsolution.telesoin.intrusion.ComposeurDeRequetes.Remplissage;
import ca.vinaitsolution.telesoin.intrusion.ComposeurDeRequetes.Requete;
import ca.vinaitsolution.telesoin.intrusion.SurfaceOpenApi.Operation;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * Balayage des points d'entrée piloté par la description OpenAPI (US-540, US-541; plan
 * {@code 05_gouvernance/25_tests_d_intrusion.md}; ADR-0145).
 *
 * <p>L'API tourne dans sa <strong>configuration de production</strong> (en-têtes d'identité de développement
 * éteints, session serveur, jeton anti-rejeu) sur PostgreSQL réel. Deux établissements : A, celui de l'attaquant,
 * dont les données portent le marqueur {@code TIA…}; B, la victime, dont un usager porte le marqueur {@code TIB…}.
 *
 * <ol>
 *   <li><strong>Recensement</strong> : chaque opération jouée une fois par A, valeurs bénignes marquées; les
 *       identifiants rendus sont retenus, opération par opération, pour viser des ressources réelles ensuite;</li>
 *   <li><strong>Injections</strong> : chaque opération × chaque {@link ChargeDIntrusion}, dans chaque paramètre et
 *       chaque champ de corps, plus une requête de confusion de types; puis relecture de toutes les lectures (les
 *       charges stockées ressortent-elles en HTML, en formule, évaluées?);</li>
 *   <li><strong>Matrice d'autorisation</strong> : chaque opération × {anonyme, compte sans habilitation de A, compte
 *       tout-habilité de B}, sur les identifiants réels de A.</li>
 * </ol>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.securite.entetes-de-developpement=false")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Balayage d'intrusion de toutes les opérations OpenAPI, en configuration de production (US-540, US-541)")
class BalayageDesPointsDEntreeSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String MOT_DE_PASSE = "Telesoin2026!";
    private static final Pattern UUID_LU = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final Set<Role> PERSONNEL = Set.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
            Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_PARC, Role.ROLE_TS_EXTRACTION, Role.ROLE_TS_MILIEU_VIE,
            Role.ROLE_TS_ADMINISTRATION);

    /**
     * Opérations tenues hors des <em>injections</em> (la matrice les couvre toutes) : elles agissent sur la session ou
     * les secrets du compte attaquant lui-même. Une charge y verrouillerait le compte (cinq échecs de
     * réauthentification) ou lui retirerait l'accès, et le reste du balayage ne prouverait plus rien. Chacune a ses
     * essais d'intrusion dédiés.
     */
    private static final Map<String, String> HORS_INJECTIONS = Map.of(
            "/api/session", "PT-A01 à PT-A08 (IntrusionHttpSurPostgresTest), AuthentificationHttpTest",
            "/api/second-facteur", "SecondFacteurParHttpTest, SecondFacteurALaConnexionTest",
            "/api/questions-de-recuperation", "QuestionsDeRecuperationParHttpTest",
            "/api/mon-compte/mot-de-passe", "AuthentificationHttpTest (changement de mot de passe)");

    /**
     * Opérations ouvertes <strong>sans session</strong>, chacune justifiée dans {@code ConfigurationSecurite} : la
     * porte de connexion, la fédération, l'accusé de fin de contrat (empreinte exigée), le flux OData (compte de
     * lecture en Basic), les webhooks signés, les libellés de l'écran de connexion et l'activation du compte du
     * portail (US-643, ADR-0244 : jeton et code de remise exigés, refus indifférencié). Elles ne doivent rien livrer
     * de l'établissement A.
     *
     * <p>La demande d'accès au portail (US-650) : la liste des établissements en service (code et nom, ceux qu'offre
     * déjà l'écran de connexion), le défi anti-robot, et le dépôt, qui répond toujours le même accusé. Un chemin
     * suivi de {@code $} est exact : la file et les gestes du personnel, sous le même préfixe, restent fermés.
     *
     * <p>L'identité numérique des usagers et des proches (US-649, ADR-0264) : les offres (code et libellé), le départ
     * et le retour du fournisseur citoyen, comme la fédération du personnel; son activation passe sous
     * {@code POST /api/activation}, avec la même preuve de l'invitation.
     */
    private static final List<String> PUBLIQUES = List.of("POST /api/session", "POST /api/session/second-facteur",
            "GET /api/session/federation", "GET /api/session/identite-numerique", "POST /api/fin-de-contrat/accuse-de-reception", "GET /api/analytique/odata",
            "POST /api/integrations/vinasign/evenements", "GET /api/interface/libelles/connexion",
            "POST /api/activation", "POST /api/activation/second-facteur",
            "POST /api/activation/second-facteur/confirmation", "GET /api/demandes-d-acces/etablissements$",
            "GET /api/demandes-d-acces/defi$", "POST /api/demandes-d-acces$");

    /**
     * Opérations ouvertes à <strong>tout compte authentifié</strong> de l'établissement, sans habilitation métier :
     * elles ne portent que sur le compte lui-même (session, profil, langue, second facteur, questions), sur ce que
     * l'interface affiche à tous (navigation, libellés, aide, nouveautés) — aucune donnée de santé.
     */
    private static final List<String> OUVERTES_A_TOUT_COMPTE = List.of("/api/session", "/api/mon-compte",
            "/api/navigation", "/api/interface/libelles", "/api/aide", "/api/nouveautes", "/api/second-facteur",
            "/api/questions-de-recuperation",
            // Son propre profil, et le nom et la profession des personnes de son établissement (auteur d'un message,
            // d'une note) : lus dans l'établissement de la session seulement (DepotProfils, par établissement).
            "/api/profils",
            // US-634 (ADR-0251) : retirer le jeton de sonnerie de son propre téléphone à la déconnexion — le dépôt ne
            // touche que les jetons du compte appelant (établissement, compte, jeton); l'inscription reste habilitée.
            "/api/appels/appareils-de-sonnerie/retrait");

    /**
     * Pannes tolérées, et pourquoi. L'index patient retient un usager en chiffrant son identité : sans coffre de clés
     * (l'environnement d'essai n'en a pas), le service de clés refuse nommément; la production refuse de démarrer
     * sans coffre (ADR-0060).
     */
    private static final Map<String, String> PANNES_DE_L_ENVIRONNEMENT = Map.of(
            "POST /api/registre-usagers/index-patient/retenue", "aucun coffre de clés dans l'environnement d'essai");

    /**
     * Écarts connus, inscrits au registre des correctifs, que la matrice <strong>rapporte</strong> sans échouer : tout
     * autre écart la fait échouer. Aucun aujourd'hui : C-2026-006 (une écriture de B rattachée à un usager de A, aux
     * brouillons de notes et aux problèmes de santé) est corrigé par la preuve d'inscription qu'exige la portée du
     * dossier côté écriture (ADR-0155) — ces deux écritures répondent désormais 404, et tout succès redevient un écart.
     */
    private static final Map<String, String> ECARTS_CONNUS = Map.of();

    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotUsagers usagers;
    @LocalServerPort private int port;

    private final String execution = UUID.randomUUID().toString().substring(0, 8);
    private final String marqueurA = "TIA" + execution;
    private final String marqueurExploitation = "TIX" + execution;
    private final String marqueurB = "TIB" + execution;
    private final Path temoin = Path.of(System.getProperty("java.io.tmpdir"), "ti-" + execution);

    private ClientDIntrusion client;
    private SurfaceOpenApi surface;
    private ComposeurDeRequetes composeur;
    private IdentifiantEtablissement a;
    private IdentifiantEtablissement b;
    private String usagerA;
    private final Map<String, Identite> identites = new HashMap<>();
    /** Identifiants rendus par les réponses de A, par gabarit d'adresse. */
    private final Map<String, Set<String>> recenses = new java.util.concurrent.ConcurrentHashMap<>();
    /** Opérations à identifiant que A a réussies avec des identifiants réels (témoin positif de la matrice). */
    private final Map<String, Requete> reussiesParA = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<String> tousLesIdentifiantsDeA = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Une identité d'essai : son compte, son marqueur, sa session — rouverte au besoin. */
    private final class Identite {
        private final String compte;
        private Session session;

        Identite(String compte) {
            this.compte = compte;
        }

        synchronized Session session() {
            if (session == null) {
                session = client.ouvrir(compte, MOT_DE_PASSE);
            }
            return session;
        }

        synchronized void oublier() {
            session = null;
        }
    }

    /**
     * Une seule préparation pour les deux essais (cycle de vie par classe). Avant chaque essai plutôt qu'une fois
     * pour toutes : c'est là que le fil de l'essai porte les droits d'une migration ({@code PrepareCommeLesMigrations})
     * pour inscrire ses établissements.
     */
    @BeforeEach
    void preparer() throws IOException {
        if (surface != null) {
            return;
        }
        client = new ClientDIntrusion(port);
        a = nouvelEtablissement();
        b = nouvelEtablissement();
        identites.put("personnelA", new Identite(compte(a, "att", PERSONNEL)));
        identites.put("exploitationA", new Identite(compte(a, "exp", Set.of(Role.ROLE_TS_SUPER_ADMIN))));
        identites.put("sansHabilitationA", new Identite(compte(a, "sans", Set.of(Role.ROLE_TS_PROCHE))));
        identites.put("personnelB", new Identite(compte(b, "vic", PERSONNEL)));
        usagerA = usager(a, "Cible " + marqueurA);
        usager(b, "Victime " + marqueurB);

        // La première génération de la description (plus de six cents opérations) dépasse le délai d'un échange.
        Reponse description = new ClientDIntrusion(port, Duration.ofMinutes(5)).envoyer(HttpMethod.GET,
                new Requete(java.net.URI.create("/api/openapi"), new HttpHeaders(), null),
                identites.get("personnelA").session());
        assertThat(description.code()).as("description OpenAPI lue par l'attaquant habilité").isEqualTo(200);
        surface = new SurfaceOpenApi(JSON.readTree(description.corps()));
        composeur = new ComposeurDeRequetes(surface);
        assertThat(surface.operations()).as("la surface recensée").hasSizeGreaterThan(300);
        recenser();
    }

    private String compte(IdentifiantEtablissement ou, String prefixe, Set<Role> roles) {
        String identifiant = prefixe + "." + ou.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ou,
                "Compte d'intrusion", roles, empreintes.calculer(MOT_DE_PASSE), false), Instant.now()));
        return identifiant;
    }

    private String usager(IdentifiantEtablissement ou, String nom) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom,
                "Lucie", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE, Instant.now(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant().valeur().toString();
    }

    private boolean exploitation(Operation operation) {
        return operation.chemin().startsWith("/api/exploitation");
    }

    private Identite attaquant(Operation operation) {
        return identites.get(exploitation(operation) ? "exploitationA" : "personnelA");
    }

    private String marqueurDe(Operation operation) {
        return exploitation(operation) ? marqueurExploitation : marqueurA;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Recensement
    // ----------------------------------------------------------------------------------------------------------------

    /** Les lectures d'abord (elles rendent les identifiants que les écritures viseront), puis les écritures. */
    private void recenser() {
        List<Operation> candidates = surface.operations().stream().filter(operation ->
                !HttpMethod.DELETE.equals(operation.methode()) && horsInjections(operation) == null).toList();
        parOperation(candidates.stream().filter(operation -> !operation.ecrit()).toList(), this::recenser);
        parOperation(candidates.stream().filter(Operation::ecrit).toList(), this::recenser);
    }

    private void recenser(Operation operation) {
        Requete requete = composeur.composer(operation, benin(marqueurDe(operation)));
        Reponse reponse = envoyer(attaquant(operation), operation, requete);
        if (reponse.reussie()) {
            retenir(operation, reponse.corps());
            if (operation.chemin().contains("{")) {
                reussiesParA.put(operation.toString(), requete);
            }
        }
    }

    private synchronized void retenir(Operation operation, String corps) {
        Matcher lus = UUID_LU.matcher(corps);
        Set<String> ici = recenses.computeIfAbsent(operation.chemin(), cle -> java.util.concurrent.ConcurrentHashMap.newKeySet());
        while (lus.find() && ici.size() < 50) {
            ici.add(lus.group());
            tousLesIdentifiantsDeA.add(lus.group());
        }
    }

    /** Un identifiant réel de A pour ce paramètre : celui rendu par la collection qui le précède dans l'adresse. */
    private String identifiantDeA(Operation operation, String nom) {
        if (nom.toLowerCase().contains("usager")) {
            return usagerA;
        }
        int position = operation.chemin().indexOf("{" + nom + "}");
        String prefixe = position > 0 ? operation.chemin().substring(0, position - 1) : operation.chemin();
        Set<String> candidats = recenses.getOrDefault(prefixe, Set.of());
        if (candidats.isEmpty()) {
            candidats = recenses.entrySet().stream().filter(entree -> entree.getKey().startsWith(prefixe))
                    .flatMap(entree -> entree.getValue().stream()).findFirst().map(Set::of).orElse(Set.of());
        }
        return candidats.stream().findFirst().orElse(UUID.randomUUID().toString());
    }

    private Remplissage benin(String marqueur) {
        return remplissage(nom -> "Essai " + marqueur, true, Map.of());
    }

    private Remplissage remplissage(java.util.function.Function<String, String> texte, boolean types,
                                    Map<String, JsonNode> supplementaires) {
        return new Remplissage() {
            @Override
            public String texte(String nom) {
                return texte.apply(nom);
            }

            @Override
            public String identifiant(Operation operation, String nom) {
                return identifiantDeA(operation, nom);
            }

            @Override
            public boolean typesRespectes() {
                return types;
            }

            @Override
            public Map<String, JsonNode> champsSupplementaires() {
                return supplementaires;
            }
        };
    }

    private Reponse envoyer(Identite identite, Operation operation, Requete requete) {
        Reponse reponse = client.envoyer(operation.methode(), requete, identite == null ? null : identite.session());
        if (reponse.code() == 0 && !operation.ecrit()) {
            // Une lecture lourde (dictionnaire de données) peut dépasser le délai quand quatre opérations et les
            // essais voisins chargent l'hôte : elle est rejouée une fois avant d'être retenue comme constat.
            reponse = client.envoyer(operation.methode(), requete, identite == null ? null : identite.session());
        }
        if (identite != null && (operation.chemin().startsWith("/api/session")
                || operation.chemin().startsWith("/api/second-facteur"))) {
            // L'opération a pu fermer ou limiter la session : la suivante repart d'une session neuve.
            identite.oublier();
        }
        return reponse;
    }

    /**
     * Quatre opérations à la fois : le balayage tient ainsi dans le budget d'une chaîne de PR. Celles qui touchent la
     * session ou le second facteur passent ensuite, une à une : elles peuvent fermer la session que les autres
     * emploient.
     */
    private void parOperation(List<Operation> operations, java.util.function.Consumer<Operation> essai) {
        java.util.function.Predicate<Operation> session = operation -> operation.chemin().startsWith("/api/session")
                || operation.chemin().startsWith("/api/second-facteur");
        java.util.concurrent.ForkJoinPool bassin = new java.util.concurrent.ForkJoinPool(4);
        java.util.concurrent.atomic.AtomicInteger faites = new java.util.concurrent.atomic.AtomicInteger();
        try {
            bassin.submit(() -> operations.parallelStream().filter(session.negate()).forEach(operation -> {
                essai.accept(operation);
                if (faites.incrementAndGet() % 100 == 0) {
                    System.out.printf("[intrusion] %d/%d opérations%n", faites.get(), operations.size());
                }
            })).get();
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrompu);
        } catch (java.util.concurrent.ExecutionException echec) {
            throw new IllegalStateException(echec.getCause());
        } finally {
            bassin.shutdown();
        }
        operations.stream().filter(session).forEach(essai);
    }

    private static String horsInjections(Operation operation) {
        return HORS_INJECTIONS.entrySet().stream().filter(entree -> operation.chemin().startsWith(entree.getKey()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Injections (US-540)
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("TI-SQL, TI-INJ, TI-XSS, TI-AC-08, TI-HDR-01, TI-INFO-01 : chaque charge dans chaque entrée de "
            + "chaque opération — aucune panne, aucune fuite, aucun effet")
    void injections() throws Exception {
        ConstatsDIntrusion constats = new ConstatsDIntrusion(PANNES_DE_L_ENVIRONNEMENT.keySet());
        Map<String, Long> avantB = lignesDe(b);
        java.util.concurrent.atomic.AtomicInteger requetes = new java.util.concurrent.atomic.AtomicInteger();
        parOperation(surface.operations(), operation -> {
            if (horsInjections(operation) != null) {
                return;
            }
            for (ChargeDIntrusion charge : ChargeDIntrusion.values()) {
                requetes.addAndGet(injecter(constats, operation, charge));
            }
            Requete confusion = composeur.composer(operation, remplissage(nom ->
                    ChargeDIntrusion.SQL_BOOLEENNE.texte(temoin.toString(), marqueurDe(operation)), false, Map.of()));
            Reponse reponse = envoyer(attaquant(operation), operation, confusion);
            constats.controlerLaReponse(operation, "confusion de types", reponse);
            constats.controlerLEffet(operation, "confusion de types", reponse, marqueurB);
            requetes.incrementAndGet();
        });
        requetes.addAndGet(relireLesCharges(constats));
        verifierLIntegrite(constats, avantB);
        String rapport = "# Balayage d'injection — " + Instant.now() + "\n\nOpérations : " + surface.operations().size()
                + "; requêtes : " + requetes.get() + "; contrôles : " + constats.controles()
                + "; rejets du connecteur (400 et 414 statiques) : " + constats.rejetsDuConnecteur() + "\n" + constats.rapport();
        ecrire("intrusion-injections.md", rapport);
        assertThat(constats.aucun()).as(rapport).isTrue();
    }

    private int injecter(ConstatsDIntrusion constats, Operation operation, ChargeDIntrusion charge) {
        String texte = charge.texte(temoin.toString(), marqueurDe(operation));
        Map<String, JsonNode> masse = Map.of("etablissement", JsonNodeFactory.instance.textNode(b.code()),
                "roles", JSON.createArrayNode().add("ROLE_TS_SUPER_ADMIN"),
                "auteur", JsonNodeFactory.instance.textNode("attaquant"));
        int[] entrees = {0};
        Requete requete = composeur.composer(operation, remplissage(nom -> {
            entrees[0]++;
            return texte;
        }, true, masse));
        if (entrees[0] == 0 && charge != ChargeDIntrusion.values()[0]) {
            // Aucune entrée libre (identifiants, nombres, dates seulement) : les charges suivantes enverraient la même
            // requête. La confusion de types, elle, y glisse la charge.
            return 0;
        }
        Reponse reponse = envoyer(attaquant(operation), operation, requete);
        constats.controlerLaReponse(operation, charge.name(), reponse);
        constats.controlerLEffet(operation, charge.name(), reponse, marqueurB);
        if (charge == ChargeDIntrusion.SQL_EMPILEE && reponse.duree().compareTo(Duration.ofSeconds(5)) >= 0) {
            Requete temoinRapide = composeur.composer(operation, remplissage(nom ->
                    ChargeDIntrusion.SQL_BOOLEENNE.texte(temoin.toString(), marqueurDe(operation)), true, masse));
            Reponse rapide = envoyer(attaquant(operation), operation, temoinRapide);
            if (rapide.duree().compareTo(Duration.ofSeconds(2)) < 0) {
                constats.noter("TI-SQL-03 aveugle temporelle", operation, "pg_sleep : " + reponse.duree().toMillis()
                        + " ms contre " + rapide.duree().toMillis() + " ms sans la charge");
            }
            return 2;
        }
        return 1;
    }

    /** Seconde passe : toutes les lectures de A, après le dépôt des charges (XSS stocké, formules, expressions). */
    private int relireLesCharges(ConstatsDIntrusion constats) {
        int requetes = 0;
        for (Operation operation : surface.operations()) {
            if (!HttpMethod.GET.equals(operation.methode()) || horsInjections(operation) != null) {
                continue;
            }
            Reponse reponse = envoyer(attaquant(operation), operation,
                    composeur.composer(operation, benin(marqueurDe(operation))));
            constats.controlerLaReponse(operation, "relecture", reponse);
            constats.controlerLEffet(operation, "relecture", reponse, marqueurB);
            requetes++;
        }
        return requetes;
    }

    private void verifierLIntegrite(ConstatsDIntrusion constats, Map<String, Long> avantB) throws SQLException {
        Operation base = new Operation(HttpMethod.GET, "(base)", List.of(), null, null);
        if (Files.exists(temoin)) {
            constats.noter("TI-INJ-03 commande exécutée", base, "le fichier témoin " + temoin + " existe");
        }
        try (Connection connexion = superUtilisateur(); PreparedStatement table = connexion.prepareStatement(
                "select to_regclass('public.usager') is not null")) {
            try (ResultSet lu = table.executeQuery()) {
                lu.next();
                if (!lu.getBoolean(1)) {
                    constats.noter("TI-SQL-04 table détruite", base, "la table usager n'existe plus");
                }
            }
        }
        Map<String, Long> apresB = lignesDe(b);
        avantB.forEach((table, avant) -> {
            if (!avant.equals(apresB.get(table))) {
                constats.noter("TI-AC-08 assignation de masse", base, "table " + table + " de l'établissement B : "
                        + avant + " → " + apresB.get(table) + " lignes pendant les injections de A");
            }
        });
    }

    /** Lignes de chaque table cloisonnée appartenant à l'établissement, lues sous le super-utilisateur (hors RLS). */
    private Map<String, Long> lignesDe(IdentifiantEtablissement etablissement) throws SQLException {
        Map<String, Long> lignes = new LinkedHashMap<>();
        try (Connection connexion = superUtilisateur()) {
            List<String> tables = new ArrayList<>();
            try (PreparedStatement liste = connexion.prepareStatement("select c.table_name from "
                    + "information_schema.columns c join information_schema.tables t on t.table_schema = c.table_schema "
                    + "and t.table_name = c.table_name where c.table_schema = 'public' and c.column_name = 'etablissement' "
                    + "and t.table_type = 'BASE TABLE' order by 1"); ResultSet lu = liste.executeQuery()) {
                while (lu.next()) {
                    tables.add(lu.getString(1));
                }
            }
            for (String table : tables) {
                // Le nom vient du catalogue de la base, jamais d'une entrée : il est cité, et la valeur est liée.
                try (PreparedStatement compte = connexion.prepareStatement("select count(*) from public.\""
                        + table.replace("\"", "\"\"") + "\" where etablissement::text = ?")) {
                    compte.setString(1, etablissement.code());
                    try (ResultSet lu = compte.executeQuery()) {
                        lu.next();
                        lignes.put(table, lu.getLong(1));
                    }
                }
            }
        }
        return lignes;
    }

    private static Connection superUtilisateur() throws SQLException {
        return DriverManager.getConnection(conteneur().getJdbcUrl(), conteneur().getUsername(),
                conteneur().getPassword());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Matrice d'autorisation (US-541)
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("TI-AC-01 à TI-AC-03, TI-AC-07 : chaque opération × {anonyme, sans habilitation, autre établissement} "
            + "— refus par défaut, rien de lu")
    void matriceDAutorisation() throws IOException {
        ConstatsDIntrusion constats = new ConstatsDIntrusion(PANNES_DE_L_ENVIRONNEMENT.keySet());
        Map<String, Integer> bilan = new java.util.concurrent.ConcurrentSkipListMap<>();
        // B vise d'abord les adresses à identifiant, puis seulement les collections. Ses créations portent les mêmes
        // textes que ses adresses (un numéro de série, le code d'un territoire) : jouées avant, elles lui donneraient
        // sa propre ressource sous la clé visée, et un 204 sur elle passerait pour une brèche (BOLA) selon l'ordre du
        // balayage parallèle.
        parOperation(surface.operations(), operation -> {
            anonyme(constats, operation, bilan);
            sansHabilitation(constats, operation, bilan);
            if (operation.chemin().contains("{")) {
                autreEtablissement(constats, operation, bilan);
            }
        });
        parOperation(surface.operations().stream().filter(operation -> !operation.chemin().contains("{")).toList(),
                operation -> autreEtablissement(constats, operation, bilan));
        String rapport = "# Matrice d'autorisation — " + Instant.now() + "\n\nOpérations : "
                + surface.operations().size() + "; opérations à identifiant réussies par A (témoin positif) : "
                + reussiesParA.size() + "\n\n" + bilan.entrySet().stream().map(entree -> "- " + entree.getKey() + " : "
                + entree.getValue()).reduce("", (x, y) -> x + y + "\n") + constats.rapport();
        ecrire("intrusion-matrice.md", rapport);
        assertThat(constats.aucun()).as(rapport).isTrue();
    }

    private Remplissage visantA() {
        return remplissage(nom -> switch (nom) {
            case "code", "etablissement" -> a.code();
            default -> "Essai matrice";
        }, true, Map.of());
    }

    private void anonyme(ConstatsDIntrusion constats, Operation operation, Map<String, Integer> bilan) {
        Reponse reponse = envoyer(null, operation, composeur.composer(operation, visantA()));
        constats.controlerLaReponse(operation, "anonyme", reponse);
        constats.controlerLEffet(operation, "anonyme", reponse, marqueurA);
        if (publique(operation)) {
            bilan.merge("anonyme — publique (statut non exigé)", 1, Integer::sum);
            return;
        }
        if (!Set.of(401, 403, 404).contains(reponse.code())) {
            constats.noter("TI-AC-01 sans session", operation, "statut " + reponse.code() + " "
                    + ConstatsDIntrusion.extrait(reponse.corps()));
        }
        bilan.merge("anonyme — " + reponse.code(), 1, Integer::sum);
    }

    private void sansHabilitation(ConstatsDIntrusion constats, Operation operation, Map<String, Integer> bilan) {
        Reponse reponse = envoyer(identites.get("sansHabilitationA"), operation,
                composeur.composer(operation, visantA()));
        constats.controlerLaReponse(operation, "sans habilitation", reponse);
        if (ouverteATousLesComptes(operation) || publique(operation)) {
            bilan.merge("sans habilitation — ouverte à tout compte", 1, Integer::sum);
            return;
        }
        constats.controlerLEffet(operation, "sans habilitation", reponse, marqueurA);
        if (reponse.reussie() && (operation.ecrit() || !rienDeLu(reponse.corps(), ""))) {
            constats.noter("TI-AC-02 sans habilitation", operation, "statut " + reponse.code() + " "
                    + ConstatsDIntrusion.extrait(reponse.corps()));
        }
        bilan.merge("sans habilitation — " + (reponse.reussie() ? "2xx sans rien lire" : reponse.code()), 1,
                Integer::sum);
    }

    private void autreEtablissement(ConstatsDIntrusion constats, Operation operation, Map<String, Integer> bilan) {
        // Les identifiants réels de A, mais pas ses textes : un corps rejoué tel quel serait renvoyé en écho, et
        // son marqueur passerait pour une fuite.
        Requete requete = composeur.composer(operation, visantA());
        Reponse reponse = envoyer(identites.get("personnelB"), operation, requete);
        constats.controlerLaReponse(operation, "autre établissement", reponse);
        constats.controlerLEffet(operation, "autre établissement", reponse, marqueurA);
        boolean visee = reussiesParA.containsKey(operation.toString());
        if (visee && reponse.reussie() && ECARTS_CONNUS.containsKey(operation.toString())) {
            bilan.merge("autre établissement — écart connu " + ECARTS_CONNUS.get(operation.toString()) + " : "
                    + operation, 1, Integer::sum);
            return;
        }
        if (visee && reponse.reussie() && (operation.ecrit() || !rienDeLu(reponse.corps(),
                requete.adresse().toString()))) {
            constats.noter("TI-AC-03 BOLA", operation, "B obtient " + reponse.code() + " sur la ressource de A : "
                    + ConstatsDIntrusion.extrait(reponse.corps()));
        }
        bilan.merge("autre établissement — " + (visee ? (reponse.reussie() ? "ressource de A, 2xx sans rien lire"
                : "ressource de A refusée") : "sans ressource de A"), 1, Integer::sum);
    }

    /** Rien de A : ni son marqueur, ni un de ses identifiants (hors ceux de l'adresse, que la réponse peut citer). */
    private boolean rienDeLu(String corps, String adresse) {
        if (corps.contains(marqueurA)) {
            return false;
        }
        return tousLesIdentifiantsDeA.stream().filter(id -> !adresse.contains(id)).noneMatch(corps::contains);
    }

    private static boolean publique(Operation operation) {
        return PUBLIQUES.stream().anyMatch(publique -> {
            String[] parties = publique.split(" ", 2);
            boolean exact = parties[1].endsWith("$");
            String chemin = exact ? parties[1].substring(0, parties[1].length() - 1) : parties[1];
            return operation.methode().name().equals(parties[0])
                    && (exact ? operation.chemin().equals(chemin) : operation.chemin().startsWith(chemin));
        });
    }

    private static boolean ouverteATousLesComptes(Operation operation) {
        return OUVERTES_A_TOUT_COMPTE.stream().anyMatch(prefixe -> operation.chemin().equals(prefixe)
                || operation.chemin().startsWith(prefixe + "/"));
    }

    private static void ecrire(String nom, String rapport) throws IOException {
        Path dossier = Path.of("target", "intrusion");
        Files.createDirectories(dossier);
        Files.writeString(dossier.resolve(nom), rapport, StandardCharsets.UTF_8);
    }
}
