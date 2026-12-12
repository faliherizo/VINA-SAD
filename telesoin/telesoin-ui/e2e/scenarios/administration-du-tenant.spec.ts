import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/administration-du-tenant.json' with { type: 'json' };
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
 * US-635 (d), ADR-0240 : le compte d'administration de l'établissement ouvre toute l'administration — chaque écran
 * de la page « Administration », sans refus ni message d'erreur — et aucun écran clinique. Cas :
 * `administration-du-tenant.cas.md`; données : `donnees/administration-du-tenant.json`.
 */
const echapper = (chemin: string): string => chemin.replace(/[/-]/g, '\\$&');

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page): Promise<string[]> {
  const refus: string[] = [];
  page.on('response', (reponse) => {
    if (reponse.url().includes('/api/') && [401, 403].includes(reponse.status())) {
      refus.push(`${reponse.status()} ${reponse.request().method()} ${new URL(reponse.url()).pathname}`);
    }
  });
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  return refus;
}

test.describe('Administration du tenant (US-635)', () => {
  test('CE-635-01 et 02 — chaque réglage de l’administration s’ouvre, sans refus ni message d’erreur', async ({ page }) => {
    test.setTimeout(15 * 60_000);
    const refus = await ouvrir(page);
    await page.goto(DONNEES.page);
    const ecrans = page.getByRole('navigation', { name: DONNEES.navigation });
    await expect(ecrans).toBeVisible();
    const offerts = await ecrans.getByRole('link').evaluateAll((liens) =>
      liens.map((lien) => lien.getAttribute('href') ?? ''));
    expect(offerts).toEqual(expect.arrayContaining(DONNEES.ecransAttendus));

    for (const chemin of offerts) {
      await page.goto(chemin);
      await expect(page, chemin).toHaveURL(new RegExp(`${echapper(chemin)}(?:[/?#]|$)`));
      await expect(page.getByRole('heading', { level: 1 }), chemin).toHaveCount(1);
      await expect(page.getByText(DONNEES.refus), chemin).toHaveCount(0);
      await expect(page.locator('.zone .notification'), `${chemin} : aucune notification`).toHaveCount(0);
      await verifierLEtat(page, `Administration — ${chemin}`);
    }
    expect(refus, 'réponses 401/403 de l’API').toEqual([]);
  });

  test('CE-635-03 — un écran clinique est refusé proprement, avec sa raison', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    for (const chemin of DONNEES.ecransCliniques) {
      await page.goto(chemin);
      await expect(page.getByText(DONNEES.refus).first(), chemin).toBeVisible();
      await expect(page, chemin).toHaveURL(/\/accueil$/);
    }
    await verifierLEtat(page, 'Administration — refus d’un écran clinique');
  });

  test('CE-635-04 — le suivi des interfaces sans la lecture d’un message', async ({ page }) => {
    await ouvrir(page);
    await page.goto('/interfaces');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Lire le contenu' })).toHaveCount(0);
    await verifierLEtat(page, 'Administration — suivi des interfaces');
  });
});
