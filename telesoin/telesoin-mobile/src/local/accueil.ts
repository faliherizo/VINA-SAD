import { Tache } from '../services/contrats';

/**
 * L'accueil de la personne suivie (US-594, maquette M11; Devis 5.8, 4.3, 10.1; écart E-M1) : quand vient-on, qu'attend
 * l'équipe aujourd'hui, et a-t-on un message. L'écran n'écrit aucune phrase lui-même.
 */

/** Une visite à venir, telle que `GET /api/espace-usager/{id}/prochaines-visites` la rend : minimisée au serveur. */
export interface ProchaineVisite {
  readonly identifiant: string;
  /** Jour civil à l'heure de l'établissement, « AAAA-MM-JJ ». */
  readonly jour: string;
  /** Heure de début ramenée à la demi-heure, « HH:mm » : la tournée peut bouger dans sa fenêtre. */
  readonly vers: string;
  readonly dureeMinutes: number;
  readonly service: string;
  readonly mode: string;
  /** Omis tant que personne n'est assigné ou n'a déclaré de métier. */
  readonly profession?: string;
  readonly deplacee: boolean;
  readonly annulee: boolean;
}

export interface VisitesALAccueil {
  /** La première visite maintenue; aucune s'il n'y en a pas. */
  readonly prochaine: ProchaineVisite | null;
  /** Les visites annulées qui la précèdent : la personne ne les attend plus. */
  readonly annuleesAvant: readonly ProchaineVisite[];
  /** Les visites maintenues après la prochaine. */
  readonly suivantes: readonly ProchaineVisite[];
}

export function visitesALAccueil(visites: readonly ProchaineVisite[]): VisitesALAccueil {
  const rang = visites.findIndex((visite) => !visite.annulee);
  if (rang < 0) {
    return { prochaine: null, annuleesAvant: visites, suivantes: [] };
  }
  return {
    prochaine: visites[rang] ?? null,
    annuleesAvant: visites.slice(0, rang),
    suivantes: visites.slice(rang + 1).filter((visite) => !visite.annulee),
  };
}

const JOURS = ['dimanche', 'lundi', 'mardi', 'mercredi', 'jeudi', 'vendredi', 'samedi'];
const MOIS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre', 'octobre',
  'novembre', 'décembre'];

function lendemain(jour: string): string {
  const date = new Date(`${jour}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + 1);
  return date.toISOString().slice(0, 10);
}

/** « aujourd'hui », « demain », sinon « mardi 24 novembre ». */
export function jourEnClair(jour: string, aujourdhui: string): string {
  if (jour === aujourdhui) {
    return 'aujourd’hui';
  }
  if (jour === lendemain(aujourdhui)) {
    return 'demain';
  }
  const date = new Date(`${jour}T12:00:00Z`);
  return `${JOURS[date.getUTCDay()]} ${date.getUTCDate()} ${MOIS[date.getUTCMonth()]}`;
}

/** « 9 h », « 13 h 30 » : l'heure à la québécoise, lue sans ambiguïté par une synthèse vocale. */
export function heureEnClair(vers: string): string {
  const [heures, minutes] = vers.split(':').map(Number);
  return minutes === 0 ? `${heures} h` : `${heures} h ${String(minutes).padStart(2, '0')}`;
}

function majuscule(texte: string): string {
  return texte.charAt(0).toUpperCase() + texte.slice(1);
}

export const libellesDeLAccueil = {
  titre: 'Accueil',
  prochaineVisite: 'Prochaine visite',
  aucuneVisite: 'Aucune visite prévue pour l’instant. Votre équipe vous appellera.',
  visitesIllisibles: 'Vos visites n’ont pas pu être lues. Elles se reliront au retour du réseau.',
  aConfirmer: 'Intervenante à confirmer',
  heureChangee: 'L’heure a changé',
  approximative: 'L’heure est approximative : la tournée peut avancer ou reculer un peu.',
  toutesMesVisites: (nombre: number) => `Toutes mes visites (${nombre})`,
  masquerMesVisites: 'Masquer mes visites',
  aFaire: 'À faire aujourd’hui',
  rienAFaire: 'Rien n’est attendu de vous aujourd’hui.',
  envoyerUneMesure: 'Envoyer une mesure',
  messages: 'Messages de l’équipe',
  aucunMessage: 'Aucun nouveau message.',
  lireEtRepondre: 'Lire et répondre',
  urgence: 'Cette application ne sert pas aux urgences : composez le 911. Pour un conseil santé, Info-Santé 811.',
} as const;

/** « Mardi 24 novembre, vers 9 h ». */
export function quandDeLaVisite(visite: ProchaineVisite, aujourdhui: string): string {
  return `${majuscule(jourEnClair(visite.jour, aujourdhui))}, vers ${heureEnClair(visite.vers)}`;
}

/** « Soins infirmiers · Visite à domicile · 45 min ». */
export function quoiDeLaVisite(visite: ProchaineVisite): string {
  return `${visite.service} · ${visite.mode} · ${visite.dureeMinutes} min`;
}

export function quiDeLaVisite(visite: ProchaineVisite): string {
  return visite.profession ?? libellesDeLAccueil.aConfirmer;
}

/** « La visite de mardi 24 novembre, vers 9 h, est annulée. » */
export function phraseDeLAnnulation(visite: ProchaineVisite, aujourdhui: string): string {
  return `La visite de ${jourEnClair(visite.jour, aujourdhui)}, vers ${heureEnClair(visite.vers)}, est annulée.`;
}

/** Ce que l'équipe attend aujourd'hui : « Tension — en retard », « Poids ». */
export function lignesAFaire(taches: readonly Tache[]): readonly string[] {
  return taches.map((tache) => (tache.enRetard ? `${tache.libelle} — en retard` : tache.libelle));
}

/** « 2 nouveaux messages », « 1 nouveau message »; rien sans message non lu. */
export function phraseDesMessages(nonLus: number): string {
  if (nonLus <= 0) {
    return libellesDeLAccueil.aucunMessage;
  }
  return nonLus === 1 ? '1 nouveau message' : `${nonLus} nouveaux messages`;
}
