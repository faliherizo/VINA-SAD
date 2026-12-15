import { Locator, expect } from '@playwright/test';

import type { Scene } from '../moteur/scene';

const PAGES_AU_PLUS = 40;

/**
 * Cherche une ligne de page en page, comme le ferait la personne : le pointeur va au bouton « Suivante » et chaque page
 * se voit. Le tableau repart de sa première page quand la recherche part d'ailleurs.
 */
export async function trouverDePageEnPage(scene: Scene, conteneur: Locator, cible: Locator): Promise<void> {
  const suivante = conteneur.locator('nav.pagination [data-cible="suivante"]');
  const decompte = conteneur.locator('nav.pagination p.etat');
  await scene.page.waitForLoadState('networkidle');
  for (let rang = 0; rang < PAGES_AU_PLUS && !(await cible.first().isVisible()); rang += 1) {
    if ((await suivante.count()) === 0 || (await suivante.isDisabled())) break;
    const avant = (await decompte.textContent()) ?? '';
    await scene.cliquer(suivante);
    await expect(decompte).not.toHaveText(avant);
  }
  await expect(cible.first()).toBeVisible();
}
