package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLaGouvernanceDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.AssujettissementALAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.SystemeDIa;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FONC-S13 (Contrat 10.26, ADR-0016) — gouvernance de l'IA : registre des autorisations, et
 * description des systèmes d'IA en service.
 *
 * <p>Les systèmes sont décrits à partir des beans réellement injectés, pas d'une liste écrite à côté :
 * si la configuration bascule l'assistant sur un modèle distant, le registre des usages le dit au
 * démarrage suivant, signature et sortie du parc comprises.
 */
@Configuration
public class ConfigurationGouvernanceIa {

    @Bean
    public PerimetreDeLIa perimetreDeLIa(CatalogueDesModules catalogue, AssistantConversationnel assistant,
                                         GuideDeLApplication guide, InterpreteClinique interprete,
                                         TraductionDesLibelles traduction) {
        CleDeModule assistance = new CleDeModule("ia-assistance");
        // L'aide à l'interprétation relève du dossier de santé : c'est son moteur, non son module, qui la
        // soumet à l'autorisation (ADR-0020). Rédigée par des règles, elle figure au registre comme
        // n'étant pas de l'IA, plutôt que d'en être omise.
        return new PerimetreDeLIa(catalogue, List.of(
                new SystemeDIa("assistant", assistance, assistant.signature(), assistant.transmetHorsDuParc()),
                new SystemeDIa("guide", assistance, guide.signature(), guide.transmetHorsDuParc()),
                new SystemeDIa("interpretation", new CleDeModule("dossier-sante"), interprete.signature(),
                        interprete.transmetHorsDuParc(),
                        AssujettissementALAutorisationIa.selonSonMoteur(interprete.estFondeSurUnModele()))),
                traduction);
    }

    /*
     * Même calendrier que la garde : une autorisation « valide jusqu'au 31 décembre » l'est jusqu'à
     * minuit à l'heure de l'établissement (DYN-05).
     */
    @Bean
    public GererLesAutorisationsIa gererLesAutorisationsIa(DepotEtablissements etablissements,
                                                           DepotAutorisationsIa depot,
                                                           CalendrierDesEtablissements calendrier) {
        return new GererLesAutorisationsIa(etablissements, depot, calendrier, UUID::randomUUID);
    }

    @Bean
    public ConsulterLaGouvernanceDeLIa consulterLaGouvernanceDeLIa(DepotEtablissements etablissements,
                                                                   DepotModulesDuTenant modules,
                                                                   PerimetreDeLIa perimetre,
                                                                   CalendrierDesEtablissements calendrier) {
        return new ConsulterLaGouvernanceDeLIa(etablissements, modules, perimetre, calendrier);
    }
}
