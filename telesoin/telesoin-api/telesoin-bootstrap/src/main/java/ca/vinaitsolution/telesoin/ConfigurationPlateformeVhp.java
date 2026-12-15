package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.ComposerLeManifesteVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.PublierLeManifesteVhp;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.SourceDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.AccesPlateformeVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.AppelsDeLaPlateformeVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.EtatDesModulesVhpEnCache;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.EtatDesModulesVhpHttp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.PublicationDuManifesteVhpHttp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.RattachementsVhpParConfiguration;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Télésoin comme module SAD de la plateforme VHP (US-639, ADR-0271).
 *
 * <p>Sans {@code TELESOIN_VHP_PLATEFORME_URL}, rien n'est branché : aucun appel, aucun ordonnanceur, aucun établissement
 * contrôlé. Avec elle, tout réglage manquant ou mal écrit fait refuser le démarrage, en nommant la variable : c'est une
 * erreur d'exploitation, à voir tout de suite. La plateforme injoignable, elle, n'empêche jamais de démarrer.
 */
@Configuration
public class ConfigurationPlateformeVhp {

    static final String PREFIXE = "telesoin.vhp.";
    /** Vrai dès que l'adresse de la plateforme est posée. */
    static final String BRANCHEE = "!'${telesoin.vhp.plateforme-url:}'.isBlank()";

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationPlateformeVhp.class);

    @Bean
    public GardeDuModuleVhp gardeDuModuleVhp(Environment reglages, Clock horloge) {
        if (lire(reglages, "plateforme-url").isEmpty()) {
            return GardeDuModuleVhp.eteinte();
        }
        RattachementsVhp rattachements = RattachementsVhpParConfiguration.lire(lire(reglages, "rattachements"));
        JOURNAL.info("Plateforme VHP branchée; établissements contrôlés : {}.", rattachements.parEtablissement());
        EtatDesModulesVhpHttp etats =
                new EtatDesModulesVhpHttp(appels(reglages, horloge, EtatDesModulesVhpHttp.PORTEE));
        return new GardeDuModuleVhp(rattachements,
                new EtatDesModulesVhpEnCache(etats, horloge, duree(reglages, "cache", "PT1M")));
    }

    @Bean
    @ConditionalOnExpression(BRANCHEE)
    public PublierLeManifesteVhp publierLeManifesteVhp(Environment reglages, Clock horloge,
                                                      ComposerLeManifesteVhp.Declarations declarations) {
        return new PublierLeManifesteVhp(new ComposerLeManifesteVhp(acces(reglages).module(), declarations),
                new PublicationDuManifesteVhpHttp(appels(reglages, horloge, PublicationDuManifesteVhpHttp.PORTEE)));
    }

    @Bean
    @ConditionalOnExpression(BRANCHEE)
    public ComposerLeManifesteVhp.Declarations declarationsDuManifesteVhp(CatalogueDesModules modules,
                                                                         CatalogueDesPermissions permissions,
                                                                         PlanDeNavigation navigation,
                                                                         SourceDeLaVersion version) {
        return new ComposerLeManifesteVhp.Declarations(modules, permissions.composables(), navigation, version);
    }

    private static AppelsDeLaPlateformeVhp appels(Environment reglages, Clock horloge, String portee) {
        return AppelsDeLaPlateformeVhp.sousPortee(acces(reglages), horloge, duree(reglages, "delai", "PT3S"), portee);
    }

    private static AccesPlateformeVhp acces(Environment reglages) {
        return new AccesPlateformeVhp(URI.create(exiger(reglages, "plateforme-url")),
                URI.create(exiger(reglages, "emetteur")), exiger(reglages, "module"),
                new AccesPlateformeVhp.ClientDeService(exiger(reglages, "client"), exiger(reglages, "client-secret")));
    }

    private static Duration duree(Environment reglages, String nom, String parDefaut) {
        String reglage = lire(reglages, nom);
        Duration lue = DurationStyle.detectAndParse(reglage.isEmpty() ? parDefaut : reglage);
        if (lue.isNegative() || lue.isZero()) {
            throw new IllegalStateException(variable(nom) + " doit être une durée positive.");
        }
        return lue;
    }

    private static String exiger(Environment reglages, String nom) {
        String valeur = lire(reglages, nom);
        if (valeur.isEmpty()) {
            throw new IllegalStateException("TELESOIN_VHP_PLATEFORME_URL est posée : " + variable(nom)
                    + " doit l'être aussi.");
        }
        return valeur;
    }

    private static String lire(Environment reglages, String nom) {
        return reglages.getProperty(PREFIXE + nom, "").strip();
    }

    private static String variable(String nom) {
        return "TELESOIN_VHP_" + nom.replace('-', '_').toUpperCase(java.util.Locale.ROOT);
    }
}
