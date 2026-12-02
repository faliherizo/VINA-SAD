import { Page, expect, test } from '@playwright/test';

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
 * Lot B2 — critères 3.4 et 3.6 du Devis (ADR-0042) : chronologie unifiée du dossier de l'usager, filtrée
 * par rubrique, période et texte, éléments dépliés sur place, et historique des modifications. Depuis US-570,
 * l'écran est un onglet de l'espace de l'usager : son titre est un h2, ses éléments des h3.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni
 * recouvrement, aux quatre largeurs de référence, cibles d'au moins 24 px (écran professionnel).
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const USAGER = '11111111-1111-4111-8111-111111111111';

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

async function ouvrir(page: Page, vue: 'chronologie' | 'historique'): Promise<void> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await page.goto(`/usagers/${USAGER}/${vue}`);
}

test.describe('Chronologie du dossier (critères 3.4 et 3.6)', () => {
  test('réunit les rubriques par date d’effet et déplie un élément sur place', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'chronologie');
    const liste = page.getByRole('list', { name: 'Éléments de la chronologie' });
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText([
      'Soins infirmiers — Réalisé',
      'Visite à domicile',
      'Évaluation du risque de chute',
      'Plan thérapeutique infirmier — version 2',
      'Demande de services reçue',
    ]);
    await expect(liste.getByRole('list', { name: 'Signalements' }).first()).toContainText('Note tardive');
    await verifierLEtat(page, 'Chronologie du dossier — liste');

    const details = page.getByRole('button', { name: 'Détails — Visite à domicile' });
    await details.click();
    await expect(details).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByRole('list', { name: 'Compléments' })).toContainText('Famille avisée du prochain passage.');
    await verifierLEtat(page, 'Chronologie du dossier — élément déplié');
  });

  test('filtre par rubrique et par texte, et dit quand rien ne correspond', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'chronologie');
    // Sur un écran large, les filtres sont ouverts d'emblée (US-570); les rubriques attendent « Plus de filtres ».
    const filtres = page.getByRole('button', { name: /^Filtres/ });
    await expect(filtres).toHaveAttribute('aria-expanded', 'true');
    // Le bouton se renomme « Moins de filtres » une fois déplié : on le suit sous ses deux noms.
    const plusDeFiltres = page.getByRole('button', { name: /^(Plus|Moins) de filtres$/ });
    await expect(plusDeFiltres).toHaveText('Plus de filtres');
    await plusDeFiltres.click();
    await expect(plusDeFiltres).toHaveAttribute('aria-expanded', 'true');
    await verifierLEtat(page, 'Chronologie du dossier — filtres ouverts');

    await page.getByRole('checkbox', { name: 'Plan d’intervention' }).check();
    await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
    const liste = page.getByRole('list', { name: 'Éléments de la chronologie' });
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText(['Plan thérapeutique infirmier — version 2']);

    await page.getByRole('button', { name: 'Effacer les filtres' }).click();
    await page.getByLabel('Texte cherché').fill('cicatrisation inexistante');
    await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(page.getByText('Aucun élément ne répond aux filtres.')).toBeVisible();
    await verifierLEtat(page, 'Chronologie du dossier — liste vide');
  });

  test('filtre par service et par acte réalisé, et les dit sous l’élément', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'chronologie');
    await expect(page.getByRole('button', { name: /^Filtres/ })).toHaveAttribute('aria-expanded', 'true');
    await page.getByLabel('Acte réalisé').selectOption({ label: 'Bain' });
    await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
    const liste = page.getByRole('list', { name: 'Éléments de la chronologie' });
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText(['Soins infirmiers — Réalisé']);
    await page.getByRole('button', { name: 'Détails — Soins infirmiers — Réalisé' }).click();
    await expect(liste).toContainText('Actes réalisés');
    await expect(liste).toContainText('Bain, Pansement');
    await verifierLEtat(page, 'Chronologie du dossier — filtrée par acte réalisé');

    await page.getByLabel('Acte réalisé').selectOption({ label: 'Tous les actes' });
    await page.locator('select[name="service"]').selectOption({ label: 'Soins infirmiers' });
    await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText([
      'Soins infirmiers — Réalisé',
      'Demande de services reçue',
    ]);
    await expect(page.getByRole('button', { name: /^Filtres/ })).toContainText('1 actifs');
  });

  test('refuse une période dont la fin précède le début', async ({ page }) => {
    await ouvrir(page, 'chronologie');
    await expect(page.getByRole('button', { name: /^Filtres/ })).toHaveAttribute('aria-expanded', 'true');
    await page.getByLabel('Du (jour compris)').fill('2026-11-20');
    await page.getByLabel('Au (jour compris)').fill('2026-11-01');
    await page.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(page.getByLabel('Au (jour compris)')).toHaveAttribute('aria-invalid', 'true');
    await verifierLEtat(page, 'Chronologie du dossier — période inversée');
  });

  test('l’historique dit qui a modifié quoi et quand', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'historique');
    const liste = page.getByRole('list', { name: 'Modifications du dossier' });
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText(['Coordonnées', 'Personne ressource']);
    await expect(liste).toContainText('Téléphone modifié');
    await expect(liste).toContainText('adm.leblanc');
    await verifierLEtat(page, 'Historique du dossier');

    // Depuis US-570, on passe de l'historique à la chronologie par les onglets de l'espace de l'usager.
    await page.getByRole('navigation', { name: 'Sections du dossier' })
      .getByRole('link', { name: 'Chronologie', exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/chronologie$`));
  });
});
