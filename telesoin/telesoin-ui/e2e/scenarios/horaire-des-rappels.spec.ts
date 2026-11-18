import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Horaire des rappels — section 10.3 de l'avis.
 *
 * <p>L'écran corrige un défaut qui ne se voyait pas : une constante de douze heures décidait seule
 * quand un rappel pouvait s'afficher, ce qui plaçait celui d'une mesure attendue au petit matin en
 * pleine nuit. Ce qui est vérifié ici est donc moins le formulaire que ce qu'il rend possible —
 * qu'un établissement puisse décider de ses propres heures, et sache si quelqu'un l'a déjà fait.
 */
test.describe('Horaire des rappels', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/horaire-des-rappels');
  });

  test('annonce que rien n’a encore été fixé, plutôt que de laisser deviner', async ({ page }) => {
    // « Personne n'a rien décidé » appelle une décision ; « quelqu'un a décidé exactement cela »
    // non. Confondre les deux laisse un réglage par défaut en place pour toujours.
    await expect(page.getByRole('heading', { name: 'Horaire des rappels' })).toBeVisible();
    await expect(page.getByText('Aucun horaire n’a encore été fixé')).toBeVisible();
  });

  test('présente les trois réglages avec ce qu’ils changent pour l’usager', async ({ page }) => {
    await expect(page.getByLabel('Début de la journée')).toHaveValue('08:00');
    await expect(page.getByLabel('Fin de la journée')).toHaveValue('20:00');
    await expect(page.getByLabel('Avance (minutes)')).toHaveValue('240');
    await expect(page.getByLabel('Délai de grâce (minutes)')).toHaveValue('360');
    // Par défaut, les rappels suivent le fuseau de l'établissement (DYN-05).
    await expect(page.getByLabel('Fuseau')).toHaveValue('');
    await expect(page.getByLabel('Fuseau').locator('option:checked')).toHaveText(
      'Celui de l’établissement',
    );

    // Le formulaire dit pourquoi chaque réglage existe : un champ « avance » sans explication se
    // règle au hasard, et personne ne saura pourquoi les rappels partent trop tôt.
    await expect(page.getByText('ne fait pas prendre la mesure : il réveille')).toBeVisible();
    await expect(page.getByText('oublié avant l’échéance')).toBeVisible();
  });

  test('un horaire enregistré cesse d’être annoncé comme le défaut', async ({ page }) => {
    await page.getByLabel('Début de la journée').fill('09:00');
    await page.getByLabel('Avance (minutes)').fill('120');
    await page.getByRole('button', { name: 'Enregistrer l’horaire' }).click();

    await expect(page.getByText('Horaire des rappels enregistré.')).toBeVisible();
    await expect(page.getByText('Aucun horaire n’a encore été fixé')).toBeHidden();
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA', async ({ page }) => {
    await verifierLAccessibilite(page, 'Horaire des rappels');
  });
});
