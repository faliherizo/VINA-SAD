import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Utilisation de la plateforme — sections 12 et 17.3 de l'avis.
 *
 * <p>L'écran porte les compteurs que l'Établissement suivra chaque semaine pendant les quatorze
 * mois d'évaluation, dont le dernier à avoir été livré : le décompte des licences d'intervenants.
 *
 * <p>Ce qui est éprouvé ici tient en une phrase : un chiffre de gestion n'est utile que si l'on
 * sait comment il a été obtenu. Les quatre valeurs sont donc vérifiées avec la règle qui les
 * accompagne — sans elle, « douze licences » ne dit pas si l'usager en occupe une.
 */
test.describe('Utilisation de la plateforme', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/utilisation');
  });

  test('distingue les postes ouverts, occupés, inutilisés et suspendus', async ({ page }) => {
    /*
     * Quatre chiffres et non un seul. Un total de licences se lit toujours de travers : il ne dit
     * ni combien servent, ni combien pourraient être rendues, ni combien sont désactivées tout en
     * continuant d'être facturées.
     */
    const licences = page.getByLabel("Licences d'intervenants");

    await expect(licences).toBeVisible();
    for (const [intitule, valeur] of [
      ['Postes ouverts', '12'],
      ['Postes occupés', '9'],
      ['Postes inutilisés', '3'],
      ['Postes suspendus', '2'],
    ]) {
      await expect(licences.getByText(intitule, { exact: true })).toBeVisible();
      await expect(licences.getByText(valeur, { exact: true })).toBeVisible();
    }
  });

  test('affiche la règle appliquée à côté du chiffre', async ({ page }) => {
    // La fenêtre du décompte ne suit pas la période de l'écran : la dire est ce qui évite de lire
    // les postes occupés comme s'ils portaient sur sept jours.
    const regle = page.getByText('Un poste est ouvert lorsqu’un compte actif');

    await expect(regle).toContainText('30 derniers jours');
    await expect(regle).toContainText('n’occupent pas de licence');
  });

  test('la période de l’écran ne déplace pas la fenêtre des licences', async ({ page }) => {
    await expect(page.getByText('Connectés dans les 30 derniers jours')).toBeVisible();

    await page.getByRole('button', { name: '30 jours' }).click();
    await expect(page.getByText('Connectés dans les 30 derniers jours')).toBeVisible();

    await page.getByRole('button', { name: '7 jours' }).click();
    await expect(page.getByText('Connectés dans les 30 derniers jours'))
      .toBeVisible();
  });

  test('montre la volumétrie de l’établissement exigée en temps réel', async ({ page }) => {
    // Section 12 : ces compteurs n'avaient aucun écran, l'adresse qui les sert n'étant appelée
    // que par la simulation des essais.
    const volumetrie = page.getByLabel("Volumétrie de l'établissement");

    await expect(volumetrie).toBeVisible();
    for (const intitule of [
      'Usagers recrutés',
      'Usagers suivis',
      'Appareils actifs',
      'Appareils en réserve',
      'Réattributions',
      'Appareils indisponibles',
    ]) {
      await expect(volumetrie.getByText(intitule, { exact: true })).toBeVisible();
    }
    await expect(volumetrie.getByText('Sur 1 au parc')).toBeVisible();
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA', async ({ page }) => {
    await verifierLAccessibilite(page, 'Utilisation de la plateforme');
  });
});
