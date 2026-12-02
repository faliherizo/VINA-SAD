import { WritableSignal } from '@angular/core';

import { refusEnClair } from '../../partage/refus-en-clair';

/** Ce qu'une carte de l'accueil sait de sa lecture : en cours, faite (avec sa valeur), ou refusée (avec le motif). */
export type Lecture<T> =
  | { readonly etat: 'chargement' }
  | { readonly etat: 'lue'; readonly valeur: T }
  | { readonly etat: 'illisible'; readonly motif: string };

/**
 * Une carte que la personne n'a pas le droit de lire n'est pas rendue (maquette E01, état « Refus ») : `null`.
 * Sinon, sa lecture.
 */
export type Carte<T> = Lecture<T> | null;

/**
 * Remplit une carte : rien si la lecture n'est pas permise, sinon le chargement puis la valeur ou le motif du refus.
 * Chaque carte échoue seule : le motif du serveur reste dans la carte, les autres restent utilisables.
 */
export async function remplir<T>(carte: WritableSignal<Carte<T>>, permise: boolean, lire: () => Promise<T>): Promise<void> {
  if (!permise) {
    carte.set(null);
    return;
  }
  carte.set({ etat: 'chargement' });
  try {
    carte.set({ etat: 'lue', valeur: await lire() });
  } catch (erreur) {
    carte.set({ etat: 'illisible', motif: refusEnClair(erreur) });
  }
}
