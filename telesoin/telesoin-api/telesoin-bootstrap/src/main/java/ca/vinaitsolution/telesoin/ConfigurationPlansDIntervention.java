package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.plan.AccesAuxPlans;
import ca.vinaitsolution.telesoin.application.plan.AdministrerLesGabaritsDePlan;
import ca.vinaitsolution.telesoin.application.plan.CiblerLesTypesDePlan;
import ca.vinaitsolution.telesoin.application.plan.ConfierLesPlans;
import ca.vinaitsolution.telesoin.application.plan.ConsulterLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.PlansOuvertsAuxPartenaires;
import ca.vinaitsolution.telesoin.application.plan.PlansPourLesDemandes;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.RemettreLePlanALUsager;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.plan.TypesDePlanProposes;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.questionnaire.LibellesDesRoles;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.pdf.PlanRemisEnPdf;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Plans d'intervention SAD (lot D1 : critères 4.2 et 4.11 du Devis, ADR-0030) : PTI, plans de soins, PI,
 * PII, PSI, leurs versions en ajout seul et leur comparaison.
 *
 * <p>Les dépendances communes sont assemblées dans chaque méthode plutôt qu'exposées en bean : un
 * enregistrement de la couche application n'a pas à devenir un composant que les aspects voudraient
 * envelopper.
 */
@Configuration
public class ConfigurationPlansDIntervention {

    /* La version en vigueur se lit au calendrier de l'établissement (DYN-05), non à celui du serveur. */
    @Bean
    public ConsulterLesPlansDIntervention consulterLesPlansDIntervention(DepotPlansDIntervention plans,
                                                                         DepotUsagers usagers,
                                                                         DepotProblemes problemes,
                                                                         ConsulterLesReferentiels referentiels,
                                                                         PorteeDuDossier portee,
                                                                         CalendrierDesEtablissements calendrier,
                                                                         DemandesDOrigine demandes,
                                                                         DepotGabaritsDePlan gabarits) {
        return new ConsulterLesPlansDIntervention(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes), referentiels), portee, calendrier,
                new ConsulterLesPlansDIntervention.Sources(demandes, gabarits));
    }

    /*
     * Addenda 1, Q19 (ADR-0179) : le plan remis à l'usager, en PDF/A-2b, dans une langue du catalogue où le document
     * est rédigé.
     */
    @Bean
    public RemettreLePlanALUsager remettreLePlanALUsager(DepotPlansDIntervention plans, DepotUsagers usagers,
                                                         DepotProblemes problemes,
                                                         ConsulterLesReferentiels referentiels,
                                                         PorteeDuDossier portee,
                                                         CalendrierDesEtablissements calendrier,
                                                         TraductionDesLibelles traduction,
                                                         CatalogueDesLibelles catalogue) {
        return new RemettreLePlanALUsager(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes), referentiels), portee, calendrier,
                new PlanRemisEnPdf(traduction, catalogue.langues()));
    }

    /** Les plans tels que les demandes de services les lisent, sans lire leurs tables (ADR-0124). */
    @Bean
    public PlansIssusDesDemandes plansPourLesDemandes(DepotPlansDIntervention plans, DepotUsagers usagers,
                                                      DepotProblemes problemes, ConsulterLesReferentiels referentiels,
                                                      PorteeDuDossier portee, CalendrierDesEtablissements calendrier) {
        return new LiensEntrePlansEtDemandes.PlansVusParLesDemandes(new PlansPourLesDemandes(
                new AccesAuxPlans.Dependances(plans, usagers, new ProblemesPourLesPlans(problemes), referentiels),
                portee, calendrier));
    }

    /**
     * Les plans tels que le module des partenaires les lit (addenda 1, Q18; ADR-0178), sans lire leurs tables : nommer
     * des partenaires au plan, et le leur ouvrir en lecture seule au portail.
     */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public PlansPourLesPartenaires plansPourLesPartenaires(DepotPlansDIntervention plans, DepotUsagers usagers,
                                                          DepotProblemes problemes,
                                                          ConsulterLesReferentiels referentiels,
                                                          PorteeDuDossier portee,
                                                          CalendrierDesEtablissements calendrier,
                                                          GardeDesModules garde) {
        return new PlansDuDossierPourLesPartenaires(new PlansOuvertsAuxPartenaires(new AccesAuxPlans.Dependances(
                plans, usagers, new ProblemesPourLesPlans(problemes), referentiels), portee, calendrier), garde);
    }

    /*
     * Lot D3 (critères 4.1 et 4.9, ADR-0056) : chaque type de plan suit sa règle de consignation, à l'ouverture
     * et à chaque révision, et son ciblage à l'ouverture, lu dans la situation des formulaires enrichis.
     */
    @Bean
    public RedigerLesPlansDIntervention redigerLesPlansDIntervention(DepotPlansDIntervention plans,
                                                                     DepotUsagers usagers, DepotProblemes problemes,
                                                                     ConsulterLesReferentiels referentiels,
                                                                     PorteeDuDossier portee,
                                                                     DepotOrganisation organisation,
                                                                     DepotComptes comptes,
                                                                     DepotReglesDeConsignation regles,
                                                                     DepotChampsDExercice champs,
                                                                     DepotCiblagesDesTypesDePlan ciblages,
                                                                     SituationsDeSaisie situations, Clock horloge,
                                                                     DemandesDOrigine demandes,
                                                                     DepotGabaritsDePlan gabarits) {
        TypesDePlanProposes proposes = new TypesDePlanProposes(ReglesDeConsignation.depuis(regles, champs), ciblages,
                situations);
        return new RedigerLesPlansDIntervention(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes), referentiels),
                new RedigerLesPlansDIntervention.Annuaires(organisation, comptes, demandes),
                new RedigerLesPlansDIntervention.Sources(horloge, UUID::randomUUID),
                new RedigerLesPlansDIntervention.Encadrement(portee, proposes, gabarits));
    }

    /** Les plans dans un transfert de charge (critère 5.12, ADR-0058). */
    @Bean
    public ConfierLesPlans confierLesPlans(DepotPlansDIntervention plans, DepotUsagers usagers,
                                           DepotProblemes problemes, ConsulterLesReferentiels referentiels,
                                           PorteeDuDossier portee, DepotOrganisation organisation,
                                           DepotComptes comptes, Clock horloge, DepotGabaritsDePlan gabarits) {
        return new ConfierLesPlans(new AccesAuxPlans.Dependances(plans, usagers, new ProblemesPourLesPlans(problemes),
                referentiels), new RedigerLesPlansDIntervention.Encadrement(portee, TypesDePlanProposes.SANS_REGLE,
                gabarits), new RedigerLesPlansDIntervention.Annuaires(organisation, comptes), horloge);
    }

    /*
     * Critère 4.2, point ambigu 4.2 (ADR-0142) : gabarits de plan importés et activés par l'établissement. Aucun n'est
     * semé : ni Liquibase ni l'amorçage n'en insèrent.
     */
    @Bean
    public AdministrerLesGabaritsDePlan administrerLesGabaritsDePlan(DepotGabaritsDePlan gabarits,
                                                                     ConsulterLesReferentiels referentiels,
                                                                     Clock horloge) {
        return new AdministrerLesGabaritsDePlan(gabarits, referentiels, UUID::randomUUID, horloge);
    }

    @Bean
    public CiblerLesTypesDePlan ciblerLesTypesDePlan(DepotCiblagesDesTypesDePlan ciblages,
                                                     ConsulterLesReferentiels referentiels,
                                                     DepotOrganisation organisation,
                                                     LibellesDesRoles libellesDesRoles, Clock horloge) {
        return new CiblerLesTypesDePlan(ciblages, referentiels,
                new DimensionsDeCiblage(referentiels, organisation, libellesDesRoles), horloge);
    }
}
