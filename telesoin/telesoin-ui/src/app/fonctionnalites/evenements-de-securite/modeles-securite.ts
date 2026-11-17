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

export const ETAPES: Readonly<Record<EtapeDeLEvenement, string>> = {
  A_SIGNALER: 'À signaler',
  SIGNALE: 'Signalé',
  RAPPORT_PRODUIT: 'Rapport produit',
};

export const NATURES: Readonly<Record<NatureDInscription, string>> = {
  MESURE: 'Mesure',
  COMPTE_RENDU: 'Compte rendu de mesure',
  PREUVE: 'Preuve',
  COMPLEMENT: 'Complément',
  OBSERVATION: 'Observation de l’organisme',
};

/** Les six rubriques du signalement, dans l'ordre du contrat (10.23.05 b i à vi). */
export const RUBRIQUES: readonly { readonly cle: string; readonly libelle: string }[] = [
  { cle: 'RENSEIGNEMENTS_VISES', libelle: 'i) Renseignements visés' },
  { cle: 'CIRCONSTANCES_ET_CAUSE', libelle: 'ii) Circonstances et cause' },
  { cle: 'DATE_OU_PERIODE', libelle: 'iii) Date ou période' },
  { cle: 'PRISE_DE_CONNAISSANCE', libelle: 'iv) Prise de connaissance' },
  { cle: 'PERSONNES_CONCERNEES', libelle: 'v) Personnes concernées' },
  { cle: 'MESURES', libelle: 'vi) Mesures' },
];

export const REGLES: Readonly<Record<RegleDeDetection, string>> = {
  REFUS_REPETES: 'Refus d’accès répétés',
  VERROUILLAGE_DE_COMPTE: 'Compte verrouillé après des échecs de connexion',
  TRAME_D_APPAREIL_INCONNU: 'Trames d’un appareil sans appairage actif',
};

export function libelleDeRubrique(cle: string | null): string {
  return RUBRIQUES.find((rubrique) => rubrique.cle === cle)?.libelle ?? '';
}

/**
 * Écart lisible, en jours, heures et minutes : « 1 h 05 min », « 2 j 3 h », « moins d'une minute ».
 * L'exigence est « immédiat »; l'écart se lit d'un coup d'œil, sans calcul.
 */
export function formaterEcart(secondes: number): string {
  const minutes = Math.floor(Math.max(0, secondes) / 60);
  if (minutes === 0) {
    return 'moins d’une minute';
  }
  const jours = Math.floor(minutes / 1440);
  const heures = Math.floor((minutes % 1440) / 60);
  const reste = minutes % 60;
  if (jours > 0) {
    return heures > 0 ? `${jours} j ${heures} h` : `${jours} j`;
  }
  if (heures > 0) {
    return `${heures} h ${String(reste).padStart(2, '0')} min`;
  }
  return `${reste} min`;
}
