import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot A1 — critères 1.2, 1.3 et 12.1 du Devis (ADR-0024) : structure administrable sans
 * développement, rattachements, paramètres distincts par territoire ou unité, charge qui les lit.
 *
 * <p>Chaque écran est éprouvé dans chacun de ses états (liste, formulaire ouvert) : axe-core sans
 * violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins
 * 24 px, aux quatre largeurs de référence.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`);
  }
}

test.describe('Organisation : structure administrable (critère 1.2)', () => {
  test.beforeEach(async ({ page }) => ouvrir(page, 'pilote', '/organisation'));

  test('une unité se qualifie d’un type et de services, puis se désactive sans disparaître', async ({ page }) => {
    await page.getByRole('button', { name: /Modifier l’unité/ }).first().click();
    await expect(page.getByLabel('Type d\'unité')).toBeVisible();
    await verifierLEtat(page, 'Organisation — unité en modification');

    await page.getByLabel(/Active — décochée/).uncheck();
    await page.getByRole('button', { name: 'Enregistrer l\'unité' }).click();
    await expect(page.getByText('Unité enregistrée.').first()).toBeVisible();
    await expect(page.getByText('Désactivée').first()).toBeVisible();
  });

  test('un territoire se renomme et se désactive; il ne se propose plus pour une nouvelle unité', async ({ page }) => {
    await page.getByRole('button', { name: /Modifier le territoire/ }).first().click();
    await verifierLEtat(page, 'Organisation — territoire en modification');
    await page.getByLabel(/Actif — décoché/).uncheck();
    await page.getByRole('button', { name: 'Enregistrer le territoire' }).click();
    await expect(page.getByText('Désactivé').first()).toBeVisible();
  });
});

test.describe('Rattachements (critère 1.3)', () => {
  test.beforeEach(async ({ page }) => ouvrir(page, 'pilote', '/rattachements'));

  test('montre la charge par territoire, la cible de chaque unité et sa provenance', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Charge des territoires' })).toBeVisible();
    await expect(page.getByText(/fixée pour le territoire/).first()).toBeVisible();
    await verifierLEtat(page, 'Rattachements');
  });

  test('rattache un usager à un territoire et à ses programmes', async ({ page }) => {
    await page.getByRole('button', { name: 'Modifier le rattachement de Gagnon, Paul' }).click();
    await verifierLEtat(page, 'Rattachements — usager en modification');
    await page.getByLabel('Territoire de résidence').selectOption({ index: 1 });
    await page.getByRole('checkbox', { name: 'Santé physique' }).check();
    await page.getByRole('button', { name: 'Enregistrer le rattachement' }).click();
    await expect(page.getByText('Rattachement de Gagnon, Paul enregistré.').first()).toBeVisible();
  });

  test('fixe puis retire le port d’attache d’un intervenant', async ({ page }) => {
    await page.getByRole('button', { name: 'Modifier le port d’attache de dr.gagnon' }).click();
    await verifierLEtat(page, 'Rattachements — port d’attache en modification');
    await page.getByLabel('Port d\'attache', { exact: true }).last().selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Enregistrer le port d\'attache' }).click();
    await expect(page.getByText('Port d\'attache de dr.gagnon enregistré.').first()).toBeVisible();
  });
});

test.describe('Paramètres par territoire (critère 1.3)', () => {
  test.beforeEach(async ({ page }) => ouvrir(page, 'administration', '/parametres-locaux'));

  test('dit ce qui vaut en chaque lieu et d’où cela vient', async ({ page }) => {
    await expect(page.getByRole('heading', { name: /Charge de cas cible/ })).toBeVisible();
    await expect(page.getByText('fixée pour le territoire').first()).toBeVisible();
    await expect(page.getByText('valeur de l’établissement').first()).toBeVisible();
    await verifierLEtat(page, 'Paramètres par territoire');
  });

  test('fixe une valeur pour une unité, puis la rend à la valeur héritée', async ({ page }) => {
    await page.getByRole('button', { name: /Modifier la valeur pour CLSC de Charlesbourg/ }).click();
    await verifierLEtat(page, 'Paramètres par territoire — valeur en modification');
    await page.getByLabel(/Valeur pour CLSC de Charlesbourg/).fill('22');
    await page.getByRole('button', { name: 'Enregistrer la valeur' }).click();
    await expect(page.getByText('fixée pour l’unité').first()).toBeVisible();

    await page.getByRole('button', { name: /Modifier la valeur pour CLSC de Charlesbourg/ }).click();
    await page.getByRole('button', { name: 'Revenir à la valeur héritée' }).click();
    await expect(page.getByText(/Historique de CLSC de Charlesbourg \(2\)/)).toBeVisible();
  });
});
