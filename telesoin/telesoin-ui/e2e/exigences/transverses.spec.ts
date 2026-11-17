import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { declarerLesTests } from './verifier-exigences';

/** Règles transversales (FONC-T01 à T07). */
test.describe('Exigences transversales', () => {
  declarerLesTests('FONC-T');

  test('FONC-T06 — la fonction d\'un module inactif est annoncée comme non offerte, non comme une panne', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.route('**/api/questionnaires**', (route) =>
      route.fulfill({
        status: 404,
        contentType: 'application/problem+json',
        json: {
          title: 'Fonction non offerte à cet établissement',
          status: 404,
          code: 'erreur.module-indisponible',
          module: 'questionnaires',
          detail: 'Cette fonction relève du module « questionnaires », qui n\'est pas offert à votre établissement.',
        },
      }),
    );
    await page.goto('/questionnaires');

    await expect(page.getByText('Fonction non offerte à votre établissement').first()).toBeVisible();
    await expect(page.getByText(/module « questionnaires »/).first()).toBeVisible();
  });
});
