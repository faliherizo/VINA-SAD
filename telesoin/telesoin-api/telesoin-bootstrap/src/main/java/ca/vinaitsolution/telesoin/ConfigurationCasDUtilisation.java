package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.application.usager.BorneTerritorialeParReglage;
import ca.vinaitsolution.telesoin.application.usager.BorneTerritorialeDuDossier;
import ca.vinaitsolution.telesoin.application.communication.MessagerieAvecLUsager;
import ca.vinaitsolution.telesoin.application.communication.NomsDesAuteurs;
import ca.vinaitsolution.telesoin.application.communication.NomsDesAuteursParLesDepots;
import ca.vinaitsolution.telesoin.application.questionnaire.LibellesDesRoles;
import ca.vinaitsolution.telesoin.application.dossier.VoletsDuTelesuivi;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesFonctionnalites;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.questionnaire.CatalogueDesSourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.identite.PlafondDesLicences;
import ca.vinaitsolution.telesoin.application.identite.CumulDesRolesDeDepart;
import ca.vinaitsolution.telesoin.application.identite.ReglesDesComptes;
import ca.vinaitsolution.telesoin.application.suivi.ConsulterLaPriseEnCharge;
import ca.vinaitsolution.telesoin.application.suivi.OuvrirUnePriseEnCharge;
import ca.vinaitsolution.telesoin.application.tenant.GererLesContrats;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.tenant.CompteurDeLicences;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;

import ca.vinaitsolution.telesoin.application.identite.AmorcerLeCompteDExploitation;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;

import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesDansLesModeles;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.application.rapport.ProduireUnRapport;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tache.MotifDeReassignation;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.education.DepotEducation;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConnecterUnAppareil;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConsulterLeCatalogueDesAppareils;
import ca.vinaitsolution.telesoin.application.objetconnecte.RecevoirUneTrame;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.EmetteurJetonAvecRelais;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.EmetteurJetonLiveKit;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisTurn;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import ca.vinaitsolution.telesoin.application.compte.ConsulterMonCompte;
import ca.vinaitsolution.telesoin.application.alerte.TraiterAlerte;
import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.application.identite.ListerLesAdministrateursDUnEtablissement;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUnAdministrateurDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.AnnuaireDesAdministrateurs;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.application.consentement.GererConsentements;
import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.interpretation.GererLeConsentementALAide;
import ca.vinaitsolution.telesoin.application.interpretation.InterpreterLeDossier;
import ca.vinaitsolution.telesoin.application.interpretation.RedacteurSousAutorisation;
import ca.vinaitsolution.telesoin.application.interpretation.RetenirUneRecommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLesVoletsPermis;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeDossierDeSante;
import ca.vinaitsolution.telesoin.application.sante.ResumerLeDossierDeSante;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.SuiviDeLaMedicationALaChronologie;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LectureDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.sante.RepertoireDesProduits;
import ca.vinaitsolution.telesoin.application.interpretation.StatuerUneSynthese;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.application.evaluation.ConsulterDictionnaire;
import ca.vinaitsolution.telesoin.application.evaluation.ExtraireJeuDeDonnees;
import ca.vinaitsolution.telesoin.application.assistance.PoserUneQuestion;
import ca.vinaitsolution.telesoin.application.rappel.NotifierLesMesuresManquees;
import ca.vinaitsolution.telesoin.application.identite.ConsulterLesLicences;
import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.journal.ExporterLeJournal;
import ca.vinaitsolution.telesoin.application.journal.VerifierLIntegriteDuJournal;
import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.rappel.ReglerLesRappels;
import ca.vinaitsolution.telesoin.application.rappel.HoraireDesRappels;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.application.communication.ConsulterMaMessagerie;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.protocole.PublierProtocole;
import ca.vinaitsolution.telesoin.application.protocole.RedigerProtocole;
import ca.vinaitsolution.telesoin.application.protocole.SimulerProtocole;
import ca.vinaitsolution.telesoin.application.suivi.ConfierLesSuivis;
import ca.vinaitsolution.telesoin.application.suivi.GererEpisodeSuivi;
import ca.vinaitsolution.telesoin.application.volumetrie.ConsulterVolumetrie;
import ca.vinaitsolution.telesoin.application.espaceusager.ConsulterEspaceUsager;
import ca.vinaitsolution.telesoin.application.espaceusager.ConsulterMesAcces;
import ca.vinaitsolution.telesoin.application.communication.ConsulterLesCorrespondants;
import ca.vinaitsolution.telesoin.application.profil.GererMonProfil;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.application.espaceusager.RepondreAuQuestionnaire;
import ca.vinaitsolution.telesoin.application.espaceusager.SaisirMesureParUsager;
import ca.vinaitsolution.telesoin.application.mesure.EchoirOccurrencesAttendues;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.protocole.InscrireUsagerAuSuivi;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.evaluation.DepotExtraction;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.protocole.DepotProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Assemblage des cas d'utilisation.
 *
 * <p>Les classes de la couche application ne portent aucune annotation de framework : c'est ici,
 * dans le module d'assemblage, que leurs dépendances sont câblées. Le choix d'implémentation d'un
 * port est une donnée de configuration, jamais une condition dans le code métier.
 *
 * <p>L'{@link Clock horloge} est injectée plutôt qu'appelée directement : c'est la condition d'un
 * test déterministe des règles temporelles — fenêtres de tolérance, échéances, escalades — qui
 * constituent l'essentiel de la logique de ce système.
 */
@Configuration
public class ConfigurationCasDUtilisation {

    @Bean
    public Clock horloge() {
        return Clock.systemUTC();
    }

    @Bean
    public EnregistrerMesureRecue enregistrerMesureRecue(DepotMesures depotMesures,
                                                         DepotMesuresAttendues depotMesuresAttendues,
                                                         DepotAlertes depotAlertes,
                                                         DepotEpisodesSuivi depotEpisodes,
                                                         DepotProtocoles depotProtocoles,
                                                         Clock horloge,
                                                             DepotQuestionnaires depotQuestionnaires) {
        return new EnregistrerMesureRecue(depotMesures, depotMesuresAttendues, depotAlertes,
                depotEpisodes, depotProtocoles, horloge, depotQuestionnaires);
    }

    /**
     * Aide à l'interprétation. Les huit dépôts nécessaires à l'assemblage sont regroupés : une
     * signature de constructeur à onze paramètres se permute à l'insu de tous.
     */
    @Bean
    public InterpreterLeDossier interpreterLeDossier(DepotEpisodesSuivi depotEpisodes,
                                                     DepotMesures depotMesures,
                                                     DepotMesuresAttendues depotMesuresAttendues,
                                                     DepotQuestionnaires depotQuestionnaires,
                                                     DepotAlertes depotAlertes,
                                                     DepotProtocoles depotProtocoles,
                                                     DepotUsagers depotUsagers,
                                                     PorteeDuDossier porteeDuDossier,
                                                     DepotSyntheses depotSyntheses,
                                                     DepotConsentementsDAideAutomatisee depotConsentementsDAide,
                                                     LectureDuDossierDeSante dossierDeSante,
                                                     RedacteurSousAutorisation redacteur,
                                                     CalendrierDesEtablissements calendrier) {
        return new InterpreterLeDossier(new InterpreterLeDossier.Depots(depotEpisodes, depotMesures,
                depotMesuresAttendues, depotQuestionnaires, depotAlertes, depotProtocoles,
                depotUsagers, porteeDuDossier), depotSyntheses, depotConsentementsDAide,
                dossierDeSante, redacteur, calendrier);
    }

    /*
     * FONC-S13 (ADR-0020, ADR-0027) : le rédacteur n'est servi aux cas d'utilisation qu'à travers le
     * choix de l'établissement et le registre des autorisations d'IA, au jour de l'établissement — même
     * calendrier que la garde des modules.
     */
    @Bean
    public RedacteurSousAutorisation redacteurSousAutorisation(
            ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa<InterpreteClinique> moteursDeLInterpretation) {
        return new RedacteurSousAutorisation(moteursDeLInterpretation);
    }

    // ------------------------------------------------------------------ Dossier de santé

    /*
     * Devis 4.1 (US-452) : chaque volet du dossier de santé s'écrit sous la règle de consignation de
     * l'établissement, lue aux mêmes registres que les notes, les formulaires et les plans (ADR-0039). Assemblée
     * dans chaque méthode, non en bean : un bean de l'application serait mandaté par l'aspect du journal, et
     * l'implémentation des règles est finale.
     */
    private static ReglesDeConsignation reglesDuDossier(
            DepotReglesDeConsignation regles,
            DepotChampsDExercice champs) {
        return ReglesDeConsignation.depuis(regles, champs);
    }

    @Bean
    public TenirLaListeDesProblemes tenirLaListeDesProblemes(DepotProblemes depotProblemes,
                                                             PorteeDuDossier porteeDuDossier,
                                                             DepotReglesDeConsignation regles,
                                                             DepotChampsDExercice champs,
                                                             Clock horloge) {
        return new TenirLaListeDesProblemes(depotProblemes, porteeDuDossier, reglesDuDossier(regles, champs), horloge);
    }

    @Bean
    public TenirLesAllergies tenirLesAllergies(DepotAllergies depotAllergies,
                                               PorteeDuDossier porteeDuDossier,
                                               ConsulterLesReferentiels referentiels,
                                               DepotReglesDeConsignation regles,
                                               DepotChampsDExercice champs,
                                               Clock horloge) {
        return new TenirLesAllergies(new TenirLesAllergies.Sources(depotAllergies, porteeDuDossier, referentiels,
                reglesDuDossier(regles, champs)), horloge);
    }

    @Bean
    public TenirLeProfilMedicamenteux tenirLeProfilMedicamenteux(DepotMedication depotMedication,
                                                                 DepotAllergies depotAllergies,
                                                                 RepertoireDesProduits repertoire,
                                                                 PorteeDuDossier porteeDuDossier,
                                                                 ConsulterLesReferentiels referentiels,
                                                                 DepotReglesDeConsignation regles,
                                                                 DepotChampsDExercice champs,
                                                                 Clock horloge) {
        return new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(depotMedication, depotAllergies,
                repertoire, porteeDuDossier, referentiels, reglesDuDossier(regles, champs)), horloge);
    }

    @Bean
    public TenirLesConsultations tenirLesConsultations(DepotConsultations depotConsultations,
                                                       DepotProblemes depotProblemes,
                                                       DepotMedication depotMedication,
                                                       DepotAllergies depotAllergies,
                                                       PorteeDuDossier porteeDuDossier,
                                                       ConsulterLesReferentiels referentiels,
                                                       DepotReglesDeConsignation regles,
                                                       DepotChampsDExercice champs,
                                                       Clock horloge) {
        return new TenirLesConsultations(new TenirLesConsultations.Sources(depotConsultations, depotProblemes,
                depotMedication, depotAllergies, porteeDuDossier, referentiels, reglesDuDossier(regles, champs)), horloge);
    }

    @Bean
    public ConsulterLesVoletsPermis consulterLesVoletsPermis(
            DepotReglesDeConsignation regles,
            DepotChampsDExercice champs) {
        return new ConsulterLesVoletsPermis(reglesDuDossier(regles, champs));
    }

    @Bean
    public ConsulterLeDossierDeSante consulterLeDossierDeSante(TenirLaListeDesProblemes problemes,
                                                               TenirLesAllergies allergies,
                                                               TenirLeProfilMedicamenteux medication,
                                                               TenirLesConsultations consultations) {
        return new ConsulterLeDossierDeSante(problemes, allergies, medication, consultations);
    }

    @Bean
    public ConsulterLaChronologie consulterLaChronologie(DepotProblemes depotProblemes,
                                                         DepotAllergies depotAllergies,
                                                         DepotMedication depotMedication,
                                                         DepotConsultations depotConsultations,
                                                         DepotMesures depotMesures,
                                                         DepotAlertes depotAlertes,
                                                         DepotSyntheses depotSyntheses,
                                                         PorteeDuDossier porteeDuDossier,
                                                         ConsulterLesReferentiels referentiels,
                                                         GardeDesModules garde,
                                                         DepotAdministrationsDeMedicament administrations,
                                                         DepotObservationsDeLaMedication observations) {
        SourcesDuSuiviDeLaMedication suiviDeLaMedication = ConfigurationMedicationEnSad.sources(depotMedication,
                administrations, observations, porteeDuDossier, referentiels);
        // ADR-0176 : les administrations et le suivi de la médication s'ajoutent aux volets du télésuivi.
        return new ConsulterLaChronologie(new ConsulterLaChronologie.Depots(depotProblemes,
                depotAllergies, depotMedication, depotConsultations, new SuiviDeLaMedicationALaChronologie(
                        suiviDeLaMedication, new VoletsDuTelesuiviGardes(garde,
                        new VoletsDuTelesuivi(depotMesures, depotAlertes, depotSyntheses)))),
                porteeDuDossier, referentiels);
    }

    /**
     * Unique porte d'entrée des autres contextes vers le dossier de santé (AD-36).
     *
     * <p>Déclarée comme telle plutôt que comme une classe parmi d'autres : c'est ce qui garantit
     * qu'aucun cas d'utilisation ne reçoit les dépôts du dossier de santé par mégarde.
     */
    @Bean
    public LectureDuDossierDeSante lectureDuDossierDeSante(DepotProblemes depotProblemes,
                                                           DepotAllergies depotAllergies,
                                                           DepotMedication depotMedication,
                                                           ConsulterLesReferentiels referentiels) {
        return new ResumerLeDossierDeSante(depotProblemes, depotAllergies, depotMedication, referentiels);
    }

    @Bean
    public RetenirUneRecommandation retenirUneRecommandation(DepotSyntheses depotSyntheses,
                                                             DepotEpisodesSuivi depotEpisodes,
                                                             DepotTaches depotTaches, CyclesDeVie cycles,
                                                             PorteeDuDossier porteeDuDossier, Clock horloge) {
        return new RetenirUneRecommandation(new RetenirUneRecommandation.Depots(depotSyntheses, depotEpisodes,
                depotTaches), cycles, porteeDuDossier, horloge);
    }

    @Bean
    public GererLeConsentementALAide gererLeConsentementALAide(
            DepotConsentementsDAideAutomatisee depot, DepotEpisodesSuivi depotEpisodes,
            RedacteurSousAutorisation redacteur, Clock horloge) {
        return new GererLeConsentementALAide(depot, depotEpisodes, redacteur, horloge);
    }

    @Bean
    public ConsulterLesSyntheses consulterLesSyntheses(DepotSyntheses depotSyntheses,
                                                       PorteeDuDossier porteeDuDossier,
                                                       Clock horloge) {
        return new ConsulterLesSyntheses(depotSyntheses, porteeDuDossier, horloge);
    }

    @Bean
    public StatuerUneSynthese statuerUneSynthese(DepotSyntheses depotSyntheses, PorteeDuDossier porteeDuDossier,
                                                 Clock horloge) {
        return new StatuerUneSynthese(depotSyntheses, porteeDuDossier, horloge);
    }

    @Bean
    public ConsulterMaMessagerie consulterMaMessagerie(DepotCommunication depotCommunication,
                                                       DepotConsentements depotConsentements,
                                                       DepotUsagers depotUsagers,
                                                       PorteeDesEquipes porteeDesEquipes, Clock horloge,
                                                       MessagerieAvecLUsager messagerieAvecLUsager,
                                                       NomsDesAuteurs nomsDesAuteurs) {
        return new ConsulterMaMessagerie(new ConsulterMaMessagerie.Sources(depotCommunication, depotConsentements,
                depotUsagers, nomsDesAuteurs), porteeDesEquipes, horloge, messagerieAvecLUsager);
    }

    /** Les auteurs d'un fil se lisent par leur nom, jamais par l'identifiant de leur session. */
    @Bean
    public NomsDesAuteurs nomsDesAuteurs(DepotProfils depotProfils, DepotComptes depotComptes,
                                         DepotUsagers depotUsagers) {
        return new NomsDesAuteursParLesDepots(depotProfils, depotComptes, depotUsagers);
    }

    /** US-567 : la messagerie avec l'usager et le proche, que l'exploitation peut retirer (addenda no 1, Q35). */
    @Bean
    public MessagerieAvecLUsager messagerieAvecLUsager(GardeDesFonctionnalites fonctionnalites) {
        return new MessagerieAvecLUsager(fonctionnalites);
    }

    @Bean
    public TraiterAlerte traiterAlerte(DepotAlertes depotAlertes, DepotOrganisation depotOrganisation,
                                       ConsulterLesReferentiels consulterLesReferentiels, Clock horloge) {
        return new TraiterAlerte(depotAlertes, depotOrganisation, consulterLesReferentiels, horloge);
    }

    /* FONC-T01 : portée d'équipe des listes et des lectures, même règle que le traitement d'une alerte. */
    @Bean
    public PorteeDesEquipes porteeDesEquipes(DepotOrganisation depotOrganisation) {
        return new PorteeDesEquipes(depotOrganisation);
    }

    /*
     * FONC-T01 : la même portée, rapportée à l'usager (santé, chronologie, notes, messagerie, synthèses).
     * C-2026-006 : le registre des usagers prouve, côté écriture, l'inscription dans l'établissement.
     * US-600 (ADR-0197) : la borne territoriale, réglée par l'établissement, s'ajoute à la portée d'équipe.
     */
    @Bean
    public PorteeDuDossier porteeDuDossier(PorteeDesEquipes porteeDesEquipes, DepotEpisodesSuivi depotEpisodes,
                                           DepotConsentements depotConsentements, DepotUsagers depotUsagers,
                                           BorneTerritorialeDuDossier borneTerritoriale, Clock horloge) {
        return new PorteeDuDossier(porteeDesEquipes,
                new PorteeDuDossier.Registres(depotEpisodes, depotConsentements, depotUsagers), borneTerritoriale,
                horloge);
    }

    @Bean
    public BorneTerritorialeDuDossier borneTerritorialeDuDossier(ParametresDEtablissement parametres,
                                                                 DepotOrganisation depotOrganisation,
                                                                 DepotPortsDAttache ports,
                                                                 DepotRattachementsDesUsagers rattachements) {
        return new BorneTerritorialeParReglage(
                new BorneTerritorialeParReglage.Sources(parametres, depotOrganisation, ports, rattachements));
    }

    @Bean
    public ConsulterFileAlertes consulterFileAlertes(DepotAlertes depotAlertes, DepotEpisodesSuivi depotEpisodes,
                                                     PorteeDesEquipes porteeDesEquipes,
                                                     ParametresAuLieu lieux, Clock horloge) {
        // ADR-0108 : le délai de prise en charge de chaque niveau est un paramètre de l'établissement; US-613
        // (ADR-0214) : il se lit au territoire de l'usager de l'alerte.
        return new ConsulterFileAlertes(depotAlertes, depotEpisodes, porteeDesEquipes,
                ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge.desLieux(lieux), horloge);
    }

    @Bean
    public InscrireUsagerAuSuivi inscrireUsagerAuSuivi(DepotEpisodesSuivi depotEpisodes,
                                                       DepotMesuresAttendues depotMesuresAttendues,
                                                       DepotProtocoles depotProtocoles,
                                                       Clock horloge) {
        return new InscrireUsagerAuSuivi(depotEpisodes, depotMesuresAttendues, depotProtocoles, horloge);
    }

    @Bean
    public EchoirOccurrencesAttendues echoirOccurrencesAttendues(DepotMesuresAttendues depot,
                                                                 Clock horloge) {
        return new EchoirOccurrencesAttendues(depot, horloge);
    }

    @Bean
    public ConsulterEspaceUsager consulterEspaceUsager(DepotEpisodesSuivi depotEpisodes,
                                                       DepotMesures depotMesures,
                                                       DepotMesuresAttendues depotMesuresAttendues,
                                                       DepotQuestionnaires depotQuestionnaires,
                                                       DepotConsentements depotConsentements,
                                                       Clock horloge) {
        return new ConsulterEspaceUsager(depotEpisodes, depotMesures, depotMesuresAttendues,
                depotQuestionnaires, depotConsentements, horloge);
    }

    @Bean
    public SaisirMesureParUsager saisirMesureParUsager(EnregistrerMesureRecue enregistrerMesureRecue,
                                                       PorteeDuDossier porteeDuDossier,
                                                       ca.vinaitsolution.telesoin.domain.exercice
                                                               .DepotReglesDeConsignation regles,
                                                       ca.vinaitsolution.telesoin.domain.exercice
                                                               .DepotChampsDExercice champs,
                                                       Clock horloge) {
        // Lot D3 (critère 4.1; ADR-0056) : la saisie d'un intervenant suit la règle de consignation du paramètre.
        return new SaisirMesureParUsager(enregistrerMesureRecue, porteeDuDossier,
                ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.depuis(regles, champs), horloge);
    }

    @Bean
    public ConsulterLesCorrespondants consulterLesCorrespondants(DepotEpisodesSuivi depotEpisodes,
                                                                 DepotOrganisation depotOrganisation,
                                                                 DepotConsentements depotConsentements,
                                                                 RegistreDePresence presences,
                                                                 DepotProfils depotProfils,
                                                                 ConsulterLesReferentiels referentiels,
                                                                 Clock horloge) {
        return new ConsulterLesCorrespondants(new ConsulterLesCorrespondants.Sources(depotEpisodes,
                depotOrganisation, depotConsentements, presences, depotProfils, referentiels), horloge);
    }

    @Bean
    public GererLesUsagers gererLesUsagers(DepotUsagers depotUsagers, DepotArchives archives,
                                           AnnuaireDossierClinique annuaire, Clock horloge,
                                           DepotHistoriqueDeLaFiche historiqueDeLaFiche) {
        // ADR-0092 : la liste courante écarte les dossiers archivés.
        return new GererLesUsagers(new GererLesUsagers.Registre(depotUsagers, archives), annuaire, horloge,
                historiqueDeLaFiche);
    }

    @Bean
    public GererMonProfil gererMonProfil(DepotProfils depotProfils, ConsulterLesReferentiels referentiels,
                                         Clock horloge) {
        return new GererMonProfil(depotProfils, referentiels, horloge);
    }

    @Bean
    public RepondreAuQuestionnaire repondreAuQuestionnaire(DepotQuestionnaires depotQuestionnaires,
                                                           DepotEpisodesSuivi depotEpisodes,
                                                           DepotConsentements depotConsentements,
                                                           DepotTaches depotTaches, CyclesDeVie cycles,
                                                           Clock horloge) {
        return new RepondreAuQuestionnaire(depotQuestionnaires, depotEpisodes, depotConsentements,
                depotTaches, cycles, horloge);
    }

    @Bean
    public ExtraireJeuDeDonnees extraireJeuDeDonnees(DepotExtraction depotExtraction,
                                                     ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation
                                                             sels) {
        return new ExtraireJeuDeDonnees(depotExtraction, sels);
    }

    @Bean
    public ConsulterDictionnaire consulterDictionnaire() {
        return new ConsulterDictionnaire();
    }

    @Bean
    public RedigerProtocole redigerProtocole(DepotRedactionProtocoles depot, Clock horloge) {
        return new RedigerProtocole(depot, horloge);
    }

    @Bean
    public PublierProtocole publierProtocole(DepotRedactionProtocoles depot, Clock horloge) {
        return new PublierProtocole(depot, horloge);
    }

    @Bean
    public SimulerProtocole simulerProtocole(DepotRedactionProtocoles depotRedaction,
                                             DepotEpisodesSuivi depotEpisodes,
                                             DepotMesures depotMesures,
                                             DepotProtocoles depotProtocoles, Clock horloge) {
        return new SimulerProtocole(depotRedaction, depotEpisodes, depotMesures, depotProtocoles,
                horloge);
    }

    @Bean
    public ConsulterUtilisation consulterUtilisation(DepotJournal depotJournal, Clock horloge) {
        return new ConsulterUtilisation(depotJournal, horloge);
    }

    @Bean
    public ConsulterLeJournal consulterLeJournal(DepotJournal depotJournal, ParametresDEtablissement parametres,
                                                 Clock horloge) {
        return new ConsulterLeJournal(depotJournal, parametres, horloge);
    }

    @Bean
    public ExporterLeJournal exporterLeJournal(DepotJournal depotJournal, ParametresDEtablissement parametres,
                                               Clock horloge) {
        return new ExporterLeJournal(depotJournal, parametres, horloge);
    }

    @Bean
    public VerifierLIntegriteDuJournal verifierLIntegriteDuJournal(ChaineDuJournal chaine,
                                                                   FonctionDEmpreinte fonction,
                                                                   RegistreDesAncres ancres) {
        return new VerifierLIntegriteDuJournal(chaine, fonction, ancres);
    }

    @Bean
    public ConsulterLesLicences consulterLesLicences(DepotComptes depotComptes, Clock horloge) {
        return new ConsulterLesLicences(depotComptes, horloge);
    }

    @Bean
    public NotifierLesMesuresManquees notifierLesMesuresManquees(
            DepotMesuresAttendues depotMesuresAttendues, DepotUsagers depotUsagers,
            HoraireDesRappels horaireDesRappels,
            ca.vinaitsolution.telesoin.domain.communication.DepotCommunication depotCommunication,
            ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi passerelle,
            ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite consentementsParFinalite, Clock horloge,
            ca.vinaitsolution.telesoin.application.communication.TraceDesNotifications trace) {
        return new NotifierLesMesuresManquees(depotMesuresAttendues, depotUsagers, horaireDesRappels,
                depotCommunication, trace.autourDe(passerelle), consentementsParFinalite, horloge);
    }

    @Bean
    public PoserUneQuestion poserUneQuestion(
            ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa<
                    ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel> moteursDeLAssistant,
            DepotEpisodesSuivi depotEpisodes, DepotMesuresAttendues depotMesuresAttendues,
            ca.vinaitsolution.telesoin.domain.education.DepotEducation depotEducation,
            DepotConsentements depotConsentements,
            DepotConsentementsDAideAutomatisee depotConsentementsDAide,
            ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements calendrier) {
        return new PoserUneQuestion(moteursDeLAssistant, depotEpisodes, depotMesuresAttendues, depotEducation,
                depotConsentements, depotConsentementsDAide, calendrier);
    }

    @Bean
    public ConsulterCohorte consulterCohorte(DepotEpisodesSuivi depotEpisodes, DepotUsagers depotUsagers,
                                             PorteeDesEquipes porteeDesEquipes, Clock horloge) {
        return new ConsulterCohorte(depotEpisodes, depotUsagers, porteeDesEquipes, horloge);
    }

    /** L'épisode de suivi dans le transfert du suivi d'un usager (critère 5.12, ADR-0058). */
    @Bean
    public ConfierLesSuivis confierLesSuivis(DepotEpisodesSuivi depotEpisodes, DepotOrganisation organisation,
                                             Clock horloge) {
        return new ConfierLesSuivis(depotEpisodes, organisation, horloge);
    }

    @Bean
    public GererEpisodeSuivi gererEpisodeSuivi(DepotEpisodesSuivi depotEpisodes, Clock horloge) {
        return new GererEpisodeSuivi(depotEpisodes, horloge);
    }

    @Bean
    public OuvrirUnePriseEnCharge ouvrirUnePriseEnCharge(DepotEpisodesSuivi depotEpisodes, DepotUsagers depotUsagers,
                                                         DepotOrganisation depotOrganisation, Clock horloge) {
        return new OuvrirUnePriseEnCharge(depotEpisodes, depotUsagers, depotOrganisation, horloge);
    }

    @Bean
    public ConsulterLaPriseEnCharge consulterLaPriseEnCharge(DepotEpisodesSuivi depotEpisodes,
                                                             PorteeDuDossier porteeDuDossier,
                                                             DepotOrganisation depotOrganisation) {
        return new ConsulterLaPriseEnCharge(depotEpisodes, porteeDuDossier, depotOrganisation);
    }

    @Bean
    public GererConsentements gererConsentements(DepotConsentements depotConsentements,
                                                 ConsulterLesReferentiels consulterLesReferentiels,
                                                 ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite consentementsParFinalite,
                                                 Clock horloge) {
        return new GererConsentements(depotConsentements, consulterLesReferentiels, consentementsParFinalite, horloge);
    }

    /*
     * Critère 16.18 (ADR-0028) : le port que chaque traitement concerné consulte au moment d'agir, et
     * la consignation des accords, refus et révocations par finalité, avec leur preuve.
     */
    @Bean
    public ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite consentementsParFinalite(
            ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement depot,
            ConsulterLesReferentiels consulterLesReferentiels) {
        return new ca.vinaitsolution.telesoin.application.consentement.VerifierLesConsentementsParFinalite(depot,
                consulterLesReferentiels);
    }

    @Bean
    public ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite
            gererLesConsentementsParFinalite(
            ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement depot,
            DepotUsagers depotUsagers, ConsulterLesReferentiels consulterLesReferentiels, Clock horloge) {
        return new ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite(depot,
                depotUsagers, consulterLesReferentiels, horloge, java.util.UUID::randomUUID);
    }

    @Bean
    public ConsulterVolumetrie consulterVolumetrie(DepotEpisodesSuivi depotEpisodes, DepotAlertes depotAlertes,
                                                   DepotParc depotParc, GardeDesModules garde) {
        return new ConsulterVolumetrie(depotEpisodes,
                new CompteursDesModulesFacultatifs(garde, depotAlertes, depotParc));
    }

    @Bean
    public ConsulterMesRappels consulterMesRappels(DepotMesuresAttendues depotMesuresAttendues,
                                                   PorteeDuDossier porteeDuDossier,
                                                   HoraireDesRappels horaireDesRappels,
                                                   Clock horloge) {
        return new ConsulterMesRappels(depotMesuresAttendues, porteeDuDossier, horaireDesRappels,
                horloge);
    }

    /* Le défaut des rappels se lit au fuseau de l'établissement (DYN-05), non à l'heure de l'Est. */
    @Bean
    public HoraireDesRappels horaireDesRappels(DepotReglageDesRappels depotReglage,
                                               CalendrierDesEtablissements calendrier) {
        return new HoraireDesRappels(depotReglage, calendrier);
    }

    @Bean
    public ReglerLesRappels reglerLesRappels(DepotReglageDesRappels depotReglage,
                                             HoraireDesRappels horaireDesRappels) {
        return new ReglerLesRappels(depotReglage, horaireDesRappels);
    }

    @Bean
    public EchangerDesMessages echangerDesMessages(DepotCommunication depotCommunication,
                                                   DepotEpisodesSuivi depotEpisodes,
                                                   PorteeDuDossier porteeDuDossier,
                                                   Clock horloge,
                                                   MessagerieAvecLUsager messagerieAvecLUsager,
                                                   NomsDesAuteurs nomsDesAuteurs) {
        return new EchangerDesMessages(new EchangerDesMessages.Sources(depotCommunication, depotEpisodes,
                nomsDesAuteurs), porteeDuDossier, horloge, messagerieAvecLUsager);
    }

    /** Abonnements temps réel : décidés comme la lecture du fil, et bornés à l'établissement. */
    @Bean
    public SuivreUnDossierEnDirect suivreUnDossierEnDirect(DepotUsagers depotUsagers,
                                                           DepotEpisodesSuivi depotEpisodes,
                                                           PorteeDuDossier porteeDuDossier) {
        return new SuivreUnDossierEnDirect(depotUsagers, depotEpisodes, porteeDuDossier);
    }

    @Bean
    public GererLeParc gererLeParc(DepotParc depotParc, DepotEpisodesSuivi depotEpisodes,
                                   Clock horloge) {
        return new GererLeParc(depotParc, depotEpisodes, horloge);
    }

    @Bean
    public ConsulterDossierUsager consulterDossierUsager(DepotEpisodesSuivi depotEpisodes,
                                                         DepotMesures depotMesures,
                                                         DepotMesuresAttendues depotMesuresAttendues,
                                                         DepotAlertes depotAlertes,
                                                         DepotProtocoles depotProtocoles,
                                                         PorteeDesEquipes porteeDesEquipes,
                                                         Clock horloge) {
        return new ConsulterDossierUsager(depotEpisodes, new ConsulterDossierUsager.Lectures(depotMesures,
                depotMesuresAttendues, depotAlertes, depotProtocoles), porteeDesEquipes, horloge);
    }

    // --- Lot G : les six manques relevés à la section 8 de l'avis.

    @Bean
    public GererLOrganisation gererLOrganisation(DepotOrganisation depotOrganisation,
                                                 ConsulterLesReferentiels referentiels) {
        return new GererLOrganisation(depotOrganisation, referentiels);
    }

    @Bean
    public RedigerQuestionnaire redigerQuestionnaire(DepotRedactionQuestionnaires depot,
                                                     DepotProvenanceQuestionnaires depotProvenance,
                                                     ConsulterLesReferentiels referentiels,
                                                     CatalogueDesSourcesDuDossier sources,
                                                     Clock horloge) {
        // Lot A3 (critère 4.4) : la publication refuse une source de préremplissage inconnue du catalogue.
        return new RedigerQuestionnaire(new RedigerQuestionnaire.Depots(depot, depotProvenance), referentiels,
                sources, horloge);
    }

    /*
     * Volet des modèles de paramétrage (DYN-06) : les formulaires publiés se capturent en brouillons, avec leur
     * définition enrichie (US-453), vérifiée dans la cible — sources déclarées, codes d'applicabilité connus.
     */
    @Bean
    public FormulairesDansLesModeles formulairesDansLesModeles(DepotRedactionQuestionnaires depot,
                                                               DepotProvenanceQuestionnaires depotProvenance,
                                                               CatalogueDesSourcesDuDossier sources,
                                                               ConsulterLesReferentiels referentiels,
                                                               DepotOrganisation organisation,
                                                               LibellesDesRoles libellesDesRoles, Clock horloge) {
        return new FormulairesDansLesModeles(depot, depotProvenance, new FormulairesDansLesModeles.Verifications(
                sources, new ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage(referentiels,
                organisation, libellesDesRoles)), horloge);
    }

    @Bean
    public RemplirUnFormulaire remplirUnFormulaire(DepotQuestionnaires depot, DepotUsagers usagers,
                                                   SituationsDeSaisie situations,
                                                   ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements
                                                           calendrier,
                                                   ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation
                                                           regles,
                                                   ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice champs,
                                                   ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches
                                                           corrections,
                                                   CatalogueDesSourcesDuDossier dossier,
                                                   Clock horloge) {
        // Lot A3 (critère 4.9) : la règle d'applicabilité est revérifiée à la saisie directe aussi.
        // Lot D2 (critères 4.1, 4.6, 4.7; ADR-0039) : champ d'exercice vérifié, fiches corrigées par ajout.
        // ADR-0143 (critère 6.8) : une valeur du dossier reprise hors ligne est relue et comparée au rejeu.
        return new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(depot, usagers, situations, calendrier, dossier),
                new RemplirUnFormulaire.Consignation(
                        ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.depuis(regles, champs),
                        corrections), horloge);
    }

    @Bean
    public GererLeContenuEducatif gererLeContenuEducatif(DepotEducation depotEducation,
                                                         PorteeDuDossier porteeDuDossier,
                                                         Clock horloge) {
        return new GererLeContenuEducatif(depotEducation, porteeDuDossier, horloge);
    }

    @Bean
    public DocumenterUneIntervention documenterUneIntervention(DepotInterventions depot,
                                                               DepotEpisodesSuivi depotEpisodes,
                                                               ConsulterLesReferentiels referentiels,
                                                               PorteeDuDossier porteeDuDossier,
                                                               ca.vinaitsolution.telesoin.domain.exercice
                                                                       .DepotReglesDeConsignation regles,
                                                               ca.vinaitsolution.telesoin.domain.exercice
                                                                       .DepotChampsDExercice champs,
                                                               ParametresAuLieu lieux,
                                                               Clock horloge) {
        // Lot D2 (critères 4.1, 4.6, 4.7; ADR-0039) : champ d'exercice, motif par type, seuil de note tardive.
        return new DocumenterUneIntervention(new DocumenterUneIntervention.Sources(depot, depotEpisodes,
                referentiels), new DocumenterUneIntervention.Regles(
                ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.depuis(regles, champs),
                ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive.desLieux(lieux)),
                porteeDuDossier, horloge);
    }

    /** Qui peut porter une tâche : un compte de l'établissement qui gère les tâches, jamais l'usager (ADR-0203). */
    @Bean
    public ca.vinaitsolution.telesoin.application.tache.PorteursConnusDesTaches porteursConnusDesTaches(
            DepotComptes comptes, ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles roles,
            ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles attributions) {
        return new ca.vinaitsolution.telesoin.application.tache.PorteursConnusDesTaches(comptes, roles,
                attributions);
    }

    /** Le personnel proposé dès trois caractères aux écrans qui nomment un compte (US-635, ADR-0239). */
    @Bean
    public ca.vinaitsolution.telesoin.application.identite.IntervenantsConnus intervenantsConnus(
            DepotComptes comptes) {
        return new ca.vinaitsolution.telesoin.application.identite.IntervenantsConnus(comptes);
    }

    @Bean
    public GererLesTaches gererLesTaches(DepotTaches depotTaches, DepotEpisodesSuivi depotEpisodes,
                                         DepotOrganisation depotOrganisation,
                                         DepotUsagers depotUsagers, CyclesDeVie cycles,
                                         ParametresDEtablissement parametres,
                                         ca.vinaitsolution.telesoin.application.tache.PorteursConnusDesTaches porteurs,
                                         Clock horloge) {
        return new GererLesTaches(depotTaches, depotEpisodes, depotOrganisation, depotUsagers,
                new GererLesTaches.Regles(cycles, MotifDeReassignation.selon(parametres), parametres, porteurs),
                horloge);
    }

    @Bean
    public ProduireUnRapport produireUnRapport(DepotRapports depotRapports, GardeDesModules garde,
                                               GardeDesFonctionnalites fonctionnalites,
                                               ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails details) {
        return new ProduireUnRapport(depotRapports, garde::estActif, fonctionnalites, details);
    }

    // --- Identité : comptes d'accès et locataires.

    @Bean
    public OuvrirUneSession ouvrirUneSession(DepotSecondsFacteurs depotFacteurs, CalculTotp calcul,
                                             DepotComptes depotComptes,
                                             DepotEtablissements depotEtablissements,
                                             EmpreinteMotDePasse empreintes, ReglesDeConnexion regles,
                                             JournalDesAuthentifications journal, Clock horloge,
                                             ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur dossiers) {
        // Règles de connexion : ConfigurationFederation (ADR-0025). Dossier en vigueur : ConfigurationFicheUsager.
        return new OuvrirUneSession(depotFacteurs, calcul, depotComptes, depotEtablissements,
                empreintes, new OuvrirUneSession.Encadrement(regles, journal, horloge, dossiers));
    }

    @Bean
    public GererLesComptes gererLesComptes(DepotComptes depotComptes, EmpreinteMotDePasse empreintes,
                                           PolitiqueDesMotsDePasse politique, PlafondDesLicences plafond,
                                           CumulDesRolesDeDepart separation,
                                           Clock horloge) {
        return new GererLesComptes(depotComptes, empreintes, new ReglesDesComptes(politique, plafond, separation),
                horloge);
    }

    @Bean
    public PlafondDesLicences plafondDesLicences(DepotContrats contrats, CompteurDeLicences compteur) {
        return new PlafondDesLicences(contrats, compteur);
    }

    /**
     * Régions d'hébergement offertes, toutes au Canada (Contrat 10.23.04) : une donnée de
     * déploiement, déclarée par configuration, non saisie à l'écran.
     */
    @Bean
    public GererLesContrats gererLesContrats(DepotEtablissements etablissements, DepotContrats contrats,
                                             CompteurDeLicences compteur,
                                             @Value("${telesoin.hebergement.regions:Canada — Québec,Canada — Ontario}")
                                             List<String> regions) {
        return new GererLesContrats(etablissements, contrats, compteur, regions);
    }

    @Bean
    public AmorcerLeCompteDExploitation amorcerLeCompteDExploitation(
            DepotEtablissements etablissements, DepotComptes depotComptes,
            PolitiqueDesMotsDePasse politique, Clock horloge) {
        return new AmorcerLeCompteDExploitation(etablissements, depotComptes, politique, horloge);
    }

    @Bean
    public OuvrirUnAdministrateurDEtablissement ouvrirUnAdministrateurDEtablissement(
            DepotEtablissements etablissements, DepotComptes depotComptes,
            PolitiqueDesMotsDePasse politique, Clock horloge) {
        return new OuvrirUnAdministrateurDEtablissement(etablissements, depotComptes, politique, horloge);
    }

    @Bean
    public ListerLesAdministrateursDUnEtablissement listerLesAdministrateursDUnEtablissement(
            DepotEtablissements etablissements, AnnuaireDesAdministrateurs annuaire) {
        return new ListerLesAdministrateursDUnEtablissement(etablissements, annuaire);
    }

    // --- Objets connectés — section 9 de l'avis.

    @Bean
    public ConnecterUnAppareil connecterUnAppareil(DepotObjetsConnectes depot,
                                                   DepotEpisodesSuivi depotEpisodes,
                                                   ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite consentementsParFinalite,
                                                   Clock horloge) {
        return new ConnecterUnAppareil(depot, depotEpisodes, consentementsParFinalite, horloge);
    }

    @Bean
    public ConsulterLeCatalogueDesAppareils consulterLeCatalogueDesAppareils() {
        return new ConsulterLeCatalogueDesAppareils();
    }

    @Bean
    public RecevoirUneTrame recevoirUneTrame(DepotObjetsConnectes depot,
                                             EnregistrerMesureRecue enregistrerMesureRecue,
                                             ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite consentementsParFinalite) {
        return new RecevoirUneTrame(depot, enregistrerMesureRecue, consentementsParFinalite);
    }

    // --- Appels audio et vidéo — section 10.6 de l'avis.

    /**
     * Émetteur des jetons d'accès au serveur média.
     *
     * <p>Le secret n'a <strong>aucune valeur par défaut</strong> : l'application refuse de démarrer
     * sans lui plutôt que de partir avec un secret connu de tous. Une valeur de repli dans le code
     * finit toujours en production.
     */
    @Bean
    public EmetteurJetonMedia emetteurJetonMedia(
            @Value("${telesoin.media.cle-api}") String cleApi,
            @Value("${telesoin.media.secret-api}") String secretApi,
            @Value("${telesoin.media.adresse}") String adresse,
            Clock horloge) {
        return new EmetteurJetonLiveKit(cleApi, secretApi, adresse, horloge);
    }

    /**
     * Relais TURN sur 443/TLS (Devis 23.5, 23.10, ADR-0048).
     *
     * <p>Sans adresse configurée, aucun relais n'est annoncé et les postes joignent le serveur média
     * par ses ports directs. Avec des adresses, le secret est exigé et une adresse TLS sur le
     * port 443 aussi : l'application refuse de démarrer plutôt que d'annoncer un relais qui ne
     * traverse pas un pare-feu limité au 443.
     */
    @Bean
    public RelaisTurn relaisTurn(@Value("${telesoin.media.relais.adresses:}") String adresses,
                                 @Value("${telesoin.media.relais.secret:}") String secret,
                                 Clock horloge) {
        return RelaisTurn.depuisConfiguration(adresses, secret, horloge);
    }

    @Bean
    public PasserUnAppel passerUnAppel(DepotAppels depotAppels,
                                       PorteeDuDossier porteeDuDossier,
                                       EmetteurJetonMedia emetteurJetonMedia,
                                       RelaisTurn relaisTurn,
                                       ConsulterLesReferentiels consulterLesReferentiels, Clock horloge) {
        return new PasserUnAppel(new PasserUnAppel.Sources(depotAppels, porteeDuDossier,
                new EmetteurJetonAvecRelais(emetteurJetonMedia, relaisTurn),
                consulterLesReferentiels), horloge);
    }

    @Bean
    public ConsulterMesAcces consulterMesAcces(DepotConsentements depotConsentements,
                                               DepotEpisodesSuivi depotEpisodes, DepotUsagers depotUsagers,
                                               ConsulterLesReferentiels consulterLesReferentiels, Clock horloge) {
        return new ConsulterMesAcces(new ConsulterMesAcces.Sources(depotConsentements, depotEpisodes, depotUsagers),
                consulterLesReferentiels, horloge);
    }

    @Bean
    public ConsulterMonCompte consulterMonCompte(DepotConsentements depotConsentements,
                                                 DepotOrganisation depotOrganisation,
                                                 ConsulterLesReferentiels consulterLesReferentiels,
                                                 Clock horloge) {
        return new ConsulterMonCompte(depotConsentements, depotOrganisation, consulterLesReferentiels, horloge);
    }
}
