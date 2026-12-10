import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/suggestions-de-personnes.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { USAGER_DE_LA_FICHE } from '../librairie/fiche-usager-simulee';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-603, ADR-0206 — dès trois caractères, l'écran propose les personnes qui existent déjà : le proche aidant qui a
 * un compte, à l'inscription d'une personne-ressource; le compte déjà ouvert, avant d'en ouvrir un second.
 * Cas : `suggestions-de-personnes.cas.md`.
 */

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

/**
 * @param cibleMinimale 44 px sur la fiche, écran du soin; l'administration des comptes, écran du personnel
 *                      administratif aux contrôles compacts, garde le minimum AA de 24 px que vérifient déjà ses
 *                      propres scénarios (`tenants-et-roles.spec.ts`).
 */
async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

test.describe('Personnes existantes proposées dès trois caractères (US-603)', () => {
  test('CS-1 à 3 — le proche qui a un compte se choisit, et son adresse devient le courriel', async ({ page }) => {
    const { proches } = DONNEES;
    const saisies: (string | null)[] = [];
    await ouvrir(page, 'intervenant', `/usagers/${USAGER_DE_LA_FICHE}/fiche`);
    await page.route('**/api/registre-usagers/proches-connus?*', async (route) => {
      saisies.push(new URL(route.request().url()).searchParams.get('saisie'));
      await route.fulfill({ json: proches.reponse });
    });
    await page.getByRole('button', { name: 'Modifier la fiche' }).click();
    await page.getByRole('button', { name: 'Ajouter une personne-ressource' }).click();

    const nom = page.locator('input[id^="personne-nom-"]').last();
    const rang = (await nom.getAttribute('id'))!.replace('personne-nom-', '');
    const etat = page.locator(`#personne-nom-${rang}-etat`);
    await nom.fill(proches.saisieCourte);
    await expect(etat).toContainText('au moins 3 caractères');

    await nom.fill(proches.saisie);
    const options = page.locator(`#personne-nom-${rang}-suggestions`).getByRole('option');
    await expect(options).toHaveCount(2);
    expect(saisies).toEqual([proches.saisie]);
    await expect(options.nth(0)).toContainText(proches.reponse[0].identifiant);
    await expect(options.nth(1)).toContainText(proches.reponse[1].identifiant);
    await verifierLEtat(page, 'Fiche de l’usager — proches proposés');

    await options.nth(0).click();
    await expect(nom).toHaveValue(proches.nomRetenu);
    await expect(page.locator(`#personne-courriel-${rang}`)).toHaveValue(proches.courrielRepris);
    await expect(options.first()).toBeHidden();
  });

  test('CS-4 à 6 — un compte déjà ouvert est proposé, et un nom en double est signalé', async ({ page }) => {
    const { comptes } = DONNEES;
    await ouvrir(page, 'administration', '/administration');
    await expect(page.getByRole('cell', { name: 'inf.tremblay', exact: true })).toBeVisible();

    const nom = page.getByRole('combobox', { name: 'Nom affiché' });
    await nom.fill(comptes.saisie);
    const option = page.getByRole('option', { name: new RegExp(comptes.suggestion) });
    await expect(option).toBeVisible();
    await expect(option).toContainText(comptes.details);
    await verifierLEtat(page, 'Comptes — comptes semblables proposés', 24);

    await nom.press('Escape');
    await nom.fill(comptes.nomEnDouble);
    const avertissement = page.getByRole('status').filter({ hasText: comptes.avertissement });
    await expect(avertissement).toBeVisible();
    await verifierLEtat(page, 'Comptes — nom déjà porté', 24);

    await nom.fill(comptes.nomNouveau);
    await expect(avertissement).toHaveCount(0);
  });
});
