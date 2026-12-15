package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Devis 16.15 (lot 11, ADR-0031) — les journaux techniques ne reçoivent aucun renseignement de santé.
 *
 * <p>Le journal d'utilisation dit qui a lu quoi, par références; le journal technique (la sortie
 * des {@code Logger}) sert au diagnostic, il est lu par l'exploitation, copié, conservé par
 * l'hébergeur : un NAM ou une valeur clinique qui y tomberait sortirait du périmètre protégé. Le
 * contrôle est fait <strong>au texte des sources</strong>, parce que c'est là qu'une fuite
 * s'introduit :
 *
 * <ul>
 *   <li>seules les classes inventoriées ({@link #CLASSES_QUI_JOURNALISENT}) écrivent au journal
 *       technique, chacune avec ce qu'elle y écrit — une nouvelle venue doit être revue;</li>
 *   <li>aucun appel de journalisation ne reçoit un argument dont le nom désigne une identité, une
 *       valeur clinique, un corps de requête ou de message, ni le message d'une exception — celui
 *       d'un client HTTP ou d'un serveur de courriel cite l'adresse demandée ou le destinataire;</li>
 *   <li>aucune configuration ne monte au niveau DEBUG ou TRACE, ni n'imprime les requêtes SQL et
 *       leurs valeurs, ni ne trace les corps de requête HTTP.</li>
 * </ul>
 *
 * <p>Le contrôle dynamique est {@code JournalTechniqueSansRenseignementDeSanteTest} (adaptateurs) et
 * {@code JournauxTechniquesSurPostgresTest} (parcours HTTP sur la vraie base).
 */
@DisplayName("Aucun renseignement de santé dans les journaux techniques (devis 16.15, ADR-0031)")
class JournauxTechniquesArchitectureTest {

    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-domain", "src", "main", "java"),
            Path.of("..", "telesoin-application", "src", "main", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));

    private static final List<Path> CONFIGURATIONS = List.of(
            Path.of("src", "main", "resources"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "resources"));

    /** Classe qui écrit au journal technique → ce qu'elle y écrit, et seulement cela. */
    private static final Map<String, String> CLASSES_QUI_JOURNALISENT = Map.ofEntries(
            Map.entry("SonnerieDesAppareils", "identifiant et état de l'appel, décompte des poussées remises, "
                    + "périmées ou en échec, nom de la panne; aucun jeton, aucun renseignement (US-634, ADR-0251)"),
            Map.entry("ConfigurationModules", "clé et date de retrait d'un module absent de la version "
                    + "déployée"),
            Map.entry("GardeDeLEnvironnement", "nature, identifiant, instant et origine de l'empreinte "
                    + "d'environnement de la base; aucune donnée (ADR-0086)"),
            Map.entry("ConfigurationFederation", "échéance de la suspension du second facteur imposé (ADR-0168); "
                    + "aucun compte, aucun usager"),
            Map.entry("AmorcageDeLExploitation", "identifiant du compte d'exploitation amorcé ou déjà présent; "
                    + "jamais son mot de passe (ADR-0053)"),
            Map.entry("OrdonnanceurEcheances", "nombres d'éléments traités par les tâches planifiées"),
            Map.entry("OrdonnanceurDesEpurations", "nombre de propositions d'épuration faites (ADR-0036)"),
            Map.entry("AspectJournalisation", "acte dont la trace n'a pu s'écrire, et l'exception de la base; aucun "
                    + "argument de l'acte"),
            Map.entry("JournalDesAuthentificationsAuJournal", "journal de sécurité : établissement, compte de "
                    + "connexion, motif technique; ni mot de passe ni jeton"),
            Map.entry("AnnuaireFhirDossierClinique", "adresse du serveur, nom du paramètre et nature de l'échec; "
                    + "jamais le critère cherché"),
            Map.entry("PasserelleJournalSeul", "canal et identifiant interne de l'usager; jamais le corps du "
                    + "message"),
            Map.entry("PasserelleCourrielSmtp", "identifiant interne de l'usager et nature de l'échec; jamais "
                    + "l'adresse"),
            Map.entry("ConversionDuJetonExterne", "motif codé du refus d'un jeton de l'API externe; ni le jeton, ni "
                    + "le client, ni l'établissement (ADR-0096)"),
            Map.entry("DecodeurDesJetonsExternes", "adresse de l'émetteur de jetons injoignable et l'exception du "
                    + "client HTTP; jamais un jeton (ADR-0096)"),
            Map.entry("FiltreDuJournalDesAppelsExternes", "l'exception d'une écriture au journal d'utilisation en défaut; "
                    + "aucun argument de l'appel (ADR-0096)"),
            Map.entry("CourrierDesTravauxSmtp", "identifiant de la fenêtre de travaux et nature de l'échec; jamais "
                    + "l'adresse du contact (ADR-0187)"),
            Map.entry("MessagerieDesInvitationsParCourriel", "classe de l'exception d'un envoi refusé par le relais; "
                    + "jamais l'adresse, le lien ni le jeton (US-644)"),
            Map.entry("MessagerieDesInvitationsParTextoSimule", "classe de l'exception d'un texto simulé non remis; "
                    + "jamais le numéro, le lien ni le code (US-644)"),
            Map.entry("ConfigurationRemiseDesInvitations", "réglage absent au démarrage (adresse publique vide, aucun "
                    + "fournisseur de textos, Q-638e); aucune donnée d'usager (US-644)"),
            Map.entry("CourrierDesPartenairesSmtp", "identifiant interne du partenaire et nature de l'échec; jamais "
                    + "l'adresse (ADR-0059)"),
            Map.entry("ServiceDeClesAzureKeyVault", "nom technique de la clé au coffre et statut HTTP d'une purge "
                    + "refusée; jamais la clé (ADR-0060)"),
            Map.entry("ConfigurationDemandesDAcces", "clé du défi anti-robot absente au démarrage; jamais la clé "
                    + "(US-650)"),
            Map.entry("OrdonnanceurDesDemandesDAcces", "code de l'établissement et nombres de demandes d'accès "
                    + "examinées, acceptées et épurées; aucune donnée d'usager (US-650)"),
            Map.entry("OrdonnanceurDeLaFinDesSuivis", "code de l'établissement et nombres de comptes suspendus et "
                    + "réactivés; aucune donnée d'usager (US-645)"),
            Map.entry("OrdonnanceurDesRepresentations", "code de l'établissement et nombres d'avis de revue, de "
                    + "représentations terminées et d'avis de seuil; aucune donnée d'usager (US-646)"),
            Map.entry("OrdonnanceurDesInvitationsAuPortail", "nombre d'invitations au portail partenaire remises "
                    + "(ADR-0059)"),
            Map.entry("OrdonnanceurDeLaRepriseDesTraces", "nombre de tracés de route reconstitués; ni coordonnée ni "
                    + "intervenant (ADR-0144)"),
            Map.entry("GardeDuCompteDExecution", "nom du compte d'exécution de la base au démarrage, ou les droits "
                    + "en trop; aucune donnée (ADR-0114)"),
            Map.entry("GardeDuTransportVersLaBase", "version de TLS de la connexion à la base; aucune donnée (ADR-0116)"),
            Map.entry("OrdonnanceurDesAncrages", "nombres de témoins déposés au coffre et d'établissements en échec; "
                    + "ni empreinte, ni usager (ADR-0115)"),
            Map.entry("OrdonnanceurDeLaVeilleDePlanification", "nombre de notifications d'anomalie déposées par la "
                    + "veille; ni usager, ni lieu, ni intervention (ADR-0109)"),
            Map.entry("CompteurDesInterfacesMicrometer", "code du flux, nature et lieu d'une panne d'interface; jamais "
                    + "son message, qui peut nommer un usager (ADR-0063)"),
            Map.entry("OrdonnanceurDuVersementAuDci", "code d'établissement et nombres de notes émises et reprises vers "
                    + "le DCI (ADR-0066)"),
            Map.entry("OrdonnanceurDeLaTransmissionICLSC", "code d'établissement et nombres de faits et de lots "
                    + "transmis à I-CLSC (ADR-0064)"),
            Map.entry("EcouteurMllp", "code du flux, port d'écoute et nature d'une coupure; jamais le contenu d'un "
                    + "message (ADR-0063)"),
            Map.entry("RevalidationDesDiffusions", "identifiant de la connexion temps réel et motif du refus "
                    + "d'accès"),
            Map.entry("CloisonnementDeLaBase", "motif nommé d'un contournement du cloisonnement de la base, et état SQL "
                    + "d'un report de portée refusé; aucune donnée (ADR-0090)"),
            Map.entry("GardeDuCloisonnement", "nom du rôle PostgreSQL de la connexion de l'application; aucune donnée "
                    + "(ADR-0090)"),
            Map.entry("GestionnaireErreurs", "moteur des routes absent ou injoignable, et son réglage; aucune adresse "
                    + "ni aucun lieu (ADR-0062)"),
            Map.entry("ConfigurationPlateformeVhp", "codes des établissements que la plateforme VHP contrôle et "
                    + "identifiants de leurs tenants, au démarrage; jamais l'adresse du client ni son secret (ADR-0271)"),
            Map.entry("EtatDesModulesVhpHttp", "code du module, identifiant du tenant VHP et nature de la panne; "
                    + "jamais le jeton ni le secret (ADR-0271)"),
            Map.entry("OrdonnanceurDuManifesteVhp", "version du manifeste publié à VHP, issue ou nature de la panne; "
                    + "jamais le jeton ni le secret (ADR-0271)"));

    /**
     * Argument d'appel admis malgré la liste des noms interdits (classe : argument) → motif. Les
     * messages d'un refus d'accès du domaine sont rédigés par le code, sans donnée.
     */
    private static final Map<String, String> ARGUMENTS_ADMIS = Map.of(
            "RevalidationDesDiffusions:refus.getMessage()", "message d'un AccesRefuse du domaine, rédigé par le "
                    + "code : « Connexion temps réel inconnue. », « Abonnement refusé. »",
            "GestionnaireErreurs:exception.getMessage()", "message d'un MoteurDeRoutesIndisponible, rédigé par le "
                    + "code : moteur et réglage manquants, ou « Le géocodeur ne répond pas. »; jamais une adresse",
            "EtatDesModulesVhpHttp:panne.getMessage()", "message d'une PlateformeVhpIndisponible, rédigé par le code : "
                    + "étape en échec et statut HTTP; la réponse de la plateforme n'y est pas",
            "OrdonnanceurDuManifesteVhp:panne.getMessage()", "message d'une PublicationVhpImpossible, rédigé par le "
                    + "code : étape en échec et statut HTTP; la réponse de la plateforme n'y est pas");

    private static final Pattern ECRITURE_AU_JOURNAL = Pattern.compile(
            "LoggerFactory|System\\.getLogger|java\\.util\\.logging|System\\.(out|err)\\b|printStackTrace\\(");

    private static final Pattern APPEL = Pattern.compile("\\b[A-Z][A-Z_]*\\.(trace|debug|info|warn|error)\\(");

    /** Noms d'arguments qui désignent une identité, une valeur clinique ou un contenu. */
    private static final Pattern ARGUMENT_INTERDIT = Pattern.compile("(?i)(\\b(nam|nom|prenom|nomAffichage"
            + "|dateDeNaissance|naissance|telephone|courriel|destinataire|valeur|valeurs|contenu|corps|body|texte"
            + "|note|notes|resume|mesure|mesures|diagnostic|terme|recherche|requete|request|payload|identite)\\b"
            + "|\\.getMessage\\(\\)|\\.message\\(\\)|\\.getBody|toString\\(\\))");

    private static final Pattern CHAINE = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");

    private static final Pattern CONFIGURATION_BAVARDE = Pattern.compile(
            "(?im)^\\s*[\\w.\\-]+\\s*:\\s*(DEBUG|TRACE|ALL)\\s*$|show[-_]sql\\s*[:=]\\s*true"
                    + "|org\\.hibernate\\.(SQL|orm\\.jdbc\\.bind|type)|log-request-details\\s*:\\s*true");

    private static final Pattern TRACE_DES_REQUETES = Pattern.compile(
            "CommonsRequestLoggingFilter|AbstractRequestLoggingFilter|ContentCachingRequestWrapper");

    private record Source(String classe, String texte) {
    }

    private static List<Source> sources() {
        List<Source> sources = new ArrayList<>();
        for (Path racine : SOURCES) {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                fichiers.filter(fichier -> fichier.toString().endsWith(".java")).forEach(fichier -> {
                    String nom = fichier.getFileName().toString();
                    sources.add(new Source(nom.substring(0, nom.length() - ".java".length()), lire(fichier)));
                });
            } catch (IOException illisible) {
                throw new UncheckedIOException(illisible);
            }
        }
        return sources;
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    /** Le texte de l'appel jusqu'à sa parenthèse fermante, chaînes comprises. */
    static String appelComplet(String texte, int ouverture) {
        int profondeur = 0;
        boolean dansUneChaine = false;
        for (int rang = ouverture; rang < texte.length(); rang++) {
            char caractere = texte.charAt(rang);
            if (dansUneChaine) {
                if (caractere == '\\') {
                    rang++;
                } else if (caractere == '"') {
                    dansUneChaine = false;
                }
            } else if (caractere == '"') {
                dansUneChaine = true;
            } else if (caractere == '(') {
                profondeur++;
            } else if (caractere == ')' && --profondeur == 0) {
                return texte.substring(ouverture + 1, rang);
            }
        }
        throw new IllegalStateException("appel non refermé");
    }

    /** Les arguments interdits d'un appel, une fois ses chaînes littérales retirées. */
    static SortedSet<String> argumentsInterdits(String classe, String appel) {
        SortedSet<String> interdits = new TreeSet<>();
        Matcher argument = ARGUMENT_INTERDIT.matcher(CHAINE.matcher(appel).replaceAll("\"\""));
        while (argument.find()) {
            interdits.add(argument.group());
        }
        interdits.removeIf(interdit -> ARGUMENTS_ADMIS.keySet().stream()
                .anyMatch(admis -> admis.startsWith(classe + ":") && admis.endsWith(interdit)));
        return interdits;
    }

    @Test
    @DisplayName("seules les classes inventoriées écrivent au journal technique, et aucune du domaine ou de "
            + "l'application")
    void classesInventoriees() {
        SortedSet<String> ecrivent = new TreeSet<>();
        for (Source source : sources()) {
            if (ECRITURE_AU_JOURNAL.matcher(source.texte()).find()) {
                ecrivent.add(source.classe());
            }
        }

        assertThat(ecrivent).as("classes qui écrivent au journal technique")
                .containsExactlyInAnyOrderElementsOf(CLASSES_QUI_JOURNALISENT.keySet());
    }

    @Test
    @DisplayName("aucun appel de journalisation ne reçoit un NAM, un nom, une valeur clinique, un corps ou "
            + "le message d'une exception")
    void argumentsSansRenseignement() {
        SortedSet<String> fautes = new TreeSet<>();
        int appels = 0;
        for (Source source : sources()) {
            Matcher appel = APPEL.matcher(source.texte());
            while (appel.find()) {
                appels++;
                String texte = appelComplet(source.texte(), appel.end() - 1);
                argumentsInterdits(source.classe(), texte)
                        .forEach(interdit -> fautes.add(source.classe() + " : " + interdit));
            }
        }

        assertThat(appels).as("appels de journalisation trouvés").isGreaterThanOrEqualTo(15);
        assertThat(fautes).as("arguments qui exposeraient un renseignement").isEmpty();
    }

    @Test
    @DisplayName("le contrôle reconnaît une fuite, et ne prend pas une chaîne littérale pour un argument")
    void controleEprouve() {
        assertThat(argumentsInterdits("X", "\"Recherche {} ({}={})\", adresse, parametre, valeur"))
                .containsExactly("valeur");
        assertThat(argumentsInterdits("X", "\"Courriel non remis : {}\", echec.getMessage()"))
                .containsExactly(".getMessage()");
        assertThat(argumentsInterdits("X", "\"message « {} » du nom {}\", envoi.usager()")).isEmpty();
        assertThat(argumentsInterdits("RevalidationDesDiffusions", "\"refus : {}\", refus.getMessage()")).isEmpty();
        assertThat(appelComplet("JOURNAL.info(\"a (b\", f(x)) + 1", "JOURNAL.info".length()))
                .isEqualTo("\"a (b\", f(x)");
    }

    @Test
    @DisplayName("aucune configuration ne monte au niveau DEBUG, n'imprime le SQL et ses valeurs, ni ne trace "
            + "les corps de requête")
    void configurationSobre() throws IOException {
        SortedSet<String> bavardes = new TreeSet<>();
        for (Path racine : CONFIGURATIONS) {
            if (!Files.isDirectory(racine)) {
                continue;
            }
            try (Stream<Path> fichiers = Files.walk(racine)) {
                for (Path fichier : fichiers.filter(chemin -> chemin.toString().matches(".*\\.(ya?ml|properties|xml)"))
                        .toList()) {
                    Matcher bavard = CONFIGURATION_BAVARDE.matcher(lire(fichier));
                    while (bavard.find()) {
                        bavardes.add(fichier.getFileName() + " : " + bavard.group().strip());
                    }
                }
            }
        }
        sources().stream().filter(source -> TRACE_DES_REQUETES.matcher(source.texte()).find())
                .forEach(source -> bavardes.add(source.classe() + " : trace des requêtes HTTP"));

        assertThat(bavardes).as("configurations qui écriraient des renseignements au journal technique").isEmpty();
    }
}
