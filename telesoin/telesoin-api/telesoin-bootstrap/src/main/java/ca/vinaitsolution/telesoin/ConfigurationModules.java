package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLeCatalogue;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesModulesDuTenant;
import ca.vinaitsolution.telesoin.application.plateforme.SynchroniserLeCatalogue;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Modules que cette version déclare (US-103, ADR-0005).
 *
 * <p>Ajouter un module, c'est ajouter un bean ici : il paraît au catalogue au démarrage suivant.
 * Chaque déclaration nomme les contextes métier dont le module est propriétaire, et
 * {@code ModulesDeclaresArchitectureTest} vérifie que le code n'emprunte pas un module qu'il ne
 * déclare pas requérir — le graphe affiché à l'exploitant est donc celui du code, non une intention.
 */
@Configuration
public class ConfigurationModules {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationModules.class);
    private static final String VERSION = "1.0";

    @Bean
    public DescripteurDeModule modulePlateforme() {
        return DescripteurDeModule.declarer("plateforme", VERSION, Set.of(),
                Set.of("tenant", "journal", "plateforme"), true);
    }

    @Bean
    public DescripteurDeModule moduleIdentite() {
        return DescripteurDeModule.declarer("identite", VERSION, Set.of("plateforme"),
                Set.of("identite", "profil"), true);
    }

    @Bean
    public DescripteurDeModule moduleOrganisation() {
        return DescripteurDeModule.declarer("organisation", VERSION, Set.of("identite"),
                Set.of("organisation"), false);
    }

    @Bean
    public DescripteurDeModule moduleUsager() {
        return DescripteurDeModule.declarer("usager", VERSION, Set.of("organisation"),
                Set.of("usager", "consentement", "compte"), false);
    }

    @Bean
    public DescripteurDeModule moduleQuestionnaires() {
        return DescripteurDeModule.declarer("questionnaires", VERSION, Set.of("usager"),
                Set.of("questionnaire"), false);
    }

    @Bean
    public DescripteurDeModule moduleTelesurveillance() {
        return DescripteurDeModule.declarer("telesurveillance", VERSION,
                Set.of("usager", "questionnaires"),
                Set.of("suivi", "mesure", "protocole", "alerte", "cohorte", "tache", "tableaubord"),
                false);
    }

    /**
     * Le dossier de santé et l'aide à l'interprétation se référencent mutuellement dans le code :
     * ils ne peuvent être, pour l'instant, que dans le même module. Les séparer — pour désactiver
     * l'aide sans toucher au dossier — est un travail de US-310.
     */
    @Bean
    public DescripteurDeModule moduleDossierSante() {
        return DescripteurDeModule.declarer("dossier-sante", VERSION, Set.of("telesurveillance"),
                Set.of("sante", "dossier", "intervention", "interpretation"), false);
    }

    @Bean
    public DescripteurDeModule moduleEducation() {
        return DescripteurDeModule.declarer("education", VERSION, Set.of("usager"),
                Set.of("education"), false);
    }

    @Bean
    public DescripteurDeModule moduleEspaceUsager() {
        return DescripteurDeModule.declarer("espace-usager", VERSION, Set.of("telesurveillance"),
                Set.of("espaceusager"), false);
    }

    @Bean
    public DescripteurDeModule moduleObjetsConnectes() {
        return DescripteurDeModule.declarer("objets-connectes", VERSION, Set.of("telesurveillance"),
                Set.of("objetconnecte", "parc"), false);
    }

    @Bean
    public DescripteurDeModule moduleCommunication() {
        return DescripteurDeModule.declarer("communication", VERSION, Set.of("telesurveillance"),
                Set.of("communication"), false);
    }

    @Bean
    public DescripteurDeModule moduleRapports() {
        return DescripteurDeModule.declarer("rapports", VERSION, Set.of("objets-connectes"),
                Set.of("rapport", "volumetrie", "evaluation"), false);
    }

    @Bean
    public DescripteurDeModule moduleIaAssistance() {
        return DescripteurDeModule.declarer("ia-assistance", VERSION,
                Set.of("dossier-sante", "education"), Set.of("assistance"), false);
    }

    /** Un catalogue incohérent (doublon, dépendance inconnue, cycle) empêche le démarrage. */
    @Bean
    public CatalogueDesModules catalogueDesModules(List<DescripteurDeModule> declarations) {
        return CatalogueDesModules.constituer(declarations);
    }

    @Bean
    public TraductionDesLibelles traductionDesLibelles() {
        return new TraductionParRessources();
    }

    @Bean
    public SynchroniserLeCatalogue synchroniserLeCatalogue(CatalogueDesModules catalogue,
                                                           DepotCatalogueDesModules depot,
                                                           TraductionDesLibelles traduction,
                                                           Clock horloge) {
        return new SynchroniserLeCatalogue(catalogue, depot, traduction, horloge);
    }

    @Bean
    public ConsulterLeCatalogue consulterLeCatalogue(DepotCatalogueDesModules depot,
                                                     TraductionDesLibelles traduction) {
        return new ConsulterLeCatalogue(depot, traduction);
    }

    /*
     * Les dates d'effet sont des dates du calendrier des établissements, non de l'UTC : avec
     * l'horloge UTC de la plateforme, « aujourd'hui » basculerait à 19 h ou 20 h à Québec, et un
     * module activé pour le 1er mars s'ouvrirait la veille au soir.
     */
    @Bean
    public GardeDesModules gardeDesModules(CatalogueDesModules catalogue,
                                           DepotModulesDuTenant depot, Clock horloge,
                                           @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                           ZoneId fuseau) {
        return new GardeDesModules(catalogue, depot, horloge.withZone(fuseau));
    }

    @Bean
    public GererLesModulesDuTenant gererLesModulesDuTenant(DepotEtablissements etablissements,
                                                           DepotModulesDuTenant depot,
                                                           CatalogueDesModules catalogue,
                                                           Clock horloge,
                                                           @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                                           ZoneId fuseau) {
        return new GererLesModulesDuTenant(etablissements, depot, catalogue,
                horloge.withZone(fuseau));
    }

    /**
     * Au démarrage, le catalogue est aligné; un libellé manquant (RG-103-6) empêche le démarrage.
     *
     * <p>Un module retiré du code est signalé à l'exploitation (RG-103-5); le croisement avec les
     * tenants qui l'ont activé viendra avec l'activation par tenant (US-104).
     */
    @Bean
    public ApplicationRunner synchronisationDuCatalogue(SynchroniserLeCatalogue synchroniser) {
        return arguments -> {
            for (ModuleAuCatalogue retire : synchroniser.executer()) {
                JOURNAL.warn("Module « {} » absent de la version déployée, retiré le {}.",
                        retire.cle(), retire.retireA());
            }
        };
    }
}
