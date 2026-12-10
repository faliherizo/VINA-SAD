import { copyFileSync, existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, relative } from 'node:path';

import type { Reporter, TestCase, TestResult } from '@playwright/test/reporter';

import type { PhraseDite } from './librairie/narration';

/**
 * Rapporteur de la campagne OVH (ADR-0201) : pour chaque cas OVH-x.y-n, son résultat, sa vidéo brute, son titre et sa
 * narration, dans `e2e/resultats/ovh/resultats.json`. Les cas rejoués seuls complètent le fichier sans effacer les
 * autres; `outils/assembler-videos-ovh.mjs` en fait les vidéos narrées.
 */

export interface ResultatOvh {
  readonly id: string;
  readonly titre: string;
  readonly narration: string;
  /** Les phrases dites et leur moment dans la vidéo (narration synchronisée); vide pour un cas d'un seul tenant. */
  readonly etapes: readonly PhraseDite[];
  readonly statut: TestResult['status'];
  readonly dureeMs: number;
  /** 0 au premier essai; 1 quand le cas n'a réussi qu'à la reprise (aléa du réseau) — signalé, jamais caché. */
  readonly reprise: number;
  readonly video: string | null;
  readonly fichierDEssai: string;
  readonly erreur: string | null;
}

const IDENTIFIANT = /OVH-(?:M|\d+\.\d+)-\d+/;

export function identifiantOvh(titre: string): string | null {
  return IDENTIFIANT.exec(titre)?.[0] ?? null;
}

const annotation = (test: TestCase, type: string): string =>
  test.annotations.find((note) => note.type === type)?.description ?? '';

/** Les phrases notées par `casOvh`; absentes ou illisibles, le cas garde sa narration d'un seul tenant. */
export function lireLesEtapes(texte: string): readonly PhraseDite[] {
  if (!texte) return [];
  try {
    const valeur: unknown = JSON.parse(texte);
    return Array.isArray(valeur) ? (valeur as PhraseDite[]) : [];
  } catch {
    return [];
  }
}

/** Les cas sont déclarés par `casOvh` dans la bibliothèque : le fichier qui compte est celui de la suite. */
function fichierDeLaSuite(test: TestCase): string {
  let suite = test.parent;
  while (suite.parent && suite.type !== 'file') suite = suite.parent;
  return suite.type === 'file' && suite.location ? suite.location.file : test.location.file;
}

export default class RapporteurOvh implements Reporter {
  private readonly racine = process.cwd();
  private readonly dossier = join(this.racine, 'e2e/resultats/ovh');
  private readonly destination = join(this.dossier, 'resultats.json');
  private readonly resultats = new Map<string, ResultatOvh>();
  private readonly brutes = new Map<string, readonly string[]>();

  onTestEnd(test: TestCase, resultat: TestResult): void {
    const id = identifiantOvh(test.title);
    if (id === null) return;
    this.brutes.set(id, resultat.attachments.filter((piece) => piece.name === 'video' && piece.path).map((piece) => piece.path!));
    this.resultats.set(id, {
      id,
      titre: annotation(test, 'titre') || test.title,
      narration: annotation(test, 'narration'),
      etapes: lireLesEtapes(annotation(test, 'etapes')),
      statut: resultat.status,
      dureeMs: resultat.duration,
      reprise: resultat.retry,
      video: null,
      fichierDEssai: relative(this.racine, fichierDeLaSuite(test)),
      // Les messages de Playwright portent des codes de couleur du terminal : retirés pour le fichier.
      erreur: resultat.error?.message?.replace(/\u001b\[[0-9;]*m/g, '').split('\n')[0] ?? null,
    });
  }

  onEnd(): void {
    mkdirSync(join(this.dossier, 'cas'), { recursive: true });
    const precedents: readonly ResultatOvh[] = existsSync(this.destination)
      ? JSON.parse(readFileSync(this.destination, 'utf8'))
      : [];
    const fusionnes = new Map(precedents.map((cas) => [cas.id, cas]));
    for (const [id, cas] of this.resultats) {
      fusionnes.set(id, { ...cas, video: this.copier(id) });
    }
    const tries = [...fusionnes.values()].sort((un, autre) => un.id.localeCompare(autre.id, 'fr', { numeric: true }));
    writeFileSync(this.destination, `${JSON.stringify(tries, null, 2)}\n`, 'utf8');
  }

  private copier(id: string): string | null {
    const cible = join(this.dossier, 'cas', `${id}.webm`);
    rmSync(cible, { force: true });
    const presentes = (this.brutes.get(id) ?? []).filter((chemin) => existsSync(chemin));
    if (presentes.length === 0) return null;
    const plusLongue = presentes.reduce((retenue, chemin) => (statSync(chemin).size > statSync(retenue).size ? chemin : retenue));
    copyFileSync(plusLongue, cible);
    return relative(this.racine, cible);
  }

  printsToStdio(): boolean {
    return false;
  }
}
