import { test } from '@playwright/test';
import { cheminDuReleve, ecrireLeReleve } from './sortie';
import { seConnecter } from '../librairie/ovh';

// Sonde (hors campagne, OVH_SONDES=1) : largeurs et grille de l'agenda de l'intervenante.
test('sonde agenda', async ({ page }) => {
  await seConnecter(page, 'intervenante');
  await page.setViewportSize({ width: 1280, height: 1000 });
  await page.goto('/agenda');
  await page.waitForLoadState('networkidle');
  await page.waitForTimeout(1500);
  const chaine = await page.evaluate(() => {
    const grille = document.querySelector('.calendrier__grille');
    const sortie: string[] = [`scrollWidth=${document.documentElement.scrollWidth}`];
    for (let e: Element | null = grille; e; e = e.parentElement) {
      const s = getComputedStyle(e);
      sortie.push(`${e.tagName.toLowerCase()}.${e.className} w=${Math.round(e.getBoundingClientRect().width)} disp=${s.display} ov=${s.overflowX} ct=${s.containerType} minw=${s.minWidth} gtc=${s.gridTemplateColumns.slice(0, 60)}`);
    }
    sortie.push('colonnes=' + document.querySelectorAll('.calendrier__colonne').length);
    return sortie.join('\n');
  });
  ecrireLeReleve('agenda.txt', chaine);
  await page.screenshot({ path: cheminDuReleve('agenda.png'), fullPage: false });
});
