import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import navigation from './donnees/navigation.json' with { type: 'json' };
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

  for (const scenario of navigation.scenarios) {
    test(`FONC-T06 / DYN-09 — ${scenario.titre} : ses écrans quittent le menu`, async ({ page }) => {
      await seConnecter(page, scenario.compte as NomDeCompte);
      await simulerLApi(page, { ecransFermes: scenario.ecransFermes });
      await page.goto('/accueil');

      for (const groupe of scenario.menu) {
        await page.getByRole('button', { name: groupe.groupe, exact: true }).click();
        for (const offert of groupe.offerts) {
          await expect(page.getByRole('link', { name: new RegExp(`^${offert}`) })).toBeVisible();
        }
        for (const retire of groupe.retires) {
          await expect(page.getByRole('link', { name: new RegExp(`^${retire}`) })).toHaveCount(0);
        }
        await page.keyboard.press('Escape');
      }
      for (const disparu of scenario.groupesDisparus) {
        await expect(page.getByRole('button', { name: disparu, exact: true })).toHaveCount(0);
      }
      await verifierLAccessibilite(page, `FONC-T06 — menu sans ${scenario.ecransFermes.join(', ')}`);
    });

    test(`FONC-T06 — ${scenario.titre} : l'adresse directe est refusée, avec la raison`, async ({ page }) => {
      await seConnecter(page, scenario.compte as NomDeCompte);
      await simulerLApi(page, { ecransFermes: scenario.ecransFermes });
      await page.goto(scenario.adresseFermee);

      await expect(page).toHaveURL(/\/accueil$/);
      await expect(page.getByText('Fonction non offerte à votre établissement').first()).toBeVisible();
    });
  }
});
