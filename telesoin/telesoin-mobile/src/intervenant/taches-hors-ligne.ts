import { CorpsDeTransition, PortDesTaches, TacheDeLIntervenante } from './taches';

/**
 * Les tâches de l'intervenante sans réseau (US-597; Devis 5.6, 6.8; addenda 2, Q10 : « consulter et mettre à jour les
 * tâches et leur statut en contexte de mobilité, selon leurs droits d'accès, y compris en mode hors ligne »).
 *
 * <p>La dernière lecture de la file se garde au coffre chiffré de la tournée, avec son heure : sans réseau, l'écran la
 * montre et dit de quand elle date. Un changement d'état demandé sans réseau se garde au même coffre et part, dans
 * l'ordre, au retour du réseau. Le serveur reste juge : un changement qu'il refuse alors (la tâche a changé entre-temps,
 * le droit est retiré) n'est pas renvoyé, il est dit à l'intervenante avec le libellé de la tâche.
 */

/** Un changement d'état demandé sans réseau, qui attend son envoi. */
export interface TransitionEnAttente {
  readonly tache: string;
  readonly libelleTache: string;
  readonly code: string;
  readonly libelleTransition: string;
  readonly corps: CorpsDeTransition;
  /** Instant ISO-8601 de la demande, sur l'horloge de l'appareil. */
  readonly demandeeLe: string;
}

/** La dernière lecture de la file, gardée pour la consulter sans réseau. */
export interface LectureGardee {
  readonly taches: readonly TacheDeLIntervenante[];
  /** Instant ISO-8601 de la lecture. */
  readonly lueLe: string;
}

/** Ce que les tâches demandent au coffre de la tournée. */
export interface RangementDesTaches {
  lire<T>(entree: 'transitionsEnAttente' | 'tachesLues'): Promise<T | null>;
  ecrire(entree: 'transitionsEnAttente' | 'tachesLues', donnees: unknown): Promise<void>;
}

export async function transitionsEnAttente(coffre: RangementDesTaches): Promise<readonly TransitionEnAttente[]> {
  return (await coffre.lire<readonly TransitionEnAttente[]>('transitionsEnAttente')) ?? [];
}

export async function garderLaLecture(coffre: RangementDesTaches, lecture: LectureGardee): Promise<void> {
  await coffre.ecrire('tachesLues', lecture);
}

export async function lectureGardee(coffre: RangementDesTaches): Promise<LectureGardee | null> {
  return coffre.lire<LectureGardee>('tachesLues');
}

/** Une erreur qui porte le code HTTP du serveur; sans code, la requête n'est pas partie. */
function sansReseau(erreur: unknown): boolean {
  return typeof (erreur as { statut?: unknown } | null)?.statut !== 'number';
}

export type IssueDuChangement =
  | { readonly issue: 'envoye' }
  | { readonly issue: 'en-attente' }
  | { readonly issue: 'refuse'; readonly erreur: unknown };

/**
 * Envoie le changement d'état; sans réseau, le garde au coffre. Un refus du serveur n'est pas gardé : le renvoyer n'y
 * changerait rien, l'écran le dit tout de suite.
 */
export async function transiterOuGarder(
  port: PortDesTaches,
  coffre: RangementDesTaches,
  changement: TransitionEnAttente,
): Promise<IssueDuChangement> {
  try {
    await port.transiter(changement.tache, changement.code, changement.corps);
    return { issue: 'envoye' };
  } catch (erreur) {
    if (!sansReseau(erreur)) {
      return { issue: 'refuse', erreur };
    }
    await coffre.ecrire('transitionsEnAttente', [...(await transitionsEnAttente(coffre)), changement]);
    return { issue: 'en-attente' };
  }
}

export interface BilanDesChangements {
  readonly envoyes: number;
  /** Les changements que le serveur a refusés à leur envoi, pour les dire à l'intervenante. */
  readonly refuses: readonly TransitionEnAttente[];
  readonly enAttente: number;
}

/**
 * Envoie les changements en attente, dans l'ordre où ils ont été demandés. Au premier échec réseau, la suite attend :
 * deux changements de la même tâche n'ont de sens que dans leur ordre.
 */
export async function envoyerLesChangementsEnAttente(
  port: PortDesTaches,
  coffre: RangementDesTaches,
): Promise<BilanDesChangements> {
  const file = await transitionsEnAttente(coffre);
  let envoyes = 0;
  const refuses: TransitionEnAttente[] = [];
  let rang = 0;
  for (; rang < file.length; rang += 1) {
    const changement = file[rang] as TransitionEnAttente;
    try {
      await port.transiter(changement.tache, changement.code, changement.corps);
      envoyes += 1;
    } catch (erreur) {
      if (sansReseau(erreur)) {
        break;
      }
      refuses.push(changement);
    }
  }
  const restants = file.slice(rang);
  if (restants.length !== file.length) {
    await coffre.ecrire('transitionsEnAttente', restants);
  }
  return { envoyes, refuses, enAttente: restants.length };
}

/** Une tâche telle que l'écran la montre : avec le changement qui attend son envoi, s'il y en a un. */
export interface TacheAMontrer extends TacheDeLIntervenante {
  /** Libellé du dernier changement d'état demandé sans réseau; `null` s'il n'y en a pas. */
  readonly changementEnAttente: string | null;
}

/**
 * Les tâches lues, avec ce qui attend. Une tâche dont un changement attend n'offre plus de transition : celles de son
 * nouvel état, seul le serveur les connaît.
 */
export function tachesAMontrer(
  taches: readonly TacheDeLIntervenante[],
  enAttente: readonly TransitionEnAttente[],
): readonly TacheAMontrer[] {
  return taches.map((tache) => {
    const derniere = enAttente.filter((changement) => changement.tache === tache.identifiant).at(-1);
    return derniere
      ? { ...tache, transitions: [], changementEnAttente: derniere.libelleTransition }
      : { ...tache, changementEnAttente: null };
  });
}
