import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import donnees from './donnees/modeles-complets.json' with { type: 'json' };

/**
 * DYN-06 — modèles complets : un modèle porte aussi formulaires et cycles de vie, et se choisit à
 * l'inscription d'un établissement. Le serveur est éprouvé sur PostgreSQL (`ModelesSurPostgresTest`);
 * ici, ce que l'exploitation voit et peut faire.
 */
test.describe('DYN-06 — modèles complets', () => {
  const { modele, scenario } = donnees;

  test('le modèle compte formulaires et cycles; le rapport dit ce qu’il advient de chacun, refus compris', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modeles-de-parametrage');

    await expect(page.getByText(scenario.resumeModele)).toBeVisible();
    await expect(page.getByText(/Les formulaires arrivent en brouillon/)).toBeVisible();

    await page.getByRole('button', { name: `Appliquer ${modele.libelle}` }).click();
    await expect(page.getByRole('status').filter({ hasText: scenario.resumeApplication })).toBeVisible();
    await expect(page.getByRole('row', { name: /SUIVI-CHUTES formulaire Ajouté/ })).toBeVisible();
    await expect(page.getByRole('cell', { name: /vient d'être publiée/ })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — rapport d’un modèle complet');
  });

  test('l’exploitation inscrit un établissement selon un modèle, et lit le résumé de son application', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByLabel('Code', { exact: true }).fill(scenario.code);
    await page.getByLabel('Nom', { exact: true }).fill(scenario.nom);
    await page.getByLabel('Modèle de paramétrage').selectOption(modele.code);
    await verifierLAccessibilite(page, 'DYN-06 — inscription, modèle choisi');
    await page.getByRole('button', { name: 'Inscrire', exact: true }).click();

    await expect(page.getByRole('status').filter({ hasText: scenario.resumeInscription })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — inscription, rapport résumé');
  });
});
