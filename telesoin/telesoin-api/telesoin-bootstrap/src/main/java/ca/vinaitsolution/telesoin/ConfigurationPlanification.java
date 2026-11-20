package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.planification.GererLesCompetences;
import ca.vinaitsolution.telesoin.application.planification.InterventionsAuDossier;
import ca.vinaitsolution.telesoin.application.planification.PermissionsConnuesDesComptes;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Planification des interventions, contrôles à l'assignation et agenda unifié (critères 5.2, 5.3 et 5.8
 * du Devis, ADR-0040). Le calendrier est celui de l'établissement — instant, jour civil et fuseau —, les
 * identifiants aléatoires : les essais les remplacent. La disponibilité vient du port des horaires (E1),
 * la gravité des conflits des paramètres du module.
 *
 * <p>Les regroupements de dépendances sont des valeurs construites ici, non des beans : les objets de la
 * couche application que Spring gère sont enveloppés par les aspects (journal, garde des modules), ce
 * qu'un enregistrement ne permet pas.
 */
@Configuration
public class ConfigurationPlanification {

    private final SourcesDeLaPlanification sources;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationPlanification(DepotInterventionsPlanifiees interventions,
                                      DepotCompetencesDesIntervenants competences, DepotOrganisation organisation,
                                      ConsulterLesReferentiels referentiels, ParametresDEtablissement parametres,
                                      DisponibilitesDesIntervenants disponibilites, ChargementDesRoles roles,
                                      DepotAttributionsDeRoles attributions, DepotComptes comptes,
                                      DepotUsagers usagers, PorteeDAccesAuDossier portee,
                                      RattachementsDeLUsager rattachements) {
        this.sources = new SourcesDeLaPlanification(interventions, competences, organisation, referentiels, parametres,
                UUID::randomUUID, new SourcesDeLaPlanification.Controles(disponibilites,
                new PermissionsConnuesDesComptes(roles, attributions, comptes),
                RegleDesConflitsDeLEtablissement.selon(parametres)),
                new SourcesDeLaPlanification.Dossiers(usagers, portee, rattachements));
    }

    @Bean
    public PlanifierLesInterventions planifierLesInterventions() {
        return new PlanifierLesInterventions(sources);
    }

    @Bean
    public AssignerLesIntervenants assignerLesIntervenants() {
        return new AssignerLesIntervenants(sources);
    }

    @Bean
    public ConsulterLAgenda consulterLAgenda() {
        return new ConsulterLAgenda(sources);
    }

    /** Les interventions planifiées de l'usager dans la chronologie et l'historique de son dossier (ADR-0042). */
    @Bean
    public InterventionsAuDossier interventionsAuDossier() {
        return new InterventionsAuDossier(sources);
    }

    @Bean
    public GererLesCompetences gererLesCompetences() {
        return new GererLesCompetences(sources);
    }
}
