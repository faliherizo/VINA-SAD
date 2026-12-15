/**
 * Les jours que le pilote planifie à l'écran : une même semaine, à trois semaines d'ici — assez proche pour que
 * l'agenda l'atteigne en trois clics, assez loin pour ne heurter ni la journée d'aujourd'hui ni celle de demain, que
 * l'intervenante remplit à l'acte 5.
 */
const SEMAINES_D_AVANCE = 3;

/** Rang dans la semaine, lundi d'abord. */
export const LUNDI = 0;
export const MARDI = 1;
export const MERCREDI = 2;
export const JEUDI = 3;
export const VENDREDI = 4;
export const SAMEDI = 5;

export function iso(jour: Date): string {
  return `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`;
}

/** Par le calendrier, non par des millisecondes : le passage à l'heure avancée ne décale aucun jour. */
export function dansDesJours(nombre: number, depuis = new Date()): Date {
  return new Date(depuis.getFullYear(), depuis.getMonth(), depuis.getDate() + nombre, 12);
}

export function lundiDe(jour: Date): Date {
  return dansDesJours(-((jour.getDay() + 6) % 7), jour);
}

/** Un jour de la semaine du film; `semaines` avance d'autant. */
export function jourDuFilm(rang: number, semaines = 0): Date {
  return dansDesJours(7 * (SEMAINES_D_AVANCE + semaines) + rang, lundiDe(new Date()));
}

/** « Mardi 22 décembre 2026 », tel que l'agenda titre ses colonnes. */
export function jourLong(jour: Date): string {
  const libelle = new Intl.DateTimeFormat('fr-CA', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }).format(jour);
  return libelle.charAt(0).toUpperCase() + libelle.slice(1);
}

/** Le prochain jour ouvrable après demain : dans la fenêtre de sept jours des anomalies. */
export function jourOuvrableProche(): Date {
  let jour = dansDesJours(2);
  while ([0, 6].includes(jour.getDay())) jour = dansDesJours(1, jour);
  return jour;
}

/** Aujourd'hui au calendrier de l'établissement, quel que soit le fuseau du poste qui tourne le film. */
export function aujourdhui(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Toronto' }).format(new Date());
}
