import { copyFileSync, existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, relative } from 'node:path';

import type { FullResult, Reporter, TestCase, TestResult } from '@playwright/test/reporter';

/**
 * Note, pour chaque cas EF-x.y-n filmé, son résultat et le chemin de sa vidéo (ADR-0147, US-546).
 *
 * <p>Playwright range chaque vidéo dans un dossier nommé d'après le titre tronqué du test : retrouver un cas à
 * partir de ce nom serait fragile. Le rapporteur lit le lien à la source — la pièce jointe « video » du résultat —
 * et copie la vidéo sous le nom du cas (`cas/EF-x.y-n.webm`) : Playwright vide son dossier de sortie à chaque
 * passe, la copie survit. La copie attend la fin de la passe — une vidéo n'est complète qu'une fois son contexte
 * fermé — et retient la plus longue des pièces : une page ouverte un instant (la connexion) a la sienne, presque
 * vide, à côté de celle de l'écran éprouvé. `resultats.json`, que l'assemblage lit ensuite, en garde le résultat. Un cas rejoué garde son dernier essai : c'est
 * celui dont le résultat compte. Une passe partielle (un critère rejoué seul) complète le fichier sans effacer les
 * autres cas : on refilme ce qui a changé, pas toute la campagne.
 */
export interface ResultatDUnCas {
  readonly id: string;
  readonly titreDuTest: string;
  readonly statut: TestResult['status'];
  readonly dureeMs: number;
  readonly video: string | null;
  readonly fichierDEssai: string;
}

const IDENTIFIANT = /EF-\d+\.\d+-\d+/;

export function identifiantDuCas(titre: string): string | null {
  return IDENTIFIANT.exec(titre)?.[0] ?? null;
}

export default class RapporteurDesVideos implements Reporter {
  private readonly resultats = new Map<string, ResultatDUnCas>();
  private readonly racine = process.cwd();
  private readonly dossier = join(this.racine, 'e2e/resultats/videos-des-exigences');
  private readonly destination = join(this.dossier, 'resultats.json');

  private readonly brutes = new Map<string, readonly string[]>();

  onTestEnd(test: TestCase, resultat: TestResult): void {
    const id = identifiantDuCas(test.title);
    if (id === null) {
      return;
    }
    this.brutes.set(id, resultat.attachments.filter((piece) => piece.name === 'video' && piece.path).map((piece) => piece.path!));
    this.resultats.set(id, {
      id,
      titreDuTest: test.title,
      statut: resultat.status,
      dureeMs: resultat.duration,
      video: null,
      fichierDEssai: relative(this.racine, test.location.file),
    });
  }

  onEnd(_resultat: FullResult): void {
    mkdirSync(join(this.dossier, 'cas'), { recursive: true });
    const precedents: readonly ResultatDUnCas[] = existsSync(this.destination)
      ? JSON.parse(readFileSync(this.destination, 'utf8'))
      : [];
    const fusionnes = new Map(precedents.map((cas) => [cas.id, cas]));
    for (const [id, cas] of this.resultats) {
      fusionnes.set(id, { ...cas, video: this.copier(id) });
    }
    const tries = [...fusionnes.values()].sort((un, autre) => un.id.localeCompare(autre.id, 'fr', { numeric: true }));
    writeFileSync(this.destination, `${JSON.stringify(tries, null, 2)}\n`, 'utf8');
  }

  /** Copie la plus longue vidéo du cas sous son identifiant; aucune, et l'ancienne copie disparaît. */
  private copier(id: string): string | null {
    const cible = join(this.dossier, 'cas', `${id}.webm`);
    rmSync(cible, { force: true });
    const presentes = (this.brutes.get(id) ?? []).filter((chemin) => existsSync(chemin));
    if (presentes.length === 0) {
      return null;
    }
    const plusLongue = presentes.reduce((retenue, chemin) => (statSync(chemin).size > statSync(retenue).size ? chemin : retenue));
    copyFileSync(plusLongue, cible);
    return relative(this.racine, cible);
  }

  printsToStdio(): boolean {
    return false;
  }
}
