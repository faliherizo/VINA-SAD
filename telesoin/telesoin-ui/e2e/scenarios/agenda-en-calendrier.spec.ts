import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/agenda-en-calendrier.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * ADR-0199 : Mon agenda en calendrier — une grille horaire au large, un jour sous l'autre sur un téléphone. Cas :
 * `agenda-en-calendrier.cas.md`; données : `donnees/agenda-en-calendrier.json`.
 */

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await page.route('**/api/planification/agenda**', (route) => route.fulfill({ json: DONNEES.agenda }));
  await page.goto('/agenda');
  await expect(page.getByRole('group', { name: DONNEES.grille })).toBeVisible();
}

const bloc = (page: Page, nom: string) => page.locator('button.calendrier__plage', { hasText: nom });

test.describe('Mon agenda en calendrier (ADR-0199)', () => {
  test('CE-CAL-01 à 04 — grille horaire au large, liste par jour sur téléphone, à chaque largeur', async ({ page }) => {
    await ouvrir(page);
    const grille = page.getByRole('group', { name: DONNEES.grille });
    await expect(grille.getByRole('heading', { level: 3 })).toHaveCount(DONNEES.colonnes);

    for (const { nom, largeur, hauteur, grille: auLarge } of DONNEES.largeurs) {
      await page.setViewportSize({ width: largeur, height: hauteur });
      const etat = `Agenda en calendrier — ${nom}`;
      const gouttiere = page.locator('.calendrier__gouttiere');
      const [premier, second] = DONNEES.chevauchement.map((usager) => bloc(page, usager));

      if (auLarge) {
        await expect(gouttiere).toBeVisible();
        await expect(gouttiere.locator('.calendrier__repere').first()).toHaveText(DONNEES.reperes.premier);
        await expect(gouttiere.locator('.calendrier__repere').last()).toHaveText(DONNEES.reperes.dernier);

        const a = (await premier.boundingBox())!;
        const b = (await second.boundingBox())!;
        expect(a.x + a.width, `${etat} : côte à côte`).toBeLessThanOrEqual(b.x + 1);
        expect(b.y, `${etat} : la seconde commence plus bas`).toBeGreaterThan(a.y);
        const neuf = (await gouttiere.locator('.calendrier__repere', { hasText: DONNEES.reperes.neufHeures }).boundingBox())!;
        expect(Math.abs(a.y - neuf.y), `${etat} : à la hauteur de 09:00`).toBeLessThanOrEqual(6);
      } else {
        await expect(gouttiere).toBeHidden();
        const colonne = (await page.locator('.calendrier__colonne').first().boundingBox())!;
        const a = (await premier.boundingBox())!;
        expect(a.width, `${etat} : le bloc prend la largeur de son jour`).toBeGreaterThan(colonne.width * 0.8);
      }

      const breve = (await bloc(page, DONNEES.breve).boundingBox())!;
      expect(breve.height, `${etat} : bloc bref, cible de 44 px`).toBeGreaterThanOrEqual(44);
      await expect(bloc(page, DONNEES.breve)).toContainText('Soins infirmiers');

      await verifierAucunDebordement(page, etat);
      await verifierAucunRecouvrementGeneral(page, etat);
      await verifierAucunTexteRecouvert(page, etat);
      await verifierLesCibles(page, etat, 44);
    }
    await page.setViewportSize({ width: 1280, height: 800 });
    await verifierLAccessibilite(page, 'Agenda en calendrier');
  });

  test('CE-CAL-05 — au clavier, un bloc se choisit', async ({ page }) => {
    await ouvrir(page);
    const premier = bloc(page, DONNEES.chevauchement[0]);
    await premier.focus();
    await page.keyboard.press('Enter');
    await expect(premier).toHaveAttribute('aria-current', 'true');
  });
});
