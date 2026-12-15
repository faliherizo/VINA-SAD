import { Page, Route } from '@playwright/test';

import { PLAN_DE_NAVIGATION } from '../../src/app/noyau/plan-de-navigation';
import { identiteDuScenario } from './connexion';
import { modeDEmploiLivre } from './mode-d-emploi-livre';
import { simulerLesDemandes } from './demandes-simulees';
import { simulerLesHoraires } from './horaires-simules';
import { simulerLaPlanification } from './planification-simulee';
import { simulerLesServicesRendus } from './services-rendus-simules';
import { simulerLaReconciliation } from './reconciliation-simulee';
import { simulerLesLibelles } from './libelles-simules';
import { simulerLImportDeDemarrage } from './import-de-demarrage-simule';
import { simulerLesClientsExternes } from './clients-externes-simules';
import { simulerLesReglesDesTypes } from './regles-des-types-simulees';
import { simulerLExploitationAutonome } from './exploitation-autonome-simulee';
import { simulerLesTableauxDeBord } from './tableaux-de-bord-simules';
import { simulerLesCharges } from './charges-simulees';
import { simulerLeSuiviDesInterventions } from './suivi-des-interventions-simule';
import { simulerLesNotesProgressives } from './notes-progressives-simulees';
import { simulerLaContinuite } from './continuite-simulee';
import { simulerLesPiecesJointes } from './pieces-jointes-simulees';
import { simulerLesInterfaces } from './interfaces-simulees';
import { simulerLaFacturation } from './facturation-simulee';
import { simulerLesDemandesDAcces } from './demandes-d-acces-simulees';
import { simulerLaFacturationDesUsagers } from './facturation-des-usagers-simulee';
import { simulerLesDoublons } from './doublons-simules';
import { simulerLesRoutes } from './routes-simulees';
import { simulerLesPartenaires } from './partenaires-simules';
import { simulerLaFicheUsager } from './fiche-usager-simulee';
import { simulerLaMedicationEnSad } from './medication-en-sad-simulee';
import { simulerLImportRsipa } from './rsipa-simule';
import { simulerLesPlansPartages } from './plans-partages-simules';
import { simulerLaSuperAdministration } from './super-administration-simulee';
import { simulerLesConsentementsParFinalite } from './consentements-par-finalite-simule';
import { simulerLaConservation } from './conservation-simulee';
import { simulerLeSoutien } from './soutien-simule';
import { simulerLesSignatures } from './signatures-simulees';
import { simulerLesNotesDeVersion } from './notes-de-version-simulees';
import { simulerLesTravauxPlanifies } from './travaux-planifies-simules';
import { simulerLaConsignation } from './consignation-simulee';
import { simulerLaChronologieDuDossier } from './chronologie-du-dossier-simulee';
import { simulerLExportDuDossier } from './export-du-dossier-simule';
import { simulerLesPlansDIntervention } from './plans-d-intervention-simule';
import { simulerLesRapportsEtLesVues } from './rapports-et-vues-simules';
import { simulerLesCiblesDeSanteQuebec } from './cibles-simulees';
import { simulerLeSocleOrganisationnel } from './socle-organisationnel-simule';

import cohorte from '../donnees/cohorte.json' with { type: 'json' };
import dictionnaire from '../donnees/dictionnaire.json' with { type: 'json' };
import donneesModeles from '../exigences/donnees/modeles.json' with { type: 'json' };
import donneesModelesComplets from '../exigences/donnees/modeles-complets.json' with { type: 'json' };
import donneesContrats from '../exigences/donnees/contrats.json' with { type: 'json' };
import donneesEspaceDExploitation from '../donnees/espace-d-exploitation.json' with { type: 'json' };
import donneesVueDEnsemble from '../donnees/vue-d-ensemble-des-etablissements.json' with { type: 'json' };
import donneesParametres from '../exigences/donnees/parametres.json' with { type: 'json' };
import donneesRoles from '../exigences/donnees/roles.json' with { type: 'json' };
import donneesEntra from '../donnees/entra-id-ecrans.json' with { type: 'json' };
import configurationVersionnee from '../exigences/donnees/configuration-versionnee.json' with { type: 'json' };
import donneesReferentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };
import donneesModules from '../exigences/donnees/modules.json' with { type: 'json' };
import donneesCyclesDeVie from '../exigences/donnees/cycles-de-vie.json' with { type: 'json' };
import { simulerLesFormulairesEnrichis } from './formulaires-enrichis-simules';
import donneesFormulaires from '../exigences/donnees/formulaires.json' with { type: 'json' };
import donneesGouvernanceIa from '../exigences/donnees/gouvernance-ia.json' with { type: 'json' };
import donneesEvenementsDeSecurite from '../exigences/donnees/evenements-de-securite.json' with { type: 'json' };
import journal from '../exigences/donnees/journal.json' with { type: 'json' };
import journalInalterable from '../exigences/donnees/journal-inalterable.json' with { type: 'json' };
import exportDesDonnees from '../exigences/donnees/export-des-donnees.json' with { type: 'json' };
import finDeContrat from '../exigences/donnees/fin-de-contrat.json' with { type: 'json' };
import donneesNouveautes from '../exigences/donnees/nouveautes.json' with { type: 'json' };
import donneesDestruction from '../exigences/donnees/destruction.json' with { type: 'json' };
import dossierClinique from '../donnees/dossier-clinique.json' with { type: 'json' };
import dossier from '../donnees/dossier-usager.json' with { type: 'json' };
import espace from '../donnees/espace-usager.json' with { type: 'json' };
import espaceTermine from '../donnees/espace-usager-termine.json' with { type: 'json' };
import aide from '../donnees/aide.json' with { type: 'json' };
import fileAlertes from '../donnees/file-alertes.json' with { type: 'json' };
import fileVide from '../donnees/file-alertes-vide.json' with { type: 'json' };
import compteRenduImport from '../donnees/import-compte-rendu.json' with { type: 'json' };
import messages from '../donnees/messages.json' with { type: 'json' };
import monCompteIntervenant from '../donnees/mon-compte-intervenant.json' with { type: 'json' };
import monCompteUsager from '../donnees/mon-compte-usager.json' with { type: 'json' };
import parc from '../donnees/parc.json' with { type: 'json' };
import parcCompteurs from '../donnees/parc-compteurs.json' with { type: 'json' };
import protocoles from '../donnees/protocoles.json' with { type: 'json' };
import questionnaires from '../donnees/questionnaires.json' with { type: 'json' };
import rappels from '../donnees/rappels.json' with { type: 'json' };
import rapprochement from '../donnees/rapprochement-divergent.json' with { type: 'json' };
import registreUsagers from '../donnees/registre-usagers.json' with { type: 'json' };
import colonneDesEchanges from '../donnees/echanges-colonne-vide.json' with { type: 'json' };
import utilisation from '../donnees/utilisation.json' with { type: 'json' };
import volumetrie from '../donnees/volumetrie.json' with { type: 'json' };
import mesConsentements from '../donnees/mes-consentements.json' with { type: 'json' };
import representationDeLUsager from '../donnees/representation-de-l-usager.json' with { type: 'json' };

/** Le personnel de la doublure, tel que `GET /api/organisation/intervenants-connus` le propose (US-635). */
const PERSONNEL_CONNU = [
  { identifiant: 'inf.tremblay', nom: 'Julie Tremblay' },
  { identifiant: 'inf.roy', nom: 'Marc Roy' },
  { identifiant: 'dr.gagnon', nom: 'Docteur Gagnon' },
] as const;

/** Accents et casse ignorés, comme les recherches du serveur. */
const sansAccent = (texte: string): string => texte.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/**
 * Interception des appels d'API et réponse par fixtures JSON.
 *
 * <p>Les fixtures sont des fichiers, non des littéraux enfouis dans les scénarios : on les relit,
 * on les compare aux réponses réelles du serveur, et on les fait évoluer sans toucher aux tests.
 */

export const DONNEES = {
  fileAlertes,
  fileVide,
  dossier,
  espace,
  espaceTermine,
  cohorte,
  registreUsagers,
  dossierClinique,
  rapprochement,
  compteRenduImport,
  volumetrie,
  protocoles,
  questionnaires,
  parc,
  parcCompteurs,
  utilisation,
  dictionnaire,
  rappels,
  messages,
  monCompteUsager,
  monCompteIntervenant,
} as const;

/** Réponses vides des points d'entrée du lot G, pour les écrans qui ne les éprouvent pas. */
const PAGE_VIDE = { elements: [], numeroPage: 0, taillePage: 25, total: 0 };

/**
 * Deux modèles d'objets connectés, choisis pour opposer les deux cas que la section 9 distingue :
 * un appareil Bluetooth qui exige une passerelle au domicile, et un appareil cellulaire qui n'exige
 * rien de l'usager.
 */
/**
 * Appel simulé, tel que le serveur le rend : l'appel lui-même et de quoi entrer dans la salle.
 * L'adresse du serveur média est volontairement inatteignable — le scénario éprouve ce que
 * l'interface affiche, non la liaison audio, qui relève du serveur média.
 */
const APPEL_SIMULE = {
  appel: {
    identifiant: 'ap000000-0000-4000-8000-000000000001',
    usager: '11111111-1111-4111-8111-111111111111',
    // Valeur « SUIVI_PROGRAMME » du référentiel nature-d-appel (exigences/donnees/referentiels.json).
    nature: '0000000e-0000-4000-8000-000000000001',
    libelleNature: 'Suivi programmé',
    avecVideo: true,
    etat: 'OUVERT',
    libelleEtat: 'Ouvert',
    ouvertPar: 'inf.tremblay',
    ouvertA: '2026-08-18T12:00:00Z',
    termineA: null,
    participants: ['inf.tremblay'],
    dureeSecondes: null,
    alerteLiee: null,
    enregistre: false,
  },
  jeton: 'jeton-simule',
  nomDeSalle: 'appel-ap000000-0000-4000-8000-000000000001',
  adresseServeur: 'ws://127.0.0.1:1',
  expireA: '2026-08-18T12:05:00Z',
  peutPublier: true,
};

/**
 * Correspondants d'un usager : l'équipe de soins et le proche consenti, l'une connectée et l'autre
 * non — les deux états doivent être éprouvés, faute de quoi rien ne distingue la pastille.
 */
const CORRESPONDANTS_SIMULES = [
  {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Julie Tremblay',
    role: 'EQUIPE_DE_SOINS',
    libelleRole: 'Équipe de soins',
    profession: '0000002a-0000-4000-8000-000000000001', // INFIRMIERE, référentiel « profession »
    libelleProfession: 'Infirmière ou infirmier',
    avecPhoto: false,
    enLigne: true,
  },
  {
    identifiant: 'dr.gagnon',
    nomAffichage: 'Docteur Gagnon',
    role: 'EQUIPE_DE_SOINS',
    libelleRole: 'Équipe de soins',
    profession: '0000002a-0000-4000-8000-000000000002', // MEDECIN, référentiel « profession »
    libelleProfession: 'Médecin',
    avecPhoto: false,
    enLigne: false,
  },
  {
    identifiant: 'proche.demonstration',
    nomAffichage: 'Marc Tremblay',
    role: 'PROCHE_AIDANT',
    libelleRole: 'Proche aidant',
    profession: '0000002a-0000-4000-8000-000000000010', // PROCHE_AIDANT, référentiel « profession »
    libelleProfession: 'Proche aidant',
    avecPhoto: false,
    enLigne: false,
  },
];

/**
 * Une intervention déjà consignée.
 *
 * <p>La liste ne doit pas être vide : c'est elle qui porte le bouton « Rectifier », et une note
 * existante est le seul moyen d'éprouver que ce bouton n'apparaît pas à qui ne peut pas l'employer.
 */
const NOTES_SIMULEES = {
  elements: [
    {
      identifiant: 'no000000-0000-4000-8000-000000000001',
      type: 'APPEL_TELEPHONIQUE',
      libelleType: 'Appel téléphonique',
      resume: 'Appel de suivi hebdomadaire',
      dureeMinutes: 12,
      consigneeA: '2026-08-17T14:00:00Z',
      consigneePar: 'inf.tremblay',
      noteRectifiee: null,
      motifRectification: null,
      // Devis 4.6, 4.7 (ADR-0039) : ni tardive ni complétée, motif de correction exigé par défaut.
      tardive: false,
      delaiDeConsignationMinutes: 0,
      motifDeCorrectionExige: true,
      addenda: [],
    },
  ],
  numeroPage: 0,
  taillePage: 25,
  total: 1,
};

/** Profil de la personne connectée, sans photo : le cas ordinaire d'un compte neuf. */
const PROFIL_SIMULE = {
  identifiant: 'inf.tremblay',
  nomAffichage: 'Julie Tremblay',
  profession: '0000002a-0000-4000-8000-000000000001', // INFIRMIERE, référentiel « profession »
  libelleProfession: 'Infirmière ou infirmier',
  precisionProfession: null,
  avecPhoto: false,
  modifieA: '2026-08-10T12:00:00Z',
};

/** Une personne accompagnée par un proche aidant, avec un droit de saisie mais pas de notification. */
const MES_ACCES_SIMULES = [
  {
    usager: '11111111-1111-4111-8111-111111111111',
    nomUsager: 'Tremblay, Louise',
    etablissement: 'SQ-CN',
    typeDeLien: '0000004a-0000-4000-8000-000000000001', // PROCHE_AIDANT, référentiel « type-de-beneficiaire »
    libelleLien: 'Proche aidant',
    peutSaisir: true,
    recoitDesNotifications: false,
    suiviOuvert: true,
    codeProtocole: 'MPOC',
    consentementDepuis: '2026-08-08T12:00:00Z',
  },
];

/** Session par défaut : une intervenante, comme la majorité des scénarios. */
const SESSION_SIMULEE = {
  identifiant: 'inf.tremblay',
  nomAffichage: 'Julie Tremblay, infirmière',
  etablissement: 'SQ-CN',
  nomEtablissement: 'Santé Québec Capitale-Nationale',
  roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
  motDePasseAChanger: false,
};

const MODELES_SIMULES = [
  {
    code: 'BLE-OXYMETRE-GENERIQUE',
    fabricant: 'Conforme au profil Bluetooth SIG',
    modele: 'Oxymètre Pulse Oximeter Profile 1.0',
    famille: 'OXYMETRE',
    libelleFamille: 'Oxymètre de pouls',
    statutCommercial: 'Commercialisé',
    homologationSanteCanada: 'À confirmer auprès du fabricant avant tout déploiement clinique',
    parametresRecueillis: ['SATURATION_OXYGENE', 'FREQUENCE_CARDIAQUE'],
    precision: '± 2 % de saturation entre 70 % et 100 %',
    frequenceHeures: 12,
    protocole: 'BLE_GATT',
    libelleProtocole: 'Bluetooth Low Energy — profils de santé GATT',
    format: 'GATT_BINAIRE',
    libelleFormat: 'Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)',
    connectivite: 'Bluetooth Low Energy ; passerelle ou téléphone à proximité',
    exigeUnePasserelle: true,
    fonctionneHorsConnexion: true,
    mesuresMemorisees: 100,
    autonomieJours: 180,
    appariement: 'Appairage à la première mesure',
    consommables: 'Deux piles AAA',
    installation: 'Aucune',
    entretien: 'Nettoyage du capteur optique',
    desinfection: 'Lingette désinfectante',
    dureeDeVieJours: 1095,
    miseAJourMicrologiciel: 'Par la passerelle',
    cybersecurite: 'Appairage chiffré',
    optionSansTelephone: 'Exige une passerelle cellulaire fournie par l’établissement',
    convientSansTelephone: false,
  },
  {
    code: 'CELL-PILULIER-JSON',
    fabricant: 'Fabricant de pilulier connecté',
    modele: 'Pilulier cellulaire à compartiments',
    famille: 'PILULIER',
    libelleFamille: 'Pilulier intelligent',
    statutCommercial: 'Commercialisé',
    homologationSanteCanada: 'À confirmer auprès du fabricant avant tout déploiement clinique',
    parametresRecueillis: ['PRISE_MEDICAMENT'],
    precision: 'Détecte l’ouverture d’un compartiment, non l’ingestion',
    frequenceHeures: 6,
    protocole: 'MQTT_CELLULAIRE',
    libelleProtocole: 'MQTT sur LTE-M ou NB-IoT',
    format: 'JSON_FABRICANT',
    libelleFormat: 'JSON du fabricant, avec table de correspondance',
    connectivite: 'LTE-M ou NB-IoT ; carte SIM intégrée',
    exigeUnePasserelle: false,
    fonctionneHorsConnexion: true,
    mesuresMemorisees: 200,
    autonomieJours: 60,
    appariement: 'Provisionnement de la carte SIM avant livraison',
    consommables: 'Aucun consommable',
    installation: 'Remplissage initial par l’équipe clinique',
    entretien: 'Recharge hebdomadaire',
    desinfection: 'Compartiments lavables',
    dureeDeVieJours: 1095,
    miseAJourMicrologiciel: 'Par voie cellulaire',
    cybersecurite: 'TLS mutuel entre l’appareil et le courtier MQTT',
    optionSansTelephone: 'Convient : cellulaire intégré, aucun téléphone ni Wi-Fi requis',
    convientSansTelephone: true,
  },
];


/** L'usagère de démonstration, celle que tous les jeux d'essai désignent. */
const USAGER_SIMULE = '11111111-1111-4111-8111-111111111111';

/**
 * Dossier de santé simulé.
 *
 * <p>Choisi pour que chaque volet ait de quoi être éprouvé : un problème actif et un résolu, une
 * allergie potentiellement fatale et une modérée, un traitement actif et un arrêté, une consultation
 * close avec son contexte figé et une encore en cours. Un jeu où tout est au même état ne mettrait
 * à l'épreuve ni les tris, ni les états vides, ni les libellés de statut.
 */
const DOSSIER_DE_SANTE_SIMULE = {
  problemes: [
    {
      identifiant: 'p1',
      libelle: 'Maladie pulmonaire obstructive chronique',
      systemeDeCodage: 'CIM-10',
      code: 'J44',
      constateA: '2025-06-01T12:00:00Z',
      statut: 'ACTIF',
      statutLibelle: 'Actif',
      precision: 'Stade GOLD 3.',
      consignePar: 'inf.tremblay',
      consigneA: '2026-07-20T12:00:00Z',
      actif: true,
    },
    {
      identifiant: 'p2',
      libelle: 'Pneumonie acquise en communauté',
      systemeDeCodage: 'CIM-10',
      code: 'J18',
      constateA: '2026-04-01T12:00:00Z',
      statut: 'RESOLU',
      statutLibelle: 'Résolu',
      resoluA: '2026-04-20T12:00:00Z',
      resoluPar: 'dr.gagnon',
      consignePar: 'inf.tremblay',
      consigneA: '2026-04-02T12:00:00Z',
      actif: false,
    },
  ],
  allergies: {
    statut: {
      etat: 'DOCUMENTE',
      libelle: 'Allergies documentées',
      questionPosee: true,
      declareA: '2026-07-20T12:00:00Z',
      declarePar: 'inf.tremblay',
    },
    allergies: [
      {
        identifiant: 'a1',
        substance: 'Pénicilline',
        categorie: '0000001b-0000-4000-8000-000000000001',
        categorieLibelle: 'Médicament',
        criticite: '0000001c-0000-4000-8000-000000000004',
        criticiteLibelle: 'Potentiellement fatale',
        gravite: 4,
        reaction: 'Œdème de Quincke en 2019.',
        statut: 'CONFIRMEE',
        statutLibelle: 'Confirmée',
        opposable: true,
        consigneeA: '2026-07-20T12:00:00Z',
        consigneePar: 'inf.tremblay',
      },
      {
        identifiant: 'a2',
        substance: 'Arachide',
        categorie: '0000001b-0000-4000-8000-000000000002',
        categorieLibelle: 'Aliment',
        criticite: '0000001c-0000-4000-8000-000000000002',
        criticiteLibelle: 'Modérée',
        gravite: 2,
        reaction: 'Urticaire.',
        statut: 'CONFIRMEE',
        statutLibelle: 'Confirmée',
        opposable: true,
        consigneeA: '2026-07-20T12:00:00Z',
        consigneePar: 'inf.tremblay',
      },
    ],
  },
  medication: [
    {
      identifiant: 'm1',
      codeProduit: '02334456',
      denomination: 'Tiotropium 18 µg, inhalateur',
      posologie: '1 inhalation le matin',
      voie: '0000000b-0000-4000-8000-000000000002',
      voieLibelle: 'Voie inhalée',
      source: '0000001a-0000-4000-8000-000000000001',
      sourceLibelle: 'Prescription',
      prescripteur: 'Dre Gagnon',
      debutA: '2024-09-01T12:00:00Z',
      active: true,
      derogee: false,
      consigneeA: '2026-07-20T12:00:00Z',
      consigneePar: 'inf.tremblay',
    },
    {
      identifiant: 'm2',
      codeProduit: '02245678',
      denomination: 'Metoprolol 50 mg, comprimé',
      posologie: '1 comprimé deux fois par jour',
      voie: '0000000b-0000-4000-8000-000000000001',
      voieLibelle: 'Voie orale',
      source: '0000001a-0000-4000-8000-000000000001',
      sourceLibelle: 'Prescription',
      prescripteur: 'Dre Gagnon',
      debutA: '2025-01-15T12:00:00Z',
      finA: '2026-06-15T12:00:00Z',
      motifDArret: 'Bradycardie symptomatique à 44/min.',
      arreteePar: 'dr.gagnon',
      active: false,
      derogee: false,
      consigneeA: '2026-07-20T12:00:00Z',
      consigneePar: 'inf.tremblay',
    },
  ],
  consultations: [
    {
      identifiant: 'c1',
      type: '0000000c-0000-4000-8000-000000000001',
      typeLibelle: 'Téléconsultation',
      motif: 'Essoufflement croissant depuis trois jours',
      realiseeA: '2026-08-15T14:00:00Z',
      consigneeA: '2026-08-15T14:30:00Z',
      auteur: 'inf.tremblay',
      signesVitaux: {
        lignes: [
          'Température : 37.8 °C (axillaire)',
          'Tension artérielle : 138/82 mm Hg',
          'Saturation en oxygène : 89 %',
        ],
      },
      referentielCode: 'MPOC-EXACERB',
      referentielTitre: 'Exacerbation de MPOC',
      referentielVersion: 4,
      statut: 'CLOSE',
      statutLibelle: 'Close',
      constat: 'Exacerbation légère ; expectorations claires, apyrétique.',
      niveauDUrgence: '0000001d-0000-4000-8000-000000000003',
      niveauDUrgenceLibelle: 'Consultation dans les 24 heures',
      suite: 'Visite à domicile le lendemain matin.',
      closeA: '2026-08-15T14:30:00Z',
      problemesFiges: ['Maladie pulmonaire obstructive chronique (CIM-10 J44)'],
      medicationFigee: ['Tiotropium 18 µg — 1 inhalation le matin'],
      allergiesFigees: ['Pénicilline — potentiellement fatale'],
      faitFoi: true,
    },
    {
      identifiant: 'c2',
      type: '0000000c-0000-4000-8000-000000000002',
      typeLibelle: 'Appel de suivi',
      motif: "Suivi de l'exacerbation",
      realiseeA: '2026-08-19T10:00:00Z',
      consigneeA: '2026-08-19T10:05:00Z',
      auteur: 'inf.tremblay',
      signesVitaux: { lignes: ['Saturation en oxygène : 92 %'] },
      statut: 'EN_COURS',
      statutLibelle: 'En cours',
      problemesFiges: [],
      medicationFigee: [],
      allergiesFigees: [],
      faitFoi: false,
    },
  ],
};

const CHRONOLOGIE_SIMULEE = [
  {
    identifiant: 'c2',
    nature: 'CONSULTATION',
    natureLibelle: 'Consultation',
    titre: "Appel de suivi — Suivi de l'exacerbation",
    detail: 'En cours',
    survenueA: '2026-08-19T10:00:00Z',
    saisieA: '2026-08-19T10:05:00Z',
    auteur: 'inf.tremblay',
  },
  {
    identifiant: 'mes1',
    nature: 'MESURE',
    natureLibelle: 'Mesure',
    titre: 'Saturation en oxygène',
    detail: '89 %',
    survenueA: '2026-08-15T13:00:00Z',
    saisieA: '2026-08-17T09:00:00Z',
    auteur: 'Transmission automatique',
  },
  {
    identifiant: 'p1',
    nature: 'PROBLEME',
    natureLibelle: 'Problème de santé',
    titre: 'Maladie pulmonaire obstructive chronique',
    detail: 'Actif',
    survenueA: '2025-06-01T12:00:00Z',
    saisieA: '2026-07-20T12:00:00Z',
    auteur: 'inf.tremblay',
  },
];

const PRODUITS_SIMULES = [
  {
    code: '02245678',
    libelle: 'Metoprolol 50 mg, comprimé',
    nomGenerique: 'Métoprolol tartrate',
    actif: true,
  },
  {
    code: '02556677',
    libelle: 'Metformine 500 mg, comprimé',
    nomGenerique: 'Chlorhydrate de metformine',
    actif: true,
  },
];

const SYNTHESE_SIMULEE = {
  identifiant: 's1',
  usager: USAGER_SIMULE,
  declencheur: "Demande d'une personne soignante",
  redigeeA: '2026-08-19T11:00:00Z',
  fenetreDebut: '2026-08-05T11:00:00Z',
  fenetreFin: '2026-08-19T11:00:00Z',
  sourcesLues: 12,
  niveau: 'A_EVALUER',
  niveauLibelle: 'À évaluer',
  resume:
    'Sur 14 jours, 12 données lues — hors seuil : Saturation en oxygène, 1 alerte du protocole. '
    + 'Lecture produite par application de règles, à confirmer par examen clinique.',
  observations: [
    {
      sujet: 'Saturation en oxygène',
      constat: '3 relevé(s) hors du seuil du protocole sur la période',
      appui: '89 % le 2026-08-15 ; 88 % le 2026-08-16 — seuil applicable : au moins 92',
    },
  ],
  pistes: [
    {
      intitule: "Piste d'exacerbation respiratoire",
      raisonnement:
        'Des relevés de saturation sous le plancher du protocole coïncident avec un essoufflement '
        + 'déclaré au questionnaire sur la même période.',
      certitude: 'Piste faible',
      elementsAVerifier: ['auscultation pulmonaire', 'température corporelle'],
    },
  ],
  recommandations: [
    {
      libelle: 'Joindre la personne pour évaluation clinique',
      delaiEnHeures: 4,
      justification: 'écarts répétés au seuil du protocole sur la période',
    },
  ],
  signature: 'Règles locales VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc',
  etat: 'En attente de revue',
  statuee: false,
  opposable: false,
  perimee: false,
};

const CONSENTEMENT_SIMULE = {
  usager: USAGER_SIMULE,
  sollicite: true,
  accorde: true,
  autoriseLeRedacteurDistant: false,
  decideA: '2026-07-20T12:00:00Z',
  recueilliPar: 'inf.tremblay',
  note: 'Explication donnée au domicile.',
  redacteurConfigure: 'Règles locales VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc',
  redacteurTransmetHorsDuParc: false,
  redacteurFondeSurUnModele: false,
  lectureActuellementPossible: true,
};

const ORGANISATION_SIMULEE = {
  territoires: [
    { code: 'CN-EST', libelle: 'Capitale-Nationale Est', pointsDeService: 2 },
    { code: 'CN-OUEST', libelle: 'Capitale-Nationale Ouest', pointsDeService: 1 },
  ],
  pointsDeService: [
    {
      code: 'PS-CHARLESBOURG',
      codeTerritoire: 'CN-EST',
      libelle: 'CLSC de Charlesbourg',
      adresse: '1000, boulevard Henri-Bourassa',
      equipes: 2,
    },
  ],
  equipes: [
    {
      identifiant: 'e1',
      codePointDeService: 'PS-CHARLESBOURG',
      libelle: 'Équipe de télésuivi A',
      membres: ['inf.tremblay', 'dr.gagnon'],
      active: true,
    },
    {
      identifiant: 'e2',
      codePointDeService: 'PS-CHARLESBOURG',
      libelle: 'Équipe de nuit (dissoute)',
      membres: [],
      active: false,
    },
  ],
};

/** L'ouverture seule d'une tâche : un historique complet et minimal (DYN-08). */
const HISTORIQUE_PAR_DEFAUT = {
  complet: true,
  transitions: [
    {
      nature: 'OUVERTURE',
      intervenantAvant: null,
      intervenantApres: null,
      de: null,
      libelleDe: null,
      vers: 'A_FAIRE',
      libelleVers: 'À faire',
      transition: null,
      libelleTransition: null,
      versionDuCycle: 1,
      auteur: 'inf.tremblay',
      survenueA: '2026-08-18T09:00:00Z',
      motif: null,
    },
  ],
};

interface Options {
  readonly file?: unknown;
  readonly dossier?: unknown;
  readonly espace?: unknown;
  readonly rappels?: unknown;
  readonly cohorte?: unknown;
  readonly questionnaires?: unknown;
  readonly provenances?: unknown;
  readonly notes?: unknown;
  /** Types de note permis (Devis 4.1); à défaut, tous les types actifs du référentiel. */
  readonly typesPermis?: unknown;
  /** Volets du dossier de santé permis (US-452); par défaut, tous. */
  readonly voletsPermis?: unknown;
  /** Registre des clés avec un sel de pseudonymisation déjà généré (ADR-0101). */
  readonly selDePseudonymisation?: boolean;
  readonly taches?: unknown;
  /** Historique rendu pour toute tâche (DYN-08); à défaut, l'ouverture seule. */
  readonly historiqueTache?: unknown;
  readonly modeles?: unknown;
  readonly appairages?: unknown;
  readonly appelsOuverts?: unknown;
  readonly correspondants?: unknown;
  readonly mesAcces?: unknown;
  readonly monCompte?: unknown;
  readonly profil?: unknown;
  /** Force une réponse d'erreur sur les écritures, pour éprouver les chemins dégradés. */
  readonly ecritureEnEchec?: boolean;
  /** Session rendue par l'ouverture ; à défaut, celle d'une intervenante. */
  readonly session?: unknown;
  /** Refuse l'ouverture de session, pour éprouver le chemin du mot de passe incorrect. */
  readonly sessionRefusee?: boolean;
  /**
   * Fournisseurs d'identités offerts par le serveur, un par établissement qui l'a activé (ADR-0025).
   *
   * <p>Aucun par défaut, comme en production : sans configuration, l'écran de connexion n'affiche
   * aucun bouton. Un double qui en offrirait d'office ferait passer pour éprouvé un chemin que
   * l'établissement n'aurait pas activé.
   */
  readonly federation?: readonly { readonly etablissement: string; readonly libelle: string }[];
  /**
   * Établissements qui offrent l'identité numérique citoyenne (US-649, ADR-0264). Aucun par défaut, comme en
   * production : l'identité numérique est désactivée tant que l'exploitation ne l'a pas déclarée et offerte.
   */
  readonly identiteNumerique?: readonly { readonly etablissement: string; readonly libelle: string }[];
  /**
   * Écrans que le serveur déclare fermés — module inactif pour l'établissement (US-105).
   *
   * <p>Par défaut aucun : tous les modules sont actifs, comme dans l'établissement de démonstration,
   * et seul le filtre par rôle de l'interface s'applique.
   */
  readonly ecransFermes?: readonly string[];
  /**
   * Écrans que le serveur ouvre au compte par permission, sans qu'aucun de ses rôles codés ne les
   * ouvre — un rôle personnalisé (DYN-09, incrément 2).
   */
  readonly ecransParPermission?: readonly string[];
  /**
   * Modules que l'établissement n'offre pas (FONC-T06) : absents de « /api/navigation/modules ».
   *
   * <p>Par défaut aucun. Les écrans de ces modules ne sont pas fermés pour autant : un scénario de
   * sous-partie éteint un module <em>sans écran</em> dans l'écran qui l'héberge, et ce sont les
   * appels de la sous-partie qu'il vérifie absents.
   */
  readonly modulesInactifs?: readonly string[];
  /**
   * Fonctionnalités que l'exploitation a retirées à l'établissement (US-567, ADR-0167), par exemple
   * « communication.messagerieUsager » : absentes de « /api/navigation/modules », comme une fonctionnalité dont le
   * module est inactif.
   */
  readonly fonctionnalitesRetirees?: readonly string[];
  /**
   * Décision d'aide automatisée rendue au dossier et à l'espace de l'usager; à défaut, un consentement
   * accordé sous un rédacteur à règles. FONC-S13 : un modèle sans autorisation se simule ici.
   */
  readonly consentementAide?: unknown;
}

/** Modules que la version déclare (ConfigurationModules), socle compris. */
const MODULES_DECLARES: readonly string[] = [
  'plateforme', 'referentiel', 'identite', 'modele', 'organisation', 'usager', 'questionnaires', 'prise-en-charge',
  'telesurveillance', 'dossier-sante', 'education', 'espace-usager', 'objets-connectes',
  'communication', 'rapports', 'ia-assistance', 'demandes', 'conservation', 'horaires', 'planification',
  'services-rendus', 'charges', 'partenaires',
];

/** Fonctionnalités retirables que les modules déclarent (US-567), offertes par défaut. */
const FONCTIONNALITES_DECLAREES: readonly string[] = [
  'communication.messagerieUsager', 'rapports.activiteClinique', 'rapports.adhesion', 'rapports.alertes',
  'rapports.delaisDesDemandes', 'rapports.usagersEnAttentePremierService', 'rapports.dureeAttentePremierService',
  'rapports.parc', 'rapports.utilisation',
];

/**
 * Écrans que le serveur déclare (ConfigurationNavigation).
 *
 * <p>DYN-09, incrément 2 : l'interface suit désormais la réponse du serveur, qui tient compte des
 * rôles et des permissions. Le double refait donc le filtre par rôle — d'après le plan même de
 * l'interface, qui recopie ceux du serveur — et ajoute les écrans qu'un scénario déclare ouverts
 * par permission (rôle personnalisé).
 */
const ECRANS_WEB: readonly string[] = [
  '/mon-suivi', '/mes-acces', '/messagerie', '/echanges', '/tableau-bord', '/cohorte', '/registre-usagers',
  '/interpretations', '/taches', '/protocoles', '/horaire-des-rappels', '/organisation',
  '/questionnaires', '/parc', '/objets-connectes', '/integration', '/console-objets',
  '/utilisation', '/rapports', '/extraction', '/administration', '/journal', '/parametres', '/cycles-de-vie', '/donnees', '/gouvernance-ia', '/evenements-de-securite', '/roles', '/referentiels', '/exploitation',
  '/exploitation/modules', '/exploitation/modeles-de-parametrage', '/exploitation/evenements-de-securite',
  '/exploitation/incidents', '/exploitation/tentatives-sur-compte-inconnu', '/exploitation/journal', '/exploitation/vue-d-ensemble', '/exploitation/facturation-des-usagers', '/exploitation/billetterie', '/demandes-de-soutien',
  '/nouveautes', '/destructions', '/exploitation/destructions', '/rattachements', '/parametres-locaux',
  '/consentements', '/demandes', '/listes-d-attente', '/plans-d-intervention', '/conservation',
  '/mon-horaire', '/disponibilites-de-l-equipe', '/horaires', '/agenda', '/continuite', '/routes', '/interfaces', '/changements-de-situation', '/faits-iclsc', '/factures-des-prestataires', '/formats-de-factures', '/doublons-d-usagers', '/demandes-d-acces-au-portail', '/imports-rsipa', '/lancement-contextuel', '/services-rendus', '/suivi-des-interventions', '/charge-de-travail', '/charges-de-cas',
  '/partenaires', '/mandats-partenaires', '/portail-partenaire',
  '/dictionnaire-de-donnees', '/dictionnaire-des-interventions',
  '/soutien', '/exploitation/soutien',
  '/signatures', '/signatures/regles', '/parametrage/types-de-plan',
  '/exploitation/notes-de-version', '/exploitation/travaux-planifies', '/exploitation/jours-feries', '/regles-de-consignation', '/libelles-de-l-interface', '/clients-externes', '/regles-des-types-de-partenaires', '/import-de-demarrage',
  '/constructeur-de-rapports', '/exploitation/lecture-analytique', '/tableaux-de-bord', '/super-administration', '/facturation-des-usagers',
];
const ONGLETS_MOBILES: readonly string[] = ['taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];

/** Écrans web qu'ouvrent ces rôles d'après le plan; tous, si l'identité n'est pas connue. */
function ecransDesRoles(roles: readonly string[] | null): readonly string[] {
  if (roles === null) {
    return ECRANS_WEB;
  }
  const entrees = PLAN_DE_NAVIGATION.flatMap((groupe) => groupe.entrees);
  return ECRANS_WEB.filter((chemin) =>
    entrees.some((entree) => entree.chemin === chemin && entree.roles.some((role) => roles.includes(role))),
  );
}

/** Une requête qui demande l'anglais (« Accept-Language »). */
function enAnglais(route: Route): boolean {
  return (route.request().headers()['accept-language'] ?? '').toLowerCase().startsWith('en');
}

export async function simulerLApi(page: Page, options: Options = {}): Promise<void> {
  // Rôles de la session ouverte par l'écran de connexion, quand le scénario n'en injecte pas.
  let rolesDeLaSession: readonly string[] | null = null;

  // ------------------------------------------------------------------ Navigation (US-105)
  await page.route('**/api/navigation**', async (route) => {
    const surface = new URL(route.request().url()).searchParams.get('surface') ?? 'WEB';
    const fermes = new Set(options.ecransFermes ?? []);
    const roles = identiteDuScenario()?.roles ?? rolesDeLaSession;
    const web = new Set([...ecransDesRoles(roles), ...(options.ecransParPermission ?? [])]);
    const ecrans = (surface === 'MOBILE' ? ONGLETS_MOBILES : [...web]).filter((chemin) => !fermes.has(chemin));
    await route.fulfill({ json: ecrans.map((chemin) => ({ chemin, module: 'simule' })) });
  });

  // FONC-T06 — modules offerts. Déclarée après la navigation, dont le motif la couvre : elle la remplace.
  await page.route('**/api/navigation/modules', async (route) => {
    const inactifs = new Set(options.modulesInactifs ?? []);
    const retirees = new Set(options.fonctionnalitesRetirees ?? []);
    const fonctionnalites = FONCTIONNALITES_DECLAREES.filter((cle) =>
      !retirees.has(cle) && !inactifs.has(cle.slice(0, cle.indexOf('.'))));
    await route.fulfill({ json: [...MODULES_DECLARES.filter((module) => !inactifs.has(module)), ...fonctionnalites] });
  });

  // ------------------------------------------------------------------ Échanges (ADR-0182)
  // La barre relève chaque minute les non-lus des échanges entre intervenants (US-580), sur tout écran : une
  // colonne vide par défaut. Le scénario des échanges déclare la sienne après, qui la remplace.
  await page.route('**/api/echanges', async (route) => {
    await route.fulfill({ json: colonneDesEchanges });
  });

  // ------------------------------------------------------------------ Mode d'emploi
  await page.route('**/api/aide', async (route) => {
    await route.fulfill({ json: aide as object });
  });

  /*
   * Le guide répond depuis la fixture, sans modèle ni serveur.
   *
   * Ce qui est éprouvé de bout en bout est l'écran — la question part, la réponse s'affiche, la
   * source est citée. La règle de refus clinique, elle, est éprouvée là où elle vit : dans le
   * contrat du port, rejoué contre chaque implantation.
   */
  await page.route('**/api/aide/questions', async (route) => {
    const demande = route.request().postDataJSON() as { question: string };
    const clinique = /grave|dois-je|dose|symptôme|essouffl/i.test(demande.question);
    await route.fulfill({
      json: clinique
        ? {
            texte: "Je réponds sur l'usage de l'application, non sur le soin.",
            sources: [],
            issue: 'HORS_SUJET_CLINIQUE',
            signature: 'Guide local VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc',
          }
        : {
            texte: aide[0].contenu,
            sources: [aide[0].titre],
            issue: 'EXPLIQUEE',
            signature: 'Guide local VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc',
          },
    });
  });

  await page.route('**/api/tableau-bord/alertes**', async (route) => {
    await route.fulfill({ json: (options.file ?? fileAlertes) as object });
  });

  await page.route('**/api/tableau-bord/cohorte**', async (route) => {
    await route.fulfill({ json: (options.cohorte ?? cohorte) as object });
  });

  // US-635 : le personnel proposé aux écrans d'administration, et les usagers du registre proposés à la planification.
  await page.route('**/api/organisation/intervenants-connus?*', async (route) => {
    const saisie = sansAccent(new URL(route.request().url()).searchParams.get('saisie') ?? '').trim();
    await route.fulfill({
      json: saisie.length < 3 ? [] : PERSONNEL_CONNU.filter((compte) => sansAccent(`${compte.nom} ${compte.identifiant}`).includes(saisie)),
    });
  });
  await page.route('**/api/registre-usagers/recherche/suggestions?*', async (route) => {
    const saisie = sansAccent(new URL(route.request().url()).searchParams.get('saisie') ?? '').trim();
    const lignes = ((options.cohorte ?? cohorte) as { elements: { usager: string; nomAffichage: string | null }[] }).elements;
    await route.fulfill({
      json: saisie.length < 3 ? [] : lignes
        .filter((ligne) => sansAccent(ligne.nomAffichage ?? '').includes(saisie))
        .slice(0, 10)
        .map((ligne) => ({ identifiant: ligne.usager, nomAffichage: ligne.nomAffichage, namFormate: null,
          dateDeNaissance: null, numeroDeDossier: null, adresse: null })),
    });
  });

  // US-635 : les suggestions du sélecteur d'usager — trois caractères au moins, dix au plus, comme le serveur.
  await page.route('**/api/tableau-bord/cohorte/suggestions?*', async (route) => {
    const saisie = sansAccent(new URL(route.request().url()).searchParams.get('saisie') ?? '').trim();
    const lignes = ((options.cohorte ?? cohorte) as { elements: { usager: string; nomAffichage: string | null }[] }).elements;
    await route.fulfill({
      json: saisie.length < 3 ? [] : lignes
        .filter((ligne) => sansAccent(`${ligne.nomAffichage ?? ''} ${ligne.usager}`).includes(saisie))
        .slice(0, 10),
    });
  });

  await page.route('**/api/tableau-bord/volumetrie', async (route) => {
    await route.fulfill({ json: volumetrie as object });
  });

  /*
   * Session : refusée.
   *
   * Les scénarios injectent leur identité dans le stockage local et le serveur d'essai les
   * authentifie par en-têtes ; aucune session n'est ouverte côté serveur. La sonde du démarrage
   * doit donc recevoir un refus, comme en développement — et non traverser jusqu'au serveur, qui
   * répondrait autre chose.
   */
  /*
   * Second facteur : inactif par défaut, comme sur presque tous les comptes.
   *
   * Le rendre actif ici imposerait une seconde étape à six cents scénarios qui n'ont rien à voir
   * avec l'authentification. Les scénarios qui l'éprouvent déclarent leurs propres interceptions.
   */
  /* Questions de récupération : non rédigées par défaut, comme sur la plupart des comptes. */
  await page.route('**/api/questions-de-recuperation', async (route) => {
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: { definies: false, nombre: 0 } });
      return;
    }
    await route.fulfill({ status: 200, body: '' });
  });

  await page.route('**/api/questions-de-recuperation/comptes/*', async (route) => {
    await route.fulfill({
      json: {
        identifiantCompte: 'magasin.capitale',
        enonces: ['Le nom de mon premier chien ?', 'Ma rue d’enfance ?', 'Mon plat préféré ?'],
      },
    });
  });

  await page.route('**/api/questions-de-recuperation/comptes/*/verification', async (route) => {
    const demande = route.request().postDataJSON() as { reponses: string[] };
    // Le double tranche sur une valeur convenue : ce que le scénario éprouve est l'écran, non
    // l'algorithme de comparaison, qui est vérifié là où il vit.
    await route.fulfill({ json: { concordent: demande.reponses[0]?.toLowerCase() === 'filou' } });
  });

  await page.route('**/api/second-facteur', async (route) => {
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: { configure: false, actif: false, codesDeSecoursRestants: 0 } });
      return;
    }
    if (route.request().method() === 'POST') {
      await route.fulfill({
        json: {
          secret: 'JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP',
          adresseOtpauth: 'otpauth://totp/VINA:essai?secret=JBSWY3DPEHPK3PXP&issuer=VINA',
        },
      });
      return;
    }
    await route.fulfill({ status: 200, body: '' });
  });

  await page.route('**/api/second-facteur/confirmation', async (route) => {
    await route.fulfill({
      json: ['ABCDE-FGHJK', 'KLMNP-QRSTU', 'VWXYZ-23456', '78999-ABCDE',
             'FGHJK-LMNPQ', 'RSTUV-WXYZ2', '34567-89ABC', 'DEFGH-JKLMN'],
    });
  });

  await page.route('**/api/second-facteur/codes-de-secours', async (route) => {
    await route.fulfill({ json: ['NOUVE-AU001', 'NOUVE-AU002'] });
  });

  await page.route('**/api/session', async (route) => {
    // L'ouverture rend la session demandée par le scénario ; la sonde du démarrage et la fermeture
    // refusent, faute de session ouverte côté serveur.
    if (route.request().method() === 'POST') {
      if (options.sessionRefusee) {
        await route.fulfill({
          status: 401,
          json: { detail: 'Identifiant ou mot de passe incorrect.' },
        });
        return;
      }
      const session = (options.session ?? SESSION_SIMULEE) as { readonly roles?: readonly string[] };
      rolesDeLaSession = session.roles ?? null;
      await route.fulfill({ json: session as object });
      return;
    }
    /*
     * La sonde rend la session que le scénario a injectée, comme le ferait le vrai serveur.
     *
     * Elle refusait systématiquement, ce qui obligeait l'application à conserver une identité que
     * le serveur ne reconnaissait pas — un repli permissif introduit pour complaire au double
     * d'essai, et dont le prix se payait en exploitation : après expiration, un rechargement
     * rouvrait l'application comme si l'on était connecté, puis tout échouait.
     *
     * Un double qui ment sur un point finit toujours par faire écrire dans le code une tolérance
     * qui n'a de sens que pour lui.
     */
    /*
     * La page fait foi ; l'identité retenue par la bibliothèque n'est qu'un filet.
     *
     * Se fier à la seule variable de module fut une faute : elle survit d'un scénario au suivant
     * dans un même ouvrier, si bien qu'un scénario n'appelant pas « seConnecter » héritait de
     * l'identité du précédent. Vingt-trois scénarios en sont morts, sur des écrans qui n'avaient
     * rien à voir.
     *
     * Lire le stockage de la page est exact, mais échoue pendant une navigation — le contexte
     * d'exécution est alors détruit, et c'est justement quand part la sonde au rechargement. Les
     * deux ensemble : la page quand elle répond, le filet quand elle est en train de changer.
     */
    let identite: unknown = null;
    try {
      const brut = await page.evaluate(() => {
        try {
          return window.sessionStorage.getItem('telesoin.session');
        } catch {
          return null;
        }
      });
      identite = brut ? (JSON.parse(brut) as unknown) : null;
    } catch {
      identite = identiteDuScenario();
    }

    if (route.request().method() === 'GET' && identite) {
      await route.fulfill({ json: { ...(identite as object), motDePasseAChanger: false } });
      return;
    }
    await route.fulfill({ status: 401, json: { detail: 'Aucune session.' } });
  });

  // ------------------------------------------------------------------ Fédération
  await page.route('**/api/session/federation', async (route) => {
    await route.fulfill({
      json: (options.federation ?? []) as object,
    });
  });

  // US-649 (ADR-0264) — identité numérique des usagers et des proches; l'adresse rendue reste dans le double.
  await page.route('**/api/session/identite-numerique', async (route) => {
    await route.fulfill({ json: (options.identiteNumerique ?? []) as object });
  });
  await page.route('**/api/session/identite-numerique/depart**', async (route) => {
    await route.fulfill({ json: { adresse: 'https://identite.exemple.invalid/autoriser?state=etat-d-essai' } });
  });

  await page.route('**/api/session/federation/depart**', async (route) => {
    // L'adresse rendue reste dans le domaine du double : un scénario qui partirait pour de bon
    // quitterait l'application, et il n'y aurait plus rien à observer.
    await route.fulfill({
      json: { adresse: 'https://fournisseur.exemple.quebec/autoriser?state=etat-d-essai' },
    });
  });

  // ------------------------------------------------------- Registre des usagers
  //
  // Les trois voies d'entrée d'une fiche partagent un préfixe. Playwright examine les
  // interceptions de la plus récente à la plus ancienne : la générique est donc déclarée
  // **en premier**, les plus précises ensuite. Dans l'ordre inverse, la générique répondait à la
  // comparaison par une page de fiches, et l'écran d'arbitrage restait vide sans qu'aucune erreur
  // ne parte — le plus difficile des défauts à voir.
  await page.route('**/api/registre-usagers**', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({ status: 201, json: registreUsagers.elements[0] as object });
      return;
    }
    await route.fulfill({ json: registreUsagers as object });
  });

  // La carte « Représentation et inaptitude » de toute fiche (US-646) : sans cette réponse, la générique lui servait une
  // page de fiches; la carte plantait au rendu, et la passe interrompue laissait vide une carte voisine (les heures
  // autorisées, fiche-usager.spec), par intermittence. Un usager majeur, apte, sans représentant.
  await page.route('**/api/registre-usagers/*/representation', async (route) => {
    const { majeur, regles, echeanceProposee } = representationDeLUsager;
    await route.fulfill({ json: { age: majeur.age, seuil: majeur.seuil, sousLeSeuil: false, inaptitude: null,
      inaptitudesLevees: [], representants: [], echeanceProposee, regles } });
  });

  await page.route('**/api/registre-usagers/dossier-clinique**', async (route) => {
    await route.fulfill({ json: dossierClinique as object });
  });

  await page.route('**/api/registre-usagers/dossier-clinique/rapatriement', async (route) => {
    await route.fulfill({ status: 201, json: registreUsagers.elements[1] as object });
  });

  await page.route('**/api/registre-usagers/dossier-clinique/*/comparaison', async (route) => {
    await route.fulfill({ json: rapprochement as object });
  });

  await page.route('**/api/registre-usagers/import', async (route) => {
    await route.fulfill({ json: compteRenduImport as object });
  });

  await page.route('**/api/registre-usagers/import/format', async (route) => {
    await route.fulfill({
      json: {
        attendues: ['nam', 'nom', 'prenom', 'dateDeNaissance', 'telephone', 'courriel'],
        exemple: 'nam;nom;prenom;dateDeNaissance;telephone;courriel',
      },
    });
  });

  await page.route('**/api/protocoles?**', async (route) => {
    await route.fulfill({ json: protocoles as object });
  });

  await page.route('**/api/parc?**', async (route) => {
    await route.fulfill({ json: parc as object });
  });

  await page.route('**/api/parc/compteurs', async (route) => {
    await route.fulfill({ json: parcCompteurs as object });
  });

  // Catalogue des rapports : vide suffit à ouvrir l'écran; les scénarios qui produisent un rapport
  // posent le leur, plus récent, donc prioritaire.
  await page.route('**/api/rapports', async (route) => {
    await route.fulfill({ json: [] });
  });

  await page.route('**/api/utilisation**', async (route) => {
    await route.fulfill({ json: utilisation as object });
  });

  /*
   * Enregistrée après la route générale, et c'est ce qui la rend atteignable : Playwright essaie
   * les interceptions de la plus récente à la plus ancienne. Sans cet ordre, le décompte des
   * licences recevrait la charge utile des indicateurs d'utilisation, et l'écran afficherait
   * « undefined » sans qu'aucune requête n'échoue.
   */
  await page.route('**/api/utilisation/licences**', async (route) => {
    await route.fulfill({
      json: {
        postesOuverts: 12,
        postesOccupes: 9,
        postesInutilises: 3,
        postesSuspendus: 2,
        joursDeReference: 30,
        definitionRetenue:
          'Un poste est ouvert lorsqu’un compte actif de l’établissement porte au moins un rôle '
          + 'professionnel ; il est occupé lorsque son titulaire s’est connecté au cours des 30 '
          + 'derniers jours. Les usagers et leurs proches n’occupent pas de licence.',
      },
    });
  });

  await page.route('**/api/extraction/dictionnaire', async (route) => {
    await route.fulfill({ json: dictionnaire as object });
  });

  // Horaire des rappels : le GET rend le défaut annoncé comme tel ; le PUT renvoie ce qui a été
  // saisi, en le marquant comme fixé — c'est cette bascule que l'écran doit refléter.
  await page.route('**/api/communication/reglage-des-rappels', async (route) => {
    if (route.request().method() === 'PUT') {
      const saisi = route.request().postDataJSON() as Record<string, unknown>;
      // Un fuseau vide suit celui de l'établissement, que le serveur rend comme fuseau effectif.
      await route.fulfill({
        json: {
          ...saisi,
          fuseau: saisi['fuseau'] || 'America/Toronto',
          fuseauImpose: Boolean(saisi['fuseau']),
          parDefaut: false,
        },
      });
      return;
    }
    await route.fulfill({
      json: {
        debutDeLaJournee: '08:00',
        finDeLaJournee: '20:00',
        avanceEnMinutes: 240,
        graceEnMinutes: 360,
        fuseau: 'America/Toronto',
        fuseauImpose: false,
        parDefaut: true,
      },
    });
  });

  /*
   * Assistant conversationnel : deux réponses selon la question.
   *
   * Le tri est ce qui compte à l'écran — une question d'horaire reçoit une réponse sourcée, une
   * question de santé une orientation avec son message déjà rédigé. Rendre toujours la même
   * réponse ferait passer les deux scénarios sans distinguer ce qui les sépare.
   */
  await page.route('**/api/assistant/usagers/*/questions', async (route) => {
    const posee = (route.request().postDataJSON() as { question?: string }).question ?? '';
    if (/essouffl|douleur|mal|sant/i.test(posee)) {
      await route.fulfill({
        json: {
          texte: "Cette question demande l'avis de votre équipe de soins.",
          sources: [],
          orienteVersLEquipe: true,
          motifDOrientation: 'la question porte sur votre état de santé',
          messageProposeALEquipe: posee,
          signature: 'Assistant local VINA TÉLÉSOIN v1',
        },
      });
      return;
    }
    await route.fulfill({
      json: {
        texte: 'Votre prochaine mesure de saturation est attendue à 8 h.',
        sources: ['vos mesures attendues'],
        orienteVersLEquipe: false,
        motifDOrientation: null,
        messageProposeALEquipe: null,
        signature: 'Assistant local VINA TÉLÉSOIN v1',
      },
    });
  });

  await page.route('**/api/communication/usagers/*/rappels', async (route) => {
    await route.fulfill({ json: (options.rappels ?? rappels) as object });
  });

  // Un message affiché est lu : la lecture consignée se relit, comme au serveur — sans quoi l'écran, qui relit le fil
  // après chaque lecture, le trouverait encore non lu et le consignerait sans fin.
  const lus = new Set<string>();
  await page.route('**/api/communication/usagers/*/messages**', async (route) => {
    if (route.request().method() !== 'GET') {
      await repondreALEcriture(route, options, 'Message envoyé.');
      return;
    }
    await route.fulfill({ json: { ...messages, elements: messages.elements.map((message) =>
      lus.has(message.identifiant) ? { ...message, lu: true } : message) } });
  });
  await page.route('**/api/communication/messages/*/lecture', async (route) => {
    lus.add(new URL(route.request().url()).pathname.split('/').at(-2) ?? '');
    await route.fulfill({ status: 204 });
  });

  // Lot G : les écrans en dépendent, sans que ce soit l'objet des scénarios ci-dessous. Une
  // réponse vide vaut mieux qu'une absence de route — une requête non interceptée atteindrait le
  // vrai serveur et rendrait le scénario dépendant de son état.
  // DYN-05 — paramètres (données : e2e/exigences/donnees/parametres.json); passé et hors-bornes refusés.
  const parametres = donneesParametres.modules.map((module) => ({ ...module, enVigueur: { ...module.enVigueur } as unknown as Record<string, string>, aVenir: [] as object[], historique: [] as object[] }));
  await page.route('**/api/administration/parametres**', async (route) => {
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: parametres });
      return;
    }
    const [, module, cle] = new URL(route.request().url()).pathname.match(/parametres\/([^/]+)\/([^/]+)$/) ?? [];
    const corps = route.request().postDataJSON() as { valeur: string; effectifDu: string | null };
    const cible = parametres.find((candidat) => candidat.module === module);
    const champ = cible?.champs.find((candidat) => candidat.cle === cle);
    const nombre = Number(corps.valeur);
    if (!cible || !champ || (champ.minimum !== null && (nombre < champ.minimum || nombre > (champ.maximum ?? nombre)))) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: `« ${cle} » doit être compris entre ${champ?.minimum} et ${champ?.maximum}.` } });
      return;
    }
    const valeur = { cle, valeur: String(nombre), effectifDu: corps.effectifDu ?? donneesParametres.scenario.aujourdHui, auteur: 'admin.capitale', saisieA: new Date().toISOString() };
    if (corps.effectifDu) {
      cible.aVenir.push(valeur);
    } else {
      cible.enVigueur[cle ?? ''] = valeur.valeur;
    }
    cible.historique.unshift(valeur);
    await route.fulfill({ json: valeur });
  });

  // DYN-04 — rôles (données : e2e/exigences/donnees/roles.json); l'auto-attribution est refusée
  // comme le ferait le serveur.
  const roles = donneesRoles.roles.map((role) => ({ ...role, comptes: [...role.comptes] as string[], permissions: [...role.permissions], portee: 'ETABLISSEMENT' }));
  // ---------------------------------------- FONC-T05 — configuration versionnée
  // Comme le serveur (Liquibase 057) : chaque changement effectif d'un rôle publie une version
  // signée, chaque attribution ou retrait effectif est inscrit; rien ne se réécrit. Les rôles de
  // départ portent leur version 1, signée par la plateforme. Données : configuration-versionnee.json.
  type RoleSimule = (typeof roles)[number];
  const { signataires, publieLe } = configurationVersionnee;
  const versionsDesRoles = new Map<string, object[]>();
  const mouvementsDesRoles = new Map<string, object[]>();
  const contenuDuRole = (role: RoleSimule) =>
    JSON.stringify([role.code, role.libelle, [...role.permissions].sort(), role.actif, role.portee]);
  const publierLeRole = (role: RoleSimule, signePar: string) => {
    const versions = versionsDesRoles.get(role.id) ?? [];
    const derniere = versions[0] as { contenu?: string } | undefined;
    if (derniere?.contenu === contenuDuRole(role)) return;
    versions.unshift({ numero: versions.length + 1, libelle: role.libelle, permissions: [...role.permissions].sort(), actif: role.actif, portee: role.portee, signePar, signeLe: publieLe, contenu: contenuDuRole(role) });
    versionsDesRoles.set(role.id, versions);
  };
  roles.forEach((role) => publierLeRole(role, signataires.plateforme));
  // Critère 18.8 (ADR-0082) — séparation des tâches : aucune règle livrée; le serveur refuse une paire
  // déjà déclarée ou qu'un rôle réunit, et tout rôle composé qui réunirait une paire déclarée.
  const { separation } = donneesRoles;
  const incompatibilites: { id: string; premiere: string; seconde: string; motif: string; declareePar: string; declareeLe: string }[] = [];
  const refusMetier = (detail: string) => ({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail } });
  const paireRangee = (une: string, autre: string) => (une < autre ? [une, autre] : [autre, une]) as [string, string];
  const incompatibiliteReunie = (permissions: readonly string[]) =>
    incompatibilites.find((regle) => permissions.includes(regle.premiere) && permissions.includes(regle.seconde));
  const routerLaSeparation = async (route: Route, id: string, regle?: string): Promise<void> => {
    const methode = route.request().method();
    if (id === 'matrice') {
      const entete = ['Module', 'Permission', ...roles.map((role) => `${role.code} — ${role.libelle}`), 'Incompatible avec'];
      const lignes = donneesRoles.permissions.map((permission) => [permission.split('.')[0], permission,
        ...roles.map((role) => (role.permissions.includes(permission) ? 'X' : '')), '']);
      const csv = [entete, ...lignes].map((ligne) => ligne.map((cellule) => (cellule.includes(',') ? `"${cellule}"` : cellule)).join(',')).join('\r\n');
      await route.fulfill({ contentType: 'text/csv;charset=UTF-8', headers: { 'Content-Disposition': 'attachment; filename="matrice-des-roles.csv"' }, body: `${csv}\r\n` });
      return;
    }
    if (methode === 'GET') {
      await route.fulfill({ json: incompatibilites });
      return;
    }
    if (regle) {
      incompatibilites.splice(incompatibilites.findIndex((candidate) => candidate.id === regle), 1);
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as { une: string; autre: string; motif: string };
    const [premiere, seconde] = paireRangee(corps.une, corps.autre);
    if (incompatibilites.some((candidate) => candidate.premiere === premiere && candidate.seconde === seconde)) {
      await route.fulfill(refusMetier(`Les permissions « ${premiere} » et « ${seconde} » sont déjà déclarées incompatibles.`));
      return;
    }
    const reunissant = roles.find((role) => role.permissions.includes(premiere) && role.permissions.includes(seconde));
    if (reunissant) {
      await route.fulfill(refusMetier(`Le rôle « ${reunissant.libelle} » réunit déjà « ${premiere} » et « ${seconde} » : retirez l'une des deux de ce rôle avant de les déclarer incompatibles.`));
      return;
    }
    const nouvelle = { id: `0000000c-0000-4000-8000-00000000${String(incompatibilites.length + 1).padStart(4, '0')}`, premiere, seconde, motif: corps.motif, declareePar: separation.declareePar, declareeLe: separation.declareeLe };
    incompatibilites.push(nouvelle);
    await route.fulfill({ status: 201, json: nouvelle });
  };
  // US-629 (ADR-0249) — groupes du fournisseur d'identités qui proposent un rôle, et propositions à confirmer
  // (données : e2e/donnees/entra-id-ecrans.json).
  const correspondancesDeGroupes: Record<string, unknown>[] = [];
  const propositionsDeRoles: Record<string, unknown>[] = donneesEntra.propositions.map((p) => ({ ...p }));
  const routerLesGroupes = async (route: Route, id: string, element: string | undefined, action: string | undefined) => {
    const methode = route.request().method();
    const liste = id === 'propositions' ? propositionsDeRoles : correspondancesDeGroupes;
    if (methode === 'GET') {
      await route.fulfill({ json: liste as object });
      return;
    }
    if (element && (action === 'retrait' || action === 'confirmation' || action === 'refus')) {
      const rang = liste.findIndex((candidat) => candidat['id'] === element);
      if (rang >= 0) liste.splice(rang, 1);
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    const corps = route.request().postDataJSON() as { groupe: string; libelleDuGroupe: string | null; role: string };
    const role = [...roles, donneesEntra.rolePersonnalise].find((candidat) => candidat.id === corps.role);
    const nouvelle = { id: `0000000e-0000-4000-8000-00000000${String(correspondancesDeGroupes.length + 1).padStart(4, '0')}`,
      groupe: corps.groupe, libelleDuGroupe: corps.libelleDuGroupe, role: corps.role, libelleDuRole: role?.libelle ?? corps.role,
      declareePar: 'adm.capitale', declareeLe: '2026-12-13T10:00:00Z' };
    correspondancesDeGroupes.push(nouvelle);
    await route.fulfill({ status: 201, json: nouvelle });
  };
  await page.route('**/api/administration/roles**', async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    const methode = route.request().method();
    const [, id, action, compte] = chemin.match(/roles(?:\/([^/]+))?(?:\/([^/]+))?(?:\/([^/]+))?$/) ?? [];
    if (id === 'incompatibilites' || id === 'matrice') {
      await routerLaSeparation(route, id, action);
      return;
    }
    if (id === 'groupes-du-fournisseur' || id === 'propositions') {
      await routerLesGroupes(route, id, action, compte);
      return;
    }
    if (methode === 'GET' && action === 'historique') {
      const role = roles.find((candidat) => candidat.id === id);
      await route.fulfill({ json: { role: id, code: role?.code ?? '', versions: versionsDesRoles.get(id ?? '') ?? [], mouvements: mouvementsDesRoles.get(id ?? '') ?? [] } });
      return;
    }
    if (methode === 'GET') {
      await route.fulfill({ json: id === 'permissions' ? donneesRoles.permissions : roles });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as { code?: string; libelle?: string; permissions?: string[]; portee?: string };
    const violee = corps.permissions ? incompatibiliteReunie(corps.permissions) : undefined;
    if (violee && (methode === 'POST' || methode === 'PUT')) {
      await route.fulfill(refusMetier(`Séparation des tâches : les permissions « ${violee.premiere} » et « ${violee.seconde} » ne peuvent appartenir à une même personne, et le rôle « ${corps.libelle ?? ''} » les réunirait. Motif de la règle : ${violee.motif}`));
      return;
    }
    if (methode === 'POST' && !id) {
      const nouveau = { id: `0000000b-0000-4000-8000-00000000${String(roles.length + 10).padStart(4, '0')}`, code: corps.code ?? '', libelle: corps.libelle ?? '', permissions: corps.permissions ?? [], actif: true, deDepart: false, comptes: [] as string[], portee: 'ETABLISSEMENT' };
      roles.push(nouveau);
      publierLeRole(nouveau, signataires.administration);
      await route.fulfill({ status: 201, json: nouveau });
      return;
    }
    const role = roles.find((candidat) => candidat.id === id);
    if (role && action === 'comptes' && compte) {
      if (decodeURIComponent(compte) === donneesRoles.scenario.soiMeme) {
        await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: "On ne s'attribue ni ne se retire un rôle à soi-même : demandez-le à une autre personne de l'administration." } });
        return;
      }
      const titulaire = decodeURIComponent(compte);
      const effectif = methode === 'DELETE' ? role.comptes.includes(titulaire) : !role.comptes.includes(titulaire);
      if (effectif) {
        mouvementsDesRoles.set(role.id, [{ compte: titulaire, attribution: methode !== 'DELETE', signePar: signataires.administration, signeLe: publieLe }, ...(mouvementsDesRoles.get(role.id) ?? [])]);
      }
      role.comptes = methode === 'DELETE' ? role.comptes.filter((c) => c !== titulaire) : [...new Set([...role.comptes, titulaire])];
    } else if (role && action === 'desactivation') {
      role.actif = false;
    } else if (role && action === 'reactivation') {
      role.actif = true;
    } else if (role && action === 'portee') {
      role.portee = corps.portee ?? role.portee;
    } else if (role && methode === 'PUT') {
      Object.assign(role, { libelle: corps.libelle, permissions: corps.permissions ?? [] });
    }
    if (role) publierLeRole(role, signataires.administration);
    await route.fulfill({ json: role ?? {} });
  });

  // DYN-03 — référentiels (données : e2e/exigences/donnees/referentiels.json), avec un état que
  // l'écran d'administration modifie et que les listes de saisie relisent.
  const referentiels = new Map<string, Record<string, unknown>[]>(
    Object.entries(donneesReferentiels.valeurs).map(([type, valeurs]) => [type, valeurs.map((valeur) => ({ ...valeur }))]),
  );
  const vueDuType = (type: (typeof donneesReferentiels.types)[number]) => {
    const valeurs = referentiels.get(type.cle) ?? [];
    return { ...type, valeurs: valeurs.length, actives: valeurs.filter((valeur) => valeur['active']).length };
  };
  await page.route('**/api/administration/referentiels', async (route) => {
    await route.fulfill({ json: donneesReferentiels.types.map(vueDuType) });
  });
  await page.route('**/api/administration/referentiels/*/valeurs**', async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    const [, type, id, action] = chemin.match(/referentiels\/([^/]+)\/valeurs(?:\/([^/]+))?(?:\/([^/]+))?$/) ?? [];
    const valeurs = referentiels.get(type ?? '') ?? [];
    const methode = route.request().method();
    if (methode === 'GET') {
      await route.fulfill({ json: [...valeurs].sort((a, b) => Number(a['ordre']) - Number(b['ordre'])) });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (methode === 'POST' && !id) {
      if (valeurs.some((valeur) => valeur['code'] === corps['code'])) {
        await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: `Le code « ${String(corps['code'])} » existe déjà dans « ${type} ».` } });
        return;
      }
      const nouvelle = { ...corps, id: `0000000a-0000-4000-8000-00000000${String(valeurs.length + 10).padStart(4, '0')}`, ordre: valeurs.length, active: true, attributs: {} };
      valeurs.push(nouvelle);
      await route.fulfill({ status: 201, json: nouvelle });
      return;
    }
    const valeur = valeurs.find((candidate) => candidate['id'] === id);
    if (valeur && action === 'desactivation') valeur['active'] = false;
    if (valeur && action === 'reactivation') valeur['active'] = true;
    if (valeur && methode === 'PUT') Object.assign(valeur, { libelleFrancais: corps['libelleFrancais'], libelleAnglais: corps['libelleAnglais'] });
    if (valeur && action === 'rang') {
      const triees = [...valeurs].sort((a, b) => Number(a['ordre']) - Number(b['ordre'])).filter((v) => v !== valeur);
      triees.splice(Math.max(0, Math.min(Number(corps['rang']), triees.length)), 0, valeur);
      triees.forEach((v, position) => (v['ordre'] = position));
    }
    await route.fulfill({ json: action === 'rang' ? valeurs : valeur ?? {} });
  });
  // DYN-03 — échange CSV : l'export rend la liste; l'import applique la règle du serveur — tout ou
  // rien, un code mal formé refusé — sur l'état ci-dessus.
  await page.route('**/api/administration/referentiels/*/export', async (route) => {
    const type = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const lignes = (referentiels.get(type) ?? []).map((v) => `${v['code']},${v['libelleFrancais']},,${v['active'] ? 'oui' : 'non'},,`);
    await route.fulfill({ contentType: 'text/csv', headers: { 'Content-Disposition': `attachment; filename="referentiel-${type}.csv"` },
      body: ['code,libelle_fr,libelle_en,actif,parent,code_externe', ...lignes].join('\r\n') });
  });
  await page.route('**/api/administration/referentiels/*/import**', async (route) => {
    const adresse = new URL(route.request().url());
    const type = adresse.pathname.split('/').at(-2) ?? '';
    const simulation = adresse.searchParams.get('simulation') === 'true';
    const valeursDuType = referentiels.get(type) ?? [];
    const [, ...corps] = (route.request().postData() ?? '').split(/\r?\n/).filter((ligne) => ligne.trim());
    const lignes = corps.map((ligne, rang) => {
      const [code = '', libelle = ''] = ligne.split(';');
      if (!/^[A-Z0-9][A-Z0-9_-]*$/.test(code)) {
        return { numero: rang + 2, code, issue: 'REFUSEE', raison: `Code de valeur invalide : « ${code} »`, libelle };
      }
      const existante = valeursDuType.find((v) => v['code'] === code);
      const issue = !existante ? 'CREEE' : existante['libelleFrancais'] === libelle ? 'INCHANGEE' : 'MODIFIEE';
      return { numero: rang + 2, code, issue, raison: null, libelle };
    });
    const applique = !simulation && lignes.every((ligne) => ligne.issue !== 'REFUSEE');
    if (applique) {
      for (const ligne of lignes.filter((l) => l.issue === 'CREEE')) {
        valeursDuType.push({ id: `0000000a-0000-4000-8000-0000000001${String(valeursDuType.length).padStart(2, '0')}`, code: ligne.code,
          libelleFrancais: ligne.libelle, libelleAnglais: null, ordre: valeursDuType.length, active: true, parent: null, attributs: {}, codeExterne: null });
      }
    }
    await route.fulfill({ json: { applique, lignes: lignes.map(({ libelle: _libelle, ...ligne }) => ligne) } });
  });

  await page.route('**/api/referentiels/*', async (route) => {
    const type = new URL(route.request().url()).pathname.split('/').pop() ?? '';
    const valeurs = (referentiels.get(type) ?? [])
      .filter((valeur) => valeur['active'])
      .sort((a, b) => Number(a['ordre']) - Number(b['ordre']))
      // Comme le serveur (ADR-0121) : le libellé anglais à une requête en anglais, le français à défaut.
      .map((valeur) => ({ ...valeur, libelle: (enAnglais(route) ? valeur['libelleAnglais'] : null) ?? valeur['libelleFrancais'] }));
    await route.fulfill({ json: valeurs });
  });

  // Devis 4.1 (ADR-0039) : sans règle de consignation, tous les types actifs sont permis.
  await page.route('**/api/interventions/types-permis', async (route) => {
    const types = (referentiels.get('type-d-intervention') ?? [])
      .filter((valeur) => valeur['active'])
      .sort((a, b) => Number(a['ordre']) - Number(b['ordre']))
      .map((valeur) => ({ identifiant: valeur['id'], code: valeur['code'], libelle: valeur['libelleFrancais'],
        motifDeCorrectionExige: true }));
    await route.fulfill({ json: options.typesPermis ?? types });
  });

  await page.route('**/api/interventions/*/addenda', async (route) => {
    await repondreALEcriture(route, options, 'Addenda consigné.');
  });

  await page.route('**/api/interventions/usagers/*', async (route) => {
    if (route.request().method() !== 'GET') {
      await repondreALEcriture(route, options, 'Intervention consignée.');
      return;
    }
    await route.fulfill({ json: options.notes ?? NOTES_SIMULEES });
  });

  // Lot D4 (critères 4.5, 4.9; ADR-0057) : brouillons de notes et gabarits ciblés, déclarés après les notes.
  await simulerLesNotesProgressives(page);

  // Une fiche remise et non lue, au texte volontairement long : c'est ce qui fait apparaître le
  // bloc dans le balayage de mise en page. Une liste vide y aurait laissé un écran incomplet, et
  // le texte déplié — la partie la plus susceptible de déborder — n'aurait jamais été mesuré à
  // 390 px.
  await page.route('**/api/education/usagers/*/remises', async (route) => {
    await route.fulfill({
      json: [
        {
          identifiant: 'c0000000-0000-4000-8000-000000000001',
          codeFiche: 'OXYMETRE-BON-USAGE',
          numeroVersion: 1,
          titre: 'Bien mesurer sa saturation',
          resume: "Comment placer l'oxymètre et quand faire la mesure.",
          contenu:
            "Posez l'oxymètre sur l'index ou le majeur, main réchauffée et au repos.\n\n"
            + 'Restez assis, sans parler, pendant une minute avant de lire la valeur.\n\n'
            + "Retirez le vernis à ongles du doigt utilisé : il fausse la lecture.\n\n"
            + "Notez la mesure même si elle vous surprend. C'est votre équipe qui l'interprète ; "
            + "une valeur écartée est une valeur qu'elle ne verra jamais.",
          remiseA: '2026-08-15T13:00:00Z',
          lueA: null,
        },
      ],
    });
  });

  await page.route('**/api/education/fiches**', async (route) => {
    await route.fulfill({ json: PAGE_VIDE });
  });

  // Éditeur de questionnaires : la liste des brouillons sert aussi à repérer une collision de
  // code avant l'envoi.
  await page.route('**/api/questionnaires/types-de-question', async (route) => {
    await route.fulfill({
      json: [
        { code: 'OUI_NON', libelle: 'Oui ou non', exigeDesChoix: false },
        { code: 'ECHELLE', libelle: 'Échelle graduée', exigeDesChoix: true },
        { code: 'TEXTE', libelle: 'Texte libre', exigeDesChoix: false },
      ],
    });
  });

  // Provenances : par défaut aucune n'est déclarée, ce qui est l'état d'un établissement qui
  // commence. Les écritures renvoient l'état résultant, car c'est lui que l'écran doit refléter.
  await page.route('**/api/questionnaires/provenances', async (route) => {
    await route.fulfill({ json: (options.provenances ?? []) as object });
  });

  await page.route('**/api/questionnaires/*/provenance', async (route) => {
    const saisi = route.request().postDataJSON() as Record<string, unknown>;
    await route.fulfill({
      json: {
        code: 'MPOC-SYMPTOMES',
        licence: saisi['licence'],
        libelleLicence: 'Sous licence : droit d’usage requis',
        source: saisi['source'],
        reference: saisi['reference'],
        droitDUsageConfirme: false,
        confirmePar: null,
        confirmeA: null,
        publiable: saisi['licence'] !== 'SOUS_LICENCE',
      },
    });
  });

  await page.route('**/api/questionnaires/*/provenance/droit-d-usage', async (route) => {
    const retire = route.request().method() === 'DELETE';
    await route.fulfill({
      json: {
        code: 'MPOC-SYMPTOMES',
        licence: 'SOUS_LICENCE',
        libelleLicence: 'Sous licence : droit d’usage requis',
        source: 'Pfizer Inc.',
        reference: null,
        droitDUsageConfirme: !retire,
        confirmePar: retire ? null : 'pilote.clinique',
        confirmeA: retire ? null : '2026-08-24T12:00:00Z',
        publiable: !retire,
      },
    });
  });

  await page.route('**/api/questionnaires/series', async (route) => {
    await route.fulfill({ json: [] });
  });

  await page.route('**/api/questionnaires?**', async (route) => {
    await route.fulfill({ json: (options.questionnaires ?? questionnaires) as object });
  });

  await page.route('**/api/questionnaires', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fallback();
      return;
    }
    await repondreALEcriture(route, options, 'Brouillon de questionnaire créé.');
  });

  await page.route('**/api/taches**', async (route) => {
    if (route.request().method() !== 'GET') {
      await repondreALEcriture(route, options, 'Tâche ouverte.');
      return;
    }
    await route.fulfill({ json: options.taches ?? PAGE_VIDE });
  });

  await page.route('**/api/taches/compteurs', async (route) => {
    await route.fulfill({ json: { ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 } });
  });

  // Enregistrée après la file : sans elle, « **/api/taches** » rendrait une page de tâches à la
  // place de l'historique.
  await page.route('**/api/taches/*/historique', async (route) => {
    await route.fulfill({ json: options.historiqueTache ?? HISTORIQUE_PAR_DEFAUT });
  });

  // Communication temps réel et appels (section 10.6). L'écran les sollicite dès qu'un dossier
  // s'ouvre ; sans interception, la requête atteindrait le vrai serveur.
  await page.route('**/api/appels/usagers/*/correspondants', async (route) => {
    await route.fulfill({ json: options.correspondants ?? CORRESPONDANTS_SIMULES });
  });

  await page.route('**/api/appels/usagers/*/ouverts', async (route) => {
    await route.fulfill({ json: options.appelsOuverts ?? [] });
  });

  await page.route('**/api/appels/usagers/*', async (route) => {
    await route.fulfill({ json: PAGE_VIDE });
  });

  await page.route('**/api/appels', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fallback();
      return;
    }
    await route.fulfill({ status: 201, json: APPEL_SIMULE });
  });

  // Sortie, annulation, fin : ce qui referme un appel. Sans ces routes, un appel dont la liaison
  // média échoue tenterait de se clore sur le vrai serveur.
  await page.route('**/api/appels/*/{annulation,sortie,fin,entree}', async (route) => {
    if (route.request().url().endsWith('/entree')) {
      await route.fulfill({ json: APPEL_SIMULE });
      return;
    }
    await route.fulfill({ status: 204, body: '' });
  });

  /*
   * Contrat d'intégration : engendré par le serveur depuis ses énumérations.
   * La fixture en reprend un extrait représentatif — un protocole avec passerelle, un sans,
   * un paramètre codé LOINC et un qui ne l'est pas.
   */
  // DYN-08 — cycles de vie (données : e2e/exigences/donnees/cycles-de-vie.json). La publication est
  // validée comme le ferait le serveur sur un point : un état non terminal sans sortie est refusé.
  const cycleDesTaches = structuredClone(donneesCyclesDeVie.objet) as { versions: Record<string, unknown>[] } & Record<string, unknown>;
  await page.route('**/api/administration/cycles-de-vie', async (route) => {
    await route.fulfill({ json: [donneesCyclesDeVie.objet.cle] });
  });
  // DYN-09 : l'écran lit les permissions exigibles sous sa propre permission, non sous celle des rôles.
  await page.route('**/api/administration/cycles-de-vie/permissions-exigibles', async (route) => {
    await route.fulfill({ json: donneesRoles.permissions });
  });
  await page.route('**/api/administration/cycles-de-vie/tache', async (route) => {
    await route.fulfill({ json: cycleDesTaches });
  });
  await page.route('**/api/administration/cycles-de-vie/tache/versions', async (route) => {
    const contenu = route.request().postDataJSON() as { etats: { code: string; nature: string }[]; transitions: { de: string }[] };
    const sansSortie = contenu.etats.find((etat) => !['FAITE', 'ANNULEE'].includes(etat.nature)
      && !contenu.transitions.some((transition) => transition.de === etat.code));
    if (sansSortie) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: donneesCyclesDeVie.scenario.refus } });
      return;
    }
    const publiee = { objet: 'tache', version: cycleDesTaches.versions.length + 1, publiePar: 'admin.capitale', publieA: new Date().toISOString(), contenu };
    cycleDesTaches.versions.unshift(publiee);
    await route.fulfill({ status: 201, json: publiee });
  });

  // DYN-07 — formulaires dynamiques (données : e2e/exigences/donnees/formulaires.json) : destination
  // et champ tiré d'un référentiel côté éditeur; saisie et relecture des fiches côté intervenant.
  const brouillonFormulaire = structuredClone(donneesFormulaires.brouillon) as Record<string, unknown> & {
    questions: object[];
  };
  const fichesFormulaires: Record<string, unknown>[] = [];
  await page.route('**/api/questionnaires/referentiels', async (route) => {
    await route.fulfill({ json: donneesFormulaires.referentiels });
  });
  await page.route('**/api/questionnaires/*/destination', async (route) => {
    brouillonFormulaire['destination'] = (route.request().postDataJSON() as { destination: string }).destination;
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/questionnaires/*/champs-referentiel', async (route) => {
    const champ = route.request().postDataJSON() as { codeQuestion: string; libelle: string; obligatoire: boolean };
    if (brouillonFormulaire.questions.some((question) => (question as { code: string }).code === champ.codeQuestion)) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: `Une question porte déjà le code « ${champ.codeQuestion} ».` } });
      return;
    }
    brouillonFormulaire.questions.push({ code: champ.codeQuestion, libelle: champ.libelle, aide: null, type: 'CHOIX_UNIQUE', choix: donneesFormulaires.valeursDuReferentiel, obligatoire: champ.obligatoire, condition: null });
    await route.fulfill({ status: 201, json: { identifiant: '2', message: 'Question ajoutée.' } });
  });
  await page.route(`**/api/questionnaires/${donneesFormulaires.brouillon.code}`, async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fallback();
      return;
    }
    await route.fulfill({ json: brouillonFormulaire });
  });
  await page.route(`**/api/questionnaires/${donneesFormulaires.brouillon.code}/versions`, async (route) => {
    await route.fulfill({ json: [] });
  });
  await page.route('**/api/formulaires', async (route) => {
    await route.fulfill({ json: donneesFormulaires.offerts });
  });
  await page.route('**/api/formulaires/usagers/*/fiches', async (route) => {
    await route.fulfill({ json: fichesFormulaires });
  });
  // Devis 4.6, 4.7 (ADR-0039) : la correction ajoute une fiche liée; l'originale reste, marquée corrigée.
  await page.route('**/api/formulaires/usagers/*/fiches/*/correction', async (route) => {
    const visee = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const { reponses, motif } = route.request().postDataJSON() as { reponses: Record<string, string>; motif: string | null };
    const index = fichesFormulaires.findIndex((fiche) => fiche['identifiant'] === visee);
    if (index < 0) {
      await route.fulfill({ status: 404, json: { title: 'Ressource introuvable', detail: 'Fiche introuvable pour cet usager.' } });
      return;
    }
    const originale = fichesFormulaires[index];
    const nouvelle = `fiche-${fichesFormulaires.length + 1}`;
    fichesFormulaires[index] = { ...originale, corrigeePar: nouvelle };
    fichesFormulaires.unshift({ ...originale, identifiant: nouvelle, rempliA: new Date().toISOString(), reponses,
      ficheCorrigee: visee, motifCorrection: motif, corrigeePar: null });
    await route.fulfill({ status: 201, json: { identifiant: nouvelle, message: 'Fiche corrigée.' } });
  });
  await page.route('**/api/formulaires/*/usagers/*', async (route) => {
    const offert = donneesFormulaires.offerts[0];
    const { reponses } = route.request().postDataJSON() as { reponses: Record<string, string> };
    fichesFormulaires.unshift({ identifiant: `fiche-${fichesFormulaires.length + 1}`, codeFormulaire: offert.code, numeroVersion: offert.numeroVersion, titre: offert.titre, rempliA: new Date().toISOString(), auteur: 'inf.tremblay', reponses });
    await route.fulfill({ status: 201, json: { identifiant: 'fiche', message: 'Fiche enregistrée.' } });
  });
  // Lot A3 (ADR-0032) : saisie progressive, préremplissage, applicabilité, essai et retrait.
  await simulerLesFormulairesEnrichis(page, donneesFormulaires.offerts as never, fichesFormulaires);

  // ------------------------------------------------ Exploitation et administration

  // DYN-01 — cycle de vie (données : e2e/exigences/donnees/contrats.json) : chaque transition
  // change l'état, comme le ferait le serveur.
  const etats = new Map<string, string>(Object.entries(donneesContrats.etats));
  const transitions: Record<string, string> = {
    suspension: 'SUSPENDU', reactivation: 'ACTIF', 'mise-en-service': 'ACTIF', 'engagement-de-cloture': 'EN_CLOTURE', cloture: 'CLOTURE',
  };
  await page.route('**/api/exploitation/etablissements', async (route) => {
    if (route.request().method() === 'POST') {
      const preparation = (route.request().postDataJSON() as { enPreparation?: boolean }).enPreparation === true;
      etats.set('SQ-EST', preparation ? 'EN_PREPARATION' : 'ACTIF');
      await route.fulfill({ status: 201, json: { code: 'SQ-EST', nom: 'Santé Québec — Estrie', actif: !preparation, inscritA: '2026-08-21T12:00:00Z', inscritPar: 'exploitation', etat: etats.get('SQ-EST') } });
      return;
    }
    await route.fulfill({
      json: [
        { code: 'SQ-CN', nom: 'Santé Québec — Capitale-Nationale', inscritA: '2026-01-10T12:00:00Z', inscritPar: 'exploitation' },
        { code: 'SQ-EST', nom: 'Santé Québec — Estrie', inscritA: '2026-03-02T12:00:00Z', inscritPar: 'exploitation' },
      ].map((ligne) => ({ ...ligne, etat: etats.get(ligne.code), actif: etats.get(ligne.code) === 'ACTIF' })) as object,
    });
  });

  await page.route('**/api/exploitation/etablissements/*/**', async (route) => {
    const [, code, action] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\/([^/]+)$/) ?? [];
    const suivant = transitions[action ?? ''];
    if (code && suivant) {
      etats.set(code, suivant);
    }
    await route.fulfill({ status: 204, body: '' });
  });

  // US-548, US-550 (ADR-0148) — fiche d'un établissement (données : e2e/donnees/espace-d-exploitation.json) : les
  // contacts enregistrés se relisent, et leur présence rend la préparation prête, comme le ferait le serveur.
  const contactsSimules = new Map<string, object[]>();
  await page.route('**/api/exploitation/etablissements/*/contacts', async (route) => {
    const code = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    if (route.request().method() === 'PUT') {
      const { contacts } = route.request().postDataJSON() as { contacts: { courriel: string }[] };
      if (contacts.some((contact) => !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(contact.courriel))) {
        await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donneesEspaceDExploitation.refusCourriel });
        return;
      }
      contactsSimules.set(code, contacts);
    }
    await route.fulfill({ json: { ...donneesEspaceDExploitation.contacts, code, contacts: contactsSimules.get(code) ?? [] } });
  });
  await page.route('**/api/exploitation/etablissements/*/preparation', async (route) => {
    const code = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const { aFaire, prete } = donneesEspaceDExploitation.preparation;
    const etat = etats.get(code) ?? 'ACTIF';
    // Comme le domaine (PreparationDeLEtablissement) : seul un établissement en préparation attend sa mise en service.
    await route.fulfill({
      json: { ...((contactsSimules.get(code) ?? []).length > 0 ? prete : aFaire), code, etat, attendLaMiseEnService: etat === 'EN_PREPARATION' },
    });
  });
  // US-549 (ADR-0148) — journal de l'exploitation, par période, établissement et page.
  await page.route('**/api/exploitation/journal?**', async (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const { page1, page2, estrie, vide } = donneesEspaceDExploitation.journal;
    if (parametres.get('du') && parametres.get('au') && parametres.get('du')! > parametres.get('au')!) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donneesEspaceDExploitation.refusPeriode });
      return;
    }
    const choisie = parametres.get('du') === '2026-01-01' ? vide : parametres.get('etablissement') === 'SQ-EST' ? estrie : null;
    await route.fulfill({ json: choisie ?? (parametres.get('page') === '1' ? page2 : page1) });
  });

  // US-587 (ADR-0190) — vue d'ensemble des établissements : filtres cumulés, export CSV aux mêmes filtres.
  await page.route('**/api/exploitation/vue-d-ensemble**', async (route) => {
    const adresse = new URL(route.request().url());
    const parametres = adresse.searchParams;
    if ((parametres.get('recherche') ?? '').length > 100) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donneesVueDEnsemble.refusRecherche });
      return;
    }
    if (adresse.pathname.endsWith('/export')) {
      await route.fulfill({
        contentType: 'text/csv;charset=UTF-8',
        headers: { 'Content-Disposition': 'attachment; filename="vue-d-ensemble-des-etablissements.csv"' },
        body: donneesVueDEnsemble.csv,
      });
      return;
    }
    const { ensemble, suspendusEnAlerte, aucun } = donneesVueDEnsemble;
    const choisie = parametres.get('etat') === 'SUSPENDU' ? suspendusEnAlerte : parametres.get('recherche') ? aucun : ensemble;
    await route.fulfill({ json: choisie });
  });

  // DYN-06 — modèles (données : e2e/exigences/donnees/modeles.json) : la seconde application
  // trouve tout « déjà présent », comme le ferait le serveur.
  const modelesSimules = [...donneesModeles.modeles] as Record<string, unknown>[];
  const applications = new Map<string, number>();
  await page.route('**/api/exploitation/modeles-de-parametrage', async (route) => {
    if (route.request().method() === 'POST') {
      const demande = route.request().postDataJSON() as { code: string; libelle: string; depuis: string };
      const capture = { ...donneesModeles.capture, code: demande.code, libelle: demande.libelle, captureA: '2026-11-17T12:00:00Z' };
      modelesSimules.push(capture);
      await route.fulfill({ status: 201, json: capture });
      return;
    }
    await route.fulfill({ json: modelesSimules });
  });
  await page.route('**/api/exploitation/etablissements/*/modeles-de-parametrage/rapports', async (route) => {
    await route.fulfill({ json: [] });
  });
  await page.route('**/api/exploitation/etablissements/*/modeles-de-parametrage/*/application**', async (route) => {
    const [, code, modele] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\/modeles-de-parametrage\/([^/]+)\/application$/) ?? [];
    const cle = `${code}/${modele}`;
    const fois = (applications.get(cle) ?? 0) + 1;
    applications.set(cle, fois);
    const lignes = (fois === 1 ? donneesModeles.premiereApplication : donneesModeles.premiereApplication.map((ligne) => ({ ...ligne, issue: ligne.issue === 'REFUSE' ? 'REFUSE' : 'DEJA_PRESENT', motif: ligne.issue === 'REFUSE' ? ligne.motif : '' })));
    await route.fulfill({ json: { modele, aligner: false, appliqueA: '2026-11-17T12:00:00Z', lignes } });
  });

  // DYN-06 — modèles complets (données : e2e/exigences/donnees/modeles-complets.json) : le modèle
  // d'essai porte formulaires et cycles; son application et l'inscription selon lui rendent le même
  // rapport, refus compris. Enregistrées après les précédentes, ces routes l'emportent pour lui seul.
  modelesSimules.push(donneesModelesComplets.modele);
  const rapportComplet = { modele: donneesModelesComplets.modele.code, aligner: false, appliqueA: '2026-11-17T12:00:00Z', lignes: donneesModelesComplets.application };
  await page.route(`**/api/exploitation/etablissements/*/modeles-de-parametrage/${donneesModelesComplets.modele.code}/application**`, async (route) => {
    await route.fulfill({ json: rapportComplet });
  });
  await page.route('**/api/exploitation/modeles-de-parametrage/*/inscriptions', async (route) => {
    const demande = route.request().postDataJSON() as { code: string; nom: string; enPreparation?: boolean };
    etats.set(demande.code, demande.enPreparation ? 'EN_PREPARATION' : 'ACTIF');
    const etablissement = { code: demande.code, nom: demande.nom, actif: !demande.enPreparation, inscritA: '2026-11-17T12:00:00Z', inscritPar: 'exploitation', etat: etats.get(demande.code) };
    await route.fulfill({ status: 201, json: { etablissement, rapport: { ...rapportComplet, aligner: true } } });
  });

  // DYN-SA-01, DYN-SA-08 — contrat et plafond de licences.
  const contrats = new Map<string, { contrat: object | null; optionsExercees: number }>();
  await page.route('**/api/exploitation/etablissements/*/contrat**', async (route) => {
    const [, code, option] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\/contrat(\/option)?$/) ?? [];
    const courant = contrats.get(code ?? '') ?? { contrat: null, optionsExercees: 0 };
    if (route.request().method() === 'PUT') {
      const saisie = route.request().postDataJSON() as { regionDHebergement: string };
      if (!donneesContrats.regionsAutorisees.includes(saisie.regionDHebergement)) {
        await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: "Région d'hébergement non autorisée (Contrat 10.23.04)." } });
        return;
      }
      courant.contrat = saisie;
    } else if (option) {
      courant.optionsExercees += 1;
    }
    contrats.set(code ?? '', courant);
    const plafond = (courant.contrat as { plafondDeLicences?: number | null } | null)?.plafondDeLicences ?? null;
    const consommees = (donneesContrats.consommees as Record<string, number>)[code ?? ''] ?? 0;
    await route.fulfill({
      json: {
        code, contrat: courant.contrat, optionsExercees: courant.optionsExercees,
        finEffective: courant.contrat ? (courant.contrat as { fin: string }).fin : null,
        licences: { consommees, plafond, alerte: plafond !== null && consommees * 100 >= plafond * 90, atteint: plafond !== null && consommees >= plafond },
        regionsAutorisees: donneesContrats.regionsAutorisees,
      },
    });
  });

  // DYN-02 — catalogue et réglages (données : e2e/exigences/donnees/modules.json).
  await page.route('**/api/exploitation/modules', async (route) => {
    await route.fulfill({ json: donneesModules.catalogue as object });
  });

  // FONC-S02 — journal détaillé (données : e2e/exigences/donnees/journal.json).
  await page.route('**/api/utilisation/journal**', async (route) => {
    await route.fulfill({ json: journal as object });
  });

  /*
   * FONC-S02 — intégrité et export (données : e2e/exigences/donnees/journal-inalterable.json).
   * Déclarées après la route du journal, qu'elles précisent : Playwright essaie d'abord la route
   * la plus récente, et la consultation du journal garde sa réponse.
   */
  await page.route('**/api/utilisation/journal/integrite', async (route) => {
    await route.fulfill({ json: journalInalterable.integre as object });
  });
  await page.route('**/api/utilisation/journal/ancrages', async (route) => {
    await route.fulfill({ json: journalInalterable.temoinsConcordants as object });
  });
  await page.route('**/api/utilisation/journal/export**', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'text/csv;charset=UTF-8',
      headers: { 'Content-Disposition': `attachment; filename="${journalInalterable.export.fichier}"` },
      body: journalInalterable.export.contenu,
    });
  });

  /*
   * FONC-S10 — documentation (données : e2e/exigences/donnees/documentation.json).
   * Le mode d'emploi livré — les fichiers mêmes du serveur, non une copie —, filtré comme le
   * serveur le filtre : un écran déclaré fermé (module inactif) emporte sa section. Comme pour la
   * navigation, le filtre par rôle n'est pas refait ici; il est prouvé sur PostgreSQL
   * (ModeDEmploiSurPostgresTest). Déclarée après la doublure générale de « /api/aide », elle la
   * remplace.
   */
  const modeDEmploi = { fr: modeDEmploiLivre('fr'), en: modeDEmploiLivre('en') } as const;
  await page.route('**/api/aide', async (route) => {
    const fermes = new Set(options.ecransFermes ?? []);
    // Critère 1.2 (ADR-0122) : la langue de la requête, le français à défaut — comme le serveur.
    const langue = (route.request().headers()['accept-language'] ?? '').slice(0, 2).toLowerCase() === 'en' ? 'en' : 'fr';
    await route.fulfill({
      json: modeDEmploi[langue].filter((section) => section.ecran === null || !fermes.has(section.ecran)),
    });
  });

  /*
   * FONC-S03 — export complet (données : e2e/exigences/donnees/export-des-donnees.json).
   * Un état propre à la page : l'export ajoute son paquet et, s'il répond à une demande, en inscrit
   * la remise; une demande consignée s'ajoute au registre — comme le fait le serveur.
   */
  const paquetsExportes: object[] = structuredClone(exportDesDonnees.paquets);
  const demandesDeTransmission: Record<string, unknown>[] = structuredClone(exportDesDonnees.demandes);
  await page.route('**/api/administration/donnees/paquets', async (route) => {
    await route.fulfill({ json: paquetsExportes });
  });
  await page.route('**/api/administration/donnees/demandes', async (route) => {
    if (route.request().method() === 'POST') {
      const saisie = route.request().postDataJSON() as { objet: string; recueLe: string; echeance: string };
      const consignee = {
        ...saisie, identifiant: `d-simulee-${demandesDeTransmission.length + 1}`, consigneePar: 'admin.cn',
        consigneeA: '2026-11-17T15:00:00Z', situation: 'EN_COURS', joursRestants: 13, remise: null,
      };
      demandesDeTransmission.unshift(consignee);
      await route.fulfill({ status: 201, json: consignee });
      return;
    }
    await route.fulfill({ json: demandesDeTransmission });
  });
  /*
   * Devis 20.2 (ADR-0083) — clé publique du destinataire : aucune au départ; une clé « trop faible » est refusée
   * avec le motif du serveur; une fois enregistrée, l'export rend un fichier .zip.gpg et son paquet porte la preuve
   * du chiffrement — comme le fait le serveur.
   */
  let cleDuDestinataire: object | null = null;
  await page.route('**/api/administration/donnees/cle-du-destinataire', async (route) => {
    if (route.request().method() === 'PUT') {
      const { armure } = route.request().postDataJSON() as { armure: string };
      if (armure.trim() !== exportDesDonnees.cleDuDestinataire.armure) {
        await route.fulfill({ status: 422, json: { title: 'Règle métier non respectée',
          detail: exportDesDonnees.cleDuDestinataire.refus } });
        return;
      }
      cleDuDestinataire = exportDesDonnees.cleDuDestinataire.vue;
      await route.fulfill({ json: cleDuDestinataire });
      return;
    }
    await route.fulfill(cleDuDestinataire ? { json: cleDuDestinataire } : { status: 204 });
  });
  await page.route('**/api/administration/donnees/export**', async (route) => {
    const demande = new URL(route.request().url()).searchParams.get('demande');
    const chiffrement = cleDuDestinataire ? exportDesDonnees.cleDuDestinataire.chiffrement : null;
    const paquet = { ...exportDesDonnees.export.paquet, demande, chiffrement };
    paquetsExportes.unshift(paquet);
    const servie = demandesDeTransmission.find((candidate) => candidate['identifiant'] === demande);
    if (servie) {
      servie['situation'] = 'REMISE_DANS_LE_DELAI';
      servie['remise'] = { paquet: paquet.identifiant, remiseA: paquet.produitA, empreinte: paquet.empreinte };
    }
    if (chiffrement) {
      await route.fulfill({
        status: 200,
        contentType: 'application/octet-stream',
        headers: { 'Content-Disposition': `attachment; filename="${exportDesDonnees.cleDuDestinataire.fichier}"` },
        // En-tête d'un message OpenPGP binaire : paquet de clé de session chiffrée (étiquette 1, nouveau format).
        body: Buffer.from([0xc1, 0x00]),
      });
      return;
    }
    await route.fulfill({
      status: 200,
      contentType: 'application/zip',
      headers: { 'Content-Disposition': `attachment; filename="${exportDesDonnees.export.fichier}"` },
      // Archive ZIP vide mais valide : la fin du répertoire central, seule.
      body: Buffer.from([0x50, 0x4b, 0x05, 0x06, ...new Array<number>(18).fill(0)]),
    });
  });

  /*
   * FONC-S05 — fin de contrat (données : e2e/exigences/donnees/fin-de-contrat.json).
   * Déclarées après le cycle de vie, qu'elles précisent : l'engagement fixe l'échéance; la clôture
   * est refusée tant que le paquet n'est pas remis; la production ajoute un paquet; la remise et
   * l'accusé s'inscrivent une fois — comme le fait le serveur. L'accusé, sans session, exige
   * l'empreinte du paquet remis.
   */
  const finsDeContrat = new Map<string, Record<string, unknown>>();
  // Remise déjà faite, attendant l'accusé : l'écran public s'éprouve sans rejouer la conduite.
  const remiseEnAttente = structuredClone(finDeContrat.remiseEnAttente) as Record<string, unknown>;
  await page.route('**/api/exploitation/etablissements/*/engagement-de-cloture', async (route) => {
    const [, code] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\//) ?? [];
    etats.set(code ?? '', 'EN_CLOTURE');
    finsDeContrat.set(code ?? '', { ...structuredClone(finDeContrat.engagement), code, remise: null, accuse: null, paquets: [] });
    await route.fulfill({ status: 204, body: '' });
  });
  await page.route('**/api/exploitation/etablissements/*/cloture', async (route) => {
    const [, code] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\//) ?? [];
    if (!finsDeContrat.get(code ?? '')?.['remise']) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier non respectée', status: 422, detail: finDeContrat.refusDeCloture } });
      return;
    }
    etats.set(code ?? '', 'CLOTURE');
    await route.fulfill({ status: 204, body: '' });
  });
  await page.route('**/api/exploitation/etablissements/*/fin-de-contrat**', async (route) => {
    const [, code, suite] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\/fin-de-contrat(\/[a-z]+)?$/) ?? [];
    const fin = finsDeContrat.get(code ?? '');
    if (!fin) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Ressource introuvable', status: 404, detail: 'Aucune fin de contrat engagée.' } });
      return;
    }
    if (suite === '/paquet') {
      (fin['paquets'] as object[]).unshift(structuredClone(finDeContrat.paquet));
      await route.fulfill({
        status: 200,
        contentType: 'application/zip',
        headers: { 'Content-Disposition': `attachment; filename="${finDeContrat.fichier}"` },
        // Archive ZIP vide mais valide : la fin du répertoire central, seule.
        body: Buffer.from([0x50, 0x4b, 0x05, 0x06, ...new Array<number>(18).fill(0)]),
      });
      return;
    }
    if (suite === '/remise') {
      const demande = route.request().postDataJSON() as { paquet: string; moyen: string };
      fin['remise'] = { paquet: demande.paquet, moyen: demande.moyen, empreinte: finDeContrat.paquet.empreinte, ...finDeContrat.remise };
      fin['situation'] = 'REMISE_DANS_LE_DELAI';
    }
    await route.fulfill({ json: fin });
  });
  await page.route('**/api/fin-de-contrat/accuse-de-reception', async (route) => {
    const demande = route.request().postDataJSON() as { etablissement: string; empreinte: string; signataire: string; fonction: string };
    const fin = finsDeContrat.get(demande.etablissement) ?? (demande.etablissement === finDeContrat.etablissement ? remiseEnAttente : null);
    const remise = fin?.['remise'] as { empreinte: string } | null | undefined;
    if (!fin || !remise || fin['accuse'] || remise.empreinte !== demande.empreinte.toLowerCase()) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier non respectée', status: 422, detail: finDeContrat.refusDAccuse } });
      return;
    }
    const accuse = { accuseA: finDeContrat.accuseA, signataire: demande.signataire, fonction: demande.fonction };
    fin['accuse'] = accuse;
    await route.fulfill({ status: 201, json: { code: demande.etablissement, ...accuse } });
  });

  // US-104 — modules d'un établissement, avec un état que les bascules modifient.
  const modules = new Map<string, { cle: string; socle: boolean; actif: boolean; du: string | null; au: string | null; dependances: string[] }>([
    ['identite', { cle: 'identite', socle: true, actif: true, du: null, au: null, dependances: ['plateforme'] }],
    ['plateforme', { cle: 'plateforme', socle: true, actif: true, du: null, au: null, dependances: [] }],
    ['prise-en-charge', { cle: 'prise-en-charge', socle: false, actif: true, du: '2026-11-16', au: null, dependances: ['usager'] }],
    ['telesurveillance', { cle: 'telesurveillance', socle: false, actif: true, du: '2026-11-16', au: null, dependances: ['communication', 'dossier-sante'] }],
    ['usager', { cle: 'usager', socle: false, actif: true, du: '2026-11-16', au: null, dependances: ['organisation'] }],
    ['education', { cle: 'education', socle: false, actif: false, du: null, au: null, dependances: ['usager'] }],
    ['ia-assistance', { cle: 'ia-assistance', socle: false, actif: true, du: '2026-11-16', au: null, dependances: ['usager'] }],
    ['communication', { cle: 'communication', socle: false, actif: true, du: '2026-11-16', au: null, dependances: ['prise-en-charge'] }],
  ]);
  // Devis 18.1, 18.3, 18.12 (ADR-0025) — fournisseur d'identités et accès locaux d'un établissement.
  let federationSimulee: Record<string, unknown> = {
    etablissement: 'SQ-CN', configure: false, libelle: null, emetteur: null, identifiantClient: null,
    referenceDuSecret: null, secretDisponible: false, revendicationDIdentifiant: 'preferred_username', portees: [],
    approbationDesAttributs: null, mfaExigeeDuFournisseur: false, active: false, modifieePar: null, modifieeA: null,
    methodeDuClient: 'SECRET_PARTAGE', locataire: null, lireLesGroupes: false, certificatExpireLe: null,
    certificatBientotEchu: false,
  };
  const accesLocauxSimules: Record<string, unknown>[] = [];
  // US-649 (ADR-0264) — identité numérique citoyenne de l'établissement, non configurée au départ (DYN-05).
  let identiteNumeriqueSimulee: Record<string, unknown> = {
    etablissement: 'SQ-CN', configure: false, libelle: null, emetteur: null, identifiantClient: null,
    referenceDuSecret: null, secretDisponible: false, portees: [], approbationDesAttributs: null, niveauxDeGarantie: [],
    garantieMinimale: null, active: false, modifieePar: null, modifieeA: null,
  };
  await page.route('**/api/exploitation/etablissements/*/federation-citoyenne', async (route) => {
    if (route.request().method() === 'PUT') {
      identiteNumeriqueSimulee = { ...identiteNumeriqueSimulee, ...(route.request().postDataJSON() as object),
        configure: true, secretDisponible: true, modifieePar: 'exploitation', modifieeA: '2026-12-14T14:00:00Z' };
    }
    await route.fulfill({ json: identiteNumeriqueSimulee });
  });
  await page.route('**/api/exploitation/etablissements/*/federation', async (route) => {
    if (route.request().method() === 'PUT') {
      const reglage = route.request().postDataJSON() as Record<string, unknown>;
      const certificat = reglage['methodeDuClient'] === 'CERTIFICAT';
      federationSimulee = { ...federationSimulee, ...reglage, configure: true, secretDisponible: true,
        modifieePar: 'exploitation', modifieeA: '2026-11-18T14:00:00Z',
        certificatExpireLe: certificat ? donneesEntra.certificat.expireLe : null,
        certificatBientotEchu: certificat && donneesEntra.certificat.bientotEchu };
    }
    await route.fulfill({ json: federationSimulee });
  });
  // US-629 (ADR-0249) — essai du fournisseur : découverte, clés, locataire concordant avec l'émetteur, identifiants
  // du client et, pour un certificat, son échéance. Déclarée après l'adresse générique des établissements.
  await page.route('**/api/exploitation/etablissements/*/federation/essai', async (route) => {
    if (!federationSimulee['configure']) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json',
        json: { title: 'Introuvable', status: 404, detail: 'Aucun fournisseur d’identités déclaré pour cet établissement.' } });
      return;
    }
    const locataire = federationSimulee['locataire'] as string | null;
    const emetteur = String(federationSimulee['emetteur'] ?? '');
    const certificat = federationSimulee['methodeDuClient'] === 'CERTIFICAT';
    const verifications = [
      { code: 'DECOUVERTE', reussie: true, detail: null },
      { code: 'CLEFS_PUBLIEES', reussie: true, detail: donneesEntra.clefsPubliees },
      ...(locataire ? [{ code: 'LOCATAIRE', reussie: emetteur.includes(`/${locataire}/`), detail: locataire }] : []),
      { code: 'IDENTIFIANTS_DU_CLIENT', reussie: true, detail: null },
      ...(certificat ? [{ code: 'ECHEANCE_DU_CERTIFICAT', reussie: !donneesEntra.certificat.bientotEchu,
        detail: donneesEntra.certificat.expireLe.slice(0, 10) }] : []),
    ];
    await route.fulfill({ json: { etablissement: federationSimulee['etablissement'],
      reussi: verifications.every((verification) => verification.reussie), verifications } });
  });
  // Devis 16.10, 22.4 (ADR-0060) — registre de la clé maîtresse d'un établissement, et sa rotation.
  const registreDesCles: Record<string, unknown>[] = [{ nature: 'GENEREE', libelle: 'Générée',
    versionDeCle: 'https://coffre.vault.azure.net/keys/telesoin-sq-cn/1a2b3c', par: 'systeme',
    le: '2026-11-18T14:00:00Z', motif: 'Premier chiffrement' }];
  // ADR-0101 : sur option, le sel de pseudonymisation déjà généré, que l'exploitation renouvelle.
  if (options.selDePseudonymisation) {
    registreDesCles.push({ nature: 'SEL_GENERE', libelle: 'Sel de pseudonymisation généré', versionDeCle: 'sel-v1',
      par: 'systeme', le: '2026-11-18T14:05:00Z', motif: 'Première extraction pseudonymisée' });
  }
  await page.route('**/api/exploitation/etablissements/*/cles**', async (route) => {
    if (route.request().method() === 'POST') {
      const demande = route.request().postDataJSON() as Record<string, unknown>;
      const pivotee = { nature: 'PIVOTEE', libelle: 'Pivotée',
        versionDeCle: `https://coffre.vault.azure.net/keys/telesoin-sq-cn/v${registreDesCles.length + 1}`,
        par: 'exploitation', le: '2026-11-19T14:00:00Z', motif: String(demande['motif']) };
      registreDesCles.push(pivotee);
      await route.fulfill({ json: pivotee });
      return;
    }
    await route.fulfill({ json: registreDesCles as object });
  });
  // Déclarée après l'adresse générique des clés : Playwright retient la dernière déclarée qui correspond.
  await page.route('**/api/exploitation/etablissements/*/cles/sel/renouvellement', async (route) => {
    const demande = route.request().postDataJSON() as Record<string, unknown>;
    const versions = registreDesCles.filter((evenement) => String(evenement['nature']).startsWith('SEL_')).length;
    const renouvele = { nature: 'SEL_RENOUVELE', libelle: 'Sel de pseudonymisation renouvelé',
      versionDeCle: `sel-v${versions + 1}`, par: 'exploitation', le: '2026-11-19T15:00:00Z',
      motif: String(demande['motif']) };
    registreDesCles.push(renouvele);
    await route.fulfill({ json: renouvele });
  });
  await page.route('**/api/exploitation/etablissements/*/acces-locaux**', async (route) => {
    const methode = route.request().method();
    if (methode === 'POST') {
      const demande = route.request().postDataJSON() as Record<string, unknown>;
      const acces = { ...demande, autorisePar: 'exploitation', autoriseLe: '2026-11-18T14:00:00Z',
        revoirAvant: `${String(demande['revoirAvant'])}T00:00:00Z`, enVigueur: true };
      accesLocauxSimules.push(acces);
      await route.fulfill({ status: 201, json: acces });
      return;
    }
    if (methode === 'DELETE') {
      accesLocauxSimules.splice(0, accesLocauxSimules.length);
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    await route.fulfill({ json: accesLocauxSimules as object });
  });

  await page.route('**/api/exploitation/etablissements/*/modules', async (route) => {
    await route.fulfill({ json: [...modules.values()] as object });
  });
  await page.route('**/api/exploitation/etablissements/*/modules/*/*', async (route) => {
    const [, cle, sens] = new URL(route.request().url()).pathname.match(/modules\/([^/]+)\/([^/]+)$/) ?? [];
    const module = modules.get(cle ?? '');
    if (sens === 'desactivation' && cle === 'usager') {
      await route.fulfill({
        status: 422,
        contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: '« usager » est requis par « telesurveillance », actif : désactivez « telesurveillance » d’abord.' },
      });
      return;
    }
    if (module) {
      modules.set(module.cle, { ...module, actif: sens === 'activation', du: sens === 'activation' ? '2026-11-17' : null });
    }
    await route.fulfill({ status: 204, body: '' });
  });

  // DYN-SA-05 — réglages : validés comme le ferait le serveur, sur bornes et choix.
  const reglages = new Map<string, Record<string, string>>();
  // FONC-T05 — configuration versionnée : un enregistrement qui change une valeur publie une version
  // signée des réglages, rendue avec eux du plus récent au plus ancien.
  const versionsDesReglages = new Map<string, { numero: number; valeurs: Record<string, string>; signePar: string; signeLe: string }[]>();
  await page.route('**/api/exploitation/etablissements/*/modules/*/configuration', async (route) => {
    const [, cle] = new URL(route.request().url()).pathname.match(/modules\/([^/]+)\/configuration$/) ?? [];
    const schema = (donneesModules.configuration as Record<string, { champs: { cle: string; minimum: number | null; maximum: number | null; choix: string[] }[]; valeurs: Record<string, string> }>)[cle ?? ''];
    if (!schema) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404, detail: `Aucun module « ${cle} ».` } });
      return;
    }
    const courantes = reglages.get(cle ?? '') ?? schema.valeurs;
    if (route.request().method() === 'PUT') {
      const saisie = (route.request().postDataJSON() as { valeurs: Record<string, string> }).valeurs;
      for (const champ of schema.champs) {
        const valeur = saisie[champ.cle];
        const nombre = Number(valeur);
        const horsBornes = champ.minimum !== null && champ.maximum !== null && (nombre < champ.minimum || nombre > champ.maximum);
        const horsChoix = champ.choix.length > 0 && valeur !== undefined && !champ.choix.includes(valeur);
        if (horsBornes || horsChoix) {
          await route.fulfill({
            status: 422,
            contentType: 'application/problem+json',
            json: { title: 'Règle métier', status: 422, detail: `« ${champ.cle} » doit être compris entre ${champ.minimum} et ${champ.maximum}.` },
          });
          return;
        }
      }
      const enregistrees = { ...courantes, ...saisie };
      reglages.set(cle ?? '', enregistrees);
      const versions = versionsDesReglages.get(cle ?? '') ?? [];
      if (JSON.stringify(versions[0]?.valeurs) !== JSON.stringify(enregistrees)) {
        versionsDesReglages.set(cle ?? '', [{ numero: versions.length + 1, valeurs: enregistrees, signePar: configurationVersionnee.signataires.exploitation, signeLe: configurationVersionnee.publieLe }, ...versions]);
      }
    }
    await route.fulfill({ json: { ...schema, valeurs: reglages.get(cle ?? '') ?? courantes, historique: versionsDesReglages.get(cle ?? '') ?? [] } });
  });

  // ------------------------------------------------ FONC-S13 — gouvernance de l'IA
  /*
   * Registre des autorisations d'IA (données : e2e/exigences/donnees/gouvernance-ia.json), déclaré
   * après la route générique des établissements. L'état part de la continuité — module d'IA actif,
   * registre vide —, comme un établissement d'avant le registre. Une inscription l'autorise; un
   * retrait le suspend et le module d'IA cesse d'être offert, comme le décide le serveur.
   */
  interface AutorisationIaSimulee {
    identifiant: string;
    etat: string;
    conditionsEnVigueur: string[];
    decisions: object[];
    [rubrique: string]: unknown;
  }
  const autorisationsIa: AutorisationIaSimulee[] = [];
  const rubriquesIa: readonly (readonly [string, string])[] = [
    ['reference', 'la référence de l’écrit'],
    ['natureEtFinalites', 'a) la nature et les finalités'],
    ['typesDeDonnees', 'b) les types de données traitées'],
    ['mesures', 'c) les mesures de sécurité, de gouvernance et de transparence'],
    ['tiers', 'd) les tiers impliqués (écrire « aucun » s’il n’y en a pas)'],
    ['lieuDeTraitement', 'e) le lieu d’hébergement ou de traitement'],
  ];
  const iaEnVigueur = (): boolean => autorisationsIa.some((autorisation) => autorisation.etat === 'EN_VIGUEUR');
  const situationIa = (): string => {
    const module = modules.get('ia-assistance');
    if (iaEnVigueur()) return 'AUTORISEE';
    if (!module?.du || module.au) return 'NON_AUTORISEE';
    return autorisationsIa.length === 0 ? 'ACTIVE_SANS_AUTORISATION_ENREGISTREE' : 'SUSPENDUE';
  };
  const offrirLIa = (offerte: boolean): void => {
    const module = modules.get('ia-assistance');
    if (module?.du && !module.au) modules.set(module.cle, { ...module, actif: offerte });
  };
  await page.route('**/api/exploitation/etablissements/*/autorisations-ia', async (route) => {
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[4] ?? '');
    if (route.request().method() !== 'POST') {
      await route.fulfill({
        json: { etablissement: code, situation: situationIa(), autorisations: autorisationsIa, usages: donneesGouvernanceIa.usages },
      });
      return;
    }
    const corps = route.request().postDataJSON() as Record<string, unknown>;
    const manquante = rubriquesIa.find(([cle]) => !String(corps[cle] ?? '').trim());
    if (manquante) {
      await route.fulfill({
        status: 422,
        contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: `Rubrique manquante (Contrat 10.26.02) : ${manquante[1]}.` },
      });
      return;
    }
    const autorisation: AutorisationIaSimulee = {
      ...corps,
      identifiant: `00000000-0000-0000-0000-${String(autorisationsIa.length + 1).padStart(12, '0')}`,
      etat: 'EN_VIGUEUR',
      conditionsEnVigueur: corps['conditions'] ? [String(corps['conditions'])] : [],
      inscritePar: 'exploitation',
      inscriteA: new Date().toISOString(),
      decisions: [],
    };
    autorisationsIa.unshift(autorisation);
    offrirLIa(true);
    await route.fulfill({ status: 201, json: autorisation });
  });
  await page.route('**/api/exploitation/etablissements/*/autorisations-ia/*/decisions', async (route) => {
    const [, identifiant] = new URL(route.request().url()).pathname.match(/autorisations-ia\/([^/]+)\/decisions$/) ?? [];
    const autorisation = autorisationsIa.find((candidate) => candidate.identifiant === identifiant);
    if (!autorisation) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404, detail: 'Aucune autorisation de ce nom.' } });
      return;
    }
    const corps = route.request().postDataJSON() as { nature: string; texte: string; effectifDu: string | null };
    autorisation.decisions.push({ ...corps, effectifDu: corps.effectifDu ?? donneesGouvernanceIa.scenario.aujourdHui, saisiePar: 'exploitation', saisieA: new Date().toISOString() });
    if (corps.nature === 'RETRAIT') {
      autorisation.etat = 'RETIREE';
      offrirLIa(iaEnVigueur());
    } else {
      autorisation.conditionsEnVigueur.push(corps.texte);
    }
    await route.fulfill({ json: autorisation });
  });
  // Plus précise que la bascule des modules : sans autorisation en vigueur, l'IA ne s'active pas.
  await page.route('**/api/exploitation/etablissements/*/modules/ia-assistance/activation', async (route) => {
    if (iaEnVigueur()) {
      await route.fallback();
      return;
    }
    await route.fulfill({
      status: 422,
      contentType: 'application/problem+json',
      json: { title: 'Règle métier', status: 422, detail: donneesGouvernanceIa.scenario.refusActivation },
    });
  });
  /*
   * Devis 20.3 (ADR-0027) — le moteur retenu par l'établissement, système par système. Comme le serveur :
   * le motif est exigé, un moteur non offert est refusé, un modèle n'est retenu que sous une autorisation
   * en vigueur (celle des données d'essai l'est), et le choix s'inscrit à l'historique, daté.
   */
  const usagesIa = structuredClone(donneesGouvernanceIa.usages).map((usage) => ({
    ...usage,
    moteurs: { ...usage.moteurs, choix: [] as object[] },
  }));
  await page.route('**/api/gouvernance-ia', async (route) => {
    await route.fulfill({ json: { ...donneesGouvernanceIa.etablissement, usages: usagesIa } });
  });
  await page.route('**/api/gouvernance-ia/systemes/*/moteur', async (route) => {
    const systeme = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[4] ?? '');
    const usage = usagesIa.find((candidat) => candidat.cle === systeme);
    const corps = route.request().postDataJSON() as { moteur: string; effectifDu: string | null; motif: string };
    const moteur = usage?.moteurs.offerts.find((offert) => offert.cle === corps.moteur);
    const refus = (detail: string, status = 422) =>
      route.fulfill({ status, contentType: 'application/problem+json', json: { title: 'Règle métier', status, detail } });
    if (!usage) {
      await refus(`Aucun système d'IA « ${systeme} » n'est déclaré par la plateforme.`, 404);
      return;
    }
    if (!moteur) {
      await refus(`Ce moteur n'est pas offert pour « ${systeme} ».`);
      return;
    }
    if (!corps.motif?.trim()) {
      await refus(donneesGouvernanceIa.scenario.choixDeMoteur.motifManquant);
      return;
    }
    const choix = {
      moteur: moteur.cle,
      effectifDu: corps.effectifDu ?? donneesGouvernanceIa.scenario.aujourdHui,
      motif: corps.motif.trim(),
      saisiPar: 'administration',
      saisiA: new Date().toISOString(),
    };
    usage.moteurs.choix.unshift(choix);
    if (choix.effectifDu <= donneesGouvernanceIa.scenario.aujourdHui) {
      usage.moteurs.retenu = moteur;
      usage.moteur = moteur.signature;
    }
    await route.fulfill({ status: 201, json: choix });
  });
  await page.route('**/api/gouvernance-ia/inventaire', async (route) => {
    const { etablissement, situation, autorisations } = donneesGouvernanceIa.etablissement;
    const tiers = usagesIa.flatMap((usage) => usage.moteurs.offerts).filter((moteur) => moteur.transmetHorsDuParc);
    await route.fulfill({
      headers: {
        'Content-Disposition': `attachment; filename="inventaire-ia-${etablissement}-${donneesGouvernanceIa.scenario.aujourdHui}.json"`,
      },
      json: {
        etablissement,
        jour: donneesGouvernanceIa.scenario.aujourdHui,
        produitA: new Date().toISOString(),
        situation,
        systemes: usagesIa,
        tiers,
        autorisations,
      },
    });
  });

  // ------------------------------------------------ FONC-S12 — nouveautés
  /*
   * Version en service et notes de livraison (données : e2e/exigences/donnees/nouveautes.json, notes
   * reprises du fichier livré, telesoin-infrastructure/src/main/resources/livraison). Ouvert à tout
   * compte, comme le serveur; en lecture seule.
   */
  await page.route('**/api/nouveautes', async (route) => {
    await route.fulfill({ json: donneesNouveautes.nouveautes });
  });

  // ------------------------------------------------ FONC-S08 — événements de sécurité
  /*
   * Registre des événements de sécurité et détections (données : e2e/exigences/donnees/
   * evenements-de-securite.json), déclaré après la route générique des établissements. Comme le serveur :
   * tout s'ajoute, rien ne se réécrit; un second signalement est refusé; une rubrique i) sans description
   * ni raison est refusée; qualifier une détection la retire de la file, et l'ouvrir crée un événement.
   */
  type EvenementSimule = Record<string, unknown> & { identifiant: string; inscriptions: object[] };
  const evenementsSecurite: EvenementSimule[] = structuredClone(donneesEvenementsDeSecurite.evenements) as EvenementSimule[];
  const detectionsSecurite = structuredClone(donneesEvenementsDeSecurite.detections) as Record<string, unknown>[];
  const refusSecurite = (detail: string) => ({
    status: 422,
    contentType: 'application/problem+json',
    json: { title: 'Règle métier', status: 422, detail },
  });
  const ouvrirSimule = (etablissement: string, titre: string, origine: string): EvenementSimule => {
    const maintenant = new Date().toISOString();
    const evenement: EvenementSimule = {
      identifiant: `00000000-0000-0000-0000-${String(evenementsSecurite.length + 100).padStart(12, '0')}`,
      etablissement, titre, origine, priseDeConnaissance: maintenant, ouvertPar: 'exploitation', ouvertA: maintenant,
      etape: 'A_SIGNALER', signale: false, ecartDeSignalementSecondes: 0, signalement: null, inscriptions: [], rapport: null,
    };
    evenementsSecurite.unshift(evenement);
    return evenement;
  };
  const inscrireSimule = (evenement: EvenementSimule, nature: string, corps: Record<string, unknown>): void => {
    const precisions: Record<string, unknown> = { MESURE: corps['etat'], PREUVE: corps['conservation'], COMPLEMENT: corps['rubrique'] };
    evenement.inscriptions.push({
      identifiant: `00000000-0000-0000-0000-${String(evenement.inscriptions.length + 500).padStart(12, '0')}`,
      nature, texte: corps['texte'] ?? corps['description'], precision: precisions[nature] ?? null,
      date: corps['date'] ?? null, mesure: corps['mesure'] ?? null, auteur: 'exploitation', a: new Date().toISOString(),
    });
  };
  await page.route('**/api/exploitation/evenements-de-securite', async (route) => {
    await route.fulfill({ json: evenementsSecurite });
  });
  await page.route('**/api/exploitation/detections-de-securite', async (route) => {
    await route.fulfill({ json: detectionsSecurite });
  });
  await page.route('**/api/exploitation/detections-de-securite/passage', async (route) => {
    await route.fulfill({ json: { proposees: 0, aQualifier: detectionsSecurite } });
  });
  await page.route('**/api/exploitation/etablissements/*/detections-de-securite/*/qualification', async (route) => {
    const [, code, identifiant] = new URL(route.request().url()).pathname.match(/etablissements\/([^/]+)\/detections-de-securite\/([^/]+)\//) ?? [];
    const corps = route.request().postDataJSON() as { decision: string; motif: string | null; titre: string | null };
    const indice = detectionsSecurite.findIndex((detection) => detection['identifiant'] === identifiant);
    if (!corps.motif) {
      await route.fulfill(refusSecurite('Renseignement manquant : le motif de la qualification.'));
      return;
    }
    const [detection] = detectionsSecurite.splice(indice, 1);
    const ouvert = corps.decision === 'OUVERTE' ? ouvrirSimule(decodeURIComponent(code ?? ''), corps.titre ?? '', 'DETECTION') : null;
    await route.fulfill({ json: { ...detection, decision: corps.decision, motif: corps.motif, evenement: ouvert?.identifiant ?? null, qualifieePar: 'exploitation' } });
  });
  await page.route('**/api/exploitation/etablissements/*/evenements-de-securite', async (route) => {
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[4] ?? '');
    const corps = route.request().postDataJSON() as { titre: string | null };
    await route.fulfill({ status: 201, json: ouvrirSimule(code, corps.titre ?? '', 'SAISIE') });
  });
  await page.route('**/api/exploitation/etablissements/*/evenements-de-securite/*/*', async (route) => {
    const [, identifiant, suite] = new URL(route.request().url()).pathname.match(/evenements-de-securite\/([^/]+)\/([^/]+)$/) ?? [];
    const evenement = evenementsSecurite.find((candidat) => candidat.identifiant === identifiant);
    if (!evenement) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404, detail: 'Aucun événement de ce nom.' } });
      return;
    }
    const corps = route.request().postDataJSON() as Record<string, unknown>;
    if (suite === 'signalement') {
      if (evenement['signale']) {
        await route.fulfill(refusSecurite('Cet événement est déjà signalé : ce qui s’apprend ensuite s’ajoute en complément.'));
        return;
      }
      if (!corps['renseignementsVises'] === !corps['raisonSiInconnus']) {
        await route.fulfill(refusSecurite(donneesEvenementsDeSecurite.scenario.refusRubrique));
        return;
      }
      Object.assign(evenement, {
        etape: 'SIGNALE', signale: true,
        signalement: { ...corps, signalePar: 'exploitation', signaleA: new Date().toISOString() },
      });
      (corps['mesures'] as Record<string, unknown>[]).forEach((mesure) => inscrireSimule(evenement, 'MESURE', mesure));
    } else if (suite === 'rapport') {
      Object.assign(evenement, { etape: 'RAPPORT_PRODUIT', rapport: { ...corps, produitPar: 'exploitation', produitA: new Date().toISOString() } });
    } else {
      const natures: Record<string, string> = { mesures: 'MESURE', 'comptes-rendus': 'COMPTE_RENDU', preuves: 'PREUVE', complements: 'COMPLEMENT' };
      inscrireSimule(evenement, natures[suite ?? ''] ?? 'MESURE', corps);
    }
    await route.fulfill({ json: evenement });
  });
  await page.route('**/api/evenements-de-securite', async (route) => {
    await route.fulfill({ json: evenementsSecurite.filter((evenement) => evenement['etablissement'] === 'SQ-CN') });
  });
  await page.route('**/api/evenements-de-securite/*/observations', async (route) => {
    const [, identifiant] = new URL(route.request().url()).pathname.match(/evenements-de-securite\/([^/]+)\/observations$/) ?? [];
    const evenement = evenementsSecurite.find((candidat) => candidat.identifiant === identifiant)!;
    const corps = route.request().postDataJSON() as { texte: string };
    evenement.inscriptions.push({
      identifiant: '00000000-0000-0000-0000-000000000900', nature: 'OBSERVATION', texte: corps.texte, precision: null,
      date: null, mesure: null, auteur: 'admin.capitale', a: new Date().toISOString(),
    });
    await route.fulfill({ json: evenement });
  });

  // US-102 — déclarée après la route générique : Playwright consulte d'abord la plus récente.
  await page.route('**/api/exploitation/etablissements/*/administrateurs', async (route) => {
    if (route.request().method() === 'POST') {
      const corps = route.request().postDataJSON() as { identifiant: string; nomAffichage: string };
      await route.fulfill({
        status: 201,
        json: { identifiant: corps.identifiant, nomAffichage: corps.nomAffichage, actif: true, motDePasseAChanger: true },
      });
      return;
    }
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[4] ?? '');
    await route.fulfill({
      json: (code === 'SQ-CN'
        ? [{ identifiant: 'admin.capitale', nomAffichage: 'Administration Capitale-Nationale', actif: true, motDePasseAChanger: false }]
        : []) as object,
    });
  });

  // ADR-0204 — modules, demandes de soutien et comptes de l'espace de super-administration. Les comptes
  // déclarés juste après remplacent ceux de ce jeu, comme le voulait chaque écran qui les lit déjà.
  await simulerLaSuperAdministration(page);

  await page.route('**/api/administration/comptes', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({ status: 201, json: { identifiant: 'nouvelle.agente', nomAffichage: 'Nouvelle agente', etablissement: 'SQ-CN', roles: ['ROLE_TS_INSCRIPTION'], actif: true, verrouille: false, motDePasseAChanger: true } });
      return;
    }
    await route.fulfill({
      json: [
        { identifiant: 'inf.tremblay', nomAffichage: 'Tremblay, Julie', etablissement: 'SQ-CN', roles: ['ROLE_TS_INTERVENANT'], actif: true, verrouille: false, motDePasseAChanger: false },
        { identifiant: 'magasin.capitale', nomAffichage: 'Magasin', etablissement: 'SQ-CN', roles: ['ROLE_TS_PARC'], actif: false, verrouille: false, motDePasseAChanger: false },
      ] as object,
    });
  });

  await page.route('**/api/administration/comptes/*/**', async (route) => {
    await route.fulfill({ status: 204, body: '' });
  });
  // ADR-0261 — liaison Entra ID préparée par l'administration (données : e2e/donnees/entra-id-ecrans.json,
  // « liaisonPreparee »). Déclarée après l'adresse générique des comptes, qu'elle précise.
  const liaisonsPrepareesSimulees = new Map<string, Record<string, unknown>>();
  const { liaisonPreparee } = donneesEntra;
  await page.route('**/api/administration/comptes/liaisons-preparees', async (route) => {
    await route.fulfill({ json: [...liaisonsPrepareesSimulees.values()] as object });
  });
  await page.route(/\/api\/administration\/comptes\/[^/]+\/liaison-(institutionnelle|preparee(\/revocation)?)$/, async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/');
    const compte = decodeURIComponent(morceaux[4] ?? '');
    if (morceaux[5] === 'liaison-institutionnelle') {
      await route.fulfill({ json: { compte, emetteur: liaisonPreparee.emetteur, liee: false, lieeLe: null,
        preparee: liaisonsPrepareesSimulees.get(compte) ?? null } });
      return;
    }
    if (morceaux[6] === 'revocation') {
      liaisonsPrepareesSimulees.delete(compte);
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    const { objet } = route.request().postDataJSON() as { objet: string };
    if (objet.toLowerCase() === liaisonPreparee.objetDejaLie) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: liaisonPreparee.refusDejaLie } });
      return;
    }
    const nouvelle = { compte, objet: objet.toLowerCase(), sujet: null, prepareePar: liaisonPreparee.prepareePar,
      prepareeLe: liaisonPreparee.prepareeLe, expireLe: liaisonPreparee.expireLe };
    liaisonsPrepareesSimulees.set(compte, nouvelle);
    await route.fulfill({ status: 201, json: nouvelle });
  });

  await page.route('**/api/objets-connectes/contrat-d-integration', async (route) => {
    await route.fulfill({
      json: {
        protocoles: [
          { code: 'BLE_GATT', libelle: 'Bluetooth Low Energy — profils de santé GATT', exigeUnePasserelle: true },
          { code: 'HTTPS_WEBHOOK', libelle: 'Rappel HTTPS du fabricant', exigeUnePasserelle: false },
        ],
        formats: [
          { code: 'GATT_BINAIRE', libelle: 'Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)' },
          { code: 'JSON_TELESOIN', libelle: 'JSON normalisé VINA TÉLÉSOIN' },
        ],
        familles: [
          { code: 'OXYMETRE', libelle: 'Oxymètre de pouls', parametres: ['SATURATION_OXYGENE', 'FREQUENCE_CARDIAQUE'] },
          { code: 'PASSERELLE', libelle: 'Passerelle cellulaire', parametres: [] },
        ],
        parametres: [
          { code: 'SATURATION_OXYGENE', libelle: 'Saturation en oxygène', unite: '%', codeLoinc: '59408-5' },
          { code: 'CHUTE_DETECTEE', libelle: 'Chute détectée', unite: '', codeLoinc: '' },
        ],
        modesDeCollecte: [
          { code: 'AUTOMATIQUE', libelle: "Transmission automatique de l'appareil" },
          { code: 'CARNET', libelle: "Report d'un carnet papier" },
        ],
      } as object,
    });
  });

  await page.route('**/api/objets-connectes/modeles**', async (route) => {
    await route.fulfill({ json: options.modeles ?? MODELES_SIMULES });
  });

  await page.route('**/api/objets-connectes/appairages**', async (route) => {
    if (route.request().method() !== 'GET') {
      await repondreALEcriture(route, options, 'Appareil connecté au dossier.');
      return;
    }
    await route.fulfill({ json: options.appairages ?? PAGE_VIDE });
  });

  await page.route('**/api/objets-connectes/trames**', async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fulfill({
        status: 202,
        json: { numeroDeSerie: 'SN', usager: 'u', mesuresEnregistrees: 1, alertesGenerees: 0,
                parametres: ['SATURATION_OXYGENE'] },
      });
      return;
    }
    await route.fulfill({ json: PAGE_VIDE });
  });

  /*
   * Banc d'essai : il décode sans rien écrire.
   * La fixture rend les deux verdicts — compris et non compris — car c'est la distinction que
   * l'écran doit rendre lisible, et un banc qui réussit toujours ne prouverait rien.
   */
  await page.route('**/api/objets-connectes/banc-essai', async (route) => {
    const corps = route.request().postDataJSON() as { chargeHexadecimale?: string };
    const lisible = /^[0-9a-fA-F\s]*$/.test(corps?.chargeHexadecimale ?? '');
    await route.fulfill({
      json: lisible
        ? {
            decodee: true,
            codeModele: 'BLE-OXYMETRE-GENERIQUE',
            format: 'GATT_BINAIRE',
            libelleFormat: 'Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)',
            protocole: 'BLE_GATT',
            lectures: [
              {
                parametre: 'SATURATION_OXYGENE',
                libelleParametre: 'Saturation en oxygène',
                valeur: 94,
                unite: '%',
                codeLoinc: '59408-5',
                priseA: '2026-08-21T14:24:53Z',
              },
              {
                parametre: 'FREQUENCE_CARDIAQUE',
                libelleParametre: 'Fréquence cardiaque',
                valeur: 72,
                unite: '/min',
                codeLoinc: '8867-4',
                priseA: '2026-08-21T14:24:53Z',
              },
            ],
            motifDEchec: null,
          }
        : {
            decodee: false,
            codeModele: 'BLE-OXYMETRE-GENERIQUE',
            format: 'GATT_BINAIRE',
            libelleFormat: 'Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)',
            protocole: 'BLE_GATT',
            lectures: [],
            motifDEchec: 'Charge hexadécimale illisible : not a hexadecimal digit: "Z" = 90',
          },
    });
  });

  // Attribution d'un appareil : plus spécifique que « /api/parc », donc déclarée après pour que
  // Playwright la retienne d'abord.
  await page.route('**/api/parc/*/attribution', async (route) => {
    await repondreALEcriture(route, options, 'Appareil attribué.');
  });

  await page.route('**/api/parc', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({ status: 201, json: { identifiant: 'OXY-2026-0042', message: 'Appareil entré en parc.' } });
      return;
    }
    await route.fallback();
  });

  await page.route('**/api/objets-connectes/simulation', async (route) => {
    await route.fulfill({
      json: {
        numeroDeSerie: 'OXY-1',
        codeModele: 'BLE-OXYMETRE-GENERIQUE',
        chargeHexadecimale: '0158006800EA0708120D1A27',
        champs: { caracteristiqueGatt: '0x2A5E' },
        recueA: '2026-08-18T12:00:00Z',
      },
    });
  });

  await page.route('**/api/usagers/*/dossier', async (route) => {
    await route.fulfill({ json: (options.dossier ?? dossier) as object });
  });

  await page.route('**/api/espace-usager/*', async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fallback();
      return;
    }
    await route.fulfill({ json: (options.espace ?? espace) as object });
  });

  await page.route('**/api/espace-usager/*/mesures', async (route) => {
    await repondreALEcriture(route, options, 'Mesure enregistrée. Merci.');
  });

  await page.route('**/api/espace-usager/*/questionnaires/**', async (route) => {
    await repondreALEcriture(route, options, 'Questionnaire transmis. Merci.');
  });

  // Enregistrée après « /api/espace-usager/* » : Playwright retient la dernière route déclarée
  // qui correspond, et la règle générique absorberait sinon cette adresse-ci.
  await page.route('**/api/espace-usager/mes-acces', async (route) => {
    await route.fulfill({ json: options.mesAcces ?? MES_ACCES_SIMULES });
  });

  // « Mon compte » (section 10.5) : la vue de l'utilisateur sur lui-même, et sur qui voit son
  // dossier. Le retrait d'un consentement passe par POST, non par DELETE : le motif voyage dans le
  // corps, et un corps sur DELETE se perd en chemin chez certains mandataires.
  // Profils : nom, métier et photo de la personne connectée. Les métiers proposés viennent du
  // référentiel « profession » (FONC-T03), servi plus haut avec les autres référentiels.
  await page.route('**/api/profils/moi', async (route) => {
    if (route.request().method() !== 'GET') {
      await repondreALEcriture(route, options, 'Profil enregistré.');
      return;
    }
    await route.fulfill({ json: options.profil ?? PROFIL_SIMULE });
  });

  await page.route('**/api/profils/moi/photo', async (route) => {
    await repondreALEcriture(route, options, 'Photo enregistrée.');
  });

  await page.route('**/api/mon-compte', async (route) => {
    await route.fulfill({ json: (options.monCompte ?? monCompteIntervenant) as object });
  });

  await page.route('**/api/suivis/consentements/*/revocation', async (route) => {
    await repondreALEcriture(route, options, 'Accès retiré.');
  });

  await page.route('**/api/alertes/*/**', async (route) => {
    await repondreALEcriture(route, options, 'Traitée.');
  });

  // ------------------------------------------------------------ Dossier de santé

  // Les adresses les plus spécifiques d'abord : Playwright retient la dernière déclarée qui
  // correspond, et un motif générique déclaré après capturerait tout ce qui suit.
  await page.route('**/api/usagers/*/sante/chronologie', async (route) => {
    await route.fulfill({ json: CHRONOLOGIE_SIMULEE as object });
  });

  await page.route('**/api/usagers/*/sante/produits**', async (route) => {
    const terme = new URL(route.request().url()).searchParams.get('terme') ?? '';
    await route.fulfill({
      json: (terme.length < 3
        ? []
        : PRODUITS_SIMULES.filter((produit) =>
            produit.libelle.toLowerCase().includes(terme.toLowerCase()),
          )) as object,
    });
  });

  await page.route('**/api/usagers/*/sante/problemes**', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({ status: 201, json: DOSSIER_DE_SANTE_SIMULE.problemes[0] as object });
      return;
    }
    await route.fulfill({ json: DOSSIER_DE_SANTE_SIMULE.problemes as object });
  });

  await page.route('**/api/usagers/*/sante/allergies**', async (route) => {
    await route.fulfill({
      status: route.request().method() === 'POST' ? 201 : 200,
      json: DOSSIER_DE_SANTE_SIMULE.allergies as object,
    });
  });

  await page.route('**/api/usagers/*/sante/medication**', async (route) => {
    await route.fulfill({
      status: route.request().method() === 'POST' ? 201 : 200,
      json: DOSSIER_DE_SANTE_SIMULE.medication as object,
    });
  });

  await page.route('**/api/usagers/*/sante/consultations**', async (route) => {
    await route.fulfill({
      status: route.request().method() === 'POST' ? 201 : 200,
      json: DOSSIER_DE_SANTE_SIMULE.consultations[0] as object,
    });
  });

  await page.route('**/api/usagers/*/sante', async (route) => {
    await route.fulfill({ json: DOSSIER_DE_SANTE_SIMULE as object });
  });

  // Devis 4.1 (US-452) : sans règle de consignation, la permission seule décide — tous les volets.
  await page.route('**/api/sante/volets-permis', async (route) => {
    await route.fulfill({
      json: options.voletsPermis ?? { problemes: true, allergies: true, medication: true, consultations: true },
    });
  });

  await page.route('**/api/espace-usager/*/sante', async (route) => {
    await route.fulfill({ json: DOSSIER_DE_SANTE_SIMULE as object });
  });

  // ------------------------------------------------------------ Aide à l'interprétation

  await page.route('**/api/interpretations/*/revue', async (route) => {
    await route.fulfill({
      json: { ...SYNTHESE_SIMULEE, statuee: true, opposable: true, etat: 'Validée par inf.tremblay' } as object,
    });
  });

  await page.route('**/api/interpretations/*/recommandations/*/retenir', async (route) => {
    await route.fulfill({
      status: 201,
      json: {
        identifiantTache: 't1',
        libelle: 'Joindre la personne pour évaluation clinique',
        echeance: '2026-08-19T15:00:00Z',
        dejaOuverte: false,
      } as object,
    });
  });

  await page.route('**/api/interpretations/*', async (route) => {
    await route.fulfill({ json: SYNTHESE_SIMULEE as object });
  });

  await page.route('**/api/interpretations/en-attente**', async (route) => {
    await route.fulfill({ json: [SYNTHESE_SIMULEE] as object });
  });

  await page.route('**/api/usagers/*/interpretations**', async (route) => {
    await route.fulfill({ json: [SYNTHESE_SIMULEE] as object });
  });

  await page.route('**/api/usagers/*/interpretation', async (route) => {
    await route.fulfill({ status: 201, json: SYNTHESE_SIMULEE as object });
  });

  await page.route('**/api/usagers/*/consentement-aide', async (route) => {
    await route.fulfill({ json: (options.consentementAide ?? CONSENTEMENT_SIMULE) as object });
  });

  // Devis 16.18 (US-472) — l'usager se prononce lui-même (données : e2e/donnees/mes-consentements.json).
  await page.route('**/api/registre-usagers/*/mes-consentements', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({ status: 201, json: { identifiant: 'd2', message: 'Déclaration consignée.' } });
      return;
    }
    await route.fulfill({ json: mesConsentements.avant });
  });
  await page.route('**/api/espace-usager/*/consentement-aide', async (route) => {
    await route.fulfill({ json: (options.consentementAide ?? CONSENTEMENT_SIMULE) as object });
  });

  await page.route('**/api/espace-usager/*/rapport-de-sante', async (route) => {
    if (route.request().method() === 'POST') {
      await route.fulfill({
        status: 202,
        json: {
          identifiant: 's1',
          message:
            'Votre rapport a été transmis à votre équipe de soins. Il vous sera présenté ici '
            + 'après relecture.',
        } as object,
      });
      return;
    }
    await route.fulfill({
      json: [
        {
          identifiant: 's1',
          redigeeA: SYNTHESE_SIMULEE.redigeeA,
          niveau: SYNTHESE_SIMULEE.niveau,
          niveauLibelle: SYNTHESE_SIMULEE.niveauLibelle,
          /*
           * Le résumé destiné à l'usagère, non celui destiné à l'équipe — et sans les
           * observations, qui citent les valeurs et le seuil appliqué. La fixture reproduit le
           * contrat du serveur : lui laisser l'ancien laisserait passer une régression que le
           * serveur, lui, refuse désormais.
           */
          resume:
            'Vos mesures des derniers jours ont été relues par votre équipe de soins. ' +
            'Une infirmière vous rappellera pour en parler avec vous.',
          recommandations: SYNTHESE_SIMULEE.recommandations,
          reluPar: 'inf.tremblay',
          commentaireDuRelecteur: 'À revoir au prochain appel.',
        },
      ] as object,
    });
  });

  // ------------------------------------------------------------ Organisation et conduite du suivi

  // Lot A1 (critère 1.3) : structure modifiable, rattachements, paramètres par lieu et charge.
  await simulerLeSocleOrganisationnel(page, ORGANISATION_SIMULEE);

  // Lot B1 (critères 3.2 à 3.5) : fiche synthèse, historique, recherche détaillée, consignes. Après le
  // registre, dont la route générale couvrirait sinon ces adresses.
  await simulerLaFicheUsager(page);
  // Addenda 1, Q13 (ADR-0177) : évaluations du RSIPA, importées d'un fichier et lues à la fiche.
  await simulerLImportRsipa(page);

  // Lot C1 (critères 2.1 à 2.5) : file des demandes, traitement, orientations et listes d'attente.
  await simulerLesDemandes(page);

  // Lot E1 (critère 5.1) : horaires, exceptions, absences et disponibilités des intervenants.
  await simulerLesHoraires(page);
  // Lot E2 (critères 5.2, 5.3, 5.8) : planification, assignation contrôlée et agenda unifié.
  await simulerLaPlanification(page);
  // Lot E3 (critères 2.7, 5.5, 5.11, 5.12) : remplacement, suspension et reprise, transfert de charge. Après la
  // planification, qu'elle précise.
  await simulerLaContinuite(page);
  await simulerLesPiecesJointes(page);
  await simulerLesRoutes(page);
  // Lot J1 (critères 19.12 et 5.4, ADR-0063) : suivi des interfaces HL7 v2 et changements de situation reçus.
  await simulerLesInterfaces(page);
  // Lot G2 (critère 9.1, ADR-0067) : tarifs et factures des prestataires.
  await simulerLaFacturation(page);
  // Lot J3 (critère 19.7, ADR-0065) : doublons d'usagers signalés par l'index patient.
  await simulerLesDoublons(page);
  // US-650 (ADR-0244) : file des demandes d'accès au portail faites par les usagers.
  await simulerLesDemandesDAcces(page);
  // US-630 (ADR-0250) : facturation des usagers court et long terme, établissement et exploitation.
  await simulerLaFacturationDesUsagers(page);
  // Lot G (critères 7.1 à 7.6, 9.1) : services rendus, corrections et file des écarts.
  await simulerLesServicesRendus(page);
  // Lot E4 (critères 5.9, 5.10) : charge de travail planifiée et réalisée, charges de cas et attributions.
  await simulerLesCharges(page);
  // Lot E5 (critères 5.6, 3.5) : suivi des interventions et de leur état; après les services rendus, qu'il précise.
  await simulerLeSuiviDesInterventions(page);
  // Lot I (critères 2.4, 8.1 à 8.6) : répertoire, mandats, portail; après les services rendus, qu'elle précise.
  await simulerLesPartenaires(page);
  // Lot K1 (critères 11.2 à 11.4) : rapports filtrés et triés, vues enregistrées, détail, dictionnaires.
  // Après la route générale du catalogue et celle des référentiels, qu'elles précisent.
  await simulerLesRapportsEtLesVues(page);
  // Addenda 1, Q33 (ADR-0175) : cibles de Santé Québec, leurs deux rapports et leur détail.
  await simulerLesCiblesDeSanteQuebec(page);
  // Critère 6.9 (ADR-0084) : la réconciliation des saisies de terrain en conflit, ouverte depuis sa tâche.
  await simulerLaReconciliation(page);
  // Critère 1.2 (ADR-0087) : les libellés de l'interface, surchargés par l'établissement et relus par la coquille.
  await simulerLesLibelles(page);
  // Critère 19.13 (ADR-0128) : l'import des dossiers de démarrage, simulé puis exécuté, et ses rapports.
  await simulerLImportDeDemarrage(page);
  // Critères 8.4 et 19.2 (ADR-0096) : les clients de l'API d'échange externe, enregistrés et révoqués.
  await simulerLesClientsExternes(page);
  // Critère 8.3 (ADR-0141) : les règles par type de prestataire, publiées en versions motivées.
  await simulerLesReglesDesTypes(page);
  // Critère 11.3 (ADR-0098) : constructeur de rapports et comptes de lecture analytique.
  await simulerLExploitationAutonome(page);
  // Critère 11.3 (ADR-0139) : tableaux de bord graphiques, sur le catalogue du constructeur.
  await simulerLesTableauxDeBord(page);

  await page.route('**/api/organisation/mes-equipes', async (route) => {
    await route.fulfill({ json: [ORGANISATION_SIMULEE.equipes[0]] as object });
  });

  // ADR-0166 — la prise en charge d'un usager par une équipe : aucune, puis celle que l'essai ouvre.
  let priseEnCharge: Record<string, unknown> | null = null;
  await page.route('**/api/suivis/*/prise-en-charge', async (route) => {
    if (route.request().method() === 'POST') {
      const { equipe } = route.request().postDataJSON() as { equipe: string };
      const choisie = ORGANISATION_SIMULEE.equipes.find((une) => une.identifiant === equipe);
      priseEnCharge = {
        episode: 'ep-prise-en-charge', equipe, libelleEquipe: choisie?.libelle ?? null, libelleEtat: 'Actif',
        depuis: '2026-11-30T15:00:00Z',
      };
      await route.fulfill({ status: 201, json: { episode: 'ep-prise-en-charge' } });
      return;
    }
    await (priseEnCharge ? route.fulfill({ json: priseEnCharge }) : route.fulfill({ status: 204 }));
  });

  await page.route('**/api/organisation/equipes**', async (route) => {
    await route.fulfill({ json: ORGANISATION_SIMULEE.equipes as object });
  });

  await page.route('**/api/parc/usagers/*', async (route) => {
    await route.fulfill({
      json: [
        {
          numeroDeSerie: 'OXY-001',
          libelleFamille: 'Oxymètre de pouls',
          modele: 'Nonin 3230',
          libelleEtat: 'Chez l’usager',
          attribueA: '2026-07-01T12:00:00Z',
          reattributions: 1,
        },
      ] as object,
    });
  });

  await page.route('**/api/tableau-bord/usagers/*/alertes**', async (route) => {
    await route.fulfill({
      json: [
        {
          identifiant: 'al1',
          niveau: 'URGENTE',
          motif: 'Saturation sous le plancher',
          etat: 'OUVERTE',
          genereeA: '2026-08-15T13:05:00Z',
        },
      ] as object,
    });
  });

  await page.route('**/api/communication/mes-conversations', async (route) => {
    await route.fulfill({
      json: {
        messagesNonLus: 2,
        conversationsAvecDuNonLu: 1,
        conversations: [
          {
            usager: USAGER_SIMULE,
            nomAffichage: 'Louise Tremblay',
            messagesNonLus: 2,
            dernierMessageA: '2026-08-19T15:20:00Z',
            dernierAuteur: USAGER_SIMULE,
            nomDernierAuteur: 'Louise Tremblay',
            apercu: 'Je me sens un peu plus essoufflée depuis hier soir.',
          },
          {
            usager: '33333333-3333-4333-8333-333333333333',
            nomAffichage: 'Sophie Boucher',
            messagesNonLus: 0,
            dernierMessageA: '2026-08-17T09:05:00Z',
            dernierAuteur: 'inf.tremblay',
            nomDernierAuteur: 'Julie Tremblay, infirmière',
            apercu: 'Bonjour, votre prochaine pesée est prévue jeudi matin.',
          },
        ],
      } as object,
    });
  });

  await page.route('**/api/appels/compteurs**', async (route) => {
    await route.fulfill({
      json: { ouverts: 24, aboutis: 19, manques: 5, dureeTotaleMinutes: 312 } as object,
    });
  });

  await page.route('**/api/interventions/charge**', async (route) => {
    await route.fulfill({
      json: { nombreDeNotes: 41, dureeTotaleMinutes: 620, usagersRejoints: 17 } as object,
    });
  });

  // ------------------------------------------------ FONC-S06 — destruction
  /*
   * Instructions de destruction, exécution et attestation (données : e2e/exigences/donnees/destruction.json),
   * déclarées après la route générique des établissements. Comme le serveur : une instruction consignée
   * s'ajoute en tête, à exécuter; l'exécuter y attache le journal d'effacement, une seule fois; seules les
   * instructions de l'établissement du compte lui sont rendues.
   */
  type InstructionSimulee = Record<string, unknown> & { identifiant: string; etablissement: string; execution: unknown };
  const instructionsDeDestruction = structuredClone(donneesDestruction.instructions) as InstructionSimulee[];
  const attestationPdf = async (route: Parameters<Parameters<Page['route']>[1]>[0], identifiant: string) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/pdf',
      headers: { 'Content-Disposition': `attachment; filename="attestation-destruction-${identifiant}.pdf"` },
      // Document PDF minimal mais valide : en-tête, catalogue vide, fin de fichier.
      body: Buffer.from('%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n', 'latin1'),
    });
  };
  await page.route('**/api/exploitation/destructions', async (route) => {
    await route.fulfill({ json: instructionsDeDestruction });
  });
  await page.route('**/api/exploitation/etablissements/*/destructions', async (route) => {
    const etablissement = new URL(route.request().url()).pathname.split('/').at(-2)!;
    const saisie = route.request().postDataJSON() as Record<string, unknown>;
    const consignee: InstructionSimulee = {
      ...saisie, identifiant: `0d0d0d0d-0000-4000-8000-${String(instructionsDeDestruction.length + 100).padStart(12, '0')}`,
      etablissement, consigneePar: 'exploitation', consigneeA: '2026-11-17T15:00:00Z', situation: 'A_EXECUTER',
      joursRestants: 13, execution: null,
    };
    instructionsDeDestruction.unshift(consignee);
    await route.fulfill({ status: 201, json: consignee });
  });
  await page.route('**/api/exploitation/etablissements/*/destructions/*/execution', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2)!;
    const instruction = instructionsDeDestruction.find((candidate) => candidate.identifiant === identifiant);
    if (!instruction || instruction.execution) {
      await route.fulfill({
        status: 422, contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: "Cette instruction a déjà été exécutée; son journal d'effacement en fait foi." },
      });
      return;
    }
    instruction.execution = structuredClone(donneesDestruction.execution);
    instruction['situation'] = 'EXECUTEE_DANS_LE_DELAI';
    await route.fulfill({ json: instruction });
  });
  await page.route('**/api/exploitation/etablissements/*/destructions/*/attestation', async (route) => {
    await attestationPdf(route, new URL(route.request().url()).pathname.split('/').at(-2)!);
  });
  await page.route('**/api/destructions', async (route) => {
    await route.fulfill({ json: instructionsDeDestruction.filter((instruction) => instruction.etablissement === 'SQ-CN') });
  });
  await page.route('**/api/destructions/*/attestation', async (route) => {
    await attestationPdf(route, new URL(route.request().url()).pathname.split('/').at(-2)!);
  });

  // Lot 10 (critère 16.18) : déclarées en dernier, elles l'emportent sur le registre et les référentiels.
  await simulerLesConsentementsParFinalite(page);

  // Lot D1 (critères 4.2 et 4.11) : plans d'intervention, versions et comparaison.
  await simulerLesPlansDIntervention(page);

  // Lot TI 9 (critère 16.19) : calendrier de conservation, gels et épurations.
  await simulerLaConservation(page);

  // Lot TI 12 (critère 16.7) : accès de soutien demandés, décidés, signalés et journalisés.
  await simulerLeSoutien(page);
  // Lot A4 (critère 4.8) : signature, cosignature et approbation des plans et des fiches; règles.
  await simulerLesSignatures(page);
  // Lot TI 16 (critère 15.3) : notes de version; reprend « Nouveautés », qu'elles complètent.
  await simulerLesNotesDeVersion(page);
  // Devis 14.8, 17.1 (US-586) — fenêtres de maintenance, exclusions du mois et bandeau.
  await simulerLesTravauxPlanifies(page);
  // Lot D2 (critères 4.1, 4.7) : règles de consignation et champs d'exercice des comptes.
  await simulerLaConsignation(page);
  // Lot B2 (critères 3.4, 3.6) : chronologie unifiée et historique du dossier de l'usager.
  await simulerLaChronologieDuDossier(page);
  // Lot B4 (critère 3.8) : export complet du dossier de l'usager.
  await simulerLExportDuDossier(page);
  // US-561 (addenda 1, Q40; ADR-0176) : administrations consignées et suivi infirmier de la médication.
  await simulerLaMedicationEnSad(page);
  // US-562 (addenda 1, Q18; ADR-0178) : partenaires nommés au plan et plans lus en lecture seule au portail.
  await simulerLesPlansPartages(page);
}

async function repondreALEcriture(
  route: Parameters<Parameters<Page['route']>[1]>[0],
  options: Options,
  message: string,
): Promise<void> {
  if (options.ecritureEnEchec) {
    await route.fulfill({
      status: 422,
      contentType: 'application/problem+json',
      json: {
        title: 'Règle métier non respectée',
        detail: "Cette valeur n'est pas recevable pour cette mesure.",
      },
    });
    return;
  }
  await route.fulfill({ status: 201, json: { identifiant: 'simule', message } });
}
