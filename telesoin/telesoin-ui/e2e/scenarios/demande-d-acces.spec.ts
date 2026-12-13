import { createHash } from 'node:crypto';

import { Page, Request, Route, expect, test } from '@playwright/test';

import DONNEES from '../donnees/demande-d-acces.json' with { type: 'json' };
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
 * US-650 (ADR-0244) — l'usager demande lui-même l'accès au portail, sans session; la réponse est toujours la même.
 * Cas : `demande-d-acces.cas.md`.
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

type Reponse = { status: number; json: unknown };

/** Les trois adresses publiques; les dépôts rejouent les réponses dans l'ordre et chaque requête reçue est gardée. */
async function ouvrir(page: Page, depots: Reponse[] = [{ status: 202, json: DONNEES.recue }], adresse = '/demande-d-acces'): Promise<Request[]> {
  const recus: Request[] = [];
  await seDeconnecter(page);
  await simulerLApi(page);
  await page.route('**/api/demandes-d-acces/etablissements', (route) => route.fulfill({ json: DONNEES.etablissements }));
  await page.route('**/api/demandes-d-acces/defi', (route) => route.fulfill({ json: DONNEES.defi }));
  await page.route('**/api/demandes-d-acces', async (route: Route) => {
    recus.push(route.request());
    await route.fulfill(depots.length > 1 ? depots.shift()! : depots[0]);
  });
  await page.goto(adresse);
  await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.titre })).toBeVisible();
  return recus;
}

async function remplir(page: Page, courriel = DONNEES.saisie.courriel): Promise<void> {
  await page.getByLabel('Établissement qui vous suit').selectOption(DONNEES.saisie.etablissement);
  await page.getByLabel('Prénom').fill(DONNEES.saisie.prenom);
  await page.getByLabel('Nom de famille').fill(DONNEES.saisie.nom);
  await page.getByLabel('Date de naissance').fill(DONNEES.saisie.dateDeNaissance);
  await page.getByLabel('Adresse courriel').fill(courriel);
}

const envoyer = (page: Page) => page.getByRole('button', { name: 'Envoyer ma demande' });
const accord = (page: Page) => page.getByRole('checkbox');

/** Le serveur recalcule l'empreinte : `difficulte` bits nuls en tête de SHA-256(`defi:preuve`). */
function preuveValide(defi: string, preuve: string, bits: number): boolean {
  const empreinte = createHash('sha256').update(`${defi}:${preuve}`).digest();
  const tete = empreinte.readUInt32BE(0);
  return bits === 0 || tete >>> (32 - bits) === 0;
}

test.describe('Demande d’accès au portail par l’usager (US-650)', () => {
  test('CA-1 — le lien de la connexion mène au formulaire, sans présélection ni accord coché', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.route('**/api/demandes-d-acces/etablissements', (route) => route.fulfill({ json: DONNEES.etablissements }));
    await page.goto('/connexion');
    await page.getByRole('link', { name: 'Demander l’accès au portail' }).click();
    await expect(page).toHaveURL(/\/demande-d-acces$/);
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.titre })).toBeVisible();
    await expect(page.getByLabel('Établissement qui vous suit')).toHaveValue('');
    await expect(page.getByLabel('Établissement qui vous suit').locator('option')).toHaveCount(3);
    await expect(accord(page)).not.toBeChecked();
    await verifierLEtat(page, 'Demande d’accès — formulaire vide');
  });

  test('CA-2 — un formulaire vide signale chaque champ, sans rien envoyer', async ({ page }) => {
    const recus = await ouvrir(page);
    await envoyer(page).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.erreurs);
    for (const id of ['etablissement', 'prenom', 'nom', 'dateDeNaissance', 'courriel', 'accord']) {
      await expect(page.locator(`#demande-${id}`)).toHaveAttribute('aria-invalid', 'true');
      await expect(page.locator(`#demande-${id}`)).toHaveAttribute('aria-describedby', new RegExp(`demande-${id}-erreur`));
    }
    await expect(page.getByLabel('Établissement qui vous suit')).toBeFocused();
    expect(recus).toEqual([]);
    await verifierLEtat(page, 'Demande d’accès — champs signalés');
  });

  test('CA-3 — sans l’accord et avec un courriel incomplet, seuls ces deux champs sont signalés', async ({ page }) => {
    const recus = await ouvrir(page);
    await remplir(page, 'rita.tremblay');
    await envoyer(page).click();
    await expect(page.getByText(DONNEES.francais.erreurCourriel)).toBeVisible();
    await expect(page.getByText(DONNEES.francais.erreurAccord)).toBeVisible();
    await expect(page.locator('[aria-invalid="true"]')).toHaveCount(2);
    expect(recus).toEqual([]);
    await verifierLEtat(page, 'Demande d’accès — courriel et accord manquants');
  });

  test('CA-4 — la demande part avec sa preuve de travail; la réponse est neutre', async ({ page }) => {
    const recus = await ouvrir(page, undefined, `/demande-d-acces?etablissement=${DONNEES.saisie.etablissement}`);
    await expect(page.getByLabel('Établissement qui vous suit')).toHaveValue(DONNEES.saisie.etablissement);
    await remplir(page);
    await accord(page).check();
    await envoyer(page).click();

    await expect(page.getByRole('heading', { level: 1, name: DONNEES.francais.recueTitre })).toBeVisible();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.francais.recue })).toBeVisible();
    const corps = recus[0].postDataJSON();
    expect(corps).toEqual({
      ...DONNEES.saisie, accord: true, langue: 'fr-CA', defi: DONNEES.defi.defi, preuve: expect.any(String), siteWeb: '',
    });
    expect(preuveValide(DONNEES.defi.defi, corps.preuve, DONNEES.defi.difficulte)).toBe(true);
    await verifierLEtat(page, 'Demande d’accès — demande reçue');
    await page.getByRole('link', { name: 'Retour à la connexion' }).click();
    await expect(page).toHaveURL(/\/connexion$/);
  });

  test('CA-5 — le frein, puis un service injoignable; la saisie reste en place', async ({ page }) => {
    await ouvrir(page, [{ status: 429, json: { detail: 'frein' } }, { status: 503, json: {} }]);
    await remplir(page);
    await accord(page).check();

    await envoyer(page).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.frein);
    await verifierLEtat(page, 'Demande d’accès — trop de demandes');
    await envoyer(page).click();
    await expect(page.getByRole('alert')).toContainText(DONNEES.francais.injoignable);
    await expect(page.getByLabel('Prénom')).toHaveValue(DONNEES.saisie.prenom);
    await expect(accord(page)).toBeChecked();
    await verifierLEtat(page, 'Demande d’accès — service injoignable');
  });

  test('CA-6 — en anglais, avant toute session', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.anglais.titre })).toBeVisible();
    await expect(page.getByLabel(DONNEES.anglais.prenom, { exact: true })).toBeVisible();
    await expect(page.getByText(DONNEES.anglais.accord)).toBeVisible();
    await expect(page.getByRole('button', { name: DONNEES.anglais.envoyer })).toBeVisible();
    await expect(page.locator('ts-demande-d-acces')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Demande d’accès — en anglais');
  });
});
