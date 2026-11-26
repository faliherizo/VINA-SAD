package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.ConsulterLesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.RegistreDesTentativesSurCompteInconnu;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lecture du registre des tentatives sur compte inconnu par l'exploitation (Devis 18.13, US-508, ADR-0130). Les jours
 * de la période sont ceux du fuseau de la plateforme, comme les mois du rapport d'exploitation.
 */
@Configuration
public class ConfigurationTentativesSurCompteInconnu {

    @Bean
    public ConsulterLesTentativesSurCompteInconnu consulterLesTentativesSurCompteInconnu(
            RegistreDesTentativesSurCompteInconnu registre, Clock horloge,
            @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        return new ConsulterLesTentativesSurCompteInconnu(registre, horloge, fuseau);
    }
}
