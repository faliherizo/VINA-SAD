import { CDPSession, Locator, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { VISITE, activerLesMecanismesAPreuve } from '../librairie/services-rendus-simules';

/**
 * Critère 7.6 (US-626, ADR-0262) : le pavé de signature de l'écran web, au doigt, comme celui de VinaSign. Sur un
 * appareil tactile (`pointer: coarse`), il s'ouvre en « Tracer », en grand, et se trace au doigt (événements tactiles
 * réels, par le protocole de Chrome); « Taper son nom » reste l'alternative. À la souris, rien ne change. Cas :
 * scenarios/pave-de-signature-tactile.cas.md.
 */

const LARGEURS = [
  { nom: 'Samsung S21', largeur: 360, hauteur: 800 },
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const zone = (page: Page): Locator => page.getByRole('img', { name: /^Zone de signature/ });

async function ouvrirLaSignature(page: Page): Promise<void> {
  await seConnecter(page, 'intervenant');
  activerLesMecanismesAPreuve(page);
  await simulerLApi(page);
  await page.goto(`/agenda/occurrences/${VISITE}/service-rendu`);
  await expect(page.getByRole('heading', { name: 'Service rendu', level: 1 })).toBeVisible();
  await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
  await page.getByLabel('Mécanisme de confirmation').selectOption({ label: 'Signature de l’usager' });
  await expect(zone(page)).toBeVisible();
}

/** Un trait au doigt : toucher, glisser en zigzag, lever — des événements tactiles, non une souris. */
async function tracerAuDoigt(page: Page, cdp: CDPSession, cible: Locator): Promise<void> {
  await cible.scrollIntoViewIfNeeded();
  const boite = (await cible.boundingBox())!;
  const point = (rang: number) => ({ x: boite.x + 20 + rang * (boite.width - 40) / 12,
    y: boite.y + boite.height / 2 + (rang % 2 ? -15 : 15) });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [point(0)] });
  for (let rang = 1; rang <= 12; rang++) {
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [point(rang)] });
  }
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
  await page.waitForTimeout(50);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
}

test.describe('Pavé de signature tactile, écran web (critère 7.6, US-626)', () => {
  test.describe('au doigt', () => {
    test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 } });

    test('PT-01 à PT-03 : en « Tracer » d’emblée, en grand, tracé au doigt puis effacé', async ({ page }) => {
      test.slow();
      await ouvrirLaSignature(page);
      expect(await page.evaluate(() => matchMedia('(pointer: coarse)').matches), 'émulation tactile').toBe(true);
      await expect(page.getByRole('radio', { name: 'Tracer sa signature' })).toBeChecked();
      await expect(page.getByRole('radio', { name: 'Taper son nom (sans tracer)' })).toBeVisible();
      await expect(zone(page)).toHaveClass(/zone--tactile/);
      await expect(zone(page)).toHaveCSS('touch-action', 'none');
      await expect(page.getByText(/tournez-le à l’horizontale/)).toBeVisible();
      const largeurDuPave = (await zone(page).boundingBox())!.width;
      const largeurDuParent = await zone(page).evaluate((element) => element.parentElement!.clientWidth);
      expect(largeurDuPave, 'toute la largeur offerte').toBeGreaterThanOrEqual(largeurDuParent - 4);
      await verifierLEtat(page, 'Pavé tactile — vide');

      await page.setViewportSize({ width: 390, height: 844 });
      const cdp = await page.context().newCDPSession(page);
      await zone(page).scrollIntoViewIfNeeded();
      const avant = await page.evaluate(() => scrollY);
      await tracerAuDoigt(page, cdp, zone(page));
      await expect(page.getByText('Signature tracée.')).toBeVisible();
      expect(await page.evaluate(() => scrollY), 'le doigt trace, la page ne défile pas').toBe(avant);
      await verifierLEtat(page, 'Pavé tactile — tracé');

      await page.setViewportSize({ width: 390, height: 844 });
      await page.getByRole('button', { name: 'Effacer le tracé' }).click();
      await expect(page.getByText(/Zone de signature vide ou tracé trop court/)).toBeVisible();
    });

    test('PT-04 : en paysage, l’invitation à tourner l’appareil disparaît', async ({ page }) => {
      await ouvrirLaSignature(page);
      await page.setViewportSize({ width: 844, height: 390 });
      await expect(page.getByText(/tournez-le à l’horizontale/)).toBeHidden();
      await expect(zone(page)).toBeVisible();
    });

    test('PT-05 : « Taper son nom » reste l’alternative accessible au geste', async ({ page }) => {
      await ouvrirLaSignature(page);
      await page.getByRole('radio', { name: 'Taper son nom (sans tracer)' }).check();
      await expect(zone(page)).toHaveCount(0);
      await expect(page.getByText(/atteste par son nom tapé/)).toBeVisible();
      await verifierLEtat(page, 'Pavé tactile — nom tapé');
    });
  });

  test.describe('à la souris', () => {
    test('PT-06 : le pavé garde sa taille, sans invitation; les deux façons sont offertes', async ({ page }) => {
      await ouvrirLaSignature(page);
      expect(await page.evaluate(() => matchMedia('(pointer: coarse)').matches)).toBe(false);
      await expect(zone(page)).not.toHaveClass(/zone--tactile/);
      await expect(page.getByText(/tournez-le à l’horizontale/)).toHaveCount(0);
      await expect(page.getByRole('radio', { name: 'Tracer sa signature' })).toBeChecked();
      await expect(page.getByRole('radio', { name: 'Taper son nom (sans tracer)' })).toBeVisible();
    });
  });
});
