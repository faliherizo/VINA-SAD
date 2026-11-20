import { Choix, ContenuDeConfirmation, ContenuDeNote, ListesDeSaisie, PaquetDeTournee } from './contrats';

/**
 * Règles de la saisie hors ligne, appliquées sur l'appareil avant la mise en file (critères 6.8 et 7.2 du
 * Devis, ADR-0043, ADR-0050) : la période n'est demandée que pour un service rendu, en tout ou en partie;
 * un service qui n'est pas entièrement réalisé porte son motif, et la précision quand le motif l'exige.
 *
 * <p>Le serveur reste juge : il rejoue chaque saisie avec ses propres règles. Contrôler ici évite surtout
 * qu'une saisie manifestement incomplète ne revienne, des heures plus tard, en conflit. Le motif est exigé
 * pour toute nature autre que « réalisé » : l'établissement peut en dispenser certaines natures, mais
 * l'appareil ne connaît pas ce réglage, et un motif de trop ne fait rien refuser.
 */

const NATURES_AVEC_PERIODE: ReadonlySet<string> = new Set(['REALISE', 'PARTIELLEMENT_REALISE']);
const ENTIEREMENT_REALISE = 'REALISE';

/** Ce que la saisie refuse, dit en toutes lettres pour l'écran. */
export const refus = {
  sansListes:
    "La tournée ne contient pas les listes de saisie (statuts, motifs, types de note) : la saisie hors ligne "
    + "est impossible. Retéléchargez la tournée quand le réseau sera revenu.",
  statut: 'Choisissez le statut de réalisation.',
  periode: 'Indiquez le début et la fin du service (AAAA-MM-JJTHH:MM), la fin après le début.',
  motif: "Choisissez le motif : le service n'a pas été entièrement réalisé.",
  precision: 'Ce motif exige une précision écrite.',
  type: 'Choisissez le type de note.',
  note: 'Écrivez le texte de la note et sa durée en minutes.',
} as const;

export type Construction<T> = { readonly contenu: T } | { readonly erreur: string };

/** Les listes du paquet, ou `null` si elles manquent : sans elles, rien ne se saisit. */
export function listesUtilisables(paquet: PaquetDeTournee): ListesDeSaisie | null {
  const listes = paquet.listes;
  return listes && listes.statuts.length > 0 && listes.typesDeNote.length > 0 ? listes : null;
}

export function periodeExigee(statut: Choix | undefined): boolean {
  return statut?.nature != null && NATURES_AVEC_PERIODE.has(statut.nature);
}

export function motifExige(statut: Choix | undefined): boolean {
  return statut !== undefined && statut.nature !== ENTIEREMENT_REALISE;
}

export interface EntreeDeConfirmation {
  readonly statut: string | null;
  readonly debut: string;
  readonly fin: string;
  readonly motif: string | null;
  readonly precision: string;
}

const HEURE_LOCALE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/;

export function construireConfirmation(
  listes: ListesDeSaisie,
  entree: EntreeDeConfirmation,
): Construction<ContenuDeConfirmation> {
  const statut = listes.statuts.find((choix) => choix.id === entree.statut);
  if (!statut) {
    return { erreur: refus.statut };
  }
  const avecPeriode = periodeExigee(statut);
  if (avecPeriode && !periodeValide(entree.debut, entree.fin)) {
    return { erreur: refus.periode };
  }
  const motif = motifExige(statut) ? listes.motifs.find((choix) => choix.id === entree.motif) : undefined;
  if (motifExige(statut) && !motif) {
    return { erreur: refus.motif };
  }
  const precision = entree.precision.trim();
  if (motif?.precisionExigee && precision.length === 0) {
    return { erreur: refus.precision };
  }
  return {
    contenu: {
      statut: statut.id,
      debut: avecPeriode ? entree.debut : null,
      fin: avecPeriode ? entree.fin : null,
      dureeMinutes: avecPeriode ? minutesEntre(entree.debut, entree.fin) : null,
      motif: motif?.id ?? null,
      precision: motif && precision.length > 0 ? precision : null,
    },
  };
}

export interface EntreeDeNote {
  readonly type: string | null;
  readonly resume: string;
  readonly dureeMinutes: number;
  readonly realiseeA: string;
}

export function construireNote(listes: ListesDeSaisie, entree: EntreeDeNote): Construction<ContenuDeNote> {
  const type = listes.typesDeNote.find((choix) => choix.id === entree.type);
  if (!type) {
    return { erreur: refus.type };
  }
  const resume = entree.resume.trim();
  if (resume.length === 0 || !Number.isInteger(entree.dureeMinutes) || entree.dureeMinutes <= 0) {
    return { erreur: refus.note };
  }
  return { contenu: { type: type.id, resume, dureeMinutes: entree.dureeMinutes, realiseeA: entree.realiseeA } };
}

function periodeValide(debut: string, fin: string): boolean {
  return HEURE_LOCALE.test(debut) && HEURE_LOCALE.test(fin) && fin > debut;
}

/** Minutes entre deux heures locales « AAAA-MM-JJTHH:MM », lues comme UTC : seul l'écart compte. */
function minutesEntre(debut: string, fin: string): number {
  return Math.round((Date.parse(`${fin}:00Z`) - Date.parse(`${debut}:00Z`)) / 60_000);
}
