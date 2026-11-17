import { InjectionToken } from '@angular/core';
import { Room } from 'livekit-client';

/** Ce que le service des appels demande au serveur média : une salle, et rien d'autre. */
export type FabriqueDeSalle = () => Room;

/**
 * Fabrique de la salle média.
 *
 * <p>Le service construisait la salle lui-même. Cela paraissait anodin — une ligne, un
 * constructeur — et rendait pourtant <strong>tout le service inéprouvable</strong> : la
 * bibliothèque du serveur média assigne ses méthodes à l'instance et non au prototype, si bien
 * qu'aucun double ne peut s'y substituer une fois l'objet créé. Les décisions qui comptent — une
 * caméra absente n'emporte pas l'appel audio, une entrée ratée referme l'appel — n'étaient
 * vérifiables qu'avec deux vrais navigateurs, c'est-à-dire trop tard et trop rarement.
 *
 * <p>La valeur par défaut est celle qui servait auparavant : le comportement en production ne
 * change pas. Ce qui change est qu'il existe désormais un endroit où la remplacer.
 */
export const FABRIQUE_DE_SALLE = new InjectionToken<FabriqueDeSalle>('fabrique de salle média', {
  providedIn: 'root',
  factory: () => () => new Room({ adaptiveStream: true, dynacast: true }),
});
