import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SAISIE_D_OUVERTURE } from './libelles-saisie-d-ouverture';

/**
 * Règle de saisie de l'ouverture d'une tâche ponctuelle (Devis 5.7, ADR-0052), hors du composant : elle décide
 * de ce que l'écran dit avant l'envoi, et s'éprouve sans rendu.
 *
 * <p>Sans elle, « Ouvrir la tâche » ne faisait rien quand le libellé ou l'échéance manquait : aucun envoi, aucun
 * message — l'échéance est pourtant obligatoire, et la personne ne savait pas quoi corriger.
 */

/** Ce qui empêche d'ouvrir la tâche, dit en clair avec ce qu'il faut corriger; `null` si elle peut partir. */
export function erreurDOuverture(libelle: string, echeance: string, traduire: Traduction<keyof typeof LIBELLES_SAISIE_D_OUVERTURE> = livre(LIBELLES_SAISIE_D_OUVERTURE)): string | null {
  if (!libelle.trim()) {
    return traduire('ecran.saisie-d-ouverture.dites-ce-qu-il-y-a-a-faire-le-libelle');
  }
  if (!echeance) {
    return traduire('ecran.saisie-d-ouverture.indiquez-l-echeance-une-tache-ponctuelle');
  }
  return null;
}
