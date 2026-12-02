import { Page, expect, test } from '@playwright/test';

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
 * Lot TI 16 — critère 15.3 du Devis (ADR-0038) : l'exploitation rédige la note d'une mise à jour —
 * nouveautés, modifications, impacts connus, actions attendues, par public — et la publie avant sa
 * date d'effet; publiée, elle paraît dans « Nouveautés » pour tous les comptes, « À venir ».
 *
 * <p>Chaque état est éprouvé — liste, brouillon rouvert, refus du serveur, note publiée, lecture par
 * un usager — par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, aux
 * quatre largeurs de référence; « Nouveautés », ouvert au grand public, l'est à 44 px.
 */

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  await page.goto('/exploitation/notes-de-version');
  await expect(page.getByRole('heading', { name: 'Notes de version', level: 1 })).toBeVisible();
  await expect(page.locator('li.ligne').first()).toBeVisible();
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 24): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Notes de version (critère 15.3)', () => {
  test('l’exploitation trouve l’écran au menu; la liste distingue la note publiée du brouillon', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Notes de version/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/notes-de-version$/);

    const publiee = page.locator('li.ligne').filter({ hasText: 'Version 0.2.0' });
    await expect(publiee).toContainText('Publiée');
    await expect(publiee.getByRole('button')).toHaveCount(0);
    const brouillon = page.locator('li.ligne').filter({ hasText: 'Version 0.3.0' });
    await expect(brouillon).toContainText('Brouillon');
    await expect(brouillon.getByRole('button', { name: 'Publier la note de la version 0.3.0' })).toBeVisible();
    await verifierLEtat(page, 'Notes de version — liste');
  });

  test('un brouillon se rédige par rubrique et par public, puis se rouvre', async ({ page }) => {
    await ouvrir(page);

    await page.getByLabel('Numéro de version').fill('0.4.0');
    await page.getByLabel('Titre', { exact: true }).fill('Mise à jour de janvier');
    await page.getByLabel('Publication prévue le').fill('2027-01-04');
    await page.getByLabel('Date d\'effet en production').fill('2027-01-11');
    const nouveautes = page.getByRole('group', { name: 'Nouveautés' });
    await nouveautes.getByLabel('Pour les utilisateurs').fill('Export JSON Lines\nRéimport vérifié');
    const actions = page.getByRole('group', { name: 'Actions attendues' });
    await actions.getByLabel('Pour les administrateurs').fill('Relire le dictionnaire');
    await verifierLEtat(page, 'Notes de version — formulaire rempli');
    await page.getByRole('button', { name: 'Enregistrer le brouillon' }).click();

    const nouvelle = page.locator('li.ligne').filter({ hasText: 'Version 0.4.0' });
    await expect(nouvelle).toContainText('3 éléments');
    await expect(page.getByRole('status').filter({ hasText: 'Brouillon de la version 0.4.0 enregistré.' })).toBeAttached();

    await nouvelle.getByRole('button', { name: 'Modifier la note de la version 0.4.0' }).click();
    await expect(page.getByRole('heading', { name: 'Modifier le brouillon de la version 0.4.0' })).toBeVisible();
    await expect(nouveautes.getByLabel('Pour les utilisateurs')).toHaveValue('Export JSON Lines\nRéimport vérifié');
    await verifierLEtat(page, 'Notes de version — brouillon rouvert');
    await page.getByRole('button', { name: 'Annuler la modification' }).click();
    await expect(page.getByRole('heading', { name: 'Rédiger une note' })).toBeVisible();
  });

  test('le serveur refuse une version déjà annoncée et une parution qui ne précède pas l’effet', async ({ page }) => {
    await ouvrir(page);

    await page.getByLabel('Numéro de version').fill('0.2.0');
    await page.getByLabel('Titre', { exact: true }).fill('Doublon');
    await page.getByLabel('Publication prévue le').fill('2027-01-04');
    await page.locator('#note-effet').fill('2027-01-11');
    await page.getByRole('button', { name: 'Enregistrer le brouillon' }).click();
    await expect(page.getByText('Une note annonce déjà la version 0.2.0.').first()).toBeVisible();
    await expect(page.getByLabel('Titre', { exact: true })).toHaveValue('Doublon');
    await verifierLEtat(page, 'Notes de version — version déjà annoncée');

    await page.getByLabel('Numéro de version').fill('0.5.0');
    await page.locator('#note-effet').fill('2027-01-04');
    await page.getByRole('button', { name: 'Enregistrer le brouillon' }).click();
    await expect(page.getByText('La note paraît avant la date d’effet de la mise à jour.').first()).toBeVisible();
  });

  test('publiée, la note paraît « À venir » dans les nouveautés d’un usager, par rubrique et par public', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: 'Publier la note de la version 0.3.0' }).click();
    const publiee = page.locator('li.ligne').filter({ hasText: 'Version 0.3.0' });
    await expect(publiee).toContainText('Publiée le');
    await expect(publiee.getByRole('button')).toHaveCount(0);
    await verifierLEtat(page, 'Notes de version — note publiée');

    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/nouveautes');
    const carte = page.getByRole('region', { name: 'Notes de version' });
    const annonce = carte.getByRole('article', { name: /Version 0\.2\.0/ });
    await expect(annonce).toContainText('À venir');
    await expect(annonce.getByRole('heading', { name: 'Nouveautés', level: 4 })).toBeVisible();
    await expect(annonce.getByRole('heading', { name: 'Actions attendues', level: 4 })).toBeVisible();
    await expect(annonce).toContainText('Pour les administrateurs');
    await expect(annonce).toContainText('Aucune action n’est attendue des utilisateurs.');
    await expect(annonce.locator('time[datetime="2026-11-26"]')).toBeVisible();
    await verifierLEtat(page, 'Nouveautés — note de version à venir', 44);
  });

  test('hors de l’exploitation, l’écran n’est pas au menu', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/accueil');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await expect(navigation.getByRole('link', { name: /Référentiels/ })).toBeVisible();
    await expect(navigation.getByRole('link', { name: /Notes de version/ })).toHaveCount(0);
  });
});
