package ca.vinaitsolution.telesoin.infrastructure.securite;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextHolderFilter;

/**
 * Chaîne de sécurité de l'adresse des métriques (Devis 13.8, 14.4, 19.2; ADR-0049).
 *
 * <p>Séparée de la chaîne de l'API, et placée avant elle : le collecteur n'ouvre pas de session, ne
 * porte pas de jeton anti-rejeu et ne relève d'aucun établissement. Elle ne sert que
 * {@code /actuator/prometheus}, au seul porteur du jeton de supervision; les sondes de santé restent
 * dans la chaîne de l'API, ouvertes et sans détail.
 */
@Configuration
public class ConfigurationSupervision {

    @Bean
    @Order(1)
    public SecurityFilterChain chaineDeSupervision(HttpSecurity http,
                                                   @Value("${telesoin.supervision.jeton:}") String jeton) throws Exception {
        return http
                .securityMatcher("/actuator/prometheus")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(acces -> acces.anyRequest().hasAuthority(FiltreJetonDeSupervision.AUTORITE))
                .exceptionHandling(gestion -> gestion
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterAfter(new FiltreJetonDeSupervision(jeton), SecurityContextHolderFilter.class)
                .build();
    }
}
