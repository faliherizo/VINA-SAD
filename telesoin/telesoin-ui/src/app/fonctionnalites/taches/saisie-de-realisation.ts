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
  maintenant: string,
): string | null {
  if (!constat.trim()) {
    return 'Le constat est obligatoire : dites ce qui a été fait ou constaté.';
  }
  const minutes = Number(duree);
  if (duree.trim() && (!Number.isInteger(minutes) || minutes < 1 || minutes > 1440)) {
    return 'La durée réelle se donne en minutes entières, de 1 à 1440 ; laissez-la vide si elle n’a pas été notée.';
  }
  if (!moment) {
    return 'Indiquez la date et l’heure de la réalisation.';
  }
  if (moment > maintenant) {
    return 'La réalisation ne peut pas être datée dans le futur : indiquez quand elle a eu lieu.';
  }
  return null;
}
