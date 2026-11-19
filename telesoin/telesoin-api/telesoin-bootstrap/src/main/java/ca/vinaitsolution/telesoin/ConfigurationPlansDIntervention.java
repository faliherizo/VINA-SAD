package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plan.AccesAuxPlans;
import ca.vinaitsolution.telesoin.application.plan.ConsulterLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.plan.RedigerLesPlansDIntervention;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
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
                                                                         CalendrierDesEtablissements calendrier) {
        return new ConsulterLesPlansDIntervention(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes), referentiels), portee, calendrier);
    }

    @Bean
    public RedigerLesPlansDIntervention redigerLesPlansDIntervention(DepotPlansDIntervention plans,
                                                                     DepotUsagers usagers, DepotProblemes problemes,
                                                                     ConsulterLesReferentiels referentiels,
                                                                     PorteeDuDossier portee,
                                                                     DepotOrganisation organisation,
                                                                     DepotComptes comptes, Clock horloge) {
        return new RedigerLesPlansDIntervention(new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes), referentiels), portee,
                new RedigerLesPlansDIntervention.Annuaires(organisation, comptes),
                new RedigerLesPlansDIntervention.Sources(horloge, UUID::randomUUID));
    }
}
