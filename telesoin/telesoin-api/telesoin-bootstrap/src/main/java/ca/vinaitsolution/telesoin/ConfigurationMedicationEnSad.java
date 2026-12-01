package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.exercice.TypesDUnReferentiel;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.VoletDuDossierConsignable;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Médication en SAD (addenda 1, Q40; critères 4.1 et 3.2; ADR-0176) : administrations consignées (actes délégués),
 * suivi infirmier de la médication, la liste des adhésions de l'établissement, et les deux catégories que la
 * consignation par champ d'exercice règle — l'administration par voie, le suivi comme volet.
 */
@Configuration
public class ConfigurationMedicationEnSad {

    /**
     * Les sources communes, assemblées à chaque usage plutôt que déclarées comme composant : un enregistrement ne se
     * prête pas aux mandataires des aspects (journal, cloisonnement).
     */
    static SourcesDuSuiviDeLaMedication sources(DepotMedication medication,
                                                DepotAdministrationsDeMedicament administrations,
                                                DepotObservationsDeLaMedication observations, PorteeDuDossier portee,
                                                ConsulterLesReferentiels referentiels) {
        return new SourcesDuSuiviDeLaMedication(medication, administrations, observations, portee, referentiels);
    }

    @Bean
    public ConsulterLeSuiviDeLaMedication consulterLeSuiviDeLaMedication(DepotMedication medication,
                                                                         DepotAdministrationsDeMedicament administrations,
                                                                         DepotObservationsDeLaMedication observations,
                                                                         PorteeDuDossier portee,
                                                                         ConsulterLesReferentiels referentiels) {
        return new ConsulterLeSuiviDeLaMedication(sources(medication, administrations, observations, portee,
                referentiels));
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : les sources du suivi et la règle de l'acte.
    public ConsignerUneAdministration consignerUneAdministration(DepotMedication medication,
                                                                 DepotAdministrationsDeMedicament administrations,
                                                                 DepotObservationsDeLaMedication observations,
                                                                 PorteeDuDossier portee,
                                                                 ConsulterLesReferentiels referentiels,
                                                                 DepotReglesDeConsignation regles,
                                                                 DepotChampsDExercice champs, Clock horloge) {
        return new ConsignerUneAdministration(sources(medication, administrations, observations, portee,
                referentiels), ReglesDeConsignation.depuis(regles, champs), horloge, UUID::randomUUID);
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : le suivi verse ses suites dans deux autres volets.
    public ConsignerUnSuiviDeLaMedication consignerUnSuiviDeLaMedication(DepotMedication medication,
                                                                         DepotAdministrationsDeMedicament administrations,
                                                                         DepotObservationsDeLaMedication observations,
                                                                         PorteeDuDossier portee,
                                                                         ConsulterLesReferentiels referentiels,
                                                                         DepotReglesDeConsignation regles,
                                                                         DepotChampsDExercice champs,
                                                                         TenirLesAllergies allergies,
                                                                         GererLesTaches taches,
                                                                         TransactionUnique transaction,
                                                                         Clock horloge) {
        return new ConsignerUnSuiviDeLaMedication(sources(medication, administrations, observations, portee,
                referentiels), new ConsignerUnSuiviDeLaMedication.Suites(
                ReglesDeConsignation.depuis(regles, champs), allergies, taches, travail -> transaction.executer(() -> {
                    travail.run();
                    return null;
                })), horloge,
                UUID::randomUUID);
    }

    /**
     * Adhésions observées à la prise (ADR-0176) : l'attribut « écart » décide si une intervention est exigée. La
     * déclaration est celle du domaine, pour que les scénarios essaient les valeurs mêmes qu'on sème.
     */
    @Bean
    public TypeDeReferentiel adhesionALaMedication() {
        return ObservationDeLaMedication.adhesions();
    }

    /** L'acte délégué d'administrer, réglé par voie d'administration : chaque voie active est une référence. */
    @Bean
    public CatalogueDeConsignation administrationsConsignables(ConsulterLesReferentiels referentiels) {
        return new TypesDUnReferentiel(NatureDeConsignation.ADMINISTRATION_DE_MEDICAMENT,
                LigneDeMedication.REFERENTIEL_DE_LA_VOIE, referentiels);
    }

    /** Le suivi infirmier de la médication, réglé comme un volet entier. */
    @Bean
    public CatalogueDeConsignation suiviDeLaMedicationConsignable() {
        return new VoletDuDossierConsignable(NatureDeConsignation.SUIVI_DE_LA_MEDICATION);
    }
}
