package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.application.exercice.TypesDUnReferentiel;
import ca.vinaitsolution.telesoin.application.mesure.ParametresConsignables;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesConsignables;
import ca.vinaitsolution.telesoin.application.sante.VoletDuDossierConsignable;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Consignation par champ d'exercice (lots D2 et D3 : critères 4.1, 4.6 et 4.7 du Devis, ADR-0039, ADR-0056) :
 * règles par type de note, par formulaire, par type de plan, par paramètre mesuré et par volet du dossier de
 * santé (US-452); champs d'exercice attribués aux comptes.
 *
 * <p>Chaque catégorie d'information clinique apporte son catalogue, qui vérifie les références d'une règle à
 * son enregistrement : une catégorie nouvelle s'ajoute par un bean de plus. Les cas d'utilisation cliniques
 * lisent les mêmes registres par {@code ReglesDeConsignation.depuis}, assemblé dans leur méthode de
 * configuration, comme les dépendances communes des plans (ADR-0030).
 */
@Configuration
public class ConfigurationConsignation {

    /* Le référentiel des types de note appartient au module du dossier de santé; il est nommé par sa clé. */
    private static final String REFERENTIEL_DES_TYPES_DE_NOTE = "type-d-intervention";

    @Bean
    public CatalogueDeConsignation typesDeNoteConsignables(ConsulterLesReferentiels referentiels) {
        return new TypesDUnReferentiel(NatureDeConsignation.TYPE_DE_NOTE, REFERENTIEL_DES_TYPES_DE_NOTE, referentiels);
    }

    @Bean
    public CatalogueDeConsignation formulairesConsignables(DepotQuestionnaires formulaires, Clock horloge) {
        return new FormulairesConsignables(formulaires, horloge);
    }

    @Bean
    public CatalogueDeConsignation typesDePlanConsignables(ConsulterLesReferentiels referentiels) {
        return new TypesDUnReferentiel(NatureDeConsignation.TYPE_DE_PLAN, TypeDePlan.REFERENTIEL, referentiels);
    }

    @Bean
    public CatalogueDeConsignation parametresConsignables() {
        return new ParametresConsignables();
    }

    /* US-452 : les quatre volets du dossier de santé, réglés chacun comme un tout. */
    @Bean
    public CatalogueDeConsignation problemesConsignables() {
        return new VoletDuDossierConsignable(NatureDeConsignation.PROBLEME_DE_SANTE);
    }

    @Bean
    public CatalogueDeConsignation allergiesConsignables() {
        return new VoletDuDossierConsignable(NatureDeConsignation.ALLERGIE);
    }

    @Bean
    public CatalogueDeConsignation medicationConsignable() {
        return new VoletDuDossierConsignable(NatureDeConsignation.MEDICATION);
    }

    @Bean
    public CatalogueDeConsignation consultationsConsignables() {
        return new VoletDuDossierConsignable(NatureDeConsignation.CONSULTATION);
    }

    @Bean
    public AdministrerLaConsignation administrerLaConsignation(DepotReglesDeConsignation regles,
                                                               DepotChampsDExercice champs, DepotComptes comptes,
                                                               ConsulterLesReferentiels referentiels,
                                                               List<CatalogueDeConsignation> catalogues,
                                                               Clock horloge) {
        return new AdministrerLaConsignation(new AdministrerLaConsignation.Ports(regles, champs, comptes),
                referentiels, catalogues, horloge);
    }
}
