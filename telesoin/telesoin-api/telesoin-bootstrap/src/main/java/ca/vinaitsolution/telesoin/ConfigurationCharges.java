package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeCas;
import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.GererLesAttributionsDeCas;
import ca.vinaitsolution.telesoin.application.charge.SourcesDesCharges;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.charge.ActivitesDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Charges de travail et charges de cas (critères 5.9 et 5.10 du Devis, ADR-0045). Le calendrier est celui de
 * l'établissement, les identifiants aléatoires : les essais les remplacent. Les activités viennent de la
 * planification et des services rendus, par un port; la structure et le registre des usagers, par les leurs.
 */
@Configuration
public class ConfigurationCharges {

    private final SourcesDesCharges sources;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationCharges(DepotAttributionsDeCas attributions, ActivitesDeTravail activites,
                                DepotOrganisation organisation, DepotPortsDAttache ports, DepotUsagers usagers,
                                DepotRattachementsDesUsagers rattachements, ConsulterLesReferentiels referentiels,
                                ParametresDesLieux lieux, ParametresDEtablissement parametres) {
        this.sources = new SourcesDesCharges(attributions, activites,
                new SourcesDesCharges.Ailleurs(organisation, ports, usagers, rattachements), referentiels, lieux,
                parametres, UUID::randomUUID);
    }

    @Bean
    public ConsulterLaChargeDeTravail consulterLaChargeDeTravail() {
        return new ConsulterLaChargeDeTravail(sources);
    }

    @Bean
    public ConsulterLaChargeDeCas consulterLaChargeDeCas() {
        return new ConsulterLaChargeDeCas(sources);
    }

    @Bean
    public GererLesAttributionsDeCas gererLesAttributionsDeCas() {
        return new GererLesAttributionsDeCas(sources);
    }
}
