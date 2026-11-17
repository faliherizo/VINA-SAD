import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Questions de récupération, vues de l'écran.
 *
 * <p>Ce que ces scénarios protègent avant tout, c'est ce que l'écran <strong>dit</strong> : ces
 * questions n'ouvrent aucune session. Le taire laisserait croire à une voie de secours autonome, et
 * l'on choisirait ses questions en conséquence — au plus commode, non au moins devinable.
 */
test.describe('Rédiger ses questions', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/mon-compte');
  });

  test('annonce que ces questions n’ouvrent aucune session', async ({ page }) => {
    const bloc = page.getByRole('region', { name: /Questions de récupération/ });

    await expect(bloc).toContainText("n'ouvrent aucune session");
    await expect(bloc).toContainText("c'est l'administration qui rétablit l'accès");
  });

  test('n’impose aucune liste : les questions se rédigent', async ({ page }) => {
    // Une liste imposée pousse vers « nom de jeune fille de votre mère », dont la réponse figure
    // dans un acte d'état civil.
    const bloc = page.getByRole('region', { name: /Questions de récupération/ });

    await expect(bloc.getByLabel('Question 1')).toBeEditable();
    await expect(bloc.getByLabel('Question 2')).toBeEditable();
    await expect(bloc.getByLabel('Question 3')).toBeEditable();
  });

  test('refuse d’enregistrer tant que la règle n’est pas satisfaite', async ({ page }) => {
    // Le bouton reste inactif plutôt que d'échouer après coup : la personne saurait autrement
    // qu'elle a mal fait, sans savoir en quoi.
    const bloc = page.getByRole('region', { name: /Questions de récupération/ });
    const enregistrer = bloc.getByRole('button', { name: 'Enregistrer mes questions' });
    await expect(enregistrer).toBeDisabled();

    await bloc.getByLabel('Question 1').fill('Le surnom de mon grand-père ?');
    await bloc.getByLabel('Question 2').fill('Ma première école ?');
    await bloc.getByLabel('Question 3').fill('Mon plat raté ?');
    // Une réponse de deux caractères se devine ; le domaine en exige trois, l'écran aussi.
    for (const rang of [0, 1, 2]) {
      await bloc.getByLabel('Réponse').nth(rang).fill('ab');
    }
    await expect(enregistrer).toBeDisabled();

    for (const rang of [0, 1, 2]) {
      await bloc.getByLabel('Réponse').nth(rang).fill('quelque chose');
    }
    await expect(enregistrer).toBeEnabled();
  });

  test('efface les réponses de l’écran une fois enregistrées', async ({ page }) => {
    // Sur une tablette partagée, ce qui reste à l'écran se lit par la personne suivante.
    const bloc = page.getByRole('region', { name: /Questions de récupération/ });
    for (const rang of [0, 1, 2]) {
      await bloc.getByLabel(`Question ${rang + 1}`).fill(`Question ${rang + 1} ?`);
      await bloc.getByLabel('Réponse').nth(rang).fill('une réponse');
    }

    await bloc.getByRole('button', { name: 'Enregistrer mes questions' }).click();

    await expect(bloc.getByLabel('Réponse').first()).toHaveValue('');
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA', async ({ page }) => {
    await expect(page.getByRole('region', { name: /Questions de récupération/ })).toBeVisible();

    await verifierLAccessibilite(page, 'Questions de récupération');
  });
});

test.describe('Vérifier l’identité, côté administration', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/administration');
  });

  test('pose les questions de la personne, sans montrer de réponse', async ({ page }) => {
    await page.getByRole('button', { name: /Vérifier l.identité/ }).first().click();

    const boite = page.getByRole('dialog');
    await expect(boite).toBeVisible();
    await expect(boite).toContainText('Le nom de mon premier chien ?');
    // Aucune réponse, ni indice sur une réponse : elles ne sortent jamais du serveur.
    await expect(boite).not.toContainText('Filou');
  });

  test('rend un verdict, et rappelle qu’il n’ouvre rien', async ({ page }) => {
    await page.getByRole('button', { name: /Vérifier l.identité/ }).first().click();
    const boite = page.getByRole('dialog');

    await boite.getByLabel('Le nom de mon premier chien ?').fill('Filou');
    await boite.getByLabel('Ma rue d’enfance ?').fill('Saint-Élie');
    await boite.getByLabel('Mon plat préféré ?').fill('tourtière');
    await boite.getByRole('button', { name: 'Vérifier les réponses' }).click();

    await expect(boite).toContainText('consignée au journal');
  });

  test('dit clairement quand les réponses ne concordent pas', async ({ page }) => {
    // « N'ouvrez pas l'accès sur cette base » est une consigne, non un constat : c'est le moment
    // où quelqu'un est tenté de passer outre parce que la voix au téléphone semblait sincère.
    await page.getByRole('button', { name: /Vérifier l.identité/ }).first().click();
    const boite = page.getByRole('dialog');

    await boite.getByLabel('Le nom de mon premier chien ?').fill('Rex');
    await boite.getByLabel('Ma rue d’enfance ?').fill('ailleurs');
    await boite.getByLabel('Mon plat préféré ?').fill('autre chose');
    await boite.getByRole('button', { name: 'Vérifier les réponses' }).click();

    await expect(boite).toContainText('N’ouvrez pas l’accès');
  });
});
