package ca.vinaitsolution.telesoin.infrastructure.web;

import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Description OpenAPI de l'interface de programmation.
 *
 * <p><strong>Engendrée depuis les contrôleurs</strong>, jamais écrite à la main : une description
 * tenue à jour manuellement dérive du code dès la première signature modifiée, et une description
 * fausse est pire qu'absente — elle est crue, et l'intégrateur perd des heures avant de soupçonner
 * le document plutôt que son propre appel.
 *
 * <p>Elle n'est <strong>pas publique</strong>. Elle décrit des adresses qui manipulent des
 * renseignements de santé : en publier la carte complète ne facilite le travail d'aucun intégrateur
 * légitime — ceux-ci ont un compte — et facilite celui de qui cherche une prise. Ce que doit
 * connaître un fabricant d'appareils sans compte figure dans le guide d'intégration, qui décrit les
 * deux seules adresses le concernant.
 */
@Configuration
public class ConfigurationOpenApi {

    private final String racinePublique;

    public ConfigurationOpenApi(@Value("${telesoin.openapi.serveur:/}") String racinePublique) {
        this.racinePublique = racinePublique;
    }

    /** Le schéma du récepteur d'alertes, que {@link RecepteurAlertmanagerController} exige seul (ADR-0100). */
    public static final String JETON_D_ALERTMANAGER = "jetonDAlertmanager";

    private static SecurityScheme jetonDAlertmanager() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .description("""
                        Jeton porteur d'Alertmanager (TELESOIN_ALERTMANAGER_JETON), propre au seul récepteur \
                        « POST /api/supervision/alertmanager » : ni session ni jeton d'anti-rejeu. Distinct du \
                        jeton du collecteur de métriques. Sans jeton configuré, l'adresse reste fermée (401).""");
    }

    /**
     * Remplace le résolveur de modèles de springdoc par un résolveur identique, à ceci près qu'il nomme chaque type
     * imbriqué par son type englobant ({@link NomsDeSchemasQualifies}) : sans quoi les corps homonymes de deux
     * contrôleurs se confondent dans la description.
     */
    @Bean
    public ModelResolver resolveurDeModeles(ObjectMapperProvider fournisseur, SpringDocConfigProperties proprietes) {
        return new ModelResolver(fournisseur.jsonMapper(), new NomsDeSchemasQualifies())
                .openapi31(proprietes.isOpenapi31());
    }

    @Bean
    public OpenAPI descriptionDeLApi() {
        SecurityScheme sessionParTemoin = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.COOKIE)
                .name("JSESSIONID")
                .description("""
                        Session ouverte par « POST /api/session ». Le serveur dépose un témoin de \
                        session et un jeton d'anti-rejeu « XSRF-TOKEN » : toute écriture doit \
                        reprendre ce jeton dans l'en-tête « X-XSRF-TOKEN ». Aucun jeton porteur \
                        n'est accepté — le témoin est marqué « HttpOnly », donc hors de portée du \
                        code exécuté dans la page.""");

        // Critères 8.4 et 19.2 (ADR-0096) : l'API d'échange externe, de système à système, par jeton porteur.
        SecurityScheme jetonOAuth2 = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("""
                        API d'échange externe (/api/externe/v1/**) seulement : jeton d'accès OAuth2 obtenu par le \
                        système du partenaire auprès de l'émetteur configuré (client_credentials), signé, pour \
                        l'audience de la plateforme, de courte durée; lié au certificat client (RFC 8705, \
                        cnf.x5t#S256) si l'établissement l'exige. Le client doit être enregistré par \
                        l'établissement, qui lui accorde ses scopes : telesoin.demandes.lire, \
                        telesoin.demandes.repondre, telesoin.mandats.echanger, telesoin.services.declarer, \
                        telesoin.pieces.deposer. Aucune session, aucun témoin.""");

        // Critère 11.3 (ADR-0098) : le flux OData des vues analytiques se lit avec un compte de lecture PostgreSQL.
        SecurityScheme compteDeLectureAnalytique = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("basic")
                .description("""
                        Flux OData v4 en lecture « /api/analytique/odata » (document de service, « $metadata », \
                        ensembles avec « $select », « $top », « $skip » et « @odata.nextLink ») : compte de \
                        lecture « bi_… » ouvert par l'exploitation, vérifié par PostgreSQL. Cinq échecs en \
                        quinze minutes freinent le compte (429). Aucune session, aucun témoin.""");

        return new OpenAPI()
                .info(new Info()
                        .title("VINA TÉLÉSOIN — interface de programmation")
                        .version("0.1.0")
                        .description("""
                                Télésurveillance et soins virtuels à domicile.

                                **Cloisonnement par établissement** : chaque appel est résolu dans \
                                l'établissement de l'appelant. Un identifiant d'usager d'un autre \
                                établissement rend « 404 », jamais « 403 » — répondre « interdit » \
                                confirmerait l'existence du dossier.

                                **Refus par défaut** : une adresse non couverte par une règle \
                                explicite exige une session authentifiée. Les habilitations sont \
                                vérifiées par le serveur, jamais seulement par l'écran.

                                **Écriture seule** : mesures, messages, notes de suivi et lectures \
                                d'aide à l'interprétation ne sont jamais réécrits. Une correction \
                                produit un nouvel enregistrement qui désigne le précédent.""")
                        .contact(new Contact().name("Vina IT Solution").email("soutien@vinaitsolution.com"))
                        .license(new License().name("Propriétaire — usage réservé aux établissements sous licence")))
                .servers(List.of(new Server().url(racinePublique).description("Serveur courant")))
                .components(new Components().addSecuritySchemes("sessionParTemoin", sessionParTemoin)
                        .addSecuritySchemes("jetonOAuth2", jetonOAuth2)
                        .addSecuritySchemes("compteDeLectureAnalytique", compteDeLectureAnalytique)
                        .addSecuritySchemes(JETON_D_ALERTMANAGER, jetonDAlertmanager()))
                .addSecurityItem(new SecurityRequirement().addList("sessionParTemoin"));
    }
}
