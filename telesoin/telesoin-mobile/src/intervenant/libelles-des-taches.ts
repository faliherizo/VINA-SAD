import { ChampDeLaTache, Groupe } from './taches';

/** Libellés de l'écran « Mes tâches » de l'intervenante (M08) : l'écran n'écrit aucune phrase lui-même. */
export const libellesDesTaches = {
  titre: 'Mes tâches',
  onglet: 'Tâches',
  ongletComplet: 'Mes tâches',
  chargement: 'Chargement de vos tâches…',
  aucune: 'Aucune tâche ouverte à votre nom.',
  aVoir: 'À voir — jamais ouverte',
  echec: "Vos tâches n'ont pas pu être lues.",
  reessayer: 'Réessayer',
  aJour: (heure: string) => `À jour à ${heure}`,
  horsLigne: (heure: string) => `Hors ligne : vos tâches telles que lues à ${heure}. Vos changements partiront au retour du réseau.`,
  gardee: 'Changement gardé sur l’appareil : il partira au retour du réseau.',
  enAttente: (libelle: string) => `En attente d’envoi : ${libelle}`,
  envoyes: (nombre: number) => (nombre > 1
    ? `${nombre} changements faits hors ligne ont été envoyés.`
    : '1 changement fait hors ligne a été envoyé.'),
  refuse: (libelleTache: string, libelleTransition: string) =>
    `Refusé par le serveur : « ${libelleTransition} » pour « ${libelleTache} ». La tâche a peut-être changé entre-temps.`,
  ajouter: 'Ajouter une tâche',
  echeance: (texte: string) => `échéance ${texte}`,
  changerLEtat: "Changer l'état",
  fermer: 'Fermer',
  etatActuel: (libelle: string) => `État : ${libelle}`,
  aucuneTransition: "Aucun changement d'état n'est permis pour cette tâche.",
  motif: 'Motif (exigé)',
  constat: 'Ce qui a été fait (exigé)',
  duree: 'Durée en minutes (facultatif)',
  enregistrer: "Enregistrer l'état",
  enregistre: 'État enregistré.',
  nouvelle: 'Nouvelle tâche',
  usager: 'Pour qui',
  aucunUsager: "Aucune personne dans votre tournée : la tâche s'ajoute depuis le poste.",
  libelle: 'Ce qu’il faut faire',
  jour: 'Échéance (AAAA-MM-JJ)',
  creer: 'Ajouter la tâche',
  creee: 'Tâche ajoutée.',
  annuler: 'Annuler',
} as const;

const GROUPES: Readonly<Record<Groupe, string>> = {
  enRetard: 'En retard',
  aujourdhui: "Aujourd'hui",
  plusTard: 'Plus tard',
};

export function libelleDuGroupe(groupe: Groupe): string {
  return GROUPES[groupe];
}

const CORRECTIONS: Readonly<Record<ChampDeLaTache, string>> = {
  motif: 'Indiquez le motif : cet état l’exige.',
  constat: 'Décrivez ce qui a été fait : la tâche ne s’achève pas sans sa note.',
  duree: 'Saisissez la durée en minutes, en chiffres (par exemple 20).',
  libelle: 'Décrivez la tâche.',
  echeance: "Saisissez une date d'échéance à venir, au format AAAA-MM-JJ.",
  usager: 'Choisissez la personne concernée.',
};

/** Ce qu'il faut corriger, dit en clair sous le champ (WCAG 3.3.1, 3.3.3). */
export function correctionDuChamp(champ: ChampDeLaTache): string {
  return CORRECTIONS[champ];
}

/** L'échéance telle que l'intervenante la lit : « aujourd'hui 17 h », « ven. 12 déc. ». */
export function echeanceLisible(echeance: string, maintenant: Date): string {
  const date = new Date(echeance);
  const heure = `${date.getHours()} h ${String(date.getMinutes()).padStart(2, '0')}`.replace(/ h 00$/, ' h');
  if (date.toDateString() === maintenant.toDateString()) {
    return `aujourd'hui ${heure}`;
  }
  return new Intl.DateTimeFormat('fr-CA', { weekday: 'short', day: 'numeric', month: 'short' }).format(date);
}
