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
 * Chaîne de sécurité du récepteur d'alertes (Devis 14.4; ADR-0100).
 *
 * <p>Comme le collecteur de métriques (ADR-0049), Alertmanager ne tient pas de session, ne porte pas de jeton
 * anti-rejeu et ne relève d'aucun établissement : il présente un jeton porteur, tiré de l'environnement
 * ({@code TELESOIN_ALERTMANAGER_JETON}), distinct de celui du collecteur — qui lit les métriques n'écrit pas au
 * registre des incidents. Sans jeton configuré, l'adresse reste fermée (401), jamais ouverte par oubli; la
 * comparaison est à temps constant ({@link FiltreJetonDeSupervision}).
 */
@Configuration
public class ConfigurationRecepteurDAlertes {

    /** L'adresse de {@code RecepteurAlertmanagerController}, et elle seule. */
    static final String ADRESSE = "/api/supervision/alertmanager";

    @Bean
    @Order(2)
    public SecurityFilterChain chaineDuRecepteurDAlertes(HttpSecurity http,
            @Value("${telesoin.supervision.alertmanager-jeton:}") String jeton) throws Exception {
        return http
                .securityMatcher(ADRESSE)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(acces -> acces.anyRequest().hasAuthority(FiltreJetonDeSupervision.AUTORITE))
                .exceptionHandling(gestion -> gestion
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterAfter(new FiltreJetonDeSupervision(jeton), SecurityContextHolderFilter.class)
                .build();
    }
}
