import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/facturation-des-usagers.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { GesteRecu, simulerLaFacturationDesUsagers } from '../librairie/facturation-des-usagers-simulee';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-630 (ADR-0250) — l'administration de l'établissement lit ses relevés de facturation des usagers et leur détail
 * sous pseudonyme. Cas : `facturation-des-usagers.cas.md`.
 */

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrir(page: Page): Promise<GesteRecu[]> {
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  const gestes = await simulerLaFacturationDesUsagers(page);
  await page.goto('/facturation-des-usagers');
  await expect(page.getByRole('heading', { level: 1, name: 'Facturation des usagers' })).toBeVisible();
  return gestes;
}

const detail = (page: Page) => page.getByRole('table', { name: 'Usagers facturables du mois, sous pseudonyme' });

test.describe('Facturation des usagers de l’établissement (US-630)', () => {
  test('CF-1 — le relevé provisoire et son détail sous pseudonyme', async ({ page }) => {
    await ouvrir(page);
    await expect(page.getByText('Provisoire — le mois n’est pas clos')).toBeVisible();
    await expect(page.getByText('115.00 $').first()).toBeVisible();
    await expect(page.getByRole('rowheader', { name: 'Long terme (item 11)' })).toBeVisible();
    await expect(page.getByText('Seuil d’alerte dépassé').first()).toBeVisible();
    await expect(detail(page).locator('tbody tr')).toHaveCount(10);
    await expect(detail(page).locator('tbody th').first()).toHaveText(/^[0-9a-f]{16}$/);
    await verifierLEtat(page, 'Facturation des usagers — relevé provisoire');
  });

  test('CF-2 — la page 2 du détail est demandée au serveur', async ({ page }) => {
    await ouvrir(page);
    const demande = page.waitForRequest((requete) => requete.url().includes('/lignes?page=1&taille=10'));
    await page.getByRole('navigation', { name: /Usagers facturables/ }).getByRole('button', { name: /2/ }).click();
    await demande;
    await expect(detail(page).locator('tbody tr')).toHaveCount(DONNEES.lignes.length - 10);
    await verifierLEtat(page, 'Facturation des usagers — page 2 du détail');
  });

  test('CF-3 — un mois clos de l’historique s’ouvre et s’exporte', async ({ page }) => {
    const gestes = await ouvrir(page);
    await page.getByRole('button', { name: 'Ouvrir le relevé de 2027-02' }).click();
    await expect(page.getByRole('heading', { level: 2, name: '2027-02' })).toBeVisible();
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter en CSV' }).click();
    expect((await telechargement).suggestedFilename()).toBe('releve-SQ-CN-2027-02.csv');
    await expect(page.getByText('Relevé exporté').first()).toBeVisible();
    expect(gestes.map((geste) => geste.adresse)).toEqual(['/api/facturation-des-usagers/releves/2027-02/export?format=CSV']);
    await verifierLEtat(page, 'Facturation des usagers — mois clos exporté');
  });
});
