import { Role } from '../../noyau/contexte-utilisateur';

/**
 * Un compte du jeu de démonstration, tel que l'écran de connexion le propose.
 *
 * <p>Distinct de {@code Utilisateur} : ce n'est plus une identité prête à l'emploi — l'identité
 * vient désormais du serveur — mais une simple aide au remplissage du formulaire.
 */
export interface CompteDeDemonstration {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly nomEtablissement: string;
  readonly roles: readonly Role[];
}

/**
 * Comptes du jeu de démonstration, proposés en aide au remplissage.
 *
 * <p>Ils existent réellement en base, avec un mot de passe — le même pour tous, publié à l'écran.
 * Ce n'est pas un oubli : ils n'existent que sous le contexte « demo », jamais en production, et un
 * environnement d'évaluation dont personne ne connaît les identifiants ne s'évalue pas.
 *
 * <p>Ils couvrent les neuf rôles de la plateforme, ce qui permet de vérifier qu'aucun profil ne se
 * retrouve devant une application vide — le défaut que l'accueil par profil corrige.
 */
export const COMPTES_DE_DEMONSTRATION: readonly CompteDeDemonstration[] = [
  {
    identifiant: 'inf.tremblay',
    nomAffichage: 'Infirmière Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
  },
  {
    identifiant: 'louise.tremblay',
    nomAffichage: 'Louise Tremblay, usagère',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_USAGER'],
  },
  {
    identifiant: 'proche.demonstration',
    nomAffichage: 'Proche aidant',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_PROCHE'],
  },
  {
    identifiant: 'agent.inscription',
    nomAffichage: 'Agent d’inscription',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_INSCRIPTION'],
  },
  {
    identifiant: 'admin.capitale',
    nomAffichage: 'Administratrice des accès',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_ADMINISTRATION'],
  },
  {
    identifiant: 'dr.gagnon',
    nomAffichage: 'Pilote clinique',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_PILOTAGE', 'ROLE_TS_EXTRACTION'],
  },
  {
    identifiant: 'magasin.capitale',
    nomAffichage: 'Magasinier',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_PARC'],
  },
  {
    identifiant: 'rpa.demonstration',
    nomAffichage: 'Personnel de résidence',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Santé Québec Capitale-Nationale',
    roles: ['ROLE_TS_MILIEU_VIE'],
  },
];

/** Description du métier de chaque compte, pour que le choix se fasse sans deviner. */
export const METIERS: Readonly<Record<string, string>> = {
  'inf.tremblay': 'Suit une cohorte, traite les alertes, documente ses interventions.',
  'louise.tremblay':
    'Transmet ses mesures, répond aux questionnaires, échange avec son équipe.',
  'proche.demonstration': 'Accompagne une personne qui l’y a autorisée.',
  'agent.inscription':
    'Inscrit les usagers : à la main, depuis le dossier clinique ou depuis un fichier.',
  'admin.capitale': 'Ouvre et ferme les accès de son établissement. Aucune donnée de santé.',
  'dr.gagnon': 'Rédige les protocoles et les questionnaires, produit les rapports.',
  'magasin.capitale': 'Gère l’inventaire des appareils et leur attribution.',
  'rpa.demonstration': 'Accompagne les résidents qui l’y ont autorisée.',
};
