package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.organisation.RattacherLesIntervenants;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.application.usager.RattacherLesUsagers;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Socle organisationnel SAD (lot A1 : critères 1.3 et 12.1 du Devis, ADR-0024) : rattachements des
 * intervenants et des usagers, paramètres par territoire et par unité, charge des territoires.
 */
@Configuration
public class ConfigurationSocleOrganisationnel {

    @Bean
    public ParametresDesLieux parametresDesLieux(ParametresDEtablissement parametres, CatalogueDesModules catalogue,
                                                 DepotSurchargesDeParametres surcharges) {
        return new ParametresDesLieux(parametres, catalogue, surcharges);
    }

    /** US-613 (ADR-0214) : où se lit un paramètre — l'unité d'une équipe, le port d'attache, le territoire de l'usager. */
    @Bean
    public ParametresAuLieu parametresAuLieu(ParametresDesLieux lieux, DepotOrganisation organisation,
                                             DepotPortsDAttache ports, DepotRattachementsDesUsagers rattachements) {
        return new ParametresAuLieu(lieux, organisation, ports, rattachements);
    }

    @Bean
    public GererLesParametresLocaux gererLesParametresLocaux(ParametresDesLieux lieux,
                                                             DepotSurchargesDeParametres surcharges,
                                                             DepotOrganisation organisation, GardeDesModules garde,
                                                             TraductionDesLibelles traduction) {
        return new GererLesParametresLocaux(lieux, surcharges, organisation, garde).nommePar(traduction);
    }

    @Bean
    public RattacherLesIntervenants rattacherLesIntervenants(DepotOrganisation organisation, DepotPortsDAttache ports) {
        return new RattacherLesIntervenants(organisation, ports);
    }

    @Bean
    public RattacherLesUsagers rattacherLesUsagers(DepotUsagers usagers, DepotRattachementsDesUsagers rattachements,
                                                   DepotOrganisation organisation,
                                                   ConsulterLesReferentiels referentiels) {
        return new RattacherLesUsagers(usagers, rattachements, organisation, referentiels);
    }

    @Bean
    public ConsulterLaChargeDesTerritoires consulterLaChargeDesTerritoires(DepotOrganisation organisation,
                                                                           DepotPortsDAttache ports,
                                                                           DepotRattachementsDesUsagers rattachements,
                                                                           ParametresDesLieux lieux,
                                                                           ConsulterLesReferentiels referentiels) {
        return new ConsulterLaChargeDesTerritoires(organisation, ports, rattachements, lieux, referentiels);
    }
}
