package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.architecture.RegistreDesDependancesExternes.Auxiliaire;
import ca.vinaitsolution.telesoin.architecture.RegistreDesDependancesExternes.Dependance;
import ca.vinaitsolution.telesoin.architecture.RegistreDesDependancesExternes.Doublure;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-651 (ADR-0266) — toute dépendance externe est simulée : chaque adaptateur sortant de l'infrastructure a une
 * doublure déclarée, et une suite de contrat de son port exécutée contre l'adaptateur réel et contre la doublure.
 *
 * <p><strong>Voie sortante</strong> : un type par lequel un appel quitte le processus — client HTTP du JDK ou de
 * Spring, prise réseau, relais SMTP, client SFTP, kit Azure, kit Anthropic, client TCP de Reactor Netty
 * ({@link #VOIES_SORTANTES}). <strong>Port</strong> : une interface du domaine ou de l'application.
 * <strong>Auxiliaire réseau</strong> : une classe de production de {@code ..infrastructure..} qui emprunte une voie
 * sortante sans tenir de port. <strong>Adaptateur sortant</strong> : une classe de {@code ..infrastructure..} qui tient
 * un port et emprunte une voie sortante, directement ou par un auxiliaire réseau. Les classes imbriquées et les lambdas
 * comptent pour leur classe de premier niveau. La détection porte sur le code compilé, non sur un nom ou une
 * annotation : un adaptateur ajouté sans déclaration est vu, quel que soit son nom, même s'il délègue l'appel.
 *
 * <p>Chaque classe ainsi détectée est soit un adaptateur du {@link RegistreDesDependancesExternes registre} (port,
 * contrat, doublures, accès réel ⛔), soit un auxiliaire nommé (rattaché à l'adaptateur qu'il sert, ou entrant, ou
 * lien vers un composant hébergé), avec son motif. Le registre ne fait que coller au code : une entrée qui ne
 * correspond plus à aucune classe détectée fait échouer l'essai.
 *
 * <p><strong>Exécuteur d'un contrat</strong> : une classe d'essai concrète assignable au contrat (sous-classe d'une
 * classe abstraite, ou implantation d'une interface à méthodes par défaut), ou le contrat lui-même s'il est concret
 * (essai paramétré). L'exécuteur exerce une implantation s'il en dépend — lui-même, ses classes imbriquées ou la
 * classe de premier niveau qui l'enferme. Une doublure en conteneur est exercée par un exécuteur qui dépend de
 * l'adaptateur et dont la source épingle l'image.
 */
@DisplayName("Dépendances externes : doublure déclarée et contrat joué contre l'adaptateur et la doublure (US-651)")
class DependancesExternesArchitectureTest {

    private static final String RACINE = "ca.vinaitsolution.telesoin";
    private static final String INFRASTRUCTURE = RACINE + ".infrastructure";

    /**
     * Les types par lesquels un appel quitte le processus. Un nom finissant par un point désigne un paquet; sinon le
     * type et ses types imbriqués.
     */
    static final Set<String> VOIES_SORTANTES = Set.of(
            "java.net.http.HttpClient",
            "java.net.Socket",
            "java.net.HttpURLConnection",
            "java.net.URLConnection",
            "java.net.DatagramSocket",
            "javax.net.SocketFactory",
            "javax.net.ssl.SSLSocketFactory",
            "javax.net.ssl.SSLSocket",
            "org.springframework.web.client.",
            "org.springframework.web.reactive.function.client.",
            "org.springframework.mail.",
            "jakarta.mail.",
            "org.apache.sshd.client.",
            "org.apache.sshd.sftp.client.",
            "com.azure.",
            "com.anthropic.client.",
            "reactor.netty.tcp.",
            "reactor.netty.http.client.",
            "software.amazon.awssdk.",
            "io.minio.");

    /** Les dossiers de sources d'essai, depuis ce module : pour lire l'image qu'un exécuteur épingle. */
    private static final List<Path> SOURCES_D_ESSAI = List.of(Path.of("src", "test", "java"),
            Path.of("..", "telesoin-infrastructure", "src", "test", "java"),
            Path.of("..", "telesoin-application", "src", "test", "java"));

    private static final JavaClasses PRODUCTION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(new SansArchivesDEssai())
            .importPackages(RACINE);

    private static final JavaClasses ESSAIS = new ClassFileImporter()
            .withImportOption(emplacement -> emplacement.contains("/test-classes/")
                    || emplacement.contains("-tests.jar"))
            .importPackages(RACINE);

    private static final List<Dependance> DEPENDANCES = RegistreDesDependancesExternes.dependances();
    private static final List<Auxiliaire> AUXILIAIRES = RegistreDesDependancesExternes.auxiliaires();

    /* ---------------------------------------------------------------- détection */

    private static boolean estUneVoieSortante(String type) {
        return VOIES_SORTANTES.stream().anyMatch(voie -> voie.endsWith(".") ? type.startsWith(voie)
                : type.equals(voie) || type.startsWith(voie + "$"));
    }

    private static String premierNiveau(String nom) {
        return nom.split("\\$")[0];
    }

    /** Les classes de premier niveau de l'infrastructure, chacune avec ses classes imbriquées. */
    private static Map<String, List<JavaClass>> infrastructure() {
        return PRODUCTION.stream().filter(classe -> classe.getPackageName().startsWith(INFRASTRUCTURE))
                .collect(Collectors.groupingBy(classe -> premierNiveau(classe.getName()), TreeMap::new,
                        Collectors.toList()));
    }

    private static Set<String> cibles(List<JavaClass> classes) {
        return classes.stream().flatMap(classe -> classe.getDirectDependenciesFromSelf().stream())
                .map(dependance -> dependance.getTargetClass().getName()).collect(Collectors.toSet());
    }

    private static boolean tientUnPort(String classe) {
        return PRODUCTION.get(classe).getAllRawInterfaces().stream().map(JavaClass::getPackageName)
                .anyMatch(paquet -> paquet.startsWith(RACINE + ".domain") || paquet.startsWith(RACINE + ".application"));
    }

    /** Les classes qui empruntent une voie sortante sans tenir de port. */
    static Set<String> auxiliairesReseau() {
        return infrastructure().entrySet().stream().filter(classe -> !tientUnPort(classe.getKey()))
                .filter(classe -> cibles(classe.getValue()).stream()
                        .anyMatch(DependancesExternesArchitectureTest::estUneVoieSortante))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(TreeSet::new));
    }

    /** Les classes qui tiennent un port et empruntent une voie sortante, directement ou par un auxiliaire réseau. */
    static Set<String> adaptateursDePort() {
        Set<String> auxiliaires = auxiliairesReseau();
        return infrastructure().entrySet().stream().filter(classe -> tientUnPort(classe.getKey()))
                .filter(classe -> cibles(classe.getValue()).stream().anyMatch(cible -> estUneVoieSortante(cible)
                        || auxiliaires.contains(premierNiveau(cible))))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(TreeSet::new));
    }

    /* ---------------------------------------------------------------- résolution des noms du registre */

    /** Le nom complet d'une classe désignée par son nom simple, ou par {@code Englobante.Imbriquee}. */
    private static Optional<String> resoudre(String nom, JavaClasses... ensembles) {
        String suffixe = "." + nom;
        List<String> trouvees = Stream.of(ensembles).flatMap(JavaClasses::stream).map(JavaClass::getName)
                .filter(complet -> complet.replace('$', '.').endsWith(suffixe)).distinct().toList();
        return trouvees.size() == 1 ? Optional.of(trouvees.getFirst()) : Optional.empty();
    }

    private static String production(String nom) {
        return resoudre(nom, PRODUCTION).orElseThrow(() -> new AssertionError(
                "classe de production introuvable ou ambiguë dans le registre : " + nom));
    }

    private static JavaClass classeDEssaiOuDeProduction(String nom) {
        String complet = resoudre(nom, ESSAIS, PRODUCTION).orElseThrow(() -> new AssertionError(
                "classe introuvable ou ambiguë dans le registre : " + nom));
        return ESSAIS.contain(complet) ? ESSAIS.get(complet) : PRODUCTION.get(complet);
    }

    /* ---------------------------------------------------------------- exécuteurs */

    private static boolean estAbstraite(JavaClass classe) {
        return classe.isInterface() || classe.getModifiers().contains(JavaModifier.ABSTRACT);
    }

    /** Les classes d'essai concrètes qui jouent le contrat. */
    static List<JavaClass> executeurs(JavaClass contrat) {
        return ESSAIS.stream().filter(classe -> !estAbstraite(classe))
                .filter(classe -> classe.equals(contrat) || classe.isAssignableTo(contrat.getName()))
                .toList();
    }

    /** Ce dont dépend le fichier de l'exécuteur : sa classe de premier niveau et tout ce qui y est imbriqué. */
    /*
     * Nommer une classe par son littéral (`AssistantClaude.class`) n'est pas l'exercer : c'est la
     * forme que prend justement une liste d'exclusion « hors contrat ». Sans ce filtre, un contrat
     * qui écarte nommément un adaptateur passerait pour le jouer.
     */
    private static final String LITTERAL_DE_CLASSE = "references class object";

    private static Set<String> dependancesDuFichier(JavaClass executeur) {
        String fichier = premierNiveau(executeur.getName());
        return ESSAIS.stream().filter(classe -> premierNiveau(classe.getName()).equals(fichier))
                .flatMap(classe -> classe.getDirectDependenciesFromSelf().stream())
                .filter(dependance -> !dependance.getDescription().contains(LITTERAL_DE_CLASSE))
                .map(Dependency::getTargetClass).map(JavaClass::getName)
                .map(DependancesExternesArchitectureTest::premierNiveau).collect(Collectors.toSet());
    }

    private static boolean exerce(JavaClass executeur, String implantation) {
        return dependancesDuFichier(executeur).contains(premierNiveau(implantation));
    }

    private static String source(JavaClass executeur) {
        Path relatif = Path.of(premierNiveau(executeur.getName()).replace('.', '/') + ".java");
        return SOURCES_D_ESSAI.stream().map(racine -> racine.resolve(relatif)).filter(Files::isRegularFile)
                .findFirst().map(DependancesExternesArchitectureTest::lire).orElse("");
    }

    private static String lire(Path fichier) {
        try {
            return Files.readString(fichier);
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    private static boolean doublureExercee(Doublure doublure, String adaptateur, List<JavaClass> executeurs) {
        if (doublure.estUnConteneur()) {
            return executeurs.stream().anyMatch(executeur -> exerce(executeur, adaptateur)
                    && source(executeur).contains("\"" + doublure.image()));
        }
        String classe = classeDEssaiOuDeProduction(doublure.classe()).getName();
        return executeurs.stream().anyMatch(executeur -> exerce(executeur, classe));
    }

    /* ---------------------------------------------------------------- essais */

    @Test
    @DisplayName("la détection voit les adaptateurs connus, y compris ceux qui délèguent l'appel : elle ne passe pas à vide")
    void detectionEprouvee() {
        assertThat(adaptateursDePort()).hasSizeGreaterThan(25).contains(
                INFRASTRUCTURE + ".communication.PasserelleCourrielSmtp",
                INFRASTRUCTURE + ".notification.CanalExpoPush",
                INFRASTRUCTURE + ".interfacage.DepotDeFichiersSftp",
                INFRASTRUCTURE + ".documents.EntrepotDeDocumentsAzureBlob",
                INFRASTRUCTURE + ".assistance.AssistantClaude",
                INFRASTRUCTURE + ".cles.ServiceDeClesOpenBao");
        assertThat(auxiliairesReseau()).contains(INFRASTRUCTURE + ".cles.ClientOpenBao")
                .doesNotContainAnyElementsOf(adaptateursDePort());
    }

    private static Set<String> declares(Stream<String> noms) {
        return noms.map(DependancesExternesArchitectureTest::production).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    @DisplayName("chaque adaptateur sortant est déclaré au registre, chaque auxiliaire réseau nommé avec son motif")
    void chaqueAdaptateurSortantEstDeclare() {
        assertThat(adaptateursDePort()).as("adaptateurs sortants sans doublure ni contrat déclarés : les inscrire "
                + "dans RegistreDesDependancesExternes (ADR-0266)")
                .isSubsetOf(declares(DEPENDANCES.stream().map(Dependance::adaptateur)));
        assertThat(auxiliairesReseau()).as("auxiliaires réseau non nommés : les inscrire dans "
                + "RegistreDesDependancesExternes.auxiliaires(), rattachés à l'adaptateur qu'ils servent")
                .isSubsetOf(declares(AUXILIAIRES.stream().map(Auxiliaire::classe)));
    }

    @Test
    @DisplayName("le registre colle au code : chaque entrée désigne une classe qui appelle encore hors du processus")
    void aucuneEntreeSansObjet() {
        Set<String> adaptateurs = adaptateursDePort();
        Set<String> auxiliaires = auxiliairesReseau();
        List<String> sansObjet = new ArrayList<>();
        DEPENDANCES.stream().map(Dependance::adaptateur).filter(nom -> !adaptateurs.contains(production(nom)))
                .forEach(sansObjet::add);
        AUXILIAIRES.stream().map(Auxiliaire::classe).filter(nom -> !auxiliaires.contains(production(nom)))
                .forEach(sansObjet::add);

        assertThat(sansObjet).as("entrées sans objet ou mal rangées : retirer ou déplacer leur ligne").isEmpty();
    }

    @Test
    @DisplayName("chaque entrée est unique, motivée, a au moins une doublure et dit son accès réel")
    void entreesUniquesEtMotivees() {
        Map<String, Long> parAdaptateurEtPort = DEPENDANCES.stream().collect(Collectors.groupingBy(
                dependance -> dependance.adaptateur() + " → " + dependance.port(), TreeMap::new, Collectors.counting()));
        Map<String, Long> parAuxiliaire = AUXILIAIRES.stream().collect(Collectors.groupingBy(Auxiliaire::classe,
                TreeMap::new, Collectors.counting()));
        Set<String> adaptateurs = DEPENDANCES.stream().map(Dependance::adaptateur).collect(Collectors.toSet());

        assertThat(DEPENDANCES).as("le registre est lu").hasSizeGreaterThan(25);
        assertThat(parAdaptateurEtPort).as("entrées en double").allSatisfy((cle, fois) -> assertThat(fois).isOne());
        assertThat(parAuxiliaire).as("auxiliaires en double").allSatisfy((cle, fois) -> assertThat(fois).isOne());
        assertThat(AUXILIAIRES).as("un auxiliaire n'est pas aussi un adaptateur déclaré")
                .noneMatch(auxiliaire -> adaptateurs.contains(auxiliaire.classe()));
        assertThat(DEPENDANCES).allSatisfy(dependance -> {
            assertThat(dependance.systeme()).as("système de %s", dependance.adaptateur()).isNotBlank();
            assertThat(dependance.doublures()).as("doublures de %s", dependance.adaptateur()).isNotEmpty();
            assertThat(dependance.doublures()).allSatisfy(doublure -> assertThat(doublure.role()).isNotBlank());
            assertThat(dependance.accesReel()).as("accès réel de %s : « ⛔ … » ou « aucun »", dependance.adaptateur())
                    .matches("(⛔ .+|aucun.*)");
        });
        assertThat(AUXILIAIRES).allSatisfy(auxiliaire -> assertThat(auxiliaire.motif())
                .as("motif de %s", auxiliaire.classe()).isNotBlank());
    }

    @Test
    @DisplayName("chaque adaptateur tient le port déclaré, et chaque auxiliaire rattaché sert un adaptateur déclaré")
    void portsEtRattachements() {
        assertThat(DEPENDANCES).allSatisfy(dependance -> assertThat(PRODUCTION.get(production(dependance.adaptateur()))
                .isAssignableTo(production(dependance.port()))).as("%s tient %s", dependance.adaptateur(),
                dependance.port()).isTrue());
        Set<String> adaptateurs = DEPENDANCES.stream().map(Dependance::adaptateur).collect(Collectors.toSet());
        assertThat(AUXILIAIRES).filteredOn(auxiliaire -> auxiliaire.rattachement().isPresent())
                .allSatisfy(auxiliaire -> assertThat(adaptateurs).as("rattachement de %s", auxiliaire.classe())
                        .contains(auxiliaire.rattachement().orElseThrow()));
    }

    @Test
    @DisplayName("le contrat du port est joué contre l'adaptateur réel")
    void contratJoueContreLAdaptateur() {
        List<String> nonJoues = DEPENDANCES.stream().filter(dependance -> dependance.lacune().isEmpty())
                .filter(dependance -> executeurs(contrat(dependance)).stream()
                        .noneMatch(executeur -> exerce(executeur, production(dependance.adaptateur()))))
                .map(dependance -> dependance.contrat() + " ↛ " + dependance.adaptateur()).toList();

        assertThat(nonJoues).as("contrats jamais joués contre l'adaptateur réel").isEmpty();
    }

    @Test
    @DisplayName("le contrat du port est joué contre chaque doublure déclarée")
    void contratJoueContreChaqueDoublure() {
        List<String> nonJoues = new ArrayList<>();
        for (Dependance dependance : DEPENDANCES) {
            List<JavaClass> executeurs = executeurs(contrat(dependance));
            dependance.doublures().stream()
                    .filter(doublure -> !doublureExercee(doublure, production(dependance.adaptateur()), executeurs))
                    .forEach(doublure -> nonJoues.add(dependance.contrat() + " ↛ " + doublure));
        }

        assertThat(nonJoues).as("doublures que le contrat n'exerce pas").isEmpty();
    }

    @Test
    @DisplayName("les lacunes sont nommées, ne font que se résorber, et une lacune comblée sort de la liste")
    void lacunesBornees() {
        Map<String, String> lacunes = DEPENDANCES.stream().filter(dependance -> dependance.lacune().isPresent())
                .collect(Collectors.toMap(Dependance::adaptateur, dependance -> dependance.lacune().orElseThrow(),
                        (premiere, seconde) -> premiere, TreeMap::new));
        List<String> comblees = DEPENDANCES.stream().filter(dependance -> dependance.lacune().isPresent())
                .filter(dependance -> executeurs(contrat(dependance)).stream()
                        .anyMatch(executeur -> exerce(executeur, production(dependance.adaptateur()))))
                .map(Dependance::adaptateur).toList();

        assertThat(lacunes.keySet()).as("une lacune de plus exige sa décision : RegistreDesDependancesExternes")
                .isSubsetOf(RegistreDesDependancesExternes.LACUNES_ADMISES);
        assertThat(lacunes.values()).allSatisfy(motif -> assertThat(motif).isNotBlank());
        assertThat(comblees).as("lacunes comblées : retirer la lacune de l'entrée et de LACUNES_ADMISES").isEmpty();
    }

    private static JavaClass contrat(Dependance dependance) {
        return classeDEssaiOuDeProduction(dependance.contrat());
    }
}
