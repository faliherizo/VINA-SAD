import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/optimisation-des-routes.json' with { type: 'json' };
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
 * US-635 (b) : « Optimiser les routes ». Le succès sur la doublure de planification, puis le service cartographique
 * indisponible (503 « routes-indisponibles ») : un message sur l'écran, avec le focus, qui dit quoi faire, et le plan
 * affiché qui reste utilisable. Cas : `optimisation-des-routes.cas.md`; données : `donnees/optimisation-des-routes.json`.
 */

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

/** Le service cartographique ne répond plus : la réponse que rend le serveur pour MoteurDeRoutesIndisponible. */
async function couperLeServiceCartographique(page: Page): Promise<void> {
  await page.route('**/api/planification/equipes/*/routes/optimisation', async (route) => {
    await route.fulfill({ status: 503, contentType: 'application/problem+json', json: DONNEES.indisponible.reponse });
  });
}

test.describe('Optimisation des routes (US-635)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto(DONNEES.ecran);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titre);
  });

  test('CE-635-01 à 03 — succès, puis service cartographique indisponible : message actionnable, plan conservé', async ({ page }) => {
    test.slow();
    await page.getByRole('button', { name: DONNEES.optimiser }).click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.succes.version })).toBeVisible();
    await expect(page.getByRole('button', { name: new RegExp(`^${DONNEES.succes.route}`) })).toBeVisible();
    await expect(page.locator('#routes-refus')).toHaveCount(0);
    await verifierLEtat(page, 'US-635 — routes optimisées');

    await couperLeServiceCartographique(page);
    await page.getByRole('button', { name: DONNEES.relancer }).click();
    const message = page.locator('#routes-refus').getByRole('alert');
    await expect(message).toContainText(DONNEES.indisponible.message);
    await expect(message).toContainText(DONNEES.indisponible.action);
    await expect(page.locator('#routes-refus')).toBeFocused();
    await expect(page.getByText('Une erreur est survenue')).toHaveCount(0);
    await expect(page.getByRole('status').filter({ hasText: DONNEES.succes.version })).toBeVisible();
    await expect(page.getByRole('button', { name: DONNEES.relancer })).toBeEnabled();
    const lien = message.getByRole('link', { name: DONNEES.indisponible.lien });
    await expect(lien).toHaveAttribute('href', DONNEES.indisponible.adresse);
    await verifierLEtat(page, 'US-635 — service cartographique indisponible');

    await lien.click();
    await expect(page).toHaveURL(new RegExp(`${DONNEES.indisponible.adresse}$`));
  });
});
