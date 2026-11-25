import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_MODELES_SECURITE } from './libelles-modeles-securite';

/** Rubriques i), ii), iii) et v) du signalement (Contrat 10.23.05 b), telles que le serveur les consigne. */
export interface VueSignalement {
  readonly renseignementsVises: string | null;
  readonly raisonSiInconnus: string | null;
  readonly circonstances: string;
  readonly cause: string | null;
  readonly survenuDu: string;
  readonly survenuAu: string | null;
  readonly periodeApproximative: boolean;
  readonly personnes: number;
  readonly personnesAuQuebec: number;
  readonly nombresApproximatifs: boolean;
  readonly signalePar: string;
  readonly signaleA: string;
}

export type NatureDInscription = 'MESURE' | 'COMPTE_RENDU' | 'PREUVE' | 'COMPLEMENT' | 'OBSERVATION';

/** Ce qui s'ajoute à un événement, signé et daté. */
export interface VueInscription {
  readonly identifiant: string;
  readonly nature: NatureDInscription;
  readonly texte: string;
  /** Rubrique d'un complément, lieu de conservation d'une preuve, état d'une mesure. */
  readonly precision: string | null;
  readonly date: string | null;
  /** Mesure visée par un compte rendu. */
  readonly mesure: string | null;
  readonly auteur: string;
  readonly a: string;
}

export interface VueRapport {
  readonly causes: string;
  readonly actions: string;
  readonly mesuresDePrevention: string;
  readonly produitPar: string;
  readonly produitA: string;
}

export type EtapeDeLEvenement = 'A_SIGNALER' | 'SIGNALE' | 'RAPPORT_PRODUIT';

export interface VueEvenementDeSecurite {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly titre: string;
  readonly origine: 'SAISIE' | 'DETECTION';
  readonly priseDeConnaissance: string;
  readonly ouvertPar: string;
  readonly ouvertA: string;
  readonly etape: EtapeDeLEvenement;
  readonly signale: boolean;
  readonly ecartDeSignalementSecondes: number;
  readonly signalement: VueSignalement | null;
  readonly inscriptions: readonly VueInscription[];
  readonly rapport: VueRapport | null;
}

export type RegleDeDetection = 'REFUS_REPETES' | 'VERROUILLAGE_DE_COMPTE' | 'TRAME_D_APPAREIL_INCONNU';

/** Une détection proposée par la relecture des traces, à qualifier par une personne. */
export interface VueDetection {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly regle: RegleDeDetection;
  readonly sujet: string;
  readonly occurrences: number;
  readonly premiere: string;
  readonly derniere: string;
  readonly seuil: number;
  readonly fenetreMinutes: number;
  readonly releveA: string;
  readonly decision: 'OUVERTE' | 'ECARTEE' | null;
  readonly motif: string | null;
  readonly evenement: string | null;
  readonly qualifieePar: string | null;
}

export const ETAPES = (traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): Readonly<Record<EtapeDeLEvenement, string>> => ({
  get A_SIGNALER() { return traduire('ecran.modeles-securite.a-signaler'); },
  get SIGNALE() { return traduire('ecran.modeles-securite.signale'); },
  get RAPPORT_PRODUIT() { return traduire('ecran.modeles-securite.rapport-produit'); },
});

export const NATURES = (traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): Readonly<Record<NatureDInscription, string>> => ({
  get MESURE() { return traduire('ecran.modeles-securite.mesure'); },
  get COMPTE_RENDU() { return traduire('ecran.modeles-securite.compte-rendu-de-mesure'); },
  get PREUVE() { return traduire('ecran.modeles-securite.preuve'); },
  get COMPLEMENT() { return traduire('ecran.modeles-securite.complement'); },
  get OBSERVATION() { return traduire('ecran.modeles-securite.observation-de-l-organisme'); },
});

/** Les six rubriques du signalement, dans l'ordre du contrat (10.23.05 b i à vi). */
export const RUBRIQUES = (traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): readonly { readonly cle: string; readonly libelle: string }[] => ([
  { cle: 'RENSEIGNEMENTS_VISES', get libelle() { return traduire('ecran.modeles-securite.i-renseignements-vises'); } },
  { cle: 'CIRCONSTANCES_ET_CAUSE', get libelle() { return traduire('ecran.modeles-securite.ii-circonstances-et-cause'); } },
  { cle: 'DATE_OU_PERIODE', get libelle() { return traduire('ecran.modeles-securite.iii-date-ou-periode'); } },
  { cle: 'PRISE_DE_CONNAISSANCE', get libelle() { return traduire('ecran.modeles-securite.iv-prise-de-connaissance'); } },
  { cle: 'PERSONNES_CONCERNEES', get libelle() { return traduire('ecran.modeles-securite.v-personnes-concernees'); } },
  { cle: 'MESURES', get libelle() { return traduire('ecran.modeles-securite.vi-mesures'); } },
]);

export const REGLES = (traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): Readonly<Record<RegleDeDetection, string>> => ({
  get REFUS_REPETES() { return traduire('ecran.modeles-securite.refus-d-acces-repetes'); },
  get VERROUILLAGE_DE_COMPTE() { return traduire('ecran.modeles-securite.compte-verrouille-apres-des-echecs'); },
  get TRAME_D_APPAREIL_INCONNU() { return traduire('ecran.modeles-securite.trames-d-un-appareil-sans-appairage-actif'); },
});

export function libelleDeRubrique(cle: string | null, traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): string {
  return RUBRIQUES(traduire).find((rubrique) => rubrique.cle === cle)?.libelle ?? '';
}

/**
 * Écart lisible, en jours, heures et minutes : « 1 h 05 min », « 2 j 3 h », « moins d'une minute ».
 * L'exigence est « immédiat »; l'écart se lit d'un coup d'œil, sans calcul.
 */
export function formaterEcart(secondes: number, traduire: Traduction<keyof typeof LIBELLES_MODELES_SECURITE> = livre(LIBELLES_MODELES_SECURITE)): string {
  const minutes = Math.floor(Math.max(0, secondes) / 60);
  if (minutes === 0) {
    return traduire('ecran.modeles-securite.moins-d-une-minute');
  }
  const jours = Math.floor(minutes / 1440);
  const heures = Math.floor((minutes % 1440) / 60);
  const reste = minutes % 60;
  if (jours > 0) {
    return heures > 0 ? traduire('ecran.modeles-securite.j-h', { jours, heures }) : traduire('ecran.modeles-securite.j', { jours });
  }
  if (heures > 0) {
    return traduire('ecran.modeles-securite.h-min', { heures, padStart: String(reste).padStart(2, '0') });
  }
  return traduire('ecran.modeles-securite.min', { reste });
}
