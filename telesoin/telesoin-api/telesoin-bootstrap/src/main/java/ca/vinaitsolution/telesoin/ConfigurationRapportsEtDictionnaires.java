package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesFonctionnalites;
import ca.vinaitsolution.telesoin.application.rapport.ConsulterLeDictionnaireDeDonnees;
import ca.vinaitsolution.telesoin.application.rapport.ForerUnIndicateur;
import ca.vinaitsolution.telesoin.application.rapport.GererLesCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.application.rapport.GererLesVuesEnregistrees;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.DepotDetailDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Rapports SAD, vues enregistrées et dictionnaires (lot K1, critères 11.2 à 11.4 du Devis, ADR-0034). Les
 * identifiants sont aléatoires et l'horloge injectée : les essais les remplacent.
 */
@Configuration
public class ConfigurationRapportsEtDictionnaires {

    @Bean
    public GererLesVuesEnregistrees gererLesVuesEnregistrees(DepotVuesEnregistrees vues, DepotOrganisation organisation,
                                                             Clock horloge) {
        return new GererLesVuesEnregistrees(vues, organisation, horloge, UUID::randomUUID);
    }

    @Bean
    public ForerUnIndicateur forerUnIndicateur(DepotDetailDesRapports detail, DepotOrganisation organisation,
                                               DepotUsagers usagers, GardeDesFonctionnalites fonctionnalites) {
        return new ForerUnIndicateur(detail, organisation, usagers, fonctionnalites);
    }

    @Bean
    public ConsulterLeDictionnaireDeDonnees consulterLeDictionnaireDeDonnees(DictionnaireDeDonnees dictionnaire) {
        return new ConsulterLeDictionnaireDeDonnees(dictionnaire);
    }

    @Bean
    public GererLeDictionnaireDesInterventions gererLeDictionnaireDesInterventions(
            DepotDictionnaire depot, ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier) {
        return new GererLeDictionnaireDesInterventions(depot, referentiels, calendrier, UUID::randomUUID);
    }

    /** Addenda 1, Q33 (ADR-0175) : les cibles de Santé Québec, fixées par l'établissement. */
    @Bean
    public GererLesCiblesDIndicateurs gererLesCiblesDIndicateurs(DepotCiblesDIndicateurs depot,
                                                                 ConsulterLesReferentiels referentiels,
                                                                 CalendrierDesEtablissements calendrier) {
        return new GererLesCiblesDIndicateurs(depot, referentiels, calendrier, UUID::randomUUID);
    }
}
