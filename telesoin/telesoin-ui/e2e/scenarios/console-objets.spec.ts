import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Console d'essai des objets connectés.
 *
 * <p>Elle existe parce qu'il n'y avait aucune façon d'éprouver un appareil sans l'apparier à une
 * personne réelle : on essayait donc sur le dossier de quelqu'un, et un modèle incompatible se
 * découvrait au domicile, après le déplacement.
 */
test.describe("Console d'essai", () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/console-objets');
  });

  test('émet une trame et montre ce que la plateforme en a compris', async ({ page }) => {
    await page.getByLabel('Modèle', { exact: true }).selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Émettre une trame simulée' }).click();

    await expect(page.getByText('Trame comprise.').first()).toBeVisible();

    // Les mesures extraites, avec leur code LOINC : c'est lui qui fait foi hors de la plateforme.
    await expect(page.getByRole('cell', { name: 'Saturation en oxygène' })).toBeVisible();
    await expect(page.getByRole('cell', { name: '59408-5' })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Fréquence cardiaque' })).toBeVisible();
  });

  test('dit pourquoi une charge illisible ne passe pas, sans rien enregistrer', async ({ page }) => {
    await page.getByLabel('Modèle', { exact: true }).selectOption({ index: 1 });
    await page.getByText('Soumettre une charge relevée sur le terrain').click();
    await page.getByLabel('Charge hexadécimale').fill('ZZZZ');
    await page.getByRole('button', { name: 'Décoder cette charge' }).click();

    await expect(page.getByText('Trame non comprise.').first()).toBeVisible();
    await expect(page.getByText(/illisible/).first()).toBeVisible();
  });

  test('la mise en service reste fermée tant que rien n’a été éprouvé', async ({ page }) => {
    /*
     * C'est la garantie du dispositif : entrer au parc un appareil dont on n'a pas vu la mesure
     * ressortir revient à le tenir pour bon sans l'avoir vérifié.
     */
    await expect(page.getByRole('button', { name: 'Entrer au parc' })).toHaveCount(0);
    await expect(page.getByText(/Éprouvez d'abord une trame/)).toBeVisible();
  });

  test('une fois la trame comprise, l’appareil peut être rendu disponible', async ({ page }) => {
    await page.getByLabel('Modèle', { exact: true }).selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Émettre une trame simulée' }).click();
    await expect(page.getByText('Trame comprise.').first()).toBeVisible();

    await page.getByLabel('Numéro de série').fill('OXY-2026-0042');
    await page.getByRole('button', { name: 'Entrer au parc' }).click();

    // Disponible, non rattaché : c'est l'appairage qui désigne la personne, jamais l'appareil.
    await expect(page.getByText('Prêt à être apparié.').first()).toBeVisible();
  });

  test("l'administration y accède depuis la barre : le banc n'ouvre aucun dossier", async ({
    page,
  }) => {
    /*
     * Ce profil n'accède à aucune donnée de santé, et c'est justement pourquoi il peut entrer ici :
     * le banc décode une charge, il ne consulte ni dossier ni appairage et n'enregistre rien.
     */
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/accueil');

    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    // Depuis la refonte (US-568), l'équipement est rangé sous la rubrique « Administration ».
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: "Console d'essai" }).click();

    await expect(page).toHaveURL(/\/console-objets/);
    await expect(page.getByRole('heading', { name: "Console d'essai" })).toBeVisible();
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await verifierLAccessibilite(page);

    await page.getByLabel('Modèle', { exact: true }).selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Émettre une trame simulée' }).click();
    await expect(page.getByText('Trame comprise.').first()).toBeVisible();
    await verifierLAccessibilite(page);
  });
});
