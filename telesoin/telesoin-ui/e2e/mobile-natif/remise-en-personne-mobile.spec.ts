import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, Route, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-644 (ADR-0244, ADR-0265) : dans l'application de l'intervenante, l'invitation au portail se remet en personne —
 * code QR du lien et code de remise montrés une seule fois, puis retirés. Rendu web d'Expo (le code QR y est un SVG;
 * sur l'appareil, des vues, éprouvées par Maestro), serveur simulé. Cas : `telesoin-mobile/src/intervenant/essais/
 * cas-d-essai-remise-en-personne.md` (RE-01 à RE-07).
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/remise-en-personne.json'), 'utf8'));
const REMETTRE = 'Remettre l’invitation au portail en personne';
const UNE_SEULE_FOIS = /^Affiché une seule fois/;
const LARGEURS = [
  { nom: 'Samsung S21', width: 360, height: 800 },
  { nom: 'téléphone', width: 390, height: 844 },
  { nom: 'tablette', width: 768, height: 1024 },
  { nom: 'portable', width: 1280, height: 800 },
  { nom: 'grand écran', width: 1680, height: 1050 },
] as const;

type EtatDuPortail = 'jamaisInvite' | 'invitationActive' | 'compteSuspendu';

interface Echanges {
  readonly invitations: Record<string, unknown>[];
  readonly reemissions: Record<string, unknown>[];
}

interface Scenario {
  readonly portail?: EtatDuPortail;
  /** Répond à l'émission, à la place du succès. */
  readonly emission?: (route: Route) => Promise<void>;
}

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

async function routerLePortail(route: Route, scenario: Scenario, echanges: Echanges): Promise<void> {
  const requete = route.request();
  if (requete.method() === 'GET') return route.fulfill(json(DONNEES.portail[scenario.portail ?? 'jamaisInvite']));
  (requete.url().endsWith('/reemission') ? echanges.reemissions : echanges.invitations).push(requete.postDataJSON());
  return scenario.emission ? scenario.emission(route) : route.fulfill(json(DONNEES.remise, 201));
}

async function simuler(page: Page, scenario: Scenario): Promise<Echanges> {
  const echanges: Echanges = { invitations: [], reemissions: [] };
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/registre-usagers/u-1/portail')) return routerLePortail(route, scenario, echanges);
    if (url.includes('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    if (url.includes('/api/terrain/tournee')) return route.fulfill(json(DONNEES.tournee));
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(['tournee', 'compte'].map((chemin) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(DONNEES.session));
    return route.fulfill(json(url.includes('/messages') ? { elements: [], page: 0, taille: 50, total: 0 } : []));
  });
  return echanges;
}

const bouton = (page: Page, nom: string | RegExp) => page.getByRole('button', { name: nom });
const codeQr = (page: Page) => page.getByTestId('code-qr');

/** Connecte, puis ouvre la fiche de la visite de Mme Tremblay. */
async function ouvrirLaFiche(page: Page, scenario: Scenario = {}): Promise<Echanges> {
  const echanges = await simuler(page, scenario);
  await page.goto('/');
  await page.getByLabel(/^(Votre identifiant|Your username)/).fill('inf.roy');
  await page.getByLabel(/^(Votre mot de passe|Your password)/).fill('Telesoin2026!');
  await page.getByRole('button', { name: /^(Me connecter|Sign in)/ }).click();
  await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click({ timeout: 20_000 });
  return echanges;
}

/** Accessibilité, débordement, recouvrement et cibles de 44 px, à chaque largeur de référence. */
async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, ...format } of LARGEURS) {
    await page.setViewportSize(format);
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    const petites = await page.locator('[role="button"], [role="radio"], input')
      .evaluateAll((elements, largeur) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
        .filter(({ b }) => b.height > 0 && (b.height < 44 || b.width < 44 || b.x < 0 || b.right > largeur + 1))
        .map(({ element, b }) => `${element.getAttribute('aria-label') ?? element.tagName} ${Math.round(b.width)}×${Math.round(b.height)}`),
      format.width);
    expect(petites, `${ecran} — ${nom} : cibles trop petites ou hors de la fenêtre`).toEqual([]);
    // Le code QR tient dans la fenêtre : un symbole coupé ne se lit pas.
    if (await codeQr(page).count()) {
      const boite = (await codeQr(page).boundingBox())!;
      expect(boite.x >= 0 && boite.x + boite.width <= format.width + 1, `${ecran} — ${nom} : code QR coupé`).toBe(true);
    }
  }
  await page.setViewportSize({ width: 390, height: 844 });
}

/** Ce que le navigateur garde (stockage local et de session) : jamais le code ni le jeton. */
async function stockageDuNavigateur(page: Page): Promise<string> {
  return page.evaluate(() => JSON.stringify([{ ...localStorage }, { ...sessionStorage }]));
}

test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 }, locale: 'fr-CA',
  timezoneId: 'America/Toronto' });

test.describe('US-644 — remise de l’invitation au portail en personne, application de l’intervenante', () => {
  test('RE-01 : en ligne, la fiche offre la remise en personne et dit ce qu’elle fera', async ({ page }) => {
    await ouvrirLaFiche(page);
    await expect(page.getByRole('heading', { name: 'Accès au portail de l’usager' })).toBeVisible();
    await expect(page.getByText(/s’affichent une seule fois et ne sont gardés nulle part sur cet appareil/))
      .toBeVisible();
    await expect(bouton(page, REMETTRE)).toBeVisible();
    await verifierLEtat(page, 'remise — offerte');
  });

  test('RE-02 : code QR et code montrés une fois, en personne; « Invitation remise » les retire', async ({ page }) => {
    test.slow();
    const echanges = await ouvrirLaFiche(page);
    await bouton(page, REMETTRE).click();
    await expect(page.getByRole('alert').filter({ hasText: UNE_SEULE_FOIS })).toBeVisible();
    expect(echanges.invitations).toEqual([{ nature: 'USAGER', canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE',
      langue: 'fr-CA' }]);
    expect(echanges.reemissions).toEqual([]);
    await expect(page.getByRole('img', { name: /^Code QR du lien d’activation/ })).toBeVisible();
    await expect(page.getByText('K7QP 2M9X', { exact: true })).toBeVisible();
    await expect(page.getByText(/^http:\/\/localhost:\d+\/activation#jeton=AbCdEfGhIjKlMnOpQrStUv$/)).toBeVisible();
    await expect(page.getByText(/^Valable jusqu’au 21 décembre 2026/)).toBeVisible();
    await expect(page.getByText('L’invitation précédente est révoquée.')).toHaveCount(0);
    await verifierLEtat(page, 'remise — montrée');
    expect(await stockageDuNavigateur(page)).not.toMatch(/K7QP2M9X|AbCdEfGhIjKlMnOpQrStUv/);

    await bouton(page, 'Invitation remise').click();
    await expect(page.getByRole('alert').filter({ hasText: 'Invitation remise : le code et le code QR ne sont plus '
      + 'affichés.' })).toBeVisible();
    await expect(codeQr(page)).toHaveCount(0);
    expect(await page.content()).not.toMatch(/K7QP|AbCdEfGhIjKlMnOpQrStUv/);
    await verifierLEtat(page, 'remise — retirée');
  });

  test('RE-03 : une invitation active se réémet, et l’écran le dit', async ({ page }) => {
    const echanges = await ouvrirLaFiche(page, { portail: 'invitationActive' });
    await bouton(page, REMETTRE).click();
    await expect(page.getByText('L’invitation précédente est révoquée.')).toBeVisible();
    expect(echanges.reemissions).toEqual([{ canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' }]);
    expect(echanges.invitations).toEqual([]);
    await expect(codeQr(page)).toBeVisible();
  });

  test('RE-04 : le refus du serveur se lit, rien n’est montré', async ({ page }) => {
    await ouvrirLaFiche(page, { emission: (route) => route.fulfill(json({ detail: DONNEES.refus }, 422)) });
    await bouton(page, REMETTRE).click();
    await expect(page.getByRole('alert').filter({ hasText: DONNEES.refus })).toBeVisible();
    await expect(codeQr(page)).toHaveCount(0);
    await verifierLEtat(page, 'remise — refusée');
  });

  test('RE-05 : un compte suspendu ne se rouvre pas par une invitation', async ({ page }) => {
    const echanges = await ouvrirLaFiche(page, { portail: 'compteSuspendu' });
    await bouton(page, REMETTRE).click();
    await expect(page.getByRole('alert').filter({ hasText: /est suspendu : une invitation ne le rouvre pas/ }))
      .toBeVisible();
    expect([...echanges.invitations, ...echanges.reemissions]).toEqual([]);
  });

  test('RE-06 : hors ligne, l’action n’est pas offerte, et l’écran dit pourquoi', async ({ page, context }) => {
    await ouvrirLaFiche(page);
    await context.setOffline(true);
    await expect(page.getByText(/^Sans réseau, l’invitation ne peut pas être émise/)).toBeVisible();
    await expect(bouton(page, REMETTRE)).toHaveCount(0);
    await verifierLEtat(page, 'remise — hors ligne');
    await context.setOffline(false);
    await expect(bouton(page, REMETTRE)).toBeVisible();
  });
});

test.describe('US-644 — en-CA', () => {
  test.use({ locale: 'en-CA' });

  test('RE-07 : sur un appareil en anglais, l’écran et la demande sont en en-CA', async ({ page }) => {
    const echanges = await ouvrirLaFiche(page);
    await bouton(page, 'Hand over the portal invitation in person').click();
    await expect(page.getByRole('alert').filter({ hasText: /^Shown only once/ })).toBeVisible();
    await expect(page.getByRole('img', { name: /^QR code of the activation link/ })).toBeVisible();
    await expect(page.getByText(/^Valid until December 21, 2026/)).toBeVisible();
    expect(echanges.invitations[0]?.['langue']).toBe('en-CA');
    await verifierLEtat(page, 'remise — en-CA');
  });
});
