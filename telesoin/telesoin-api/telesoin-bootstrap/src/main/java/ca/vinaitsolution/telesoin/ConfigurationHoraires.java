package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.ConsulterLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Horaires, exceptions, absences et disponibilités des intervenants (critère 5.1 du Devis, ADR-0033).
 * Le calendrier est celui de l'établissement — instant, jour civil et fuseau —, les identifiants
 * aléatoires : les essais les remplacent.
 *
 * <p>La disponibilité est exposée par son port, {@link DisponibilitesDesIntervenants} : la planification
 * (E2) et les remplacements (E3) en dépendent, non de son implémentation.
 */
@Configuration
public class ConfigurationHoraires {

    private final SourcesDesHoraires sources;

    public ConfigurationHoraires(DepotHorairesTypes horaires, DepotExceptionsDHoraire exceptions, DepotAbsences absences,
                                 DepotOrganisation organisation, DepotPortsDAttache ports,
                                 ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier) {
        this.sources = new SourcesDesHoraires(horaires, exceptions, absences, organisation, ports, referentiels,
                calendrier, UUID::randomUUID);
    }

    @Bean
    public GererLesHoraires gererLesHoraires() {
        return new GererLesHoraires(sources);
    }

    @Bean
    public GererLesAbsences gererLesAbsences() {
        return new GererLesAbsences(sources);
    }

    @Bean
    public ConsulterLesHoraires consulterLesHoraires() {
        return new ConsulterLesHoraires(sources);
    }

    @Bean
    public DisponibilitesDesIntervenants disponibilitesDesIntervenants() {
        return new CalculerLesDisponibilites(sources);
    }
}
