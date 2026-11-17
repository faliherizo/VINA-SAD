import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Les trois étages d'habilitation, et la cloison qui les sépare.
 *
 * <ul>
 *   <li><strong>Exploitant</strong> — inscrit les établissements. Aucune donnée de santé, dans
 *       aucun locataire.</li>
 *   <li><strong>Administration</strong> — ouvre et ferme les comptes de <em>son</em> établissement,
 *       et gère ce qui ne touche pas au soin.</li>
 *   <li><strong>Les autres</strong> — infirmière, usager, magasin… : ce que leur habilitation
 *       permet, et rien de plus.</li>
 * </ul>
 *
 * <p>Ce que ces scénarios vérifient est surtout ce qu'ils <em>refusent</em> : un étage qui verrait
 * l'étage voisin ne se remarquerait pas à l'usage — tout fonctionnerait, simplement trop.
 */
test.describe('Étages d’habilitation', () => {
  test.describe("Exploitant de la plateforme", () => {
    test('voit le registre des locataires, et peut en inscrire un', async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');

      await expect(page.getByRole('heading', { name: 'Registre des établissements' })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'SQ-CN', exact: true })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'SQ-EST', exact: true })).toBeVisible();

      await page.getByLabel('Code').fill('SQ-MTL');
      await page.getByLabel('Nom').fill('Santé Québec — Montréal');
      await page.getByRole('button', { name: 'Inscrire' }).click();

      await expect(page.getByText(/Établissement inscrit/)).toBeVisible();
    });

    test("n'entre dans aucun locataire : ni cohorte, ni dossier, ni tâches", async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);

      /*
       * Cela ne tient pas à une exception : les écrans cliniques exigent des rôles cliniques, que
       * ce compte ne porte pas. Il n'y a rien à contourner, parce qu'il n'y a rien à lui accorder.
       */
      for (const chemin of ['/cohorte', '/tableau-bord', '/taches']) {
        await page.goto(chemin);
        await expect(page, `« ${chemin} » ne doit pas s'ouvrir à l'exploitant`).not.toHaveURL(
          new RegExp(chemin.replace('/', '\\/')),
        );
      }
    });

    test("n'administre pas les comptes d'un établissement", async ({ page }) => {
      // Ouvrir un locataire n'est pas y entrer : les comptes d'un établissement sont à lui.
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page).not.toHaveURL(/\/administration/);
    });
  });

  test.describe("Administration d'un établissement", () => {
    test('ouvre un compte pour son établissement', async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page.getByRole('heading', { name: "Comptes de l'établissement" })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'inf.tremblay', exact: true })).toBeVisible();

      await page.getByLabel('Identifiant de connexion').fill('nouvelle.agente');
      await page.getByLabel('Nom affiché').fill('Nouvelle agente');
      await page.getByLabel('Mot de passe initial').fill('MotDePasseAssezLong1');
      await page.getByRole('checkbox', { name: 'Inscription au suivi' }).check();
      await page.getByRole('button', { name: 'Ouvrir le compte' }).click();

      await expect(page.getByText(/Compte ouvert/)).toBeVisible();
    });

    test("ne se voit pas offrir le rôle d'exploitant de la plateforme", async ({ page }) => {
      /*
       * Le serveur le refuse de toute façon — c'est là qu'est la garantie. L'omettre de la liste
       * évite d'offrir un choix qui serait rejeté, ce que la plateforme s'interdit.
       */
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page.getByRole('checkbox', { name: /Exploitant/ })).toHaveCount(0);
      await expect(page.getByRole('checkbox', { name: 'Intervenant clinique' })).toBeVisible();
    });

    test("n'ouvre pas le registre des locataires", async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/exploitation');

      await expect(page).not.toHaveURL(/\/exploitation/);
    });
  });

  test.describe('Les autres habilitations', () => {
    for (const compte of ['intervenant', 'pilote', 'magasinier', 'usager'] as const) {
      test(`« ${compte} » n'atteint ni le registre ni les comptes`, async ({ page }) => {
        await seConnecter(page, compte);
        await simulerLApi(page);

        for (const chemin of ['/exploitation', '/administration']) {
          await page.goto(chemin);
          await expect(page, `« ${compte} » ne doit pas ouvrir ${chemin}`).not.toHaveURL(
            new RegExp(chemin.replace('/', '\\/')),
          );
        }
      });
    }
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    await expect(page.getByRole('heading', { name: 'Registre des établissements' })).toBeVisible();
    await verifierLAccessibilite(page);

    await seConnecter(page, 'administration');
    await page.goto('/administration');
    await expect(page.getByRole('heading', { name: "Comptes de l'établissement" })).toBeVisible();
    await verifierLAccessibilite(page);
  });
});
