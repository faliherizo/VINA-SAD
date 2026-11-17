package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestionDUsage;
import ca.vinaitsolution.telesoin.application.documentation.ConsulterLeModeDEmploi;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.documentation.DepotAide;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.infrastructure.assistance.DepotAideRessource;
import ca.vinaitsolution.telesoin.infrastructure.assistance.GuideLocal;
import ca.vinaitsolution.telesoin.infrastructure.assistance.GuideOuvert;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Guide d'usage de l'application — réglé séparément de l'assistant du domicile.
 *
 * <p>Séparément, et c'est le point : les deux n'ont ni le même lecteur, ni la même matière, ni le
 * même risque. Un établissement peut vouloir un modèle distant pour expliquer ses écrans — ce qui ne
 * fait sortir qu'une documentation — et rien d'autre que le local là où un dossier est en jeu. Les
 * lier par une seule clef lui retirerait ce choix, et le pousserait à refuser les deux.
 *
 * <p>Le défaut reste néanmoins <strong>local</strong>. Non pour la confidentialité du mode d'emploi,
 * qui n'en demande aucune, mais parce que la question, elle, est écrite par une personne : rien
 * n'empêche d'y taper un nom. Trois garde-fous répondent à ce risque, et aucun ne suffit seul — la
 * consigne l'interdit et interdit de le répéter, l'écran le dit avant la saisie, et le moteur local
 * ne transmet rien.
 */
@Configuration
public class ConfigurationGuide {

    /** Une personne attend devant une bulle vide ; au-delà, elle conclut à une panne. */
    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(20);

    /** Un fichier de mode d'emploi par module du catalogue (FONC-S10). */
    @Bean
    public DepotAide depotAide(ObjectMapper lecteur, CatalogueDesModules catalogue) {
        return new DepotAideRessource(lecteur,
                catalogue.modules().stream().map(DescripteurDeModule::cle).toList());
    }

    @Bean
    public ConsulterLeModeDEmploi consulterLeModeDEmploi(DepotAide depotAide,
                                                         PlanDeNavigation plan,
                                                         GardeDesModules garde) {
        return new ConsulterLeModeDEmploi(depotAide, plan, garde);
    }

    @Bean
    public GuideDeLApplication guideDeLApplication(
            @Value("${telesoin.guide.moteur:local}") String moteur,
            @Value("${telesoin.guide.modele:}") String modele,
            @Value("${telesoin.guide.cle-api:}") String cleApi,
            @Value("${telesoin.guide.url-base:}") String urlBase,
            @Value("${telesoin.guide.fournisseur:}") String fournisseur,
            @Value("${telesoin.guide.hors-du-parc:true}") boolean horsDuParc,
            ObjectMapper lecteur) {

        if (!"ouvert".equalsIgnoreCase(moteur == null ? "local" : moteur.strip())) {
            // Un moteur inconnu retombe sur le local : une faute de frappe fait obtenir moins,
            // jamais plus.
            return new GuideLocal();
        }
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.guide.moteur=ouvert exige telesoin.guide.url-base — l'adresse "
                            + "complète du point d'entrée de conversation. Aucune valeur par "
                            + "défaut : elle désigne à qui l'on parle.");
        }
        if (modele == null || modele.isBlank()) {
            throw new IllegalStateException(
                    "telesoin.guide.moteur=ouvert exige telesoin.guide.modele — le nom du modèle "
                            + "tel que le fournisseur le désigne.");
        }

        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) DELAI_MAXIMAL.toMillis());
        fabrique.setReadTimeout((int) DELAI_MAXIMAL.toMillis());

        RestClient.Builder constructeur = RestClient.builder()
                .requestFactory(fabrique)
                .baseUrl(urlBase);
        if (cleApi != null && !cleApi.isBlank()) {
            constructeur = constructeur.defaultHeader("Authorization", "Bearer " + cleApi);
        }
        // Une clef vide reste admise : un modèle hébergé par l'établissement n'en demande pas.
        return new GuideOuvert(constructeur.build(), lecteur, modele,
                fournisseur == null || fournisseur.isBlank()
                        ? "fournisseur déclaré" : fournisseur,
                horsDuParc);
    }

    @Bean
    public PoserUneQuestionDUsage poserUneQuestionDUsage(GuideDeLApplication guide,
                                                         ConsulterLeModeDEmploi modeDEmploi,
                                                         Clock horloge) {
        return new PoserUneQuestionDUsage(guide, modeDEmploi, horloge);
    }
}
