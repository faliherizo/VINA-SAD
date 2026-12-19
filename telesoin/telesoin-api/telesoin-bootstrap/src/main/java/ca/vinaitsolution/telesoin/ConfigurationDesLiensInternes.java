package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.GardeDesLiensInternes.LienInterne;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Devis 16.9 (ADR-0131, ADR-0277) : en production, l'antivirus, le courtier temps réel et les moteurs des routes ne se
 * joignent qu'en TLS vérifié.
 */
@Configuration(proxyBeanMethods = false)
public class ConfigurationDesLiensInternes {

    @Bean
    public GardeDesLiensInternes gardeDesLiensInternes(ConfigurationAntivirus.ServiceClamAv antivirus,
            ConfigurationDuCourtierTempsReel.CourtierTempsReel courtier, ConfigurationDesRoutes.Adresses routes,
            @Value("${telesoin.liens-internes.tls-exige:false}") boolean exige) {
        return new GardeDesLiensInternes(exige, List.of(
                new LienInterne("antivirus (clamd)", antivirus.hote() != null && !antivirus.hote().isBlank(),
                        antivirus.estChiffre()),
                new LienInterne("courtier temps réel", courtier.estExterne(), courtier.estChiffre()),
                new LienInterne("moteurs des routes (cartographie)", routes.estUtilise(), routes.estChiffre())));
    }

    @Bean
    public ConfigurationDesRoutes.Adresses adressesDesRoutes(@Value("${telesoin.routes.geocodeur:}") String geocodeur,
            @Value("${telesoin.routes.itineraires:}") String itineraires,
            @Value("${telesoin.routes.optimiseur:}") String optimiseur) {
        return new ConfigurationDesRoutes.Adresses(geocodeur, itineraires, optimiseur);
    }
}
