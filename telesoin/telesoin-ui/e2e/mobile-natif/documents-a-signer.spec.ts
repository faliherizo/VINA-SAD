import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-591 (ADR-0193; Devis 4.8, 4.2) — les documents à signer de l'intervenante (M07), atteints depuis « Ma journée ».
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-signatures.md` (SI-01 à SI-09); données :
 * `donnees/documents-a-signer.json`. Rendu web d'Expo à la taille d'un téléphone, serveur simulé.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/documents-a-signer.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });
const probleme = (statut: number, detail: string) =>
  ({ status: statut, contentType: 'application/problem+json', body: JSON.stringify({ status: statut, detail }) });

interface Envoi {
  readonly chemin: string;
  readonly corps: unknown;
}

interface Simulation {
  /** La file servie; vidée après un acte réussi. */
  aTraiter?: readonly unknown[];
  readonly statutDeLaFile?: number;
  readonly statutDeLaPreuve?: number;
  readonly statutDeLActe?: number;
  horsLigne?: boolean;
}

async function simuler(page: Page, simulation: Simulation = {}): Promise<Envoi[]> {
  const envois: Envoi[] = [];
  let file: readonly unknown[] = simulation.aTraiter ?? DONNEES.aTraiter;
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const chemin = new URL(requete.url()).pathname;
    if (simulation.horsLigne) return route.abort('internetdisconnected');
    if (requete.method() === 'POST' && !chemin.startsWith('/api/session/ouverture')
      && (chemin.startsWith('/api/signatures') || chemin === '/api/session/reauthentification')) {
      envois.push({ chemin, corps: requete.postDataJSON() });
      if (chemin === '/api/session/reauthentification') {
        const statut = simulation.statutDeLaPreuve ?? 204;
        return statut === 204 ? route.fulfill({ status: 204 }) : route.fulfill(probleme(statut, 'Identifiants refusés.'));
      }
      const statut = simulation.statutDeLActe ?? 200;
      if (statut !== 200) return route.fulfill(probleme(statut, 'Le document a changé.'));
      file = [];
      return route.fulfill(json({}));
    }
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((c: string) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (chemin.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    if (chemin === '/api/taches/compteurs') return route.fulfill(json({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }));
    if (chemin === '/api/echanges') return route.fulfill(json({ discussions: [], nonLus: 0 }));
    if (chemin === '/api/signatures/a-traiter') {
      return route.fulfill(json(file, simulation.statutDeLaFile ?? 200));
    }
    const document = chemin.match(/^\/api\/signatures\/usagers\/[^/]+\/documents\/[^/]+\/([^/]+)$/);
    if (document) return route.fulfill(json(DONNEES.documents[decodeURIComponent(document[1] ?? '')]));
    return route.fulfill(json([]));
  });
  return envois;
}

async function ouvrirLesSignatures(page: Page, nombre = 2): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible({ timeout: 20_000 });
  const detail = nombre === 0 ? 'Rien à signer' : `${nombre} document${nombre > 1 ? 's' : ''} en attente`;
  await page.getByRole('button', { name: `À signer : ${detail}` }).click();
  await expect(page.getByRole('heading', { name: 'Documents à signer' })).toBeVisible();
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  const petites = await page.locator('[role="button"], [role="radio"], [role="checkbox"], [role="tab"], input, textarea')
    .evaluateAll((elements) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
      .filter(({ b }) => b.height > 0 && b.height < 44)
      .map(({ element, b }) => `${element.getAttribute('aria-label')} ${Math.round(b.height)}`));
  expect(petites, `${etat} : cibles sous 44 px`).toEqual([]);
}

const lirePti = (page: Page) => page.getByRole('button', { name: 'Lire « PTI du 1er décembre »' }).click();

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-591 — documents à signer de l’intervenante (M07)', () => {
  test('SI-01 : la file, atteinte depuis le compteur « À signer », et le retour à la journée', async ({ page }) => {
    await simuler(page);
    await ouvrirLesSignatures(page);
    await expect(page.getByText('Cosignature attendue (étape 2)')).toBeVisible();
    await expect(page.getByText('Approbation attendue', { exact: true })).toBeVisible();
    await expect(page.getByText('Plan thérapeutique infirmier · Tremblay, Louise')).toBeVisible();
    await expect(page.getByText('Signé par Roy, Nadia le 2026-12-01 14:05')).toBeVisible();
    await expect(page.getByText('Attendu de : Infirmière clinicienne')).toBeVisible();
    await verifierLEtat(page, 'signatures — file');
    await page.getByRole('button', { name: 'Retour à ma journée' }).click();
    await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible();
  });

  test('SI-02 : lire, déclarer la lecture, confirmer son identité, cosigner', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirLesSignatures(page);
    await lirePti(page);
    await expect(page.getByText('Empreinte : 9f2c4e1ab7d03c58')).toBeVisible();
    await expect(page.getByText('Contenu intact depuis la signature.')).toBeVisible();
    await expect(page.getByText('SIGNATURE · SIGNE · Roy, Nadia · 2026-12-01 14:05')).toBeVisible();
    const confirmer = page.getByRole('button', { name: 'Confirmer : Cosigner' });
    await confirmer.click();
    await expect(page.getByText(/Cochez « J’ai lu le document en entier »/)).toBeVisible();
    await page.getByRole('checkbox', { name: 'J\'ai lu le document en entier' }).click();
    await confirmer.click();
    await expect(page.getByText(/Entrez votre mot de passe/)).toBeVisible();
    await verifierLEtat(page, 'signatures — corrections');
    expect(envois).toEqual([]);
    await page.getByLabel('Votre mot de passe (chaque signature le redemande)').fill(DONNEES.motDePasse);
    await confirmer.click();
    await expect(page.getByText('Cosigner : c’est fait.')).toBeVisible();
    expect(envois.map((e) => e.chemin)).toEqual([
      '/api/session/reauthentification',
      '/api/signatures/usagers/11111111-1111-4111-8111-111111111111/documents/PTI/pti-1/cosignature',
    ]);
    expect(envois[0]?.corps).toEqual({ motDePasse: DONNEES.motDePasse });
    await expect(page.getByText('Aucun document en attente de votre signature.')).toBeVisible();
    await verifierLEtat(page, 'signatures — cosigné');
  });

  test('SI-03 : refuser exige un motif, transmis avec l’étape refusée', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirLesSignatures(page);
    await lirePti(page);
    await page.getByRole('checkbox', { name: 'J\'ai lu le document en entier' }).click();
    await page.getByRole('radio', { name: 'Refuser la cosignature' }).click();
    await page.getByLabel('Votre mot de passe (chaque signature le redemande)').fill(DONNEES.motDePasse);
    await page.getByRole('button', { name: 'Confirmer : Refuser la cosignature' }).click();
    await expect(page.getByText(/Dites pourquoi vous refusez/)).toBeVisible();
    await verifierLEtat(page, 'signatures — refus sans motif');
    await page.getByLabel('Motif du refus (exigé, transmis à l’auteur)').fill(DONNEES.motif);
    await page.getByRole('button', { name: 'Confirmer : Refuser la cosignature' }).click();
    await expect(page.getByText('Refuser la cosignature : c’est fait.')).toBeVisible();
    expect(envois[1]).toEqual({
      chemin: '/api/signatures/usagers/11111111-1111-4111-8111-111111111111/documents/PTI/pti-1/refus',
      corps: { etape: 'COSIGNATURE', motif: DONNEES.motif },
    });
  });

  test('SI-04 : mot de passe refusé — aucun acte ne part', async ({ page }) => {
    const envois = await simuler(page, { statutDeLaPreuve: 401 });
    await ouvrirLesSignatures(page);
    await lirePti(page);
    await page.getByRole('checkbox', { name: 'J\'ai lu le document en entier' }).click();
    await page.getByLabel('Votre mot de passe (chaque signature le redemande)').fill('mauvais');
    await page.getByRole('button', { name: 'Confirmer : Cosigner' }).click();
    await expect(page.getByText(/Identité non confirmée/)).toBeVisible();
    expect(envois.map((e) => e.chemin)).toEqual(['/api/session/reauthentification']);
    await expect(page.getByLabel('Votre mot de passe (chaque signature le redemande)')).toHaveValue('');
    await verifierLEtat(page, 'signatures — identité refusée');
  });

  test('SI-05 : le document a changé depuis son ouverture', async ({ page }) => {
    await simuler(page, { statutDeLActe: 409 });
    await ouvrirLesSignatures(page);
    await lirePti(page);
    await page.getByRole('checkbox', { name: 'J\'ai lu le document en entier' }).click();
    await page.getByLabel('Votre mot de passe (chaque signature le redemande)').fill(DONNEES.motDePasse);
    await page.getByRole('button', { name: 'Confirmer : Cosigner' }).click();
    await expect(page.getByText('Le document a changé depuis son ouverture : relisez-le avant de décider.')).toBeVisible();
    await verifierLEtat(page, 'signatures — document changé');
  });

  test('SI-06 : une signature personnelle exigée se fait sur le poste', async ({ page }) => {
    await simuler(page);
    await ouvrirLesSignatures(page);
    await page.getByRole('button', { name: 'Lire « Fiche de suivi du 3 décembre »' }).click();
    await expect(page.getByText(/exige votre signature personnelle/)).toBeVisible();
    await expect(page.getByRole('button', { name: /^Confirmer/ })).toHaveCount(0);
    await verifierLEtat(page, 'signatures — signature personnelle');
  });

  test('SI-07 : rien à signer', async ({ page }) => {
    await simuler(page, { aTraiter: [] });
    await ouvrirLesSignatures(page, 0);
    await expect(page.getByText('Aucun document en attente de votre signature.')).toBeVisible();
    await verifierLEtat(page, 'signatures — vide');
  });

  test('SI-08 : sans réseau, la file le dit, puis se relit', async ({ page }) => {
    const simulation: Simulation = {};
    await simuler(page, simulation);
    await ouvrirLesSignatures(page);
    simulation.horsLigne = true;
    await page.getByRole('button', { name: 'Retour à ma journée' }).click();
    await page.getByRole('button', { name: /^À signer : / }).click();
    await expect(page.getByText("Les documents à signer n'ont pas pu être lus. Ils exigent le réseau.")).toBeVisible();
    await verifierLEtat(page, 'signatures — hors réseau');
    simulation.horsLigne = false;
    await page.getByRole('button', { name: 'Réessayer' }).click();
    await expect(page.getByText('Cosignature attendue (étape 2)')).toBeVisible();
  });

  test('SI-09 : couché, la décision reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page);
    await ouvrirLesSignatures(page);
    await lirePti(page);
    await page.getByRole('radio', { name: 'Refuser la cosignature' }).click();
    await verifierLEtat(page, 'signatures — paysage');
  });
});
