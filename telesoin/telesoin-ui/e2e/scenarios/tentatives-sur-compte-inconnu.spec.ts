import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/tentatives-sur-compte-inconnu.json' with { type: 'json' };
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
 * US-508 — Devis 18.13, 16.13 (ADR-0130) : l'exploitation lit le registre des tentatives sur compte inconnu, par
 * période et par page, chaque tentative par l'empreinte de l'identifiant saisi. Cas : `tentatives-sur-compte-inconnu.cas.md`.
 */

interface Demande {
  readonly du: string | null;
  readonly au: string | null;
  readonly page: string | null;
}

async function simulerLeRegistre(page: Page, refus = false): Promise<Demande[]> {
  const demandes: Demande[] = [];
  await page.route('**/api/exploitation/tentatives-sur-compte-inconnu?**', async (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const demande = { du: parametres.get('du'), au: parametres.get('au'), page: parametres.get('page') };
    demandes.push(demande);
    if (refus) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donnees.refus });
      return;
    }
    if (demande.du === '2026-01-01') {
      await route.fulfill({ json: donnees.vide });
      return;
    }
    await route.fulfill({ json: demande.page === '1' ? donnees.page2 : donnees.page1 });
  });
  return demandes;
}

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

test.describe('Tentatives sur compte inconnu (critères 18.13, 16.13)', () => {
  test('CE-E1 — l’exploitation trouve l’écran au menu et lit la période par défaut', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    const demandes = await simulerLeRegistre(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Tentatives sur compte inconnu/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/tentatives-sur-compte-inconnu$/);
    await expect(page.getByRole('heading', { name: 'Tentatives sur compte inconnu', level: 1 })).toBeVisible();

    const registre = page.getByRole('region', { name: 'Tentatives' });
    await expect(registre).toContainText('26 tentative(s) du 2026-10-21 au 2026-11-19 (America/Toronto)');
    expect(demandes[0]).toEqual({ du: null, au: null, page: '0' });
    await expect(registre.getByRole('row')).toHaveCount(26);
    await expect(registre).toContainText(donnees.page1.tentatives[0].empreinte);
    await expect(registre).not.toContainText('robot');
    await expect(registre.getByText('Répétée')).toHaveCount(20);
    await expect(registre).toContainText('Page 1 sur 2');
    await expect(page.getByRole('button', { name: 'Page précédente' })).toBeDisabled();
    await verifierLEtat(page, 'Tentatives sur compte inconnu — première page');
  });

  test('CE-E2 — la page suivante se lit avec la période affichée; la dernière page ferme « Page suivante »', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    const demandes = await simulerLeRegistre(page);
    await page.goto('/exploitation/tentatives-sur-compte-inconnu');
    const registre = page.getByRole('region', { name: 'Tentatives' });
    await expect(registre).toContainText('Page 1 sur 2');

    await page.getByRole('button', { name: 'Page suivante' }).click();
    await expect(registre).toContainText('Page 2 sur 2');
    expect(demandes.at(-1)).toEqual({ du: '2026-10-21', au: '2026-11-19', page: '1' });
    await expect(registre.getByRole('row')).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Page suivante' })).toBeDisabled();
    await verifierLEtat(page, 'Tentatives sur compte inconnu — seconde page');
  });

  test('CE-E3 — une période choisie sans tentative le dit, sans pagination', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    const demandes = await simulerLeRegistre(page);
    await page.goto('/exploitation/tentatives-sur-compte-inconnu');
    await expect(page.getByRole('region', { name: 'Tentatives' })).toContainText('Page 1 sur 2');

    await page.getByLabel('Du', { exact: true }).fill('2026-01-01');
    await page.getByLabel('Au', { exact: true }).fill('2026-01-31');
    await page.getByRole('button', { name: 'Afficher' }).click();

    await expect(page.getByText('Aucune tentative sur compte inconnu pendant cette période.')).toBeVisible();
    expect(demandes.at(-1)).toEqual({ du: '2026-01-01', au: '2026-01-31', page: '0' });
    await expect(page.getByRole('button', { name: 'Page suivante' })).toHaveCount(0);
    await verifierLEtat(page, 'Tentatives sur compte inconnu — période vide');
  });

  test('CE-E4 — un refus du serveur est affiché; l’écran reste utilisable', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await simulerLeRegistre(page, true);
    await page.goto('/exploitation/tentatives-sur-compte-inconnu');

    await expect(page.getByText(donnees.refus.detail).first()).toBeVisible();
    await expect(page.getByText('Aucun registre affiché.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Afficher' })).toBeEnabled();
    await verifierLEtat(page, 'Tentatives sur compte inconnu — refus');
  });
});
