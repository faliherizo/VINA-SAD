package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.consentement.ConsentementsAuDossier;
import ca.vinaitsolution.telesoin.application.dossier.VoletsDuTelesuivi;
import ca.vinaitsolution.telesoin.application.intervention.NotesAuDossier;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.plan.PlansAuDossier;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.questionnaire.FichesAuDossier;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.SanteAuDossier;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.SuiviDeLaMedicationALaChronologie;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.usager.FicheAuDossier;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chronologie unifiée et historique du dossier (critères 3.4 et 3.6 du Devis, ADR-0042).
 *
 * <p>Chaque rubrique est une source déclarée comme bean, réalisée dans le module qui la tient; l'assembleur
 * reçoit toutes celles que l'application déclare. Ajouter une rubrique, c'est ajouter un bean — ici, ou
 * dans la configuration de son module quand elle en partage les sources (demandes, planification).
 */
@Configuration
public class ConfigurationChronologieDuDossier {

    @Bean
    public ConsulterLeDossierChronologique consulterLeDossierChronologique(
            List<SourceDeLaChronologie> chronologie, List<SourceDeLHistorique> historique, DepotUsagers usagers,
            PorteeDuDossier portee, ParametresDEtablissement calendrier, GardeDesModules garde) {
        return new ConsulterLeDossierChronologique(new ConsulterLeDossierChronologique.Sources(chronologie, historique),
                new ConsulterLeDossierChronologique.Acces(usagers, portee, calendrier, garde::modulesOfferts));
    }

    /**
     * Export du dossier (critère 3.8, ADR-0054) : les mêmes sources, sous une permission propre, et les pièces jointes
     * (ADR-0130); un producteur par format, archive ZIP ou Bundle FHIR R4 (ADR-0088).
     */
    @Bean
    public ExporterLeDossier exporterLeDossier(List<SourceDeLaChronologie> chronologie,
                                               List<SourceDeLHistorique> historique, DepotUsagers usagers,
                                               PorteeDuDossier portee, ParametresDEtablissement calendrier,
                                               GardeDesModules garde, List<SourceDesPiecesJointes> pieces,
                                               List<ProducteurDuPaquetDuDossier> producteurs) {
        return new ExporterLeDossier(new ConsulterLeDossierChronologique.Sources(chronologie, historique),
                new ConsulterLeDossierChronologique.Acces(usagers, portee, calendrier, garde::modulesOfferts),
                pieces, producteurs);
    }

    @Bean
    public NotesAuDossier notesAuDossier(DepotInterventions interventions, ConsulterLesReferentiels referentiels,
                                         PorteeDuDossier portee, ParametresAuLieu lieux) {
        return new NotesAuDossier(interventions, referentiels, portee, SeuilDeNoteTardive.desLieux(lieux));
    }

    @Bean
    public FichesAuDossier fichesAuDossier(DepotQuestionnaires formulaires, DepotCorrectionsDeFiches corrections) {
        return new FichesAuDossier(formulaires, corrections);
    }

    @Bean
    public PlansAuDossier plansAuDossier(DepotPlansDIntervention plans, PorteeDuDossier portee,
                                         ParametresDEtablissement calendrier) {
        return new PlansAuDossier(plans, portee, calendrier);
    }

    @Bean
    public ConsentementsAuDossier consentementsAuDossier(DepotDeclarationsDeConsentement declarations,
                                                         ConsulterLesReferentiels referentiels) {
        return new ConsentementsAuDossier(declarations, referentiels);
    }

    @Bean
    public FicheAuDossier ficheAuDossier(DepotHistoriqueDeLaFiche historique) {
        return new FicheAuDossier(historique);
    }

    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : les sept volets du dossier de santé.
    public SanteAuDossier santeAuDossier(DepotProblemes problemes, DepotAllergies allergies,
                                         DepotMedication medication, DepotConsultations consultations,
                                         DepotMesures mesures, DepotAlertes alertes, DepotSyntheses syntheses,
                                         PorteeDuDossier portee, ConsulterLesReferentiels referentiels,
                                         GardeDesModules garde, DepotAdministrationsDeMedicament administrations,
                                         DepotObservationsDeLaMedication observations) {
        SourcesDuSuiviDeLaMedication suiviDeLaMedication = ConfigurationMedicationEnSad.sources(medication,
                administrations, observations, portee, referentiels);
        // ADR-0176 : les administrations et le suivi de la médication partent avec l'export du dossier.
        return new SanteAuDossier(new ConsulterLaChronologie.Depots(problemes, allergies, medication, consultations,
                new SuiviDeLaMedicationALaChronologie(suiviDeLaMedication, new VoletsDuTelesuiviGardes(garde,
                        new VoletsDuTelesuivi(mesures, alertes, syntheses)))), portee, referentiels);
    }
}
