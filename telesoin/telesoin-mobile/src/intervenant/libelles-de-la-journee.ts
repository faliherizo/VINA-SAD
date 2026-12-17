import { ChangementDeTournee, NatureDuChangement } from './journee';

/** Libellés de l'écran « Ma journée » de l'intervenante (M01) : l'écran n'écrit aucune phrase lui-même. */
export const libellesDeLaJournee = {
  titre: 'Ma journée',
  onglet: 'Journée',
  ongletComplet: 'Ma journée',
  chargement: 'Chargement de votre journée…',
  aucunPaquet: "Votre tournée n'a pas pu être chargée. Elle le sera dès le retour du réseau.",
  horsLigne: 'Hors ligne : la journée vient de la tournée gardée sur l’appareil.',
  prochaine: (heure: string) => `Prochaine visite · ${heure}`,
  aucuneVisite: 'Aucune visite à venir aujourd’hui.',
  personneInconnue: 'Personne non précisée',
  consigne: (texte: string) => `⚠ Consigne : ${texte}`,
  ouvrirLaTournee: 'Ouvrir la tournée',
  visites: 'Visites',
  visitesDetail: (total: number, aVenir: number) => `${total} aujourd'hui · ${aVenir} à venir`,
  taches: 'Tâches',
  tachesDetail: (ouvertes: number, enRetard: number, aVoir = 0) =>
    [aVoir > 0 ? `${aVoir} à voir` : '', `${ouvertes} ouverte${ouvertes > 1 ? 's' : ''}`, enRetard > 0 ? `${enRetard} en retard` : '']
      .filter(Boolean).join(' · '),
  aSigner: 'À signer',
  aSignerDetail: (nombre: number) => (nombre > 0 ? `${nombre} document${nombre > 1 ? 's' : ''} en attente` : 'Rien à signer'),
  messages: 'Messages',
  messagesDetail: (nombre: number) => (nombre > 0 ? `${nombre} non lu${nombre > 1 ? 's' : ''}` : 'Aucun non lu'),
  indisponible: 'Non lu : réseau ou serveur indisponible',
  changements: 'Changements depuis ce matin',
  aucunChangement: 'Aucun changement à votre tournée depuis ce matin.',
} as const;

const NATURES: Readonly<Record<NatureDuChangement, string>> = {
  ajoutee: 'visite ajoutée',
  retiree: 'visite retirée',
  deplacee: 'visite déplacée',
  annulee: 'visite annulée',
};

/** « 09:00 » → « 9 h », « 10:40 » → « 10 h 40 » : l'heure telle qu'on la dit. */
export function heureDite(heure: string): string {
  const [h, m] = heure.split(':');
  return m === '00' ? `${Number(h)} h` : `${Number(h)} h ${m}`;
}

/** « 15 h 30 · visite déplacée (était à 9 h) — Gagnon, Rita » : le changement en une ligne, sans couleur requise. */
export function phraseDuChangement(changement: ChangementDeTournee, nom: string | null): string {
  const avant = changement.avant ? ` (était à ${heureDite(changement.avant)})` : '';
  const qui = nom ? ` — ${nom}` : '';
  return `${heureDite(changement.debut)} · ${NATURES[changement.nature]}${avant}${qui}`;
}
