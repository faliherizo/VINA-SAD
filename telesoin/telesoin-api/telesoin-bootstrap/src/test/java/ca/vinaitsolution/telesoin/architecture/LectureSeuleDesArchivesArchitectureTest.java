package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.conservation.GardeDesDossiersArchives;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.LectureSeuleDesArchives;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.conservation.AspectLectureSeuleDesArchives;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;

/**
 * Devis 16.19 (ADR-0092) — aucun cas d'écriture sur un usager n'échappe à la lecture seule des dossiers archivés.
 *
 * <p>La garde ({@link GardeDesDossiersArchives}) est appliquée en un point central, par
 * {@link AspectLectureSeuleDesArchives}, à toute méthode de la couche application qui porte {@link Journalise} et
 * reçoit un {@link ContexteAutorisation} et un {@link IdentifiantUsager}. Est un <em>cas d'utilisation sur un
 * usager</em> toute méthode publique d'un cas d'utilisation qui reçoit ces deux paramètres. Cet essai en fait une
 * règle vérifiée :
 *
 * <ul>
 *   <li>chacune porte {@link Journalise} — l'aspect la voit et la garde selon son acte —, ou figure nommément
 *       parmi les {@link #EXCEPTIONS}, avec son motif : une lecture sans trace propre, ou un acte qui n'écrit rien
 *       au dossier. Une méthode ajoutée demain qui n'en fait rien fait échouer l'essai;</li>
 *   <li>chaque acte admis sur un dossier archivé par {@link LectureSeuleDesArchives} et porté par l'une d'elles est
 *       une lecture ou un acte de gouvernance connu ({@link #ADMIS_CONNUS}) : un acte d'écriture nommé comme une
 *       lecture serait laissé passer, et l'essai le dirait;</li>
 *   <li>l'aspect lui-même est un composant, et son point d'application est bien celui-là.</li>
 * </ul>
 *
 * <p>Refus par défaut : une exception qui ne sert plus fait échouer l'essai.
 */
@DisplayName("Aucun cas d'écriture sur un usager n'échappe à la lecture seule des dossiers archivés (ADR-0092)")
class LectureSeuleDesArchivesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(emplacement -> !emplacement.contains("-tests.jar")
                    && !emplacement.contains("/test-classes/"))
            .importPackages("ca.vinaitsolution.telesoin");

    private static final String LISIBILITE = "garde de lecture d'une source du dossier (ADR-0042, ADR-0054) : dit si "
            + "la rubrique est lisible, sans rien lire ni écrire";
    private static final String GARDE = "garde d'accès : refuse ou laisse passer, n'écrit rien";
    private static final String LECTURE = "lecture sans trace propre (exception motivée de "
            + "LecturesJournaliseesArchitectureTest) : n'écrit rien au dossier";

    /** Méthode (classe.méthode) qui désigne un usager hors de la garde → pourquoi elle n'écrit rien au dossier. */
    private static final Map<String, String> EXCEPTIONS = Map.ofEntries(
            Map.entry("ConsentementsAuDossier.estLisible", LISIBILITE),
            Map.entry("EnregistrerUnAppareilDeSonnerie.enregistrer", "US-634 (ADR-0251) : inscrit le jeton d'un "
                    + "téléphone à la sonnerie des appels, n'écrit rien au dossier; ouvrir ou rejoindre un appel "
                    + "reste gardé"),
            Map.entry("DemandesAuDossier.estLisible", LISIBILITE),
            Map.entry("FichesAuDossier.estLisible", LISIBILITE),
            Map.entry("InterventionsAuDossier.estLisible", LISIBILITE),
            Map.entry("NotesAuDossier.estLisible", LISIBILITE),
            Map.entry("PlansAuDossier.estLisible", LISIBILITE),
            // ADR-0178 : la garde des partenaires des plans au dossier, et celle qu'elle emprunte au module des plans.
            Map.entry("PartenairesDesPlansAuDossier.estLisible", LISIBILITE),
            Map.entry("PlansOuvertsAuxPartenaires.plansLisibles", LISIBILITE),
            // US-617 (ADR-0218) : l'avis d'un plan partagé modifié lit la version en vigueur et n'en garde que la date.
            Map.entry("PlansOuvertsAuxPartenaires.pourLePortail", LECTURE + " : la date d'entrée en vigueur d'un plan "
                    + "ouvert au partenaire"),
            Map.entry("ConsulterLesCorrespondants.executer", LECTURE + " : les membres de l'équipe que l'usager "
                    + "peut joindre"),
            Map.entry("GererLeContenuEducatif.mesFiches", LECTURE + " : les fiches génériques remises"),
            Map.entry("PasserUnAppel.appelsOuvertsDe", LECTURE + " : l'état des appels entrants"),
            Map.entry("PasserUnAppel.historique", LECTURE + " : les métadonnées des appels"),
            Map.entry("ConnecterUnAppareil.appairagesDe", LECTURE + " : les appareils appairés, sans mesure"),
            Map.entry("GererLeParc.chezLUsager", LECTURE + " : les appareils prêtés"),
            Map.entry("VoletsDuTelesuivi.recentes", LECTURE + " : mesures, alertes et synthèses de la chronologie "
                    + "(ADR-0166)"),
            Map.entry("VoletsDuTelesuivi.toutes", LECTURE + " : mesures, alertes et synthèses de la chronologie "
                    + "(ADR-0166)"),
            Map.entry("SuiviDeLaMedicationALaChronologie.recentes", LECTURE + " : administrations et suivis de la "
                    + "médication à la chronologie (ADR-0176)"),
            Map.entry("SuiviDeLaMedicationALaChronologie.toutes", LECTURE + " : administrations et suivis de la "
                    + "médication à la chronologie (ADR-0176)"),
            // US-647 : le réseau des fusions ne lit que des liens entre dossiers, pour la session et la décision.
            Map.entry("LectureDuReseauDesFusions.autourDe", LECTURE + " : les dossiers liés par une fusion"),
            Map.entry("PorteeDuDossier.exiger", GARDE),
            Map.entry("PorteeDuDossier.exigerLAcces", GARDE),
            // ADR-0197 : la borne territoriale, appelée par PorteeDuDossier.exiger — une garde, non un cas.
            Map.entry("BorneTerritorialeParReglage.exiger", GARDE),
            // US-613 (ADR-0214) : le territoire de l'usager ne sert qu'à lire un paramètre; rien ne s'écrit.
            Map.entry("ParametresAuLieu.deLUsager", "lecture des paramètres au territoire de l'usager, n'écrit rien"),
            Map.entry("SuivreUnDossierEnDirect.exigerLAbonnement", GARDE + " : l'abonnement au flux en direct d'un "
                    + "dossier ouvert"));

    /**
     * Actes admis sur un dossier archivé qui ne commencent pas par un verbe de lecture : la gouvernance de sa
     * conservation, et une question à l'assistant qui le lit sans rien y écrire.
     */
    private static final Set<ActeJournalise> ADMIS_CONNUS = EnumSet.of(ActeJournalise.POSER_UN_GEL,
            ActeJournalise.LEVER_UN_GEL, ActeJournalise.POSER_UNE_QUESTION);

    private static Stream<JavaClass> casDUtilisation() {
        return CLASSES.stream()
                .filter(classe -> classe.getPackageName().startsWith("ca.vinaitsolution.telesoin.application."))
                .filter(classe -> classe.getModifiers().contains(JavaModifier.PUBLIC))
                .filter(classe -> !classe.isInterface() && !classe.isRecord() && !classe.isEnum()
                        && !classe.isAnnotation() && classe.isTopLevelClass());
    }

    private static boolean recoit(JavaMethod methode, Class<?> type) {
        return methode.getRawParameterTypes().stream().anyMatch(parametre -> parametre.isEquivalentTo(type));
    }

    /** Les cas d'utilisation sur un usager : méthodes publiques qui reçoivent le contexte et l'usager. */
    private static Stream<JavaMethod> surUnUsager() {
        return casDUtilisation().flatMap(classe -> classe.getMethods().stream())
                .filter(methode -> methode.getModifiers().contains(JavaModifier.PUBLIC))
                .filter(methode -> !methode.getModifiers().contains(JavaModifier.STATIC))
                .filter(methode -> recoit(methode, ContexteAutorisation.class))
                .filter(methode -> recoit(methode, IdentifiantUsager.class));
    }

    private static String cle(JavaMethod methode) {
        return methode.getOwner().getSimpleName() + "." + methode.getName();
    }

    /** Les accès à la méthode, et à la méthode d'interface qu'elle réalise : on l'appelle souvent par son port. */
    private static Set<JavaCodeUnit> appelants(JavaMethod methode) {
        String[] parametres = methode.getRawParameterTypes().stream().map(JavaClass::getName).toArray(String[]::new);
        Stream<JavaMethod> declarations = Stream.concat(Stream.of(methode),
                methode.getOwner().getAllRawInterfaces().stream()
                        .map(port -> port.tryGetMethod(methode.getName(), parametres))
                        .flatMap(Optional::stream));
        return declarations.flatMap(declaration -> declaration.getAccessesToSelf().stream())
                .map(acces -> acces.getOrigin())
                .collect(Collectors.toSet());
    }

    /**
     * Gardée : elle porte @Journalise, ou n'est appelée que par du code gardé — une source du dossier lue par la
     * chronologie, un volet lu par le dossier de santé. L'appelant journalisé est gardé selon son propre acte.
     */
    private static boolean gardee(JavaCodeUnit unite, Set<JavaCodeUnit> parcourues) {
        if (unite.isAnnotatedWith(Journalise.class)) {
            return true;
        }
        if (!(unite instanceof JavaMethod methode) || !parcourues.add(unite)) {
            return false;
        }
        Set<JavaCodeUnit> appelants = appelants(methode);
        return !appelants.isEmpty() && appelants.stream().allMatch(appelant -> gardee(appelant, parcourues));
    }

    private static SortedSet<String> horsDeLaGarde() {
        return surUnUsager().filter(methode -> !gardee(methode, new HashSet<>()))
                .map(LectureSeuleDesArchivesArchitectureTest::cle)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    @DisplayName("chaque cas d'utilisation sur un usager porte @Journalise, que l'aspect garde, ou figure parmi les "
            + "exceptions motivées")
    void aucunCasNEchappe() {
        SortedSet<String> echappes = horsDeLaGarde();
        echappes.removeAll(EXCEPTIONS.keySet());

        assertThat(surUnUsager().count()).as("le périmètre n'est pas vide").isGreaterThan(100);
        assertThat(echappes).as("cas d'utilisation sur un usager qui échappent à la lecture seule").isEmpty();
    }

    @Test
    @DisplayName("une exception qui ne correspond plus à une méthode hors de la garde fait échouer l'essai")
    void exceptionsVivantes() {
        SortedSet<String> perimees = new TreeSet<>(EXCEPTIONS.keySet());
        perimees.removeAll(horsDeLaGarde());

        assertThat(perimees).as("exceptions sans objet").isEmpty();
        assertThat(EXCEPTIONS.values()).allSatisfy(motif -> assertThat(motif).isNotBlank());
    }

    @Test
    @DisplayName("les actes admis sur un dossier archivé sont des lectures, ou des actes de gouvernance connus")
    void actesAdmisConnus() {
        Set<ActeJournalise> admis = surUnUsager().filter(methode -> methode.isAnnotatedWith(Journalise.class))
                .map(methode -> methode.getAnnotationOfType(Journalise.class).value())
                .filter(LectureSeuleDesArchives::admet)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ActeJournalise.class)));
        Set<ActeJournalise> ecritures = surUnUsager().filter(methode -> methode.isAnnotatedWith(Journalise.class))
                .map(methode -> methode.getAnnotationOfType(Journalise.class).value())
                .filter(acte -> !LectureSeuleDesArchives.admet(acte))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ActeJournalise.class)));

        assertThat(admis).as("lectures admises").isNotEmpty()
                .allSatisfy(acte -> assertThat(ADMIS_CONNUS.contains(acte) || Stream.of("CONSULTER_", "TELECHARGER_",
                        "EXPORTER_", "LIRE_", "APERCEVOIR_", "SUIVRE_", "EXTRAIRE_").anyMatch(acte.name()::startsWith))
                        .as(acte.name()).isTrue());
        assertThat(ecritures).as("écritures gardées").contains(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE,
                ActeJournalise.MODIFIER_LA_FICHE_USAGER, ActeJournalise.CONSIGNER_INTERVENTION,
                ActeJournalise.REVISER_UN_PLAN_D_INTERVENTION, ActeJournalise.ENVOYER_UN_MESSAGE);
    }

    @Test
    @DisplayName("l'aspect est un composant, et s'applique à toute méthode @Journalise de la couche application")
    void aspectBranche() throws NoSuchMethodException {
        assertThat(AspectLectureSeuleDesArchives.class.isAnnotationPresent(Aspect.class)).isTrue();
        assertThat(AspectLectureSeuleDesArchives.class.isAnnotationPresent(Component.class)).isTrue();
        Method avis = Arrays.stream(AspectLectureSeuleDesArchives.class.getDeclaredMethods())
                .filter(methode -> methode.isAnnotationPresent(Before.class)).findFirst().orElseThrow();
        assertThat(avis.getAnnotation(Before.class).value())
                .contains("within(ca.vinaitsolution.telesoin.application..*)", "@annotation(journalise)");
        // La garde ne commence pas par le contexte : la garde des modules ne s'y applique pas (AspectGardeDesModules).
        assertThat(GardeDesDossiersArchives.class.getMethod("exigerModifiable", ActeJournalise.class,
                ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement.class, IdentifiantUsager.class)
                .getParameterTypes()[0]).isNotEqualTo(ContexteAutorisation.class);
    }
}
