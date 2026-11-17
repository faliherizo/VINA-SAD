import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * « Connecter un appareil » : le contrat technique.
 *
 * <p>Il manquait, et son absence se payait en courriels : la fiche d'un modèle dit comment
 * l'installer chez quelqu'un, jamais par où sa mesure parvient au serveur. Un fabricant qui veut
 * brancher un appareil, un magasinier qui cherche pourquoi rien n'arrive, n'avaient aucune page à
 * lire.
 */
test.describe('Connecter un appareil', () => {
  test('nomme les deux chemins d’entrée, et qui désigne l’usager dans chacun', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/integration');

    await expect(page.getByRole('heading', { name: 'Connecter un appareil' })).toBeVisible();

    /*
     * La distinction porte tout le reste : un appareil ne nomme jamais la personne mesurée, sinon
     * changer un identifiant dans une trame écrirait au dossier de quelqu'un d'autre.
     */
    // Les adresses figurent deux fois — dans le tableau comparatif et dans l'exemple d'appel :
    // c'est voulu, on compare puis on copie.
    await expect(page.getByText('POST /api/objets-connectes/trames').first()).toBeVisible();
    await expect(page.getByText('POST /api/ingestion/mesures').first()).toBeVisible();
    await expect(page.getByText(/L'appairage/).first()).toBeVisible();
  });

  test('les tables de référence viennent du serveur, jamais de la page', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/integration');

    // Protocoles, formats, paramètres : recopiés dans le gabarit, ils dériveraient du domaine.
    await expect(page.getByRole('cell', { name: 'BLE_GATT' })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'JSON normalisé VINA TÉLÉSOIN' })).toBeVisible();

    // Le code LOINC fait foi hors de la plateforme : il accompagne toujours le paramètre.
    await expect(page.getByRole('cell', { name: '59408-5' })).toBeVisible();
  });

  test('la description OpenAPI n’est offerte qu’à qui peut l’ouvrir', async ({ page }) => {
    /*
     * Le serveur la réserve au pilotage et au parc. L'offrir à une intervenante produirait
     * « Accès refusé » sur un lien que l'écran lui a proposé — ce que la plateforme s'interdit.
     */
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/integration');

    await expect(page.getByRole('heading', { name: 'Connecter un appareil' })).toBeVisible();
    await expect(page.getByRole('link', { name: /Swagger UI/ })).toHaveCount(0);

    await seConnecter(page, 'magasinier');
    await page.goto('/integration');
    await expect(page.getByRole('link', { name: /Swagger UI/ })).toBeVisible();
  });

  test('le parc conduit à la page, sans qu’on ait à connaître son adresse', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/parc');

    await page.getByRole('link', { name: /Comment connecter un appareil/ }).click();

    await expect(page).toHaveURL(/\/integration/);
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/integration');
    await expect(page.getByRole('heading', { name: 'Connecter un appareil' })).toBeVisible();

    await verifierLAccessibilite(page);
  });
});
