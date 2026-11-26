package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.GardeDesLiensInternes.LienInterne;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Devis 16.9 (ADR-0131) : en production, l'antivirus et le courtier temps réel ne se joignent qu'en TLS vérifié. */
@Configuration(proxyBeanMethods = false)
public class ConfigurationDesLiensInternes {

    @Bean
    public GardeDesLiensInternes gardeDesLiensInternes(ConfigurationAntivirus.ServiceClamAv antivirus,
            ConfigurationDuCourtierTempsReel.CourtierTempsReel courtier,
            @Value("${telesoin.liens-internes.tls-exige:false}") boolean exige) {
        return new GardeDesLiensInternes(exige, List.of(
                new LienInterne("antivirus (clamd)", antivirus.hote() != null && !antivirus.hote().isBlank(),
                        antivirus.estChiffre()),
                new LienInterne("courtier temps réel", courtier.estExterne(), courtier.estChiffre())));
    }
}
