package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Devis 17.5 (ADR-0049, ADR-0191, ADR-0210) — l'état que retient une instance de l'API, recensé et motivé.
 *
 * <p>Plusieurs instances servent derrière un répartiteur sans affinité : un état retenu en mémoire n'est vu que de
 * l'instance qui le tient. Le recensement de l'ADR-0049 en faisait un tableau; cet essai en fait une règle :
 *
 * <ul>
 *   <li>toute classe du produit qui construit un conteneur concurrent ({@code ConcurrentHashMap}, {@code Atomic*},
 *       {@code CopyOnWrite*}, {@code ConcurrentLinked*}) ou déclare un champ {@code volatile} figure nommément dans
 *       {@link #ETAT_ADMIS}, avec la raison pour laquelle cet état peut rester propre à l'instance;</li>
 *   <li>toute tâche planifiée porte un verrou ShedLock, sauf celles de {@link #PROPRES_A_L_INSTANCE}, qui travaillent
 *       par construction pour leur seule instance.</li>
 * </ul>
 *
 * <p>Refus par défaut : un état ajouté demain sans motif fait échouer l'essai, et une exception qui ne sert plus aussi.
 */
@DisplayName("État en mémoire d'une instance de l'API : recensé et motivé (Devis 17.5, ADR-0210)")
class EtatEnMemoireDesInstancesArchitectureTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages("ca.vinaitsolution.telesoin");

    private static final Set<String> CONTENEURS_CONCURRENTS = Set.of("java.util.concurrent.ConcurrentHashMap",
            "java.util.concurrent.CopyOnWriteArrayList", "java.util.concurrent.CopyOnWriteArraySet",
            "java.util.concurrent.ConcurrentLinkedQueue", "java.util.concurrent.ConcurrentLinkedDeque",
            "java.util.concurrent.atomic.AtomicLong", "java.util.concurrent.atomic.AtomicInteger",
            "java.util.concurrent.atomic.AtomicReference", "java.util.concurrent.atomic.AtomicBoolean");

    private static final String PAQUET = "ca.vinaitsolution.telesoin.infrastructure.";
    private static final String CHOISI_PAR_CONFIGURATION = "implantation de l'instance, choisie par "
            + "telesoin.debit.compteur=instance (poste de développement, essais); la production retient en base";

    /** Classe → pourquoi son état peut rester propre à l'instance. */
    static final Map<String, String> ETAT_ADMIS = Map.ofEntries(
            Map.entry(PAQUET + "debit.CompteurParFenetreEnMemoire", CHOISI_PAR_CONFIGURATION + " (ADR-0049)"),
            Map.entry(PAQUET + "securite.CompteurDeTentativesEnMemoire", CHOISI_PAR_CONFIGURATION + " (ADR-0049)"),
            Map.entry(PAQUET + "analytique.EchecsDuFluxEnMemoire", CHOISI_PAR_CONFIGURATION + " (ADR-0210)"),
            Map.entry(PAQUET + "tempsreel.RegistreDePresenceEnMemoire", "implantation de l'instance, choisie tant "
                    + "qu'aucun courtier externe n'est désigné; avec un courtier, la présence est en base (ADR-0191)"),
            Map.entry(PAQUET + "tempsreel.ConnexionsTempsReel", "connexions STOMP ouvertes sur cette instance : un "
                    + "socket ne se partage pas; les diffusions passent par le courtier externe (ADR-0131)"),
            Map.entry(PAQUET + "interfacage.EcouteurMllp", "sockets MLLP ouverts sur cette instance, fermés à son "
                    + "arrêt; les messages reçus sont écrits en base"),
            Map.entry(PAQUET + "securite.MetadonneesOidc", "antémémoire de documents publics (découverte, JWKS), "
                    + "relue à l'expiration ou sur clé inconnue; chaque instance la reconstruit seule (ADR-0049)"),
            Map.entry(PAQUET + "plateforme.TraductionParRessources", "antémémoire des fichiers de libellés livrés "
                    + "dans l'archive, identiques sur chaque instance"),
            Map.entry(PAQUET + "persistance.JoursFeriesJpa", "relevé de la table jour_ferie, relu au plus tard à "
                    + "l'échéance de sa validité sur les autres instances (ADR-0192)"),
            Map.entry(PAQUET + "securite.externe.DecodeurDesJetonsExternes", "décodeur construit à la première "
                    + "demande à partir des réglages, identiques sur chaque instance"),
            Map.entry(PAQUET + "cloisonnement.SourceDeDonneesCloisonnee", "nature de la base constatée à la "
                    + "première connexion, identique pour chaque instance"),
            Map.entry(PAQUET + "web.NomsDeSchemasQualifies", "noms de schémas OpenAPI attribués aux classes livrées "
                    + "dans l'archive, identiques sur chaque instance; sert seulement à refuser deux homonymes "
                    + "(ADR-0247)"),
            Map.entry(PAQUET + "plateforme.vhp.EtatDesModulesVhpEnCache", "état du module SAD lu de la plateforme VHP, "
                    + "relu au plus tard après une minute par chaque instance (ADR-0271)"),
            Map.entry("ca.vinaitsolution.telesoin.OrdonnanceurDuManifesteVhp", "manifeste déjà publié par cette "
                    + "instance depuis son démarrage; une seconde publication par une autre instance est sans effet "
                    + "(ADR-0271)"));

    /** Tâche planifiée → pourquoi elle tourne sur chaque instance, sans verrou. */
    static final Map<String, String> PROPRES_A_L_INSTANCE = Map.of(
            "ca.vinaitsolution.telesoin.OrdonnanceurDeLaPresence.renouveler", "chaque instance renouvelle les "
                    + "lignes de présence des connexions qu'elle tient, et seulement celles-là (ADR-0191)");

    @Test
    @DisplayName("tout état concurrent ou volatile d'une classe du produit figure au recensement, avec son motif")
    void etatRecense() {
        SortedSet<String> tenants = new TreeSet<>();
        for (JavaClass classe : CLASSES) {
            if (construitUnConteneurConcurrent(classe) || declareUnChampVolatile(classe)) {
                tenants.add(classe.getName().split("\\$", 2)[0]);
            }
        }

        assertThat(tenants).as("classes qui retiennent un état d'instance (recensement : ETAT_ADMIS)")
                .containsExactlyInAnyOrderElementsOf(ETAT_ADMIS.keySet());
        assertThat(ETAT_ADMIS.values()).allSatisfy(motif -> assertThat(motif).hasSizeGreaterThan(40));
    }

    @Test
    @DisplayName("toute tâche planifiée porte un verrou ShedLock, sauf celles qui travaillent pour leur instance")
    void tachesVerrouillees() {
        SortedSet<String> sansVerrou = new TreeSet<>();
        int taches = 0;
        for (JavaClass classe : CLASSES) {
            for (JavaMethod methode : classe.getMethods()) {
                if (methode.isAnnotatedWith(Scheduled.class)) {
                    taches++;
                    if (!methode.isAnnotatedWith(SchedulerLock.class)) {
                        sansVerrou.add(classe.getName() + "." + methode.getName());
                    }
                }
            }
        }

        assertThat(taches).as("tâches planifiées trouvées").isGreaterThanOrEqualTo(15);
        assertThat(sansVerrou).containsExactlyInAnyOrderElementsOf(PROPRES_A_L_INSTANCE.keySet());
    }

    private static boolean construitUnConteneurConcurrent(JavaClass classe) {
        Stream<JavaAccess<?>> acces = Stream.concat(classe.getConstructorCallsFromSelf().stream(),
                classe.getMethodCallsFromSelf().stream().filter(appel -> appel.getName().equals("newKeySet")));
        return acces.anyMatch(appel -> CONTENEURS_CONCURRENTS.contains(appel.getTargetOwner().getName()));
    }

    /**
     * Un champ synthétique est un artefact du compilateur, non un état : celui d'Eclipse (extension Java de l'éditeur)
     * engendre une table d'aiguillage {@code $SWITCH_TABLE$} volatile pour un {@code switch} sur une énumération.
     */
    private static boolean declareUnChampVolatile(JavaClass classe) {
        return classe.getFields().stream().map(JavaField::getModifiers)
                .filter(modificateurs -> !modificateurs.contains(JavaModifier.SYNTHETIC))
                .anyMatch(modificateurs -> modificateurs.contains(JavaModifier.VOLATILE));
    }
}
