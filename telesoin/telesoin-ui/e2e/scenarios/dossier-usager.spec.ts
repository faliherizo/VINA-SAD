import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

const USAGER = '44444444-4444-4444-8444-444444444444';

test.describe('Dossier de télésuivi', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/notes-et-formulaires`);
  });

  test("présente le protocole, l'état du suivi et sa durée", async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Dossier de télésuivi' })).toBeVisible();
    await expect(page.getByText('INSUFFISANCE-CARDIAQUE')).toBeVisible();
    await expect(page.getByText('Suivi actif')).toBeVisible();
  });

  test("décompose l'adhésion par cause plutôt que par un taux global", async ({ page }) => {
    const adhesion = page.locator('.ts-carte', { hasText: 'Adhésion aux mesures attendues' });

    await expect(adhesion).toContainText('transmises à temps');
    await expect(adhesion).toContainText('prises mais non transmises');
    await expect(adhesion).toContainText('barrière de connectivité');
    await expect(adhesion).toContainText('non prises');
    await expect(adhesion).toContainText("adhésion de l'usager");
  });

  test('la barre d’adhésion porte un résumé accessible chiffré', async ({ page }) => {
    const barre = page.locator('.barre');

    await expect(barre).toHaveAttribute(
      'aria-label',
      /9 mesures transmises à temps, 4 prises mais non transmises, 5 non prises, sur 18 attendues\./,
    );
  });

  test('signale un taux de transmission insuffisant', async ({ page }) => {
    const tuile = page.locator('.tuile', { hasText: 'Taux de transmission' });

    await expect(tuile).toContainText('72 %');
    await expect(tuile).toHaveClass(/tuile--saillante/);
  });

  test('trace la tendance avec la bande de seuils de l’usager', async ({ page }) => {
    const tendance = page.locator('.ts-carte', { hasText: 'Tendances' });

    await expect(tendance).toContainText('Poids');
    await expect(tendance).toContainText('60 – 82');
    await expect(tendance.locator('svg')).toHaveAttribute('role', 'img');
    await expect(tendance.locator('svg')).toHaveAttribute('aria-label', /5 mesure\(s\)/);
  });

  test('remonte à la rubrique « Usagers » par le fil d’Ariane', async ({ page }) => {
    // Depuis la refonte (US-568), le fil d'Ariane part de la rubrique du rail où l'espace de l'usager est rangé.
    const fil = page.getByRole('navigation', { name: 'Fil d’Ariane' });
    await fil.getByRole('link', { name: 'Usagers', exact: true }).click();

    await expect(page).toHaveURL(/\/rubriques\/usagers$/);
    await expect(page.getByRole('heading', { level: 1, name: 'Usagers' })).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Dossier de télésuivi' })).toBeVisible();

    await verifierLAccessibilite(page, 'Dossier de télésuivi');
  });
});
