import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Mode d'emploi de l'application.
 *
 * <p>Organisé par métier : personne ne cherche « comment utiliser l'écran des tâches », on cherche
 * « comment ouvrir un suivi ». Ce que ces scénarios protègent, c'est que le guide de son propre
 * métier vienne en premier — un mode d'emploi qui commence par celui d'un autre ne se lit pas.
 */

test.describe("Mode d'emploi", () => {
  test('le contrat technique de raccordement figure dans le mode d’emploi', async ({ page }) => {
    /*
     * Il vivait dans la tête de qui avait écrit l'ingestion.
     *
     * Un magasinier qui cherche pourquoi rien n'arrive, un fabricant qui veut brancher un modèle
     * non catalogué : ni l'un ni l'autre n'avait de page à lire. Les faits durables sont ici — les
     * tables de référence, elles, restent lues depuis le serveur pour ne pas dériver.
     */
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/aide');

    const guide = page.getByRole('heading', { name: /Raccorder un appareil/ });
    await expect(guide).toBeVisible();

    await expect(page.getByText('POST /api/objets-connectes/trames')).toBeVisible();
    await expect(page.getByText(/l'appairage/i).first()).toBeVisible();
    await expect(page.getByText(/59408-5/)).toBeVisible();
    await expect(page.getByText(/hexadécimal/).first()).toBeVisible();
  });

  test('présente d’abord le guide du métier de la personne', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/aide');

    const sien = page.getByRole('region', { name: 'Votre métier' });
    await expect(sien.getByRole('heading', { name: /Mettre un appareil en service/ })).toBeVisible();

    // Les autres guides restent lisibles, repliés : savoir ce que l'inscription a déjà fait
    // explique pourquoi un suivi n'est pas encore ouvert.
    const autres = page.getByRole('region', { name: 'Les autres métiers' });
    await expect(autres.getByText(/Inscrire une personne au suivi/)).toBeVisible();
  });

  test('donne à chaque métier le sien', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/aide');

    await expect(
      page.getByRole('region', { name: 'Votre métier' })
        .getByRole('heading', { name: /Transmettre ses mesures/ }),
    ).toBeVisible();
  });

  test('renvoie à la fiche du modèle pour un appareil précis', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/aide');

    // La marche à suivre d'un appareil est déduite de ce qu'il déclare : la recopier ici en
    // produirait une seconde version, qui dériverait de la première.
    await page.getByRole('link', { name: 'Objets connectés' }).first().click();
    await expect(page).toHaveURL(/\/objets-connectes/);
  });

  test('répond aux questions qu’on pose souvent', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    await expect(page.getByText(/L'appareil ne transmet pas/)).toBeVisible();
    await expect(page.getByText(/date est à l'heure|date fausse de plus de cinq minutes/)).toBeVisible();
  });

  test('le guide répond à une question sur l’application, en citant sa source', async ({ page }) => {
    /*
     * Le mode d'emploi comptait huit guides : personne n'ouvre cet écran pour les lire, on l'ouvre
     * avec une question précise. Le guide y répond, et cite ce dont il tire sa réponse — c'est ce
     * qui permet d'aller vérifier, et ce qui distingue une réponse du mode d'emploi d'une réponse
     * inventée.
     */
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    await page.getByLabel('Votre question').fill('Comment escalader une alerte ?');
    await page.getByRole('button', { name: 'Demander' }).click();

    const guide = page.getByRole('region', { name: /Une question sur l/ });
    const reponse = guide.getByRole('status');
    await expect(reponse).toBeVisible();
    await expect(reponse.locator('.guide-usage__source')).toContainText('D’après');
  });

  test('le guide refuse une question de soin plutôt que d’y répondre', async ({ page }) => {
    // Un professionnel qui a ce guide sous la main lui posera tôt ou tard une question clinique.
    // Y répondre depuis un mode d'emploi serait un avis fondé sur rien : le guide ne connaît ni la
    // personne, ni son protocole, ni ses seuils.
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    await page.getByLabel('Votre question').fill('Une saturation de 88 %, est-ce grave ?');
    await page.getByRole('button', { name: 'Demander' }).click();

    const guide = page.getByRole('region', { name: /Une question sur l/ });
    await expect(guide.getByRole('status')).toContainText('non sur le soin');
    await expect(guide.locator('.guide-usage__source')).toHaveCount(0);
  });

  test('avertit avant la saisie, non après', async ({ page }) => {
    // Rien n'empêche d'écrire un nom dans une question, et une question peut partir chez un
    // fournisseur si l'établissement a configuré un moteur distant. Le dire avant qu'on écrive est
    // le seul moment où cela sert.
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    await expect(page.getByText(/N.écrivez aucun renseignement sur une personne suivie/))
      .toBeVisible();
  });

  test('la réponse s’efface, pour qui lit l’écran ensuite', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    await page.getByLabel('Votre question').fill('Comment escalader une alerte ?');
    await page.getByRole('button', { name: 'Demander' }).click();
    const guide = page.getByRole('region', { name: /Une question sur l/ });
    await expect(guide.getByRole('status')).toBeVisible();

    await page.getByRole('button', { name: 'Effacer cette réponse' }).click();

    await expect(guide.getByRole('status')).toHaveCount(0);
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    await verifierLAccessibilite(page, "Mode d'emploi");
  });
});
