package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.incident.ConsulterLesIncidentsDExploitation;
import ca.vinaitsolution.telesoin.application.incident.RecevoirLesAlertes;
import ca.vinaitsolution.telesoin.application.incident.SuiteDesSignaux;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registre des incidents d'exploitation (Devis 13.8, 14.4; ADR-0100) : réception des alertes d'Alertmanager et
 * rubrique « incidents significatifs » du rapport d'exploitation. Les mois du rapport sont ceux du fuseau de la
 * plateforme (heure du Québec par défaut), comme les heures de soutien du Devis 14.1. Chaque signal reçu passe
 * ensuite à la billetterie du soutien, qui ouvre une demande pour une alerte P1 ou P2 (ADR-0105).
 */
@Configuration
public class ConfigurationIncidents {

    @Bean
    public RecevoirLesAlertes recevoirLesAlertes(JournalDesSignauxDAlerte journal, Clock horloge,
                                                 SuiteDesSignaux suite) {
        return new RecevoirLesAlertes(journal, horloge, suite);
    }

    @Bean
    public ConsulterLesIncidentsDExploitation consulterLesIncidentsDExploitation(SourceDIncidents source,
            Clock horloge, @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        return new ConsulterLesIncidentsDExploitation(source, horloge, fuseau);
    }
}
