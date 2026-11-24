package ca.vinaitsolution.telesoin.infrastructure.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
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
                        .addSecuritySchemes(JETON_D_ALERTMANAGER, jetonDAlertmanager()))
                .addSecurityItem(new SecurityRequirement().addList("sessionParTemoin"));
    }
}
