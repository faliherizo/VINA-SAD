import { jourDeLEtablissement } from './formulaires';

/**
 * Les tâches de l'intervenante sur le téléphone (US-589, ADR-0193; Devis 5.6, 5.7).
 *
 * <p>Le cycle de vie d'une tâche se configure au serveur : chaque tâche arrive avec les transitions qu'il permet
 * (`transitions`), et l'application n'en code aucune. Elle se borne à demander ce que la transition exige — un motif,
 * une note de réalisation — avant l'envoi; le serveur tranche ensuite, et son refus est montré tel quel.
 */

/** Une transition offerte par le cycle de vie de la tâche, telle que le serveur la nomme. */
export interface TransitionOfferte {
  readonly code: string;
  readonly libelle: string;
  readonly motifExige: boolean;
  /** Vrai si elle achève la tâche : la note de réalisation est alors demandée (5.7). */
  readonly realisationExigee: boolean;
}

/** Une ligne de `GET /api/taches`, réduite à ce que le téléphone montre. */
export interface TacheDeLIntervenante {
  readonly identifiant: string;
  readonly usager: string;
  readonly nomUsager: string | null;
  readonly libelle: string;
  /** Instant ISO-8601. */
  readonly echeance: string;
  readonly etat: string;
  readonly libelleEtat: string;
  readonly enRetard: boolean;
  readonly transitions: readonly TransitionOfferte[];
  /** Ouverte et jamais ouverte par elle (US-632), sur le téléphone comme sur le poste; absent d'un serveur antérieur. */
  readonly aVoir?: boolean;
}

/** Le compte de ses tâches ouvertes, tel que la journée le montre. */
export interface CompteursDeTaches {
  readonly ouvertes: number;
  readonly enRetard: number;
  /** Celles qu'elle n'a pas encore ouvertes (US-632) : le compte tombe dès qu'elle en ouvre une. */
  readonly aVoir: number;
}

/** Une page de la file, comme le serveur la rend. */
export interface PageDeTaches {
  readonly elements: readonly TacheDeLIntervenante[];
}

export type Groupe = 'enRetard' | 'aujourdhui' | 'plusTard';

export interface GroupeDeTaches<T extends TacheDeLIntervenante = TacheDeLIntervenante> {
  readonly groupe: Groupe;
  readonly taches: readonly T[];
}

const ORDRE_DES_GROUPES: readonly Groupe[] = ['enRetard', 'aujourdhui', 'plusTard'];

/**
 * Range les tâches en retard, puis celles du jour, puis les suivantes, chacune par échéance.
 *
 * <p>« En retard » est le jugement du serveur (`enRetard`), non un calcul de l'appareil : une horloge de téléphone mal
 * réglée ne doit pas déclarer en retard ce que le serveur tient pour à jour. « Aujourd'hui » se lit au calendrier de
 * l'établissement. Un groupe vide n'est pas rendu : l'écran n'affiche pas d'en-tête sans contenu.
 */
export function grouperLesTaches<T extends TacheDeLIntervenante>(
  taches: readonly T[],
  maintenant: Date,
  fuseau: string | undefined,
): readonly GroupeDeTaches<T>[] {
  const aujourdhui = jourDeLEtablissement(maintenant, fuseau);
  const groupeDe = (tache: TacheDeLIntervenante): Groupe => {
    if (tache.enRetard) {
      return 'enRetard';
    }
    return jourDeLEtablissement(new Date(tache.echeance), fuseau) <= aujourdhui ? 'aujourdhui' : 'plusTard';
  };
  const parEcheance = [...taches].sort((a, b) => Date.parse(a.echeance) - Date.parse(b.echeance));
  return ORDRE_DES_GROUPES
    .map((groupe) => ({ groupe, taches: parEcheance.filter((tache) => groupeDe(tache) === groupe) }))
    .filter((groupe) => groupe.taches.length > 0);
}

/** Ce que la personne a saisi avant d'emprunter une transition. */
export interface SaisieDeTransition {
  readonly motif: string;
  readonly constat: string;
  readonly duree: string;
}

/** Le corps de `POST /api/taches/{id}/transitions/{code}`. */
export interface CorpsDeTransition {
  readonly motif?: string;
  readonly realisation?: { readonly constat: string; readonly dureeEnMinutes?: number };
}

export type ChampDeLaTache = 'motif' | 'constat' | 'duree' | 'libelle' | 'echeance' | 'usager';

/** Verdict local avant l'envoi : le corps à envoyer, ou le champ à corriger. */
export type Verdict<T> =
  | { readonly valide: true; readonly corps: T }
  | { readonly valide: false; readonly champ: ChampDeLaTache };

/**
 * Prépare le corps d'une transition : motif seulement s'il est exigé, réalisation seulement si elle achève la tâche.
 *
 * <p>Ne rien envoyer de plus que ce que la transition demande : un motif saisi puis rendu inutile par le choix d'une
 * autre transition ne doit pas partir au dossier.
 */
export function preparerLaTransition(
  transition: TransitionOfferte,
  saisie: SaisieDeTransition,
): Verdict<CorpsDeTransition> {
  const motif = saisie.motif.trim();
  const constat = saisie.constat.trim();
  if (transition.motifExige && !motif) {
    return { valide: false, champ: 'motif' };
  }
  if (transition.realisationExigee && !constat) {
    return { valide: false, champ: 'constat' };
  }
  const duree = saisie.duree.trim();
  if (transition.realisationExigee && duree && !/^\d{1,3}$/.test(duree)) {
    return { valide: false, champ: 'duree' };
  }
  const realisation = transition.realisationExigee
    ? { constat, ...(duree ? { dureeEnMinutes: Number(duree) } : {}) }
    : undefined;
  return {
    valide: true,
    corps: { ...(transition.motifExige ? { motif } : {}), ...(realisation ? { realisation } : {}) },
  };
}

/** Ce que la personne a saisi pour une tâche ponctuelle (5.7). */
export interface SaisieDOuverture {
  readonly usager: string;
  readonly libelle: string;
  /** « AAAA-MM-JJ ». */
  readonly jour: string;
}

/** Le corps de `POST /api/taches`. */
export interface CorpsDOuverture {
  readonly usager: string;
  readonly libelle: string;
  readonly echeance: string;
  readonly assigneA: string;
}

/** Heure de l'échéance d'une tâche ponctuelle : la fin de la journée de travail du jour choisi. */
export const HEURE_DE_L_ECHEANCE = '17:00';

/**
 * Prépare une tâche ponctuelle, assignée à soi.
 *
 * <p>L'échéance est lue à l'heure de l'appareil, qui est celle de l'établissement pour une intervenante en tournée;
 * le serveur la reçoit en instant. Un jour passé est refusé ici, avant le serveur, pour que la personne corrige sur
 * place.
 */
export function preparerLOuverture(
  saisie: SaisieDOuverture,
  moi: string,
  maintenant: Date,
): Verdict<CorpsDOuverture> {
  if (!saisie.usager) {
    return { valide: false, champ: 'usager' };
  }
  const libelle = saisie.libelle.trim();
  if (!libelle) {
    return { valide: false, champ: 'libelle' };
  }
  const echeance = /^\d{4}-\d{2}-\d{2}$/.test(saisie.jour) ? new Date(`${saisie.jour}T${HEURE_DE_L_ECHEANCE}:00`) : null;
  if (!echeance || Number.isNaN(echeance.getTime()) || echeance.getTime() < maintenant.getTime()) {
    return { valide: false, champ: 'echeance' };
  }
  return { valide: true, corps: { usager: saisie.usager, libelle, echeance: echeance.toISOString(), assigneA: moi } };
}

/** Port des tâches : l'écran ne connaît que lui, l'adaptateur HTTP vit dans `services/api.ts`. */
export interface PortDesTaches {
  /** Une page de ses tâches dans un état (`A_FAIRE`, `EN_COURS`). */
  mesTaches(moi: string, etat: string): Promise<PageDeTaches>;
  transiter(identifiant: string, code: string, corps: CorpsDeTransition): Promise<void>;
  ouvrir(corps: CorpsDOuverture): Promise<void>;
  /** Consigne qu'elle a ouvert la tâche (US-632) : `POST /api/taches/{id}/consultation`. */
  consulter(identifiant: string): Promise<void>;
}

/**
 * Elle ouvre la tâche (US-632) : la consultation part au serveur si la tâche était encore à voir, pour que le compte
 * tombe ici et sur le poste. Rend vrai si la tâche a cessé d'être à voir. Sans réseau, elle le reste : la prochaine
 * ouverture réessaiera, et le compte ne prétend pas qu'une ouverture a été consignée quand elle ne l'a pas été.
 */
export async function ouvrirLaTache(port: PortDesTaches, tache: TacheDeLIntervenante): Promise<boolean> {
  if (!tache.aVoir) {
    return false;
  }
  try {
    await port.consulter(tache.identifiant);
    return true;
  } catch {
    return false;
  }
}

/** États d'une tâche encore ouverte : ceux que la file de l'intervenante montre. */
export const ETATS_OUVERTS = ['A_FAIRE', 'EN_COURS'] as const;

/** Ses tâches ouvertes, lues au serveur par état (comme l'accueil web) plutôt que filtrées dans une page. */
export async function lireMesTachesOuvertes(
  port: PortDesTaches,
  moi: string,
): Promise<readonly TacheDeLIntervenante[]> {
  const pages = await Promise.all(ETATS_OUVERTS.map((etat) => port.mesTaches(moi, etat)));
  return pages.flatMap((page) => page.elements);
}

/**
 * Le compteur « Tâches » de la journée, tiré des tâches que « Mes tâches » montre (US-610).
 *
 * <p>Il venait de `GET /api/taches/compteurs`, qui compte la file de ses équipes, non ses tâches à elle : sur la
 * démonstration, « 8 ouvertes · 3 en retard » ouvrait un écran qui disait « Aucune tâche ouverte à votre nom ». La
 * doublure rendait des chiffres et des listes accordés entre eux; seul le vrai serveur a montré l'écart. Un compteur
 * qui mène à un écran compte ce que cet écran montre.
 */
export function compterLesTaches(taches: readonly TacheDeLIntervenante[]): CompteursDeTaches {
  return {
    ouvertes: taches.length,
    enRetard: taches.filter((tache) => tache.enRetard).length,
    aVoir: taches.filter((tache) => tache.aVoir).length,
  };
}

/** Une personne à qui ajouter une tâche ponctuelle. */
export interface PersonneDeLaTournee {
  readonly usager: string;
  readonly nom: string;
}

/**
 * Les personnes de sa tournée, une fois chacune, par nom : celles à qui l'intervenante peut ajouter une tâche depuis
 * le téléphone. Une personne hors de sa tournée s'ajoute depuis le poste, où le registre se consulte.
 */
export function personnesDeLaTournee(
  dossiers: readonly { readonly usager: string; readonly nom: string }[] | undefined,
): readonly PersonneDeLaTournee[] {
  const parUsager = new Map((dossiers ?? []).map((dossier) => [dossier.usager, dossier.nom]));
  return [...parUsager].map(([usager, nom]) => ({ usager, nom })).sort((a, b) => a.nom.localeCompare(b.nom, 'fr'));
}
