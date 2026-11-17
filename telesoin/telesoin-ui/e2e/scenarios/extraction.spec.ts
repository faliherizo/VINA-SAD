import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Extraction des données d'évaluation — section 16 de l'avis.
 *
 * <p>L'écran n'avait aucun scénario : il s'était ajouté sans son contrôle, et quatre formats
 * viennent d'y être offerts sans que rien ne vérifie qu'ils atteignent des points d'entrée
 * distincts. C'est précisément le défaut qu'un sélecteur introduit sans bruit — il paraît
 * fonctionner tant qu'on ne regarde pas quelle adresse est appelée.
 *
 * <p>Ce qui est éprouvé ici est donc le lien entre le choix affiché et la requête émise, puis
 * l'accessibilité de l'écran dans ses trois états : dictionnaire chargé, colonnes dépliées,
 * période refusée.
 */

/** Intercepte le téléchargement et retient l'adresse réellement appelée. */
async function capturerLExtraction(page: import('@playwright/test').Page): Promise<string[]> {
  const adresses: string[] = [];

  await page.route('**/api/extraction/*.*?**', async (route) => {
    adresses.push(new URL(route.request().url()).pathname);
    await route.fulfill({
      status: 200,
      contentType: 'application/octet-stream',
      body: 'contenu',
    });
  });

  return adresses;
}

test.describe('Extraction des données', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/extraction');
    await expect(page.getByRole('heading', { name: 'Jeux de données disponibles' })).toBeHidden();
    await expect(page.getByRole('heading', { name: 'mesures', exact: true })).toBeVisible();
  });

  test('documente chaque jeu à côté du bouton qui l’extrait', async ({ page }) => {
    // Le dictionnaire est engendré depuis le même catalogue que les colonnes extraites : l'afficher
    // ici plutôt que dans un document séparé est ce qui empêche les deux de diverger.
    for (const jeu of ['mesures', 'mesures_attendues', 'alertes', 'suivis']) {
      await expect(page.getByRole('heading', { name: jeu, exact: true })).toBeVisible();
    }
    await expect(page.getByText('10 colonnes documentées')).toBeVisible();
  });

  test('offre les quatre formats, en disant ce que chacun sert', async ({ page }) => {
    const selecteur = page.getByLabel('Format').first();

    await expect(selecteur).toHaveValue('csv');
    await expect(selecteur.locator('option')).toHaveText([
      /CSV/, /Classeur/, /JSON/, /PDF/,
    ]);
  });

  test('le format choisi décide du point d’entrée appelé, non de l’étiquette seule', async ({
    page,
  }) => {
    /*
     * Le défaut qu'un sélecteur introduit sans bruit : l'étiquette change, l'adresse non. Quatre
     * formats servis par un seul point d'entrée donneraient quatre fichiers CSV nommés « .pdf »,
     * et le contrôle ne se ferait qu'à l'ouverture, chez l'utilisateur.
     */
    const adresses = await capturerLExtraction(page);

    for (const [format, suffixe] of [
      ['csv', '.csv'],
      ['xlsx', '.xlsx'],
      ['json', '.json'],
      ['pdf', '.pdf'],
    ] as const) {
      await page.getByLabel('Format').first().selectOption(format);
      await page.getByRole('button', { name: 'Extraire' }).first().click();
      await expect(page.getByText('Jeu « mesures » extrait.')).toBeVisible();
      await expect(page.getByText('Jeu « mesures » extrait.')).toBeHidden({ timeout: 20_000 });

      expect(adresses.at(-1), `format ${format}`).toBe(`/api/extraction/mesures${suffixe}`);
    }
  });

  test('une période inversée est refusée avant d’atteindre le serveur', async ({ page }) => {
    // Une extraction sans borne exploitable finit par réclamer la table entière. Le refus vaut
    // mieux ici qu'une erreur du serveur : l'utilisateur voit ce qu'il doit corriger.
    const adresses = await capturerLExtraction(page);

    await page.getByLabel('Début').fill('2026-08-01');
    await page.getByLabel('Fin').fill('2026-07-01');

    await expect(page.getByRole('alert')).toContainText('ordonnée');
    await expect(page.getByRole('button', { name: 'Extraire' }).first()).toBeDisabled();
    expect(adresses).toEqual([]);
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, colonnes dépliées comprises', async ({
    page,
  }) => {
    await verifierLAccessibilite(page, 'Extraction — dictionnaire replié');

    await page.getByText('10 colonnes documentées').click();
    await expect(page.getByRole('table').first()).toBeVisible();
    await verifierLAccessibilite(page, 'Extraction — colonnes dépliées');

    await page.getByLabel('Fin').fill('2026-07-01');
    await page.getByLabel('Début').fill('2026-08-01');
    await expect(page.getByRole('alert')).toBeVisible();
    await verifierLAccessibilite(page, 'Extraction — période refusée');
  });
});
