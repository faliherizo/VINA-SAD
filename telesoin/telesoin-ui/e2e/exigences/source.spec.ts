import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { declarerLesTests } from './verifier-exigences';

/** Exigences SOURCE (FONC-S01 à S16) — pièces de l'appel d'offres. */
test.describe('Exigences SOURCE', () => {
  declarerLesTests('FONC-S');

  test.describe('FONC-S02 — comportements du journal', () => {
    test('la période choisie est transmise au serveur, bornes incluses', async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/journal');
      await expect(page.getByRole('table')).toBeVisible();

      const requete = page.waitForRequest((r) => r.url().includes('/api/utilisation/journal?') && r.url().includes('du='));
      await page.getByLabel('Du', { exact: true }).fill('2026-11-01');
      await page.getByLabel('Au (inclus)').fill('2026-11-17');
      await page.getByRole('button', { name: 'Afficher' }).click();

      const url = new URL((await requete).url());
      expect(url.searchParams.get('du')).toBe('2026-11-01');
      expect(url.searchParams.get('au')).toBe('2026-11-17');
      expect(url.searchParams.get('page')).toBe('0');
    });

    test("un refus figure au journal comme un accès accordé, et le dossier n'est désigné que par son identifiant", async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/journal');

      const refus = page.getByRole('row').filter({ hasText: '55555555-5555-4555-8555-555555555555' });
      await expect(refus).toContainText('Refusé');
      await expect(page.getByRole('row').filter({ hasText: 'Administration d\'un compte' })).toContainText('—');
    });
  });
});
