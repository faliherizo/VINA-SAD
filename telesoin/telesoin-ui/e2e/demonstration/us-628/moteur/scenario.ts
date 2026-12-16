import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import type { RoleDuFilm } from './comptes';

/** Le scénario d'un profil, tel que l'écrivent `donnees/profil-*.json` (README de la démonstration, § 2.2). */
export interface GesteEcrit {
  readonly cle: string;
  readonly geste: string;
  readonly voir: string;
  readonly narration: string;
}

export interface Diapositive {
  readonly id: string;
  readonly numero: number;
  readonly criteres: readonly string[];
  readonly titre: string;
  readonly sujet: string;
  /** Le compte filmé, quand un acte en montre plusieurs; absent, celui du profil. */
  readonly compte?: RoleDuFilm;
  readonly ecran: { readonly route: string; readonly titre?: string; readonly menu?: string };
  readonly gestes: readonly GesteEcrit[];
  readonly donnees: Readonly<Record<string, unknown>>;
}

export interface Scenario {
  readonly profil: string;
  readonly compte: RoleDuFilm;
  readonly identifiant: string;
  readonly partage: Readonly<Record<string, unknown>>;
  readonly diapositives: readonly Diapositive[];
}

const DONNEES = join(process.cwd(), 'e2e/demonstration/donnees');

export function lireLeScenario(profil: string): Scenario {
  return JSON.parse(readFileSync(join(DONNEES, `profil-${profil}.json`), 'utf8')) as Scenario;
}

/** Les diapositives de l'application mobile se tournent à la taille d'un téléphone, dans leur propre prise. */
export const estMobile = (diapositive: Diapositive): boolean => diapositive.ecran.route.startsWith('mobile');

/** « FILM_DIAPOSITIVES=DEMO-INT-15,DEMO-INT-16 » retourne ces seules diapositives; absent, toutes. */
export function diapositivesATourner(scenario: Scenario, choix = process.env['FILM_DIAPOSITIVES'] ?? ''): readonly Diapositive[] {
  const demandees = choix.split(',').map((id) => id.trim()).filter(Boolean);
  if (demandees.length === 0) return scenario.diapositives;
  return scenario.diapositives.filter((diapositive) => demandees.includes(diapositive.id));
}
