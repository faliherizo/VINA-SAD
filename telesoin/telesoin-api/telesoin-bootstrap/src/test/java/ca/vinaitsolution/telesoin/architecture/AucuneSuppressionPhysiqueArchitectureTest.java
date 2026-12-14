package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OneToMany;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * FONC-T02 (Contrat 10.12) — preuve d'absence de suppression physique : aucun adaptateur n'efface
 * une ligne, sauf celles énumérées ici, chacune avec son motif.
 *
 * <p>Trois portes par lesquelles une ligne disparaît d'une base JPA, et une vérification par porte :
 * <ul>
 *   <li>un appel {@code delete…} / {@code remove…} sur un dépôt Spring Data ou sur
 *       l'{@code EntityManager};</li>
 *   <li>une requête {@code delete} écrite à la main — elle doit porter un nom en {@code delete…},
 *       pour que ses appelants tombent sous la première vérification;</li>
 *   <li>une collection {@code orphanRemoval} : retirer un élément de la liste efface sa ligne;</li>
 *   <li>une instruction SQL {@code delete from} écrite dans le code, hors de tout dépôt Spring Data
 *       (JDBC) : les trois vérifications précédentes ne la voient pas, on la cherche donc dans le
 *       texte des sources.</li>
 * </ul>
 *
 * <p>Les listes blanches ne font que raccourcir : une entrée qui ne correspond plus à rien fait
 * échouer l'essai, pour qu'une exception levée ne survive pas à sa raison.
 */
@DisplayName("Aucune suppression physique de données cliniques (FONC-T02)")
class AucuneSuppressionPhysiqueArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    /*
     * US-609-h5 : motifs des deux suppressions de la planification et des routes, écrites hier en SQL (JDBC) et
     * aujourd'hui en JPQL; chacune admise deux fois, au dépôt Spring Data qui l'écrit et à l'adaptateur qui l'appelle.
     */
    private static final String ANOMALIES_OUBLIEES = "Devis 6.7 (ADR-0117) : une anomalie relevée par la veille s'oublie "
            + "dès que son intervention a commencé; état technique de la veille (empreinte, rang), sans usager ni donnée "
            + "clinique";
    /*
     * US-609-h11 : la présence partagée et le frein du flux analytique, écrits hier en SQL (JDBC), sont aujourd'hui
     * des requêtes JPQL; même double admission, au dépôt qui les écrit et à l'adaptateur qui les appelle.
     */
    private static final String PRESENCE_OUBLIEE = "Devis 17.5 (ADR-0191) : connexion temps réel fermée, ou instance "
            + "arrêtée au-delà de la validité : état de connexion éphémère, ni clinique ni journalisé";
    private static final String ECHECS_OUBLIES = "Devis 17.5 (ADR-0210) : échecs du frein du flux analytique, partagés "
            + "entre les instances, oubliés hors de leur fenêtre de quinze minutes ou après un succès; compteur "
            + "technique sous une empreinte du compte, sans usager ni donnée clinique";
    private static final String POSITIONS_OUBLIEES = "Devis 6.6 (ADR-0207) : positions de la tournée d'un intervenant "
            + "oubliées au-delà de la conservation que l'établissement a réglée (90 jours au plus) : minimisation d'une "
            + "donnée qui situe un employé, sans usager ni donnée clinique; ancrée sur l'établissement du contexte";

    /*
     * US-609-h13 (ADR-0267) : le compteur de quotas et l'épuration du journal, écrits hier en SQL (JDBC), sont
     * aujourd'hui des requêtes JPQL; même double admission, au dépôt qui les écrit et à l'adaptateur qui les appelle.
     */
    private static final String FENETRES_OUBLIEES = "Devis 19.2 (ADR-0049) : fenêtres de quota closes oubliées chaque "
            + "minute; compteurs techniques (empreinte d'un client et nombre de requêtes), sans usager ni donnée clinique";
    private static final String JOURNAL_EPURE = "Devis 16.14, 16.19 (ADR-0036) : épuration approuvée du début du journal "
            + "d'utilisation, au-delà de sa durée de conservation (au moins 12 mois); la base n'ouvre que les entrées "
            + "antérieures au seuil et de rang au plus celui de l'ancre posée dans la même transaction (Liquibase 082, "
            + "305), et la chaîne restante se vérifie depuis cette ancre";

    /*
     * US-609-h10 : motifs des suppressions des définitions de rapports, écrites hier en SQL (JDBC) et aujourd'hui en
     * JPQL; chacune admise au dépôt Spring Data qui l'écrit et à l'adaptateur qui l'appelle.
     */
    private static final String VUES_SUPPRIMEES = "vue de rapport supprimée par son auteur, et ses filtres réécrits en "
            + "bloc : paramètres d'affichage, sans résultat ni donnée d'usager (ADR-0034); l'acte est journalisé "
            + "(ENREGISTRER_UNE_VUE_DE_RAPPORT)";
    private static final String RAPPORTS_SUPPRIMES = "rapport construit supprimé par son auteur : définition (vue, "
            + "colonnes, filtres), sans résultat ni donnée d'usager (ADR-0098); l'acte est journalisé "
            + "(ENREGISTRER_UN_RAPPORT_ANALYTIQUE)";
    private static final String TABLEAUX_SUPPRIMES = "tableau de bord supprimé par son auteur : définitions des tuiles "
            + "(vue, mesure, regroupement, filtres), sans résultat ni donnée d'usager (ADR-0139); l'acte est "
            + "journalisé (ENREGISTRER_UN_TABLEAU_DE_BORD)";

    /** Appelant (classe.méthode) d'une suppression → pourquoi ce n'est pas une donnée clinique. */
    private static final Map<String, String> SUPPRESSIONS_ADMISES = Map.ofEntries(
            Map.entry("DepotSecondsFacteursJpa.retirer",
                    "secret d'authentification, non clinique; le retrait est journalisé (RETIRER_LE_SECOND_FACTEUR)"),
            Map.entry("DepotQuestionsDeRecuperationJpa.enregistrer",
                    "questions de récupération remplacées en bloc : une ancienne question ne doit pas survivre"),
            Map.entry("DepotQuestionsDeRecuperationJpa.retirer",
                    "secret de récupération, non clinique; le retrait est journalisé"),
            Map.entry("DepotRedactionQuestionnairesJpa.abandonnerBrouillon",
                    "brouillon de questionnaire jamais publié (US-608) : aucune réponse ni version ne s'y rattache; "
                            + "l'acte est journalisé (CONFIGURER_QUESTIONNAIRE)"),
            Map.entry("DepotRolesDEtablissementJpa.retirer",
                    "attribution de rôle, non clinique; l'acte est journalisé (ADMINISTRER_UN_ROLE)"),
            Map.entry("DepotDemandesDAccesJpa.epurer", "US-650 (ADR-0244) : demandes d'accès au portail échues, "
                    + "saisie publique non vérifiée et jamais versée au dossier"),
            Map.entry("DepotModulesDuTenantJpa.enregistrer",
                    "activations de modules réécrites entières, configuration de plateforme non clinique"),
            Map.entry("DepotConfigurationsDesModulesJpa.enregistrer",
                    "réglages d'un module remplacés entiers, configuration de plateforme non clinique"),
            // US-609-h : les lots de portage en JPA déplacent ici, une ligne chacun, les suppressions écrites en SQL.
            Map.entry("DepotPortsDAttacheJpa.retirer", "port d'attache d'un intervenant retiré : rattachement "
                    + "administratif, non clinique; l'acte est journalisé (RATTACHER_UN_INTERVENANT)"),
            Map.entry("DepotFichesUsagerJpa.remplacerLesListes", "adresses, personnes-ressources et identifiants "
                    + "sources d'une fiche remplacés en bloc : coordonnées, non clinique; l'état précédent reste en clair "
                    + "à l'historique de la fiche, en ajout seul (Liquibase 073), et l'acte est journalisé "
                    + "(MODIFIER_LA_FICHE_USAGER)"),
            Map.entry("DepotAppareilsDeSonnerieJpa.retirer", "US-634 (ADR-0251) : jeton de sonnerie d'un téléphone "
                    + "que la voie dit périmé — donnée technique, non clinique"),
            Map.entry("DepotAppareilsDeSonnerieJpa.retirerDe", "US-634 (ADR-0251) : jeton de sonnerie retiré par son "
                    + "titulaire à la déconnexion — donnée technique, non clinique"),
            Map.entry("DepotRattachementsDesUsagersJpa.remplacerLesProgrammes", "programmes d'un usager remplacés en "
                    + "bloc : rattachement administratif, non clinique, sans rien d'écrit au dossier; l'acte est "
                    + "journalisé (RATTACHER_UN_USAGER)"),
            Map.entry("DepotCompetencesDesIntervenantsJpa.retirer", "compétence retirée à un intervenant par "
                    + "la gestion de la planification (ADR-0040) : qualification administrative, sans usager ni donnée "
                    + "clinique; l'acte est journalisé (GERER_LES_COMPETENCES)"),
            Map.entry("DepotAnomaliesReleveesJpa.oublierJusquA", ANOMALIES_OUBLIEES),
            Map.entry("DepotTracesExecuteesJpa.oublierAvant", POSITIONS_OUBLIEES),
            Map.entry("RegistreDePresenceEnBase.fermer", PRESENCE_OUBLIEE),
            Map.entry("RegistreDePresenceEnBase.renouveler", PRESENCE_OUBLIEE),
            Map.entry("RegistreDePresenceEnBase.oublierCetteInstance", PRESENCE_OUBLIEE),
            Map.entry("EchecsDuFluxJpa.noter", ECHECS_OUBLIES),
            Map.entry("EchecsDuFluxJpa.effacer", ECHECS_OUBLIES),
            Map.entry("CompteurParFenetreJpa.oublierLesFenetresCloses", FENETRES_OUBLIEES),
            Map.entry("EpurateurDuJournalJpa.epurerDansLaTransaction", JOURNAL_EPURE),
            Map.entry("EpurationDuJournalRepository.deleteLesVisees", JOURNAL_EPURE),
            Map.entry("DepotNotesDeVersionJpa.reecrireLesElements", "Devis 15.3 (ADR-0038) : éléments d'un brouillon de "
                    + "note de version remplacés en bloc; documentation de la plateforme, non clinique; la base refuse de "
                    + "toucher aux éléments d'une note publiée (Liquibase 084), et la rédaction est journalisée "
                    + "(REDIGER_UNE_NOTE_DE_VERSION)"),
            Map.entry("JoursFeriesJpa.retirer", "jours fériés du contrat retirés par l'exploitation avant d'arriver "
                    + "(ADR-0192) : calendrier de la plateforme, sans usager ni établissement; le retrait est journalisé"),
            Map.entry("DepotContactsJpa.enregistrer", "contacts de l'organisme (fonction, nom, courriel, téléphone) "
                    + "remplacés en bloc par l'exploitation (US-548, ADR-0148) : renseignements administratifs, sans "
                    + "usager ni donnée clinique; l'acte est journalisé (ADMINISTRER_UN_ETABLISSEMENT)"),
            Map.entry("DepotJetonsDAppareilJpa.retirer", "jeton d'appareil mobile que la passerelle de notifications "
                    + "dit périmé (ADR-0095) : adresse technique d'un appareil, sans usager ni donnée clinique; le "
                    + "retrait est consigné au journal des livraisons"),
            Map.entry("DepotVuesEnregistreesJpa.enregistrer", VUES_SUPPRIMEES),
            Map.entry("DepotVuesEnregistreesJpa.supprimer", VUES_SUPPRIMEES),
            Map.entry("DepotRapportsAnalytiquesJpa.supprimer", RAPPORTS_SUPPRIMES),
            Map.entry("DepotTableauxDeBordJpa.supprimer", TABLEAUX_SUPPRIMES));

    /*
     * EffaceurDeDonneesJdbc mène la destruction; ses suppressions s'écrivent dans la langue du SGBD servi
     * (EffacementParSgbd, US-609-g), une classe par SGBD.
     */
    private static final String DESTRUCTION = "Contrat 10.23.06 a) et b), annexe A : destruction sur instruction de "
            + "l'organisme, ou de tout l'établissement clôturé au terme du contrat, menée par EffaceurDeDonneesJdbc; "
            + "chaque sélection est ancrée sur l'établissement (un voisin reste intact), et les verrous en ajout seul "
            + "ne cèdent qu'à une instruction de fin de contrat (Liquibase 051, 304)";

    /**
     * Classe dont le texte écrit une suppression SQL ou JPQL → motif. La destruction de renseignements
     * est la seule suppression que le contrat <em>exige</em> (10.23.06) : elle est admise ici, dans sa
     * seule classe, et son cloisonnement est prouvé sur PostgreSQL.
     */
    private static final Map<String, String> SUPPRESSIONS_ECRITES_ADMISES = Map.ofEntries(
            Map.entry("Repositories", "requêtes JPQL des dépôts, nommées en « delete » : leurs appelants passent par la "
                    + "première vérification"),
            Map.entry("AnomaliesReleveesRepository", ANOMALIES_OUBLIEES),
            Map.entry("PresencesTempsReelRepository", PRESENCE_OUBLIEE),
            Map.entry("TracesExecuteesRepository", POSITIONS_OUBLIEES),
            Map.entry("EchecsDuFluxRepository", ECHECS_OUBLIES),
            Map.entry("DemandesDAccesAuPortailRepository", "US-650 (ADR-0244) : demande d'accès au portail échue, oubliée au "
                    + "délai de l'établissement (DYN-05, 30 j); saisie publique non vérifiée, jamais versée au dossier, "
                    + "ancrée sur l'établissement; l'épuration est journalisée (EPURER_LES_DEMANDES_D_ACCES)"),
            Map.entry("CompteurDeDebitRepository", FENETRES_OUBLIEES),
            Map.entry("EpurationDuJournalRepository", JOURNAL_EPURE),
            Map.entry("VuesDeRapportRepository", VUES_SUPPRIMEES),
            Map.entry("FiltresDeVuesDeRapportRepository", VUES_SUPPRIMEES),
            Map.entry("RapportsAnalytiquesRepository", RAPPORTS_SUPPRIMES),
            Map.entry("TableauxDeBordRepository", TABLEAUX_SUPPRIMES),
            Map.entry("EffacementSurPostgres", DESTRUCTION + " — sur PostgreSQL (DestructionSurPostgresTest)"),
            Map.entry("EffacementSurSqlServer", DESTRUCTION + " — sur SQL Server (DestructionSurSqlServerTest; "
                    + "ADR-0230)"));


    private static final List<Path> SOURCES = List.of(
            Path.of("..", "telesoin-domain", "src", "main", "java"),
            Path.of("..", "telesoin-application", "src", "main", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "main", "java"),
            Path.of("src", "main", "java"));
    private static final Pattern SUPPRESSION_ECRITE = Pattern.compile("(?i)\\bdelete\\s+from\\b");

    /** Collection {@code orphanRemoval} (entité.champ) → motif. */
    private static final Map<String, String> ORPHELINS_ADMIS = Map.ofEntries(
            Map.entry("QuestionnaireBrouillonJpa.questions", "brouillon de questionnaire, non clinique"),
            Map.entry("QuestionnaireJpa.questions", "définition d'un instrument, non clinique"),
            Map.entry("ProtocoleBrouillonJpa.parametres", "brouillon de protocole, non clinique"),
            Map.entry("ProtocoleBrouillonJpa.regles", "brouillon de protocole, non clinique"));

    private static boolean estUneSuppression(JavaMethodCall appel) {
        String nom = appel.getTarget().getName();
        JavaClass cible = appel.getTargetOwner();
        return (nom.startsWith("delete") || nom.startsWith("remove"))
                && (cible.isAssignableTo(Repository.class) || cible.isAssignableTo(EntityManager.class));
    }

    private static Set<String> appelantsDeSuppressions() {
        return CLASSES.stream()
                .flatMap(classe -> classe.getMethodCallsFromSelf().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::estUneSuppression)
                .map(appel -> appel.getOriginOwner().getSimpleName() + "." + appel.getOrigin().getName())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    @DisplayName("aucun adaptateur n'appelle une suppression hors de la liste blanche motivée")
    void suppressionsAppelees() {
        Set<String> appelants = appelantsDeSuppressions();

        assertThat(appelants).as("suppression physique hors liste blanche — donnée clinique ?")
                .isSubsetOf(SUPPRESSIONS_ADMISES.keySet());
        assertThat(SUPPRESSIONS_ADMISES.keySet()).as("entrée de liste blanche devenue sans objet")
                .isSubsetOf(appelants);
    }

    @Test
    @DisplayName("une requête de suppression écrite à la main porte un nom en « delete », donc ses appelants sont vus")
    void requetesDeSuppressionNommees() {
        Set<String> masquees = CLASSES.stream()
                .filter(classe -> classe.isAssignableTo(Repository.class))
                .flatMap(classe -> classe.getMethods().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::estUneRequeteDeSuppression)
                .filter(methode -> !methode.getName().startsWith("delete"))
                .map(methode -> methode.getOwner().getSimpleName() + "." + methode.getName())
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(masquees).isEmpty();
    }

    private static boolean estUneRequeteDeSuppression(JavaMethod methode) {
        return methode.tryGetAnnotationOfType(Query.class)
                .map(requete -> requete.value().strip().toLowerCase(Locale.ROOT).startsWith("delete"))
                .orElse(false);
    }

    @Test
    @DisplayName("aucune collection n'efface ses orphelins hors de la liste blanche motivée")
    void orphelins() {
        Set<String> collections = CLASSES.stream()
                .flatMap(classe -> classe.getFields().stream())
                .filter(AucuneSuppressionPhysiqueArchitectureTest::effaceSesOrphelins)
                .map(champ -> champ.getOwner().getSimpleName() + "." + champ.getName())
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(collections).as("collection orphanRemoval hors liste blanche — donnée clinique ?")
                .isSubsetOf(ORPHELINS_ADMIS.keySet());
        assertThat(ORPHELINS_ADMIS.keySet()).as("entrée de liste blanche devenue sans objet")
                .isSubsetOf(collections);
    }

    private static boolean effaceSesOrphelins(JavaField champ) {
        return champ.tryGetAnnotationOfType(OneToMany.class).map(OneToMany::orphanRemoval).orElse(false);
    }

    @Test
    @DisplayName("aucune suppression SQL n'est écrite hors de la liste blanche motivée")
    void suppressionsEcrites() throws IOException {
        Set<String> auteurs = new TreeSet<>();
        for (Path racine : SOURCES) {
            try (Stream<Path> fichiers = Files.walk(racine)) {
                for (Path fichier : fichiers.filter(chemin -> chemin.toString().endsWith(".java")).toList()) {
                    if (SUPPRESSION_ECRITE.matcher(Files.readString(fichier)).find()) {
                        auteurs.add(fichier.getFileName().toString().replace(".java", ""));
                    }
                }
            }
        }

        assertThat(auteurs).as("suppression SQL écrite hors liste blanche — donnée clinique ?")
                .isSubsetOf(SUPPRESSIONS_ECRITES_ADMISES.keySet());
        assertThat(SUPPRESSIONS_ECRITES_ADMISES.keySet()).as("entrée de liste blanche devenue sans objet")
                .isSubsetOf(auteurs);
    }
}
