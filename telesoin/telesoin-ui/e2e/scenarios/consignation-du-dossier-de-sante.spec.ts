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
 * US-452 — critère 4.1 du Devis : les volets du dossier de santé (problèmes, allergies, médication,
 * consultations) se règlent par champ d'exercice à l'écran d'administration, et le dossier ne propose que les
 * volets que la personne peut écrire. Le serveur vérifie chaque écriture (`ChampDExerciceNonAutorise`, 403).
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement,
 * aux quatre largeurs de référence, cibles d'au moins 24 px.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const SANTE = '/usagers/11111111-1111-4111-8111-111111111111/sante';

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

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string, options = {}): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page, options);
  await page.goto(chemin);
}

test.describe('Dossier de santé sous les règles de consignation (critère 4.1, US-452)', () => {
  test('l’administration réserve le volet allergique à un champ d’exercice', async ({ page }) => {
    await ouvrir(page, 'administration', '/regles-de-consignation');
    const regles = page.getByRole('list', { name: 'Règles définies' });
    await expect(regles).toContainText('Visite à domicile');

    await page.getByLabel('Type d\'information').selectOption('ALLERGIE');
    await page.getByLabel('Allergies', { exact: true }).selectOption({ label: 'Volet allergique' });
    await page.getByRole('checkbox', { name: 'Infirmière ou infirmier' }).check();
    await verifierLEtat(page, 'Règles de consignation — définition du volet allergique');
    await page.getByRole('button', { name: 'Enregistrer la règle' }).click();
    await expect(regles).toContainText('Volet allergique');
    await verifierLEtat(page, 'Règles de consignation — volet allergique réglé');
  });

  test('le dossier ne propose que les volets permis, et les lit tous', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', SANTE, {
      voletsPermis: { problemes: false, allergies: true, medication: false, consultations: true },
    });

    await expect(page.getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Consigner un problème' })).toHaveCount(0);
    await verifierLEtat(page, 'Dossier de santé — problèmes en lecture seule');

    await page.getByRole('tab', { name: /Allergies/ }).click();
    await expect(page.getByRole('button', { name: 'Consigner une allergie' })).toBeVisible();
    await verifierLEtat(page, 'Dossier de santé — allergies permises');

    await page.getByRole('tab', { name: /Médication/ }).click();
    // Aussi lu à la carte de la médication en SAD (ADR-0176) : le premier est celui du volet.
    await expect(page.getByText('Tiotropium 18 µg, inhalateur').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Consigner un médicament' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Arrêter/ })).toHaveCount(0);
    await verifierLEtat(page, 'Dossier de santé — médication en lecture seule');

    await page.getByRole('tab', { name: /Consultations/ }).click();
    await expect(page.getByRole('button', { name: 'Consigner une consultation' })).toBeVisible();
    await verifierLEtat(page, 'Dossier de santé — consultations permises');
  });
});
