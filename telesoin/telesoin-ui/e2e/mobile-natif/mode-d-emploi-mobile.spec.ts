import { expect, test } from '@playwright/test';

import { LARGEURS, verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';
import { modeDEmploiLivre } from '../librairie/mode-d-emploi-livre';
import donnees from '../exigences/donnees/documentation.json' with { type: 'json' };

/**
 * FONC-S10 (Contrat 0.01.08 b) — l'aide de l'usager dans l'application mobile.
 *
 * <p>Le mode d'emploi vit dans l'onglet « Compte », le seul toujours présent ; il montre les onglets
 * du mobile, les parcours du domicile et les questions courantes — jamais les écrans web, qu'on
 * chercherait en vain dans le téléphone. Le filtre par module actif est celui du serveur, prouvé
 * sur PostgreSQL (ModeDEmploiSurPostgresTest).
 */
const LARGEURS_TELEPHONE = LARGEURS.filter((format) => format.largeur <= 768);

function reponsePour(url: string): unknown {
  if (url.includes('/api/aide')) return modeDEmploiLivre();
  if (url.includes('/api/navigation')) {
    return ['taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'].map((chemin) => ({ chemin, module: 'simule' }));
  }
  if (url.includes('/messages')) return { elements: [], page: 0, taille: 50, total: 0 };
  if (url.includes('/api/session')) return donnees.sessionMobile;
  if (url.includes('/mon-compte')) return donnees.compteMobile;
  if (url.includes('/profils/moi')) return {};
  if (url.includes('/questions-de-recuperation')) return { definies: false, nombre: 0 };
  if (/\/(remises|ouverts|mes-acces|professions|correspondants|rappels)/.test(url)) return [];
  return { usager: 'Tremblay, Louise', codeProtocole: 'MPOC', taches: [], dernieresMesures: [], toutEstFait: true };
}

async function ouvrirLeModeDEmploi(page: import('@playwright/test').Page): Promise<void> {
  await page.route('**/api/**', async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(reponsePour(route.request().url())) });
  });
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('louise.tremblay');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await page.getByRole('tab', { name: /Mon compte/ }).click();
  await page.getByRole('button', { name: "Lire le mode d'emploi" }).click();
}

test.describe('FONC-S10 — mode d’emploi dans l’application mobile', () => {
  test('montre les onglets du mobile et les parcours du domicile, jamais les écrans web', async ({ page }) => {
    await ouvrirLeModeDEmploi(page);

    await expect(page.getByRole('heading', { name: 'Mes mesures' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Transmettre ses mesures' })).toBeVisible();
    await expect(page.getByRole('heading', { name: "Pourquoi un écran m'est-il refusé ?" })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Tableau de bord populationnel' })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: 'Suivre sa cohorte au quotidien' })).toHaveCount(0);

    await page.getByRole('button', { name: "Fermer le mode d'emploi" }).click();
    await expect(page.getByRole('button', { name: "Lire le mode d'emploi" })).toBeVisible();
  });

  for (const format of LARGEURS_TELEPHONE) {
    test(`le mode d’emploi tient dans « ${format.nom} »`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await ouvrirLeModeDEmploi(page);
      await expect(page.getByRole('heading', { name: 'Mes mesures' })).toBeVisible();

      await verifierAucunDebordement(page, `Mobile — mode d’emploi — ${format.nom}`);
      await verifierAucunRecouvrementGeneral(page, `Mobile — mode d’emploi — ${format.nom}`);
    });
  }
});
