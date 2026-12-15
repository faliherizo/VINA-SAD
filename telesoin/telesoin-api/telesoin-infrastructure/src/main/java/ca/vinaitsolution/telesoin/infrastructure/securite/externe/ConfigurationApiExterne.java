package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes;
import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.debit.FiltreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.debit.ReglesDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.securite.FiltreDuModuleVhp;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Chaîne de sécurité de l'API d'échange externe ({@code /api/externe/**}), serveur de ressources OAuth2 (critères 8.4
 * et 19.2 du Devis, ADR-0096).
 *
 * <p>Elle passe avant la chaîne des sessions, et n'a rien de commun avec elle :
 * <ul>
 *   <li><strong>aucune session, aucun témoin</strong> : le jeton voyage dans l'en-tête {@code Authorization} à chaque
 *       requête. Sans créance ambiante, il n'y a pas d'anti-rejeu de formulaire à tenir;</li>
 *   <li><strong>refus par défaut</strong> : toute adresse exige un jeton admis et le scope que lui attribue la table
 *       ci-dessous — une adresse absente de la table est refusée à tous —, et chaque point d'entrée l'exige de nouveau
 *       par annotation; un test d'architecture refuse un point d'entrée externe qui n'en exige pas;</li>
 *   <li><strong>même quota et même journal</strong> que le reste de l'API : le client est compté par son compte de
 *       service (ADR-0049), et chaque appel admis est consigné.</li>
 * </ul>
 */
@Configuration
public class ConfigurationApiExterne {

    private static final String V1 = "/api/externe/v1";

    private static String autorite(ScopeDEchange scope) {
        return ConversionDuJetonExterne.autorite(scope);
    }

    @Bean
    public ReglagesDeLApiExterne reglagesDeLApiExterne(
            @Value("${telesoin.api-externe.emetteur:}") String emetteur,
            @Value("${telesoin.api-externe.adresse-des-cles:}") String adresseDesCles,
            @Value("${telesoin.api-externe.audience:}") String audience,
            @Value("${telesoin.api-externe.duree-maximale-du-jeton:PT15M}") Duration dureeMaximale,
            @Value("${telesoin.api-externe.en-tete-du-certificat:}") String enTeteDuCertificat) {
        return new ReglagesDeLApiExterne(emetteur, adresseDesCles, audience, dureeMaximale, enTeteDuCertificat);
    }

    @Bean
    public DecodeurDesJetonsExternes decodeurDesJetonsExternes(ReglagesDeLApiExterne reglages, Clock horloge) {
        return new DecodeurDesJetonsExternes(reglages, horloge);
    }

    @Bean
    @Order(1)
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public SecurityFilterChain chaineDeLApiExterne(HttpSecurity http, JwtDecoder decodeurDesJetonsExternes,
                                                   ReglagesDeLApiExterne reglages,
                                                   AuthentifierLesClientsExternes authentifier,
                                                   CloisonnementDeLaBase cloisonnement,
                                                   ConsignerLesAppelsExternes consigner, ConsommerUnQuota quotas,
                                                   ReglesDeQuota regles, Clock horloge,
                                                   GardeDuModuleVhp gardeVhp,
                                                   @Qualifier("handlerExceptionResolver")
                                                   HandlerExceptionResolver gestionnaire) throws Exception {
        RefusDeLApiExterne refus = new RefusDeLApiExterne();
        ConversionDuJetonExterne conversion = new ConversionDuJetonExterne(authentifier, cloisonnement,
                new CertificatDuClient(reglages.enTeteDuCertificatExplicite()));
        FiltreDuJournalDesAppelsExternes journal = new FiltreDuJournalDesAppelsExternes(consigner, horloge);
        return http
                .securityMatcher("/api/externe/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(contexte -> contexte.requireExplicitSave(true))
                .authorizeHttpRequests(ConfigurationApiExterne::scopesParAdresse)
                .oauth2ResourceServer(serveur -> serveur
                        .jwt(jwt -> jwt.decoder(decodeurDesJetonsExternes).jwtAuthenticationConverter(conversion))
                        .authenticationEntryPoint(refus)
                        .accessDeniedHandler(refus))
                .exceptionHandling(gestion -> gestion.authenticationEntryPoint(refus).accessDeniedHandler(refus))
                .addFilterAfter(journal, BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new FiltreDeQuota(quotas, regles), FiltreDuJournalDesAppelsExternes.class)
                // Après le journal : un appel refusé par VHP y laisse sa trace, comme les autres (ADR-0270).
                .addFilterAfter(new FiltreDuModuleVhp(gardeVhp, gestionnaire), FiltreDeQuota.class)
                .build();
    }

    /*
     * Première barrière : le scope de chaque adresse, ici, pour que le refus dise « insufficient_scope » (RFC 6750). La
     * seconde est l'annotation de chaque point d'entrée, vérifiée par un test d'architecture. Une adresse que cette
     * table ne nomme pas est refusée à tous.
     */
    private static void scopesParAdresse(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry adresses) {
        adresses.requestMatchers(HttpMethod.GET, V1 + "/portail", V1 + "/services-declares", V1 + "/pieces-deposees")
                .hasAuthority(autorite(ScopeDEchange.DEMANDES_LIRE))
                .requestMatchers(HttpMethod.POST, V1 + "/orientations/*/reponse", V1 + "/orientations/*/commentaires")
                .hasAuthority(autorite(ScopeDEchange.DEMANDES_REPONDRE))
                .requestMatchers(HttpMethod.POST, V1 + "/mandats/*/messages")
                .hasAuthority(autorite(ScopeDEchange.MANDATS_ECHANGER))
                .requestMatchers(HttpMethod.POST, V1 + "/mandats/*/services-declares")
                .hasAuthority(autorite(ScopeDEchange.SERVICES_DECLARER))
                .requestMatchers(HttpMethod.POST, V1 + "/mandats/*/pieces-deposees")
                .hasAuthority(autorite(ScopeDEchange.PIECES_DEPOSER))
                .requestMatchers(HttpMethod.GET, V1 + "/releve/horaires", V1 + "/releve/horaires.csv",
                        V1 + "/releve/horaires/schema")
                .hasAuthority(autorite(ScopeDEchange.HORAIRES_RELEVER))
                .anyRequest().denyAll();
    }
}
