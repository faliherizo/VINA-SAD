import { Page, Request, expect, test } from '@playwright/test';

import DONNEES from '../donnees/activation-du-compte.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seDeconnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-643 (ADR-0244) — l'usager, ou son proche, active son compte du portail par le lien reçu, sans session.
 * Cas : `activation-du-compte.cas.md`.
 */

const CIBLE_DU_PUBLIC_AGE = 44;

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, CIBLE_DU_PUBLIC_AGE);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

interface Reponses {
  activation?: { status: number; json: unknown }[];
  confirmation?: { status: number; json: unknown }[];
}

/** Les trois adresses publiques, rejouées dans l'ordre donné; chaque requête reçue est gardée pour l'examen. */
async function ouvrir(page: Page, reponses: Reponses, fragment = `#jeton=${DONNEES.jeton}`): Promise<Request[]> {
  const recues: Request[] = [];
  await seDeconnecter(page);
  await simulerLApi(page);
  const servir = (file: { status: number; json: unknown }[] | undefined) => async (route: import('@playwright/test').Route) => {
    recues.push(route.request());
    const reponse = file?.length && file.length > 1 ? file.shift()! : file?.[0];
    await route.fulfill(reponse ?? { status: 500, json: {} });
  };
  await page.route('**/api/activation', servir(reponses.activation));
  await page.route('**/api/activation/second-facteur', servir([{ status: 200, json: DONNEES.amorce }]));
  await page.route('**/api/activation/second-facteur/confirmation', servir(reponses.confirmation));
  await page.goto(`/activation${fragment}`);
  return recues;
}

async function remplir(page: Page): Promise<void> {
  await page.getByLabel('Code de remise').fill(DONNEES.saisie.code);
  await page.getByLabel('Date de naissance de la personne suivie').fill(DONNEES.saisie.dateDeNaissance);
  await page.getByLabel('Mot de passe choisi').fill(DONNEES.saisie.motDePasse);
  await page.getByLabel('Confirmez le mot de passe').fill(DONNEES.saisie.motDePasse);
}

const activer = (page: Page) => page.getByRole('button', { name: 'Activer mon compte' });

test.describe('Activation du compte du portail (US-643)', () => {
  test('CA-1 — un lien sans jeton dit quoi faire, sans formulaire', async ({ page }) => {
    await ouvrir(page, {}, '');
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.lienAbsent);
    await expect(page.locator('form')).toHaveCount(0);
    await verifierLEtat(page, 'Activation — lien incomplet');
  });

  test('CA-2 — le jeton quitte l’adresse; les critères se disent en toutes lettres', async ({ page }) => {
    await ouvrir(page, {});
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.titre })).toBeVisible();
    expect(page.url()).not.toContain(DONNEES.jeton);
    expect(page.url()).not.toContain('#');
    await expect(activer(page)).toBeDisabled();
    await verifierLEtat(page, 'Activation — formulaire vide');

    await page.getByLabel('Mot de passe choisi').fill('court');
    await expect(page.locator('#activation-criteres')).toContainText('À faire : Au moins 12 caractères (5 saisis)');
    await verifierLEtat(page, 'Activation — critères à faire');

    await remplir(page);
    await expect(page.locator('#activation-criteres')).not.toContainText('À faire');
    await expect(activer(page)).toBeEnabled();
    await verifierLEtat(page, 'Activation — formulaire rempli');
  });

  test('CA-3 — un refus indifférencié, la politique en détail, le frein', async ({ page }) => {
    await ouvrir(page, { activation: [
      { status: 403, json: { detail: 'refus du serveur' } },
      { status: 422, json: { detail: DONNEES.politique } },
      { status: 429, json: { detail: 'frein' } },
    ] });
    await remplir(page);

    await activer(page).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.refus);
    await verifierLEtat(page, 'Activation — refus');
    await activer(page).click();
    await expect(page.getByRole('alert')).toHaveText(DONNEES.politique);
    await activer(page).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.frein);
    await verifierLEtat(page, 'Activation — trop d’essais');
  });

  test('CA-4 — second facteur proposé : plus tard, l’identifiant attribué, puis la connexion', async ({ page }) => {
    const recues = await ouvrir(page, { activation: [{ status: 200, json: DONNEES.proposeA }] });
    await remplir(page);
    await activer(page).click();

    await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.secondFacteur })).toBeVisible();
    const envoi = recues.find((requete) => requete.url().endsWith('/api/activation'))!;
    expect(envoi.url()).not.toContain(DONNEES.jeton);
    expect(envoi.postDataJSON()).toEqual({
      jeton: DONNEES.jeton, code: DONNEES.saisie.code, dateDeNaissance: DONNEES.saisie.dateDeNaissance,
      motDePasse: DONNEES.saisie.motDePasse,
    });
    await verifierLEtat(page, 'Activation — second facteur proposé');

    await page.getByRole('button', { name: 'Plus tard' }).click();
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.ouvert })).toBeVisible();
    await expect(page.getByText(DONNEES.proposeA.identifiant, { exact: true })).toBeVisible();
    await verifierLEtat(page, 'Activation — compte ouvert');
    await page.getByRole('button', { name: 'Aller à la connexion' }).click();
    await expect(page).toHaveURL(/\/connexion$/);
  });

  test('CA-5 — second facteur imposé : QR et clé, code faux puis bon, codes de secours, identifiant', async ({ page }) => {
    await ouvrir(page, {
      activation: [{ status: 200, json: DONNEES.imposeA }],
      confirmation: [{ status: 422, json: { detail: 'code' } }, { status: 200, json: DONNEES.codesDeSecours }],
    });
    await remplir(page);
    await activer(page).click();
    await expect(page.getByRole('button', { name: 'Plus tard' })).toHaveCount(0);
    await verifierLEtat(page, 'Activation — second facteur imposé');

    await page.getByRole('button', { name: 'Activer le second facteur' }).click();
    await expect(page.getByRole('img', { name: /Code QR/ })).toBeVisible();
    await expect(page.getByText(DONNEES.amorce.secret, { exact: true })).toBeVisible();
    await verifierLEtat(page, 'Activation — code QR');

    const code = page.getByLabel("Code à six chiffres affiché par l'application");
    await code.fill('000000');
    await page.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.codeRefuse);
    await verifierLEtat(page, 'Activation — code refusé');
    await code.fill('123456');
    await page.getByRole('button', { name: 'Confirmer' }).click();
    for (const secours of DONNEES.codesDeSecours) {
      await expect(page.getByText(secours, { exact: true })).toBeVisible();
    }
    await verifierLEtat(page, 'Activation — codes de secours');

    await page.getByRole('button', { name: 'Je les ai notés' }).click();
    await expect(page.getByText(DONNEES.imposeA.identifiant, { exact: true })).toBeVisible();
  });

  test('CA-6 — en anglais, avant toute session', async ({ page }) => {
    test.slow();
    await ouvrir(page, {});
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.anglais.titre })).toBeVisible();
    await expect(page.getByLabel(DONNEES.anglais.code)).toBeVisible();
    await expect(page.getByRole('button', { name: DONNEES.anglais.activer })).toBeVisible();
    await expect(page.locator('ts-activation')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Activation — en anglais');
  });
});
