import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_MODELES } from './libelles-modeles';

/** Contrats partagés avec l'API. Ils reflètent les projections exposées par le serveur. */

export type NiveauAlerte = 'INFORMATION' | 'VIGILANCE' | 'URGENTE' | 'CRITIQUE';

export type EtatAlerte = 'GENEREE' | 'CONSULTEE' | 'PRISE_EN_CHARGE' | 'ESCALADEE' | 'FERMEE';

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

const LIBELLES_NIVEAU = (traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): Readonly<Record<NiveauAlerte, string>> => ({
  get INFORMATION() { return traduire('ecran.modeles.information'); },
  get VIGILANCE() { return traduire('ecran.modeles.vigilance'); },
  get URGENTE() { return traduire('ecran.modeles.urgente'); },
  get CRITIQUE() { return traduire('ecran.modeles.critique'); },
});

const LIBELLES_ETAT = (traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): Readonly<Record<EtatAlerte, string>> => ({
  get GENEREE() { return traduire('ecran.modeles.nouvelle'); },
  get CONSULTEE() { return traduire('ecran.modeles.consultee'); },
  get PRISE_EN_CHARGE() { return traduire('ecran.modeles.prise-en-charge'); },
  get ESCALADEE() { return traduire('ecran.modeles.escaladee'); },
  get FERMEE() { return traduire('ecran.modeles.fermee'); },
});

const LIBELLES_PARAMETRE = (traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): Readonly<Record<Parametre, string>> => ({
  get POIDS() { return traduire('ecran.modeles.poids'); },
  get TEMPERATURE() { return traduire('ecran.modeles.temperature'); },
  get SATURATION_OXYGENE() { return traduire('ecran.modeles.saturation-en-oxygene'); },
  get FREQUENCE_CARDIAQUE() { return traduire('ecran.modeles.frequence-cardiaque'); },
  get TENSION_SYSTOLIQUE() { return traduire('ecran.modeles.tension-systolique'); },
  get TENSION_DIASTOLIQUE() { return traduire('ecran.modeles.tension-diastolique'); },
  get GLYCEMIE() { return traduire('ecran.modeles.glycemie'); },
  get PRISE_MEDICAMENT() { return traduire('ecran.modeles.prise-de-medicament'); },
  get CHUTE_DETECTEE() { return traduire('ecran.modeles.chute-detectee'); },
  get ACTIVITE() { return traduire('ecran.modeles.activite'); },
});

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

export function libelleNiveau(niveau: NiveauAlerte, traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): string {
  return LIBELLES_NIVEAU(traduire)[niveau];
}

export function libelleEtat(etat: EtatAlerte, traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): string {
  return LIBELLES_ETAT(traduire)[etat];
}

export function libelleParametre(parametre: Parametre, traduire: Traduction<keyof typeof LIBELLES_MODELES> = livre(LIBELLES_MODELES)): string {
  return LIBELLES_PARAMETRE(traduire)[parametre];
}

export function unite(parametre: Parametre): string {
  return UNITES[parametre];
}
