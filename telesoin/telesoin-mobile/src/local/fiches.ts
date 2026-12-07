/**
 * Les filtres des fiches d'information (US-595, maquette M15; Devis 4.2, 3.7) : « À lire » ou « Toutes ». Tant qu'une
 * fiche attend sa lecture, la liste s'ouvre sur elles; ensuite, sur toutes.
 */

export type FiltreDesFiches = 'a-lire' | 'toutes';

interface FicheLisible {
  readonly identifiant: string;
  /** Absent tant que la fiche n'a pas été lue. */
  readonly lueA?: string | null;
}

export function nombreALire(fiches: readonly FicheLisible[]): number {
  return fiches.filter((fiche) => !fiche.lueA).length;
}

/** Le filtre choisi, ou celui qui s'impose : « À lire » s'il en reste, sinon « Toutes ». */
export function filtreRetenu(fiches: readonly FicheLisible[], choisi: FiltreDesFiches | null): FiltreDesFiches {
  return choisi ?? (nombreALire(fiches) > 0 ? 'a-lire' : 'toutes');
}

export function fichesSelon<F extends FicheLisible>(fiches: readonly F[], filtre: FiltreDesFiches): readonly F[] {
  return filtre === 'a-lire' ? fiches.filter((fiche) => !fiche.lueA) : fiches;
}

export const libellesDesFiches = {
  filtre: 'Fiches à montrer',
  aLire: (nombre: number) => `À lire (${nombre})`,
  toutes: (nombre: number) => `Toutes (${nombre})`,
  aucuneALire: 'Aucune fiche à lire : vous les avez toutes lues.',
} as const;
