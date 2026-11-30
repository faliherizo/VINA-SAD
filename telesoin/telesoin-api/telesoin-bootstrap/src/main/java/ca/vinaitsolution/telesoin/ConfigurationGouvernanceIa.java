package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ChoisirLeMoteurIa;
import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLaGouvernanceDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.ExporterLInventaireDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.GererLesAutorisationsIa;
import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa.DeclarationDeSysteme;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FONC-S13 (Contrat 10.26, ADR-0016, ADR-0027) — gouvernance de l'IA : registre des autorisations,
 * systèmes déclarés et moteurs offerts, choix de chaque établissement, inventaire.
 *
 * <p>Les systèmes sont décrits à partir des moteurs réellement offerts, pas d'une liste écrite à côté :
 * si la configuration offre un modèle distant, le registre des usages le dit au démarrage suivant,
 * fournisseur et lieu de traitement compris.
 */
@Configuration
public class ConfigurationGouvernanceIa {

    /**
     * Le moteur des alertes de télésurveillance : un jeu de règles, sans autre choix possible.
     *
     * <p>Déclaré parce que le Devis demande de déclarer tout « mécanisme de décision automatisée »
     * (21.1) : une alerte se lève sans qu'une personne l'ait décidé. Ce n'est pas de l'IA au sens du
     * Contrat 10.26 (ADR-0020), et le registre le dit.
     */
    static final MoteurDIa REGLES_D_ALERTE = DeclarationDesMoteursIa.integre("alertes",
            "Règles de seuil du protocole publié (moteur de règles déterministe)", false, false);

    @Bean
    public PerimetreDeLIa perimetreDeLIa(CatalogueDesModules catalogue,
                                         MoteursDIa<AssistantConversationnel> moteursDeLAssistant,
                                         MoteursDIa<GuideDeLApplication> moteursDuGuide,
                                         MoteursDIa<InterpreteClinique> moteursDeLInterpretation,
                                         DepotChoixDesMoteursIa choix, DepotAutorisationsIa autorisations,
                                         CalendrierDesEtablissements calendrier, TraductionDesLibelles traduction) {
        CleDeModule assistance = new CleDeModule("ia-assistance");
        // L'aide à l'interprétation relève de la télésurveillance (ADR-0166) : c'est son moteur, non son module, qui
        // la soumet à l'autorisation (ADR-0020). Rédigée par des règles, elle figure au registre comme
        // n'étant pas de l'IA, plutôt que d'en être omise.
        MoteursDIa<MoteurDIa> alertes = new MoteursDIa<>("alertes",
                List.of(new MoteursDIa.Offert<>(REGLES_D_ALERTE, Function.identity())), choix, autorisations,
                calendrier);
        return new PerimetreDeLIa(catalogue, List.of(
                new DeclarationDeSysteme("assistant", assistance, moteursDeLAssistant),
                new DeclarationDeSysteme("guide", assistance, moteursDuGuide),
                new DeclarationDeSysteme("interpretation", new CleDeModule("telesurveillance"), moteursDeLInterpretation),
                new DeclarationDeSysteme("alertes", new CleDeModule("telesurveillance"), alertes)),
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

    @Bean
    public ChoisirLeMoteurIa choisirLeMoteurIa(PerimetreDeLIa perimetre, DepotChoixDesMoteursIa choix,
                                               DepotAutorisationsIa autorisations,
                                               CalendrierDesEtablissements calendrier) {
        return new ChoisirLeMoteurIa(perimetre, choix, autorisations, calendrier);
    }

    @Bean
    public ExporterLInventaireDeLIa exporterLInventaireDeLIa(ConsulterLaGouvernanceDeLIa gouvernance,
                                                             CalendrierDesEtablissements calendrier) {
        return new ExporterLInventaireDeLIa(gouvernance, calendrier);
    }
}
