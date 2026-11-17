/** Contrats partagés avec l'API. Ils reflètent les projections exposées par le serveur. */

export type NiveauAlerte = 'INFORMATION' | 'VIGILANCE' | 'URGENTE' | 'CRITIQUE';

export type EtatAlerte = 'GENEREE' | 'CONSULTEE' | 'PRISE_EN_CHARGE' | 'ESCALADEE' | 'FERMEE';

export type Disposition =
  | 'INTERVENTION_A_DOMICILE'
  | 'SUIVI_TELEPHONIQUE'
  | 'AJUSTEMENT_PROTOCOLE'
  | 'ORIENTATION_URGENCE'
  | 'ORIENTATION_MEDECIN'
  | 'AUCUNE_ACTION_REQUISE'
  | 'FAUX_POSITIF'
  | 'PROBLEME_TECHNIQUE';

export type Parametre =
  | 'POIDS'
  | 'TEMPERATURE'
  | 'SATURATION_OXYGENE'
  | 'FREQUENCE_CARDIAQUE'
  | 'TENSION_SYSTOLIQUE'
  | 'TENSION_DIASTOLIQUE'
  | 'GLYCEMIE'
  | 'PRISE_MEDICAMENT'
  | 'CHUTE_DETECTEE'
  | 'ACTIVITE';

/** Ligne de la file d'alertes du tableau de bord populationnel. */
export interface LigneFile {
  readonly identifiant: string;
  readonly usager: string;
  readonly niveau: NiveauAlerte;
  readonly etat: EtatAlerte;
  readonly parametre: Parametre;
  readonly valeurDeclenchante: number | null;
  /** Seuil tel qu'il s'appliquait au moment de la génération — jamais le seuil courant. */
  readonly seuilApplique: string | null;
  readonly motif: string;
  readonly genereeA: string;
  readonly minutesEcoulees: number;
  readonly escaladeRequise: boolean;
}

const LIBELLES_NIVEAU: Readonly<Record<NiveauAlerte, string>> = {
  INFORMATION: 'Information',
  VIGILANCE: 'Vigilance',
  URGENTE: 'Urgente',
  CRITIQUE: 'Critique',
};

const LIBELLES_ETAT: Readonly<Record<EtatAlerte, string>> = {
  GENEREE: 'Nouvelle',
  CONSULTEE: 'Consultée',
  PRISE_EN_CHARGE: 'Prise en charge',
  ESCALADEE: 'Escaladée',
  FERMEE: 'Fermée',
};

const LIBELLES_PARAMETRE: Readonly<Record<Parametre, string>> = {
  POIDS: 'Poids',
  TEMPERATURE: 'Température',
  SATURATION_OXYGENE: 'Saturation en oxygène',
  FREQUENCE_CARDIAQUE: 'Fréquence cardiaque',
  TENSION_SYSTOLIQUE: 'Tension systolique',
  TENSION_DIASTOLIQUE: 'Tension diastolique',
  GLYCEMIE: 'Glycémie',
  PRISE_MEDICAMENT: 'Prise de médicament',
  CHUTE_DETECTEE: 'Chute détectée',
  ACTIVITE: 'Activité',
};

const UNITES: Readonly<Record<Parametre, string>> = {
  POIDS: 'kg',
  TEMPERATURE: '°C',
  SATURATION_OXYGENE: '%',
  FREQUENCE_CARDIAQUE: '/min',
  TENSION_SYSTOLIQUE: 'mmHg',
  TENSION_DIASTOLIQUE: 'mmHg',
  GLYCEMIE: 'mmol/L',
  PRISE_MEDICAMENT: '',
  CHUTE_DETECTEE: '',
  ACTIVITE: '',
};

export const LIBELLES_DISPOSITION: Readonly<Record<Disposition, string>> = {
  INTERVENTION_A_DOMICILE: 'Intervention à domicile réalisée',
  SUIVI_TELEPHONIQUE: 'Suivi téléphonique réalisé',
  AJUSTEMENT_PROTOCOLE: 'Protocole ou seuils ajustés',
  ORIENTATION_URGENCE: "Usager orienté vers l'urgence",
  ORIENTATION_MEDECIN: 'Usager orienté vers son médecin',
  AUCUNE_ACTION_REQUISE: 'Aucune action requise',
  FAUX_POSITIF: 'Faux positif documenté',
  PROBLEME_TECHNIQUE: 'Problème technique',
};

export function libelleNiveau(niveau: NiveauAlerte): string {
  return LIBELLES_NIVEAU[niveau];
}

export function libelleEtat(etat: EtatAlerte): string {
  return LIBELLES_ETAT[etat];
}

export function libelleParametre(parametre: Parametre): string {
  return LIBELLES_PARAMETRE[parametre];
}

export function unite(parametre: Parametre): string {
  return UNITES[parametre];
}
