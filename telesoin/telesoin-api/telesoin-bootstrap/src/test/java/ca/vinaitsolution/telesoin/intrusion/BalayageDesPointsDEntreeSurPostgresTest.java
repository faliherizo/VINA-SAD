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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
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

    private static final ObjectMapper JSON = new ObjectMapper();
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
     * lecture en Basic), les webhooks signés et les libellés de l'écran de connexion. Elles ne doivent rien livrer de
     * l'établissement A.
     */
    private static final List<String> PUBLIQUES = List.of("POST /api/session", "POST /api/session/second-facteur",
            "GET /api/session/federation", "POST /api/fin-de-contrat/accuse-de-reception", "GET /api/analytique/odata",
            "POST /api/integrations/vinasign/evenements", "GET /api/interface/libelles/connexion");

    /**
     * Opérations ouvertes à <strong>tout compte authentifié</strong> de l'établissement, sans habilitation métier :
     * elles ne portent que sur le compte lui-même (session, profil, langue, second facteur, questions), sur ce que
     * l'interface affiche à tous (navigation, libellés, aide, nouveautés) — aucune donnée de santé.
     */
    private static final List<String> OUVERTES_A_TOUT_COMPTE = List.of("/api/session", "/api/mon-compte",
            "/api/navigation", "/api/interface/libelles", "/api/aide", "/api/nouveautes", "/api/second-facteur",
            "/api/questions-de-recuperation");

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
    private final Map<String, Set<String>> recenses = new LinkedHashMap<>();
    /** Opérations à identifiant que A a réussies avec des identifiants réels (témoin positif de la matrice). */
    private final Map<String, Requete> reussiesParA = new LinkedHashMap<>();
    private final Set<String> tousLesIdentifiantsDeA = new LinkedHashSet<>();

    /** Une identité d'essai : son compte, son marqueur, sa session — rouverte au besoin. */
    private final class Identite {
        private final String compte;
        private Session session;

        Identite(String compte) {
            this.compte = compte;
        }

        Session session() {
            if (session == null) {
                session = client.ouvrir(compte, MOT_DE_PASSE);
            }
            return session;
        }

        void oublier() {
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

        // La première génération de la description (près de cinq cents chemins) peut dépasser le délai d'un échange.
        Reponse description = null;
        for (int essai = 0; essai < 5 && (description == null || description.code() == 0); essai++) {
            description = client.envoyer(HttpMethod.GET, new Requete(java.net.URI.create("/api/openapi"),
                    new HttpHeaders(), null), identites.get("personnelA").session());
        }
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

    private void recenser() {
        for (Operation operation : surface.operations()) {
            if (HttpMethod.DELETE.equals(operation.methode()) || horsInjections(operation) != null) {
                continue;
            }
            Requete requete = composeur.composer(operation, benin(marqueurDe(operation)));
            Reponse reponse = envoyer(attaquant(operation), operation, requete);
            if (reponse.reussie()) {
                retenir(operation, reponse.corps());
                if (operation.chemin().contains("{")) {
                    reussiesParA.put(operation.toString(), requete);
                }
            }
        }
    }

    private void retenir(Operation operation, String corps) {
        Matcher lus = UUID_LU.matcher(corps);
        Set<String> ici = recenses.computeIfAbsent(operation.chemin(), cle -> new LinkedHashSet<>());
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
        if (identite != null && (operation.chemin().startsWith("/api/session")
                || operation.chemin().startsWith("/api/second-facteur"))) {
            // L'opération a pu fermer ou limiter la session : la suivante repart d'une session neuve.
            identite.oublier();
        }
        return reponse;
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
        ConstatsDIntrusion constats = new ConstatsDIntrusion();
        Map<String, Long> avantB = lignesDe(b);
        int requetes = 0;
        for (Operation operation : surface.operations()) {
            if (horsInjections(operation) != null) {
                continue;
            }
            for (ChargeDIntrusion charge : ChargeDIntrusion.values()) {
                requetes += injecter(constats, operation, charge);
            }
            Requete confusion = composeur.composer(operation, remplissage(nom ->
                    ChargeDIntrusion.SQL_BOOLEENNE.texte(temoin.toString(), marqueurDe(operation)), false, Map.of()));
            Reponse reponse = envoyer(attaquant(operation), operation, confusion);
            constats.controlerLaReponse(operation, "confusion de types", reponse);
            constats.controlerLEffet(operation, "confusion de types", reponse, marqueurB);
            requetes++;
        }
        requetes += relireLesCharges(constats);
        verifierLIntegrite(constats, avantB);
        String rapport = "# Balayage d'injection — " + Instant.now() + "\n\nOpérations : " + surface.operations().size()
                + "; requêtes : " + requetes + "; contrôles : " + constats.controles() + "\n" + constats.rapport();
        ecrire("intrusion-injections.md", rapport);
        assertThat(constats.aucun()).as(rapport).isTrue();
    }

    private int injecter(ConstatsDIntrusion constats, Operation operation, ChargeDIntrusion charge) {
        String texte = charge.texte(temoin.toString(), marqueurDe(operation));
        Map<String, JsonNode> masse = Map.of("etablissement", JsonNodeFactory.instance.textNode(b.code()),
                "roles", JSON.createArrayNode().add("ROLE_TS_SUPER_ADMIN"),
                "auteur", JsonNodeFactory.instance.textNode("attaquant"));
        Requete requete = composeur.composer(operation, remplissage(nom -> texte, true, masse));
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
        ConstatsDIntrusion constats = new ConstatsDIntrusion();
        Map<String, Integer> bilan = new LinkedHashMap<>();
        for (Operation operation : surface.operations()) {
            anonyme(constats, operation, bilan);
            sansHabilitation(constats, operation, bilan);
            autreEtablissement(constats, operation, bilan);
        }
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
        Requete requete = reussiesParA.getOrDefault(operation.toString(), composeur.composer(operation, visantA()));
        Reponse reponse = envoyer(identites.get("personnelB"), operation, requete);
        constats.controlerLaReponse(operation, "autre établissement", reponse);
        constats.controlerLEffet(operation, "autre établissement", reponse, marqueurA);
        boolean visee = reussiesParA.containsKey(operation.toString());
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
            return operation.methode().name().equals(parties[0]) && operation.chemin().startsWith(parties[1]);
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
