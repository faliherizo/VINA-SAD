import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { CDPSession, FrameLocator, Locator, Page, Route, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * Critère 7.6 (US-626, ADR-0209, ADR-0262) : dans l'application de l'intervenante, l'usager signe sur place dans une
 * session intégrée de VinaSign, et le pavé s'ouvre au doigt. Rendu web d'Expo (la session y est une iframe; sur
 * l'appareil, une vue web native, éprouvée par Maestro), émulation tactile de Chrome, serveur et VinaSign simulés.
 * Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-signature-sur-place.md`.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));
const ORIGINE = 'https://signer.vinasign.essai';
const ENVELOPPE = 'env-essai-1';
const SUR_PLACE = 'Signer sur place dans une session VinaSign';
const TITRE_DE_LA_VUE = 'Signature sur place dans VinaSign';
const LARGEURS = [
  { nom: 'Samsung S21', width: 360, height: 800 },
  { nom: 'téléphone', width: 390, height: 844 },
  { nom: 'tablette', width: 768, height: 1024 },
  { nom: 'portable', width: 1280, height: 800 },
  { nom: 'grand écran', width: 1680, height: 1050 },
] as const;

interface Echanges {
  readonly ouvertures: Record<string, unknown>[];
  readonly annulations: string[];
  readonly confirmations: Record<string, unknown>[];
}

interface Scenario {
  readonly offre?: boolean;
  /** L'adresse rendue par le serveur, à la place d'une session de l'origine offerte. */
  readonly adresse?: string;
  /** Répond à la confirmation, à la place du succès. */
  readonly confirmation?: (route: Route) => Promise<void>;
}

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

/** L'interface du signataire simulée : elle avise la page parente comme VinaSign (VS-055). */
const PAGE_DU_SIGNATAIRE = `<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>VinaSign</title></head>
  <body><main><h1>Signer sur place</h1>
  <button id="signer" type="button" style="min-height:48px">Signer</button>
  <button id="refuser" type="button" style="min-height:48px">Refuser</button></main><script>
  const aviser = (avis) => parent.postMessage({ source: 'vinasign', avis }, '*');
  aviser('ready');
  document.getElementById('signer').onclick = () => aviser('signed');
  document.getElementById('refuser').onclick = () => aviser('declined');
  </script></body></html>`;

function occurrence(scenario: Scenario) {
  return { ...DONNEES.occurrence, mecanismes: DONNEES.mecanismes.signature,
    signatureSurPlace: scenario.offre === false ? null : { fournisseur: 'vinasign', origine: ORIGINE } };
}

async function routerLaConfirmation(route: Route, scenario: Scenario, echanges: Echanges): Promise<void> {
  const url = route.request().url();
  if (url.endsWith('/annulation')) {
    echanges.annulations.push(decodeURIComponent(url.split('/').at(-2)!));
    return route.fulfill({ status: 204, body: '' });
  }
  if (url.endsWith('/signature-sur-place')) {
    echanges.ouvertures.push(route.request().postDataJSON());
    return route.fulfill(json({ enveloppe: ENVELOPPE, adresse: scenario.adresse ?? `${ORIGINE}/integre/jeton-essai`,
      origine: ORIGINE, expireLe: '2099-01-01T00:05:00Z' }, 201));
  }
  if (route.request().method() === 'GET') return route.fulfill(json(occurrence(scenario)));
  echanges.confirmations.push(route.request().postDataJSON());
  return scenario.confirmation ? scenario.confirmation(route)
    : route.fulfill(json({ ...occurrence(scenario), serviceRendu: { version: 1 } }));
}

async function simuler(page: Page, scenario: Scenario): Promise<Echanges> {
  const echanges: Echanges = { ouvertures: [], annulations: [], confirmations: [] };
  await page.route(`${ORIGINE}/**`, (route) => route.fulfill({ contentType: 'text/html', body: PAGE_DU_SIGNATAIRE }));
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/services-rendus/occurrences/')) return routerLaConfirmation(route, scenario, echanges);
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

const choix = (page: Page, nom: string) => page.getByRole('radio', { name: nom });
const bouton = (page: Page, nom: string) => page.getByRole('button', { name: nom });
const alerte = (page: Page, texte: string | RegExp) => page.getByRole('alert').filter({ hasText: texte });
const vue = (page: Page): FrameLocator => page.frameLocator(`iframe[title="${TITRE_DE_LA_VUE}"]`);

/** Connecte, ouvre la fiche, choisit « Réalisé », ouvre les preuves et la signature de l'usager. */
async function ouvrirLaSignature(page: Page, scenario: Scenario = {}): Promise<Echanges> {
  const echanges = await simuler(page, scenario);
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await bouton(page, 'Me connecter').click();
  await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click({ timeout: 20_000 });
  await choix(page, 'Réalisé').click();
  await bouton(page, 'Confirmer en ligne avec une preuve').click();
  await expect(bouton(page, 'Confirmer maintenant')).toBeVisible();
  await expect(choix(page, 'Signature de l’usager')).toHaveAttribute('aria-checked', 'true');
  await page.getByLabel('Nom de qui signe').fill(DONNEES.signataire);
  return echanges;
}

async function ouvrirLaSession(page: Page, scenario: Scenario = {}): Promise<Echanges> {
  const echanges = await ouvrirLaSignature(page, scenario);
  await choix(page, SUR_PLACE).click();
  await bouton(page, 'Confirmer maintenant').click();
  await expect(page.getByRole('heading', { name: 'Signature sur place avec VinaSign' })).toBeVisible();
  return echanges;
}

/** Accessibilité, débordement, recouvrement et cibles de 44 px, à chaque largeur de référence. */
async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, ...format } of LARGEURS) {
    await page.setViewportSize(format);
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    const petites = await page.locator('[role="button"], [role="radio"], input, iframe')
      .evaluateAll((elements, largeur) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
        .filter(({ b }) => b.height > 0 && (b.height < 44 || b.width < 44 || b.x < 0 || b.right > largeur + 1))
        .map(({ element, b }) => `${element.getAttribute('aria-label') ?? element.tagName} ${Math.round(b.width)}×${Math.round(b.height)}`),
      format.width);
    expect(petites, `${ecran} — ${nom} : cibles trop petites ou hors de la fenêtre`).toEqual([]);
  }
  await page.setViewportSize({ width: 390, height: 844 });
}

/** Un trait au doigt : événements tactiles réels, comme sur l'appareil. */
async function tracerAuDoigt(page: Page, cdp: CDPSession, cible: Locator): Promise<void> {
  await cible.scrollIntoViewIfNeeded();
  const boite = (await cible.boundingBox())!;
  const point = (rang: number) => ({ id: 1, radiusX: 4, radiusY: 4, force: 1,
    x: Math.round(boite.x + 20 + rang * (boite.width - 40) / 12),
    y: Math.round(boite.y + boite.height / 2 + (rang % 2 ? -15 : 15)) });
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [point(0)] });
  for (let rang = 1; rang <= 12; rang++) {
    // Une image par pas : le système de répondeurs de React Native Web suit le doigt geste par geste.
    await page.waitForTimeout(20);
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [point(rang)] });
  }
  await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
}

test.use({ hasTouch: true, isMobile: true, viewport: { width: 390, height: 844 } });

test.describe('7.6 — signature sur place dans VinaSign, application de l’intervenante (US-626)', () => {
  test('SM-01 : offerte par l’établissement, la façon « sur place » se propose avec son avis', async ({ page }) => {
    await ouvrirLaSignature(page);
    await choix(page, SUR_PLACE).click();
    await expect(page.getByText(/VinaSign reçoit le nom de qui signe et l’empreinte du récapitulatif/)).toBeVisible();
    await expect(page.getByLabel(/^Zone de signature/)).toHaveCount(0);
    await choix(page, 'Son représentant').click();
    await expect(page.getByText('Le représentant légal signe au nom de l’usager, Tremblay, Louise.')).toBeVisible();
    await verifierLEtat(page, 'sur place — choisie, représentant');
  });

  test('SM-02 : non retenue par l’établissement, elle n’est pas proposée', async ({ page }) => {
    await ouvrirLaSignature(page, { offre: false });
    await expect(choix(page, 'Tracer sa signature')).toBeVisible();
    await expect(choix(page, SUR_PLACE)).toHaveCount(0);
  });

  test('SM-03 à SM-05 : la session s’ouvre, la personne signe, la confirmation part avec l’enveloppe', async ({ page }) => {
    test.slow();
    const echanges = await ouvrirLaSession(page);
    expect(echanges.ouvertures).toHaveLength(1);
    expect(echanges.ouvertures[0]['mode']).toBe('SIGNATURE_DE_L_USAGER');
    expect(echanges.ouvertures[0]['preuve']).toEqual({ signature: { signataire: DONNEES.signataire, qualite: 'USAGER',
      trace: null, enveloppe: null } });
    await expect(page.getByText(`Remettez l’appareil à ${DONNEES.signataire}.`, { exact: false })).toBeVisible();
    await expect(page.locator('iframe')).toHaveAttribute('src', `${ORIGINE}/integre/jeton-essai`);
    await expect(vue(page).getByRole('button', { name: 'Signer' })).toBeVisible();
    await verifierLEtat(page, 'sur place — session ouverte');

    await vue(page).getByRole('button', { name: 'Signer' }).click();
    await expect(alerte(page, 'Service confirmé, avec sa preuve.')).toBeVisible();
    expect(echanges.confirmations).toHaveLength(1);
    expect(echanges.confirmations[0]['preuve']).toEqual({ signature: { signataire: DONNEES.signataire,
      qualite: 'USAGER', trace: null, enveloppe: ENVELOPPE } });
    expect(echanges.annulations).toEqual([]);
    await verifierLEtat(page, 'sur place — confirmée');
  });

  test('SM-06 : la personne refuse; fermée sans signer, l’enveloppe est annulée et rien n’est confirmé', async ({ page }) => {
    test.slow();
    const echanges = await ouvrirLaSession(page);
    await vue(page).getByRole('button', { name: 'Refuser' }).click();
    await expect(alerte(page, 'La personne a refusé de signer')).toBeVisible();
    await verifierLEtat(page, 'sur place — refus');
    await bouton(page, 'Fermer sans signer').click();
    await expect(alerte(page, 'Signature sur place abandonnée : rien n’est confirmé.')).toBeVisible();
    await expect.poll(() => echanges.annulations).toEqual([ENVELOPPE]);
    expect(echanges.confirmations).toEqual([]);
    await expect(bouton(page, 'Confirmer maintenant')).toBeVisible();
    await verifierLEtat(page, 'sur place — abandonnée');
  });

  test('SM-07 : sans avis, « La personne a signé : confirmer » suffit, et le refus du serveur se lit', async ({ page }) => {
    const refus = 'Le fournisseur ne dit pas cette signature faite : faites signer de nouveau.';
    const echanges = await ouvrirLaSession(page, { confirmation: (route) => route.fulfill(json({ detail: refus }, 422)) });
    await bouton(page, 'La personne a signé : confirmer').click();
    await expect(alerte(page, refus)).toBeVisible();
    expect(echanges.confirmations).toHaveLength(1);
    expect((echanges.confirmations[0]['preuve'] as { signature: { enveloppe: string } }).signature.enveloppe)
      .toBe(ENVELOPPE);
    await verifierLAccessibilite(page, 'sur place — refus du serveur');
  });

  test('SM-08 : un avis « signé » qui ne vient pas de la session est ignoré', async ({ page }) => {
    const echanges = await ouvrirLaSession(page);
    await expect(vue(page).getByRole('button', { name: 'Signer' })).toBeVisible();
    await page.evaluate(() => window.postMessage({ source: 'vinasign', avis: 'signed' }, '*'));
    await page.waitForTimeout(300);
    expect(echanges.confirmations).toEqual([]);
    await expect(page.getByRole('heading', { name: 'Signature sur place avec VinaSign' })).toBeVisible();
  });

  test('SM-09 : une adresse hors de l’origine offerte n’est pas affichée', async ({ page }) => {
    const echanges = await ouvrirLaSignature(page, { adresse: 'https://piege.essai/integre/jeton' });
    await choix(page, SUR_PLACE).click();
    await bouton(page, 'Confirmer maintenant').click();
    await expect(alerte(page, 'Adresse de session hors de l’origine de VinaSign configurée.')).toBeVisible();
    await expect(page.locator('iframe')).toHaveCount(0);
    expect(echanges.confirmations).toEqual([]);
  });

  test('SM-10 : au doigt, le pavé s’ouvre en « Tracer », se trace et s’efface; en portrait, le paysage est proposé',
    async ({ page }) => {
      const echanges = await ouvrirLaSignature(page);
      await expect(choix(page, 'Tracer sa signature')).toHaveAttribute('aria-checked', 'true');
      await expect(page.getByText(/tournez l’appareil à l’horizontale/)).toBeVisible();
      await verifierLEtat(page, 'pavé tactile — vide');
      const cdp = await page.context().newCDPSession(page);
      await tracerAuDoigt(page, cdp, page.getByLabel(/^Zone de signature/));
      await expect(page.getByText('Signature tracée.')).toBeVisible();
      // L'encre du tracé est faite de points qui se touchent par construction, comme les barres d'un SVG : le
      // recouvrement s'éprouve sur le pavé vide (ci-dessus); tracé, l'écran reste sans violation ni débordement.
      await verifierLAccessibilite(page, 'pavé tactile — tracé');
      for (const { nom, ...format } of LARGEURS) {
        await page.setViewportSize(format);
        await verifierAucunDebordement(page, `pavé tactile — tracé — ${nom}`);
      }
      await page.setViewportSize({ width: 844, height: 390 });
      await expect(page.getByText(/tournez l’appareil à l’horizontale/)).toHaveCount(0);
      await page.setViewportSize({ width: 390, height: 844 });
      await bouton(page, 'Effacer le tracé').click();
      await expect(page.getByText(/Zone de signature vide/)).toBeVisible();
      await tracerAuDoigt(page, cdp, page.getByLabel(/^Zone de signature/));
      await bouton(page, 'Confirmer maintenant').click();
      await expect(alerte(page, 'Service confirmé, avec sa preuve.')).toBeVisible();
      const trace = (echanges.confirmations[0]['preuve'] as { signature: { trace: string } }).signature.trace;
      expect(trace).toMatch(/^M \d+ \d+( L \d+ \d+){5,}$/);
    });
});
