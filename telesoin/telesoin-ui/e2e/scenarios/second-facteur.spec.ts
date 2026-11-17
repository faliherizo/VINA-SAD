import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';

/**
 * Second facteur d'authentification, vu de l'écran.
 *
 * <p>Deux moments distincts, et c'est leur ordre qui protège : on <strong>inscrit</strong> le
 * facteur à froid depuis son compte, on le <strong>subit</strong> à la connexion. Entre les deux,
 * une confirmation — tant qu'elle n'a pas eu lieu, rien n'est exigé. C'est ce qui évite qu'une
 * personne dont l'application s'est refermée trop tôt se retrouve enfermée hors de son compte.
 */
test.describe('Inscription du second facteur', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/mon-compte');
  });

  test('propose l’activation, et explique ce qu’elle apporte', async ({ page }) => {
    const bloc = page.getByRole('region', { name: /Second facteur/ });
    await expect(bloc).toBeVisible();
    // Le fait qu'il fonctionne sans réseau n'est pas un détail en Abitibi-Témiscamingue.
    await expect(bloc).toContainText('ne demande aucun réseau');
    await expect(bloc.getByRole('button', { name: 'Activer le second facteur' })).toBeVisible();
  });

  test('montre la clé à recopier, groupée pour être lue', async ({ page }) => {
    await page.getByRole('button', { name: 'Activer le second facteur' }).click();

    const cle = page.getByLabel('Clé à recopier');
    await expect(cle).toBeVisible();
    // Groupée par quatre : trente-deux caractères ne se recopient pas d'un trait.
    await expect(cle).toContainText('JBSW Y3DP');
  });

  test('dit que rien ne change tant qu’on n’a pas confirmé', async ({ page }) => {
    // C'est la promesse qui rend l'inscription sans risque : s'arrêter en chemin ne coûte rien.
    await page.getByRole('button', { name: 'Activer le second facteur' }).click();

    await expect(page.getByText(/vous vous connectez comme avant/)).toBeVisible();
  });

  test('remet les codes de secours une seule fois, en le disant', async ({ page }) => {
    await page.getByRole('button', { name: 'Activer le second facteur' }).click();
    await page.getByLabel(/Code affiché/).fill('123456');
    await page.getByRole('button', { name: 'Confirmer' }).click();

    const avis = page.getByText(/Notez ces codes maintenant/);
    await expect(avis).toBeVisible();
    await expect(page.getByText('ABCDE-FGHJK')).toBeVisible();

    // Refermés, ils ne se relisent pas : seul un renouvellement en rend d'autres.
    await page.getByRole('button', { name: 'Je les ai notés' }).click();
    await expect(page.getByText('ABCDE-FGHJK')).toHaveCount(0);
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, clé affichée', async ({ page }) => {
    await page.getByRole('button', { name: 'Activer le second facteur' }).click();
    await expect(page.getByLabel('Clé à recopier')).toBeVisible();

    await verifierLAccessibilite(page, 'Second facteur — clé affichée');
  });
});

test.describe('Connexion en deux temps', () => {
  /** Compte dont le second facteur est actif : le serveur s'arrête après le mot de passe. */
  async function simulerUnCompteProtege(page: import('@playwright/test').Page) {
    await page.route('**/api/session', async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ json: { secondFacteurExige: true, roles: [] } });
        return;
      }
      await route.fulfill({ status: 401, json: { detail: 'Aucune session.' } });
    });
  }

  test('remplace le mot de passe par la saisie du code', async ({ page }) => {
    /*
     * Remplace, et ne s'ajoute pas : laisser le mot de passe à l'écran inviterait à le ressaisir
     * devant un formulaire qui ne l'attend plus, puis à conclure à une panne.
     */
    await seDeconnecter(page);
    await simulerLApi(page);
    await simulerUnCompteProtege(page);
    await page.goto('/connexion');

    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.getByLabel('Mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();

    await expect(page.getByLabel(/Code à six chiffres/)).toBeVisible();
    await expect(page.getByLabel('Mot de passe')).toHaveCount(0);
  });

  test('offre la voie du code de secours au moment où elle sert', async ({ page }) => {
    // C'est quand le téléphone manque qu'on en a besoin, et c'est précisément le moment où l'on
    // n'a pas la patience de chercher dans une aide.
    await seDeconnecter(page);
    await simulerLApi(page);
    await simulerUnCompteProtege(page);
    await page.goto('/connexion');
    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.getByLabel('Mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();

    await page.getByRole('button', { name: /code de secours/ }).click();

    await expect(page.getByLabel('Code de secours')).toBeVisible();
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, code demandé', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await simulerUnCompteProtege(page);
    await page.goto('/connexion');
    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.getByLabel('Mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();
    await expect(page.getByLabel(/Code à six chiffres/)).toBeVisible();

    await verifierLAccessibilite(page, 'Connexion — second facteur');
  });
});

test.describe('Désarmement par l’administration', () => {
  test('offre de désarmer le facteur d’un compte, pour le téléphone perdu', async ({ page }) => {
    /*
     * Ce geste est nécessaire : sans lui, un appareil perdu enfermerait quelqu'un hors de son
     * compte pour toujours. Il est aussi le point faible assumé du dispositif — il ramène le
     * compte au mot de passe seul —, d'où sa journalisation côté serveur.
     *
     * Il n'a pas de symétrique : personne ne peut *inscrire* un facteur à la place d'autrui, car
     * il pourrait alors s'y substituer et le facteur ne protégerait plus que des inconnus.
     */
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    let demande: string | null = null;
    await page.route('**/api/second-facteur/comptes/*', async (route) => {
      demande = new URL(route.request().url()).pathname;
      await route.fulfill({ status: 200, body: '' });
    });
    await page.goto('/administration');

    await page.getByRole('button', { name: /Désarmer le second facteur/ }).first().click();

    await expect.poll(() => demande).toContain('/api/second-facteur/comptes/');
  });
});
