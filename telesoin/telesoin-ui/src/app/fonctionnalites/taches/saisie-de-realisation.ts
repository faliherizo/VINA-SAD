import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SAISIE_DE_REALISATION } from './libelles-saisie-de-realisation';

/**
 * Règles de saisie de la note de réalisation d'une tâche (Devis 5.7, ADR-0052), hors du composant :
 * elles décident de ce que l'écran dit avant l'envoi, et s'éprouvent sans rendu.
 */

/** « AAAA-MM-JJTHH:MM » à l'heure locale : la valeur que rend et accepte un champ « date et heure ». */
export function momentLocal(date: Date): string {
  const deux = (nombre: number): string => String(nombre).padStart(2, '0');
  return (
    `${date.getFullYear()}-${deux(date.getMonth() + 1)}-${deux(date.getDate())}` +
    `T${deux(date.getHours())}:${deux(date.getMinutes())}`
  );
}

/**
 * Ce qui empêche d'envoyer la note, dit en clair et avec ce qu'il faut corriger ; `null` si elle peut
 * partir. Mêmes règles que le serveur, qui reste juge.
 */
export function erreurDeSaisie(
  constat: string,
  duree: string,
  moment: string,
  maintenant: string, traduire: Traduction<keyof typeof LIBELLES_SAISIE_DE_REALISATION> = livre(LIBELLES_SAISIE_DE_REALISATION),
): string | null {
  if (!constat.trim()) {
    return traduire('ecran.saisie-de-realisation.le-constat-est-obligatoire-dites-ce-qui-a-ete');
  }
  const minutes = Number(duree);
  if (duree.trim() && (!Number.isInteger(minutes) || minutes < 1 || minutes > 1440)) {
    return traduire('ecran.saisie-de-realisation.la-duree-reelle-se-donne-en-minutes-entieres');
  }
  if (!moment) {
    return traduire('ecran.saisie-de-realisation.indiquez-la-date-et-l-heure-de-la-realisation');
  }
  if (moment > maintenant) {
    return traduire('ecran.saisie-de-realisation.la-realisation-ne-peut-pas-etre-datee');
  }
  return null;
}
