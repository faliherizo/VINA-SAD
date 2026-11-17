import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { DONNEES, simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

test.describe('Tableau de bord populationnel', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
  });

  test("présente la file d'alertes, la plus prioritaire d'abord", async ({ page }) => {
    await page.goto('/tableau-bord');

    await expect(page.getByRole('heading', { name: 'Tableau de bord populationnel' })).toBeVisible();

    const lignes = page.locator('.ligne');
    await expect(lignes).toHaveCount(DONNEES.fileAlertes.page.elements.length);

    // Le tri est celui du serveur : la critique passe avant l'urgente, puis la vigilance.
    await expect(lignes.first()).toContainText('Critique');
    await expect(lignes.first()).toContainText('84');
  });

  test('affiche le seuil appliqué à côté de la valeur qui a déclenché', async ({ page }) => {
    await page.goto('/tableau-bord');

    const premiere = page.locator('.ligne').first();
    await expect(premiere).toContainText('seuil appliqué');
    await expect(premiere).toContainText('≥ 92');
  });

  test('signale explicitement le dépassement du délai de prise en charge', async ({ page }) => {
    await page.goto('/tableau-bord');

    await expect(page.getByText('Délai dépassé').first()).toBeVisible();
    await expect(page.locator('.ligne', { hasText: 'Variation de 2.1 kg' })).toContainText(
      'Délai dépassé',
    );
  });

  test('demande le filtrage au serveur, jamais à la page déjà reçue', async ({ page }) => {
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne').first()).toBeVisible();

    // Le filtre part en requête. Filtrer les vingt-cinq lignes déjà reçues produirait une file qui
    // ment : elle afficherait « aucun résultat » alors que la base en contient, et ses indicateurs
    // de tête porteraient sur la seule page visible.
    const requete = page.waitForRequest(
      (appel) => appel.url().includes('/api/tableau-bord/alertes') && appel.url().includes('niveaux=CRITIQUE'),
    );

    const filtre = page.getByRole('button', { name: 'Critiques' });
    await filtre.click();

    await requete;
    await expect(filtre).toHaveAttribute('aria-pressed', 'true');
  });

  test("revient à la file entière lorsqu'on retire le filtre", async ({ page }) => {
    await page.goto('/tableau-bord');
    await page.getByRole('button', { name: 'Critiques' }).click();

    const retour = page.waitForRequest(
      (appel) =>
        appel.url().includes('/api/tableau-bord/alertes') && !appel.url().includes('niveaux='),
    );
    await page.getByRole('button', { name: 'Toutes' }).click();

    await retour;
    await expect(page.locator('.ligne')).toHaveCount(DONNEES.fileAlertes.page.elements.length);
  });

  test('ouvre le dossier de télésuivi depuis le motif', async ({ page }) => {
    await page.goto('/tableau-bord');

    await page.locator('.motif').first().click();

    await expect(page).toHaveURL(/\/usagers\//);
    await expect(page.getByRole('heading', { name: 'Dossier de télésuivi' })).toBeVisible();
  });

  test('présente un état vide explicite lorsque la file est vide', async ({ page }) => {
    await simulerLApi(page, { file: DONNEES.fileVide });
    await page.goto('/tableau-bord');

    await expect(page.getByText('Aucune alerte à traiter')).toBeVisible();
    await expect(page.getByText('La file est vide pour votre établissement.')).toBeVisible();
  });

  test("n'offre pas la prise en charge à un pilote clinique", async ({ page }) => {
    await seConnecter(page, 'pilote');
    await page.goto('/tableau-bord');

    await expect(page.locator('.ligne').first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Prendre en charge' })).toHaveCount(0);
  });

  test('est navigable entièrement au clavier', async ({ page }) => {
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne').first()).toBeVisible();

    // Première tabulation : le lien d'évitement, exigence de navigation au clavier.
    await page.keyboard.press('Tab');
    await expect(page.getByRole('link', { name: 'Aller au contenu principal' })).toBeFocused();

    // La suite atteint les contrôles sans piège de focus.
    for (let saut = 0; saut < 12; saut++) {
      await page.keyboard.press('Tab');
    }
    await expect(page.locator(':focus')).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne').first()).toBeVisible();

    await verifierLAccessibilite(page, 'Tableau de bord populationnel');
  });
});
