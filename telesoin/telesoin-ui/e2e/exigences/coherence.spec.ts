import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { expect, test } from '@playwright/test';

import { EXIGENCES, Statut } from './verifier-exigences';

/**
 * Les données des tests et la matrice de traçabilité disent la même chose.
 *
 * <p>Deux sources de vérité qui divergent finissent toujours par mentir : la matrice annoncerait
 * une exigence livrée que les tests tiendraient pour manquante, ou l'inverse. Ce test lit la
 * matrice et compare, exigence par exigence.
 */
const MATRICE = resolve(
  __dirname,
  '../../../../docs/XX977349-261102/analyse/01_analyse/09_tracabilite_exigences_fonctionnelles.md',
);

const SYMBOLES: Record<string, Statut> = {
  '✅': 'implementee',
  '🟡': 'partielle',
  '❌': 'manquante',
  '⚪': 'hors-logiciel',
};

test('chaque exigence a le même statut dans la matrice et dans les données de test', () => {
  const texte = readFileSync(MATRICE, 'utf-8');
  const statutsDeLaMatrice = new Map<string, Statut>();
  for (const ligne of texte.split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const id = colonnes[1];
    const statut = SYMBOLES[colonnes[3] ?? ''];
    if (id && /^(FONC-[STP]\d\d|DYN-\d\d)$/.test(id) && statut) {
      statutsDeLaMatrice.set(id, statut);
    }
  }

  expect(statutsDeLaMatrice.size, 'exigences trouvées dans la matrice').toBe(46);
  expect(EXIGENCES).toHaveLength(46);
  for (const exigence of EXIGENCES) {
    expect(statutsDeLaMatrice.get(exigence.id), exigence.id).toBe(exigence.statut);
  }
});
