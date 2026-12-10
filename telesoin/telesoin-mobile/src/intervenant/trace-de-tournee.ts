import { PaquetDeTournee } from './contrats';
import { momentDeLEtablissement } from './journee';
import { statutDe } from './synchroniseur';
import { EtatDeLaVisite } from './visite-en-cours';

/**
 * Le tracé de la route exécutée sur l'appareil (critère 6.6 du Devis, ADR-0207).
 *
 * <p>Le recueil est un réglage de l'établissement, éteint par défaut : le paquet le dit, et l'appareil ne relève aucune
 * position tant qu'il est éteint. Allumé, il ne relève que <strong>pendant la tournée</strong> — de l'arrivée « sur
 * place » à la première visite du jour jusqu'à la confirmation de la dernière —, jamais avant ni après. Chaque position
 * est ramenée sur la grille de l'établissement avant même d'être gardée au coffre chiffré, et une position trop
 * incertaine n'est pas gardée : le serveur refait les mêmes calculs, l'appareil n'en garde pas plus.
 *
 * <p>Sans React Native ni Expo : la position, le coffre et l'envoi sont des ports, vérifiables par les essais Node.
 */

/** Au-delà, une position ne dit rien d'utile : la tolérance de la confirmation géolocalisée (ADR-0103). */
export const INCERTITUDE_MAXIMALE_METRES = 250;
/** Le lot que le serveur accepte d'un seul envoi. */
export const POSITIONS_PAR_ENVOI = 2000;
/** Entre deux relevés pendant la tournée. */
export const PERIODE_DE_RELEVE_MS = 2 * 60 * 1000;

const METRES_PAR_DEGRE = 111_320;
const COSINUS_MINIMAL = 0.01;
const CINQ_DECIMALES = 1e5;
const REFUS_METIER = 422;

/** Une position telle que le serveur la reçoit (`POST /api/terrain/positions`). */
export interface PositionDeTournee {
  /** Instant ISO 8601 du relevé. */
  readonly releveeA: string;
  readonly latitude: number;
  readonly longitude: number;
  readonly precisionMetres: number;
}

/** Ce que l'appareil sait d'un relevé : la position et son incertitude, en mètres. */
export interface ReleveDeLAppareil {
  readonly latitude: number;
  readonly longitude: number;
  readonly precision: number | null;
}

/** Ce que le recueil demande au coffre de la tournée. */
export interface RangementDeLaTrace {
  lire<T>(entree: 'traceEnAttente'): Promise<T | null>;
  ecrire(entree: 'traceEnAttente', donnees: unknown, expireA: string | null): Promise<void>;
}

export type EnvoiDesPositions = (positions: readonly PositionDeTournee[]) => Promise<unknown>;

const arrondir = (degres: number) => Math.round(degres * CINQ_DECIMALES) / CINQ_DECIMALES;
const borner = (valeur: number, limite: number) => Math.min(Math.max(valeur, -limite), limite);

/** Le centre de la case de la grille au pas donné qui contient ce point : le même calcul que le serveur. */
export function surLaGrille(latitude: number, longitude: number, pasMetres: number): readonly [number, number] {
  const pasLatitude = pasMetres / METRES_PAR_DEGRE;
  const lat = borner(arrondir(Math.round(latitude / pasLatitude) * pasLatitude), 90);
  const pasLongitude = pasMetres / (METRES_PAR_DEGRE * Math.max(Math.cos(lat * Math.PI / 180), COSINUS_MINIMAL));
  const lon = borner(arrondir(Math.round(longitude / pasLongitude) * pasLongitude), 180);
  return [lat, lon];
}

/**
 * Vrai si la tournée du jour est en cours et que l'établissement en recueille le tracé : une visite du jour a commencé
 * (« Je suis sur place ») et il en reste au moins une à confirmer.
 *
 * @param confirmees occurrences dont le service est confirmé, au serveur ou en attente dans la file
 */
export function tourneeEnCours(
  paquet: PaquetDeTournee | null,
  visites: Readonly<Record<string, EtatDeLaVisite>>,
  confirmees: ReadonlySet<string>,
  maintenant: Date,
): boolean {
  if (paquet?.traceExecutee?.recueillie !== true) {
    return false;
  }
  const { jour } = momentDeLEtablissement(maintenant, paquet.fuseau);
  const duJour = paquet.visites.filter((visite) => visite.jour === jour && !visite.annulee);
  const commencee = duJour.some((visite) => visites[visite.occurrence]?.surPlaceA);
  const restantes = duJour.filter((visite) => visite.versionDuService === 0 && !confirmees.has(visite.occurrence));
  return commencee && restantes.length > 0;
}

/** Les occurrences dont la confirmation est déjà saisie sur l'appareil, envoyée ou non. */
export function confirmeesDe(saisies: readonly { readonly nature: string; readonly occurrence: string }[]): Set<string> {
  return new Set(saisies.filter((saisie) => saisie.nature === 'CONFIRMATION_DE_SERVICE')
    .map((saisie) => saisie.occurrence));
}

/** Ce qui décide d'un relevé : le paquet, les visites en cours et les confirmations saisies. */
export interface EtatDeLaTournee {
  readonly paquet: PaquetDeTournee | null;
  readonly visites: Readonly<Record<string, EtatDeLaVisite>>;
  readonly confirmees: ReadonlySet<string>;
}

/**
 * Relève la position si, et seulement si, la tournée est en cours et que l'établissement en recueille le tracé. Rend
 * vrai si une position a été gardée.
 */
export async function releverPendantLaTournee(
  recueil: RecueilDeLaTrace,
  etat: EtatDeLaTournee,
  relever: () => Promise<ReleveDeLAppareil | null>,
  maintenant: Date,
): Promise<boolean> {
  const { paquet } = etat;
  if (!paquet?.traceExecutee || !tourneeEnCours(paquet, etat.visites, etat.confirmees, maintenant)) {
    return false;
  }
  const releve = await relever();
  return releve !== null && recueil.noter(releve, paquet.traceExecutee.pasMetres, maintenant, paquet.expireA);
}

/** Les positions relevées pendant la tournée, gardées au coffre jusqu'à leur envoi. */
export class RecueilDeLaTrace {
  constructor(
    private readonly coffre: RangementDeLaTrace,
    private readonly envoi: EnvoiDesPositions,
  ) {}

  async enAttente(): Promise<readonly PositionDeTournee[]> {
    return (await this.coffre.lire<PositionDeTournee[]>('traceEnAttente')) ?? [];
  }

  /**
   * Garde ce relevé, ramené sur la grille; rien si l'incertitude est inconnue ou trop grande, ni si la case est celle
   * du relevé précédent. Rend vrai si la position est gardée.
   */
  async noter(releve: ReleveDeLAppareil, pasMetres: number, maintenant: Date, expireA: string): Promise<boolean> {
    if (releve.precision === null || releve.precision < 0 || releve.precision > INCERTITUDE_MAXIMALE_METRES) {
      return false;
    }
    const [latitude, longitude] = surLaGrille(releve.latitude, releve.longitude, pasMetres);
    const attente = await this.enAttente();
    const derniere = attente[attente.length - 1];
    if (derniere && derniere.latitude === latitude && derniere.longitude === longitude) {
      return false;
    }
    const position = { releveeA: maintenant.toISOString(), latitude, longitude, precisionMetres: releve.precision };
    await this.coffre.ecrire('traceEnAttente', [...attente, position], expireA);
    return true;
  }

  /**
   * Envoie les positions en attente. Reçues — ou refusées parce que l'établissement a éteint le recueil (422) —, elles
   * quittent l'appareil; un réseau absent ou une panne les garde pour la prochaine fois. Rend le nombre envoyé.
   */
  async envoyer(expireA: string | null): Promise<number> {
    const attente = await this.enAttente();
    if (attente.length === 0) {
      return 0;
    }
    const lot = attente.slice(0, POSITIONS_PAR_ENVOI);
    try {
      await this.envoi(lot);
    } catch (erreur) {
      if (statutDe(erreur) !== REFUS_METIER) {
        return 0;
      }
    }
    await this.coffre.ecrire('traceEnAttente', attente.slice(lot.length), expireA);
    return lot.length;
  }
}
