package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesJoursFeries;
import ca.vinaitsolution.telesoin.infrastructure.persistance.JoursFeriesJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.JoursFeriesRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : une liste que l'exploitation tient, lue par les calendriers
 * du soutien et des travaux. Un seul adaptateur sert les deux ports, pour qu'une inscription fasse relire la liste
 * aussitôt sur cette instance.
 */
@Configuration
public class ConfigurationJoursFeries {

    /** @param validite durée au bout de laquelle une instance relit la liste qu'une autre a pu changer */
    @Bean
    public JoursFeriesJpa joursFeries(JoursFeriesRepository jours, Clock horloge,
                                      @Value("${telesoin.jours-feries.validite:PT1M}") Duration validite) {
        return new JoursFeriesJpa(jours, horloge, validite);
    }

    @Bean
    public GererLesJoursFeries gererLesJoursFeries(JoursFeriesJpa depot, Clock horloge,
                                                   @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        return new GererLesJoursFeries(depot, horloge.withZone(fuseau));
    }
}
