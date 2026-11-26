package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires;
import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.DemandesAuDossier;
import ca.vinaitsolution.telesoin.application.demande.DemandesPourLesPlans;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesListesDAttente;
import ca.vinaitsolution.telesoin.application.demande.OrienterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.SourcesDesDemandes;
import ca.vinaitsolution.telesoin.application.demande.ConstaterLaPremiereIntervention;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5 du Devis, ADR-0029).
 * L'horloge est celle de l'établissement, les identifiants aléatoires : les essais les remplacent.
 *
 * <p>Les sources communes ne sont pas un bean : une classe de la couche application exposée comme bean
 * serait enveloppée par les aspects de garde et de journal, qui ne s'appliquent qu'aux cas d'utilisation.
 */
@Configuration
public class ConfigurationDemandes {

    private final SourcesDesDemandes sources;

    public ConfigurationDemandes(DepotDemandes demandes, DepotUsagers usagers, DepotOrganisation organisation,
                                 ConsulterLesReferentiels referentiels, CyclesDeVie cycles,
                                 CalendrierDesEtablissements calendrier) {
        this.sources = new SourcesDesDemandes(demandes, usagers, organisation, referentiels, cycles, calendrier,
                UUID::randomUUID);
    }

    @Bean
    public GererLesDemandes gererLesDemandes(DepotRattachementsDesUsagers rattachements) {
        return new GererLesDemandes(sources, rattachements);
    }

    /** Les demandes de l'usager dans la chronologie et l'historique de son dossier (ADR-0042). */
    /** La première intervention constatée par un service rendu (critère 2.3, ADR-0043). */
    @Bean
    public ConstaterLaPremiereIntervention constaterLaPremiereIntervention() {
        return new ConstaterLaPremiereIntervention(sources);
    }

    @Bean
    public DemandesAuDossier demandesAuDossier() {
        return new DemandesAuDossier(sources);
    }

    /** Une demande se lit avec les plans d'intervention qui en découlent, lus par leur port (ADR-0124). */
    @Bean
    public ConsulterLesDemandes consulterLesDemandes(PlansIssusDesDemandes plans) {
        return new ConsulterLesDemandes(sources, plans);
    }

    /** Les demandes telles que les plans d'intervention les lisent, sans lire leurs tables (ADR-0124). */
    @Bean
    public DemandesDOrigine demandesPourLesPlans() {
        return new LiensEntrePlansEtDemandes.DemandesVuesParLesPlans(new DemandesPourLesPlans(sources));
    }

    @Bean
    public OrienterLesDemandes orienterLesDemandes(DepotOrientations orientations, PartenairesDestinataires partenaires,
                                                   ConsentementsParFinalite consentements) {
        return new OrienterLesDemandes(sources, orientations, partenaires, consentements);
    }

    @Bean
    public GererLesListesDAttente gererLesListesDAttente(DepotListesDAttente listes) {
        return new GererLesListesDAttente(sources, listes);
    }
}
