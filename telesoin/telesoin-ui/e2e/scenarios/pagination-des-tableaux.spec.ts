import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/pagination-des-tableaux.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * ADR-0198 : tout tableau qui peut dépasser dix lignes se pagine, par un même pied `ts-pagination`. Témoin : la liste
 * des jours fériés. Cas : `pagination-des-tableaux.cas.md`; données : `donnees/pagination-des-tableaux.json`.
 */

async function ouvrir(page: Page, nombre: number): Promise<void> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  const jours = DONNEES.jours.slice(0, nombre);
  await page.route('**/api/exploitation/jours-feries**', (route) => route.fulfill({
    json: { jours, aujourdHui: DONNEES.aujourdHui, couvertJusquAu: jours.at(-1)?.jour ?? null },
  }));
  await page.goto('/exploitation/jours-feries');
  await expect(page.getByRole('heading', { name: 'Jours fériés du contrat', level: 1 })).toBeVisible();
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 24);
    const commandes = navigation(page).getByRole('button');
    for (let rang = 0; rang < (await commandes.count()); rang++) {
      const boite = (await commandes.nth(rang).boundingBox())!;
      expect(Math.min(boite.width, boite.height), `${etat} — ${nom} : cible de pagination`).toBeGreaterThanOrEqual(44);
    }
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const region = (page: Page): Locator => page.getByRole('region', { name: DONNEES.region });
const navigation = (page: Page): Locator => page.getByRole('navigation', { name: DONNEES.navigation });
const lignes = (page: Page): Locator => region(page).locator('tbody tr');

async function verifierLaPage(page: Page, attendue: (typeof DONNEES.pages)[number]): Promise<void> {
  await expect(lignes(page)).toHaveCount(attendue.lignes);
  await expect(lignes(page).first()).toContainText(attendue.premier);
  await expect(navigation(page).getByRole('status')).toHaveText(attendue.etat);
  await expect(navigation(page).getByRole('button', { name: `Page ${attendue.numero}`, exact: true }))
    .toHaveAttribute('aria-current', 'page');
}

test.describe('Pagination des tableaux (ADR-0198)', () => {
  test('CE-PAG-01 — dix lignes tiennent sur une page : aucune navigation', async ({ page }) => {
    await ouvrir(page, DONNEES.peuDeJours);
    await expect(lignes(page)).toHaveCount(DONNEES.peuDeJours);
    await expect(navigation(page)).toHaveCount(0);
  });

  test('CE-PAG-02 à 06 — vingt-trois lignes : trois pages, à la souris comme au clavier', async ({ page }) => {
    await ouvrir(page, DONNEES.jours.length);
    const [premiere, deuxieme, troisieme] = DONNEES.pages;

    await verifierLaPage(page, premiere);
    await expect(navigation(page).getByRole('button', { name: 'Précédente' })).toHaveAttribute('aria-disabled', 'true');
    await verifierLEtat(page, 'Pagination — page 1');

    await navigation(page).getByRole('button', { name: 'Page 3', exact: true }).click();
    await verifierLaPage(page, troisieme);
    const suivante = navigation(page).getByRole('button', { name: 'Suivante' });
    await expect(suivante).toHaveAttribute('aria-disabled', 'true');
    await verifierLEtat(page, 'Pagination — dernière page');

    await suivante.focus();
    await page.keyboard.press('Enter');
    await verifierLaPage(page, troisieme);
    await expect(suivante).toBeFocused();

    const precedente = navigation(page).getByRole('button', { name: 'Précédente' });
    await precedente.focus();
    await page.keyboard.press('Enter');
    await verifierLaPage(page, deuxieme);
    await expect(precedente).toBeFocused();
    await verifierLEtat(page, 'Pagination — page 2');
  });
});
