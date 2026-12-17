import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-593 (ADR-0193; Devis 3.5, 7.1, 4.2, 6.8) — la visite en écran poussé (M04).
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-visite.md` (VI-01 à VI-07); données :
 * `donnees/visite-de-l-intervenante.json`, tournée de `donnees/confirmer-avec-preuve.json`.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/visite-de-l-intervenante.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown) => ({ status: 200, contentType: 'application/json', body: JSON.stringify(corps) });

async function simuler(page: Page, annulee = false): Promise<void> {
  const visites = TOURNEE.tournee.visites.map((une: object) => ({ ...une, annulee }));
  const tournee = { ...TOURNEE.tournee, visites, dossiers: [DONNEES.dossier] };
  await page.route('**/api/**', async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((c: string) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(tournee));
    if (chemin.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    if (chemin === '/api/taches/compteurs') return route.fulfill(json({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }));
    if (chemin === '/api/echanges') return route.fulfill(json({ discussions: [], nonLus: 0 }));
    return route.fulfill(json([]));
  });
}

async function ouvrirLaVisite(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible({ timeout: 20_000 });
  await page.getByRole('tab', { name: /Ma tournée/ }).click();
  await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click({ timeout: 20_000 });
  await expect(page.getByRole('heading', { name: 'Visite — Tremblay, Louise' })).toBeVisible();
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

const case_ = (page: Page, libelle: string) => page.getByRole('checkbox', { name: libelle });

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-593 — la visite en écran poussé (M04)', () => {
  test('VI-01 : la visite s’ouvre par-dessus la tournée, consignes en tête, et son retour y ramène', async ({ page }) => {
    await simuler(page);
    await ouvrirLaVisite(page);
    const consigne = page.getByText('⚠ Chien dans la cour : sonner et attendre.');
    const surPlace = page.getByRole('button', { name: 'Je suis sur place' });
    await expect(consigne).toBeVisible();
    const [yConsigne, ySurPlace] = await Promise.all([consigne.boundingBox(), surPlace.boundingBox()]);
    expect(yConsigne!.y).toBeLessThan(ySurPlace!.y);
    await expect(page.getByRole('heading', { name: 'À faire pendant la visite' })).toBeVisible();
    await verifierLEtat(page, 'visite — ouverte');
    await page.getByRole('button', { name: 'Retour à ma tournée' }).click();
    await expect(page.getByRole('heading', { name: 'Ma tournée' })).toBeVisible();
  });

  test('VI-02 : « Je suis sur place » note l’heure, qui devient le début proposé du service', async ({ page }) => {
    await simuler(page);
    await ouvrirLaVisite(page);
    await page.getByRole('button', { name: 'Je suis sur place' }).click();
    await expect(page.getByText(/^Sur place depuis \d{1,2} h( \d{2})? : cette heure devient le début du service\.$/))
      .toBeVisible();
    await page.getByRole('radio', { name: 'Réalisé' }).click();
    const debut = await page.getByLabel('Début (AAAA-MM-JJTHH:MM)').inputValue();
    const maintenant = new Date();
    const deux = (n: number) => String(n).padStart(2, '0');
    expect(debut.slice(0, 10)).toBe(`${maintenant.getFullYear()}-${deux(maintenant.getMonth() + 1)}-${deux(maintenant.getDate())}`);
    await verifierLEtat(page, 'visite — sur place');
  });

  test('VI-03 : les interventions cochées restent cochées après un retour à la tournée', async ({ page }) => {
    await simuler(page);
    await ouvrirLaVisite(page);
    await case_(page, DONNEES.interventions[0]).click();
    await expect(case_(page, DONNEES.interventions[0])).toHaveAttribute('aria-checked', 'true');
    await page.getByRole('button', { name: 'Retour à ma tournée' }).click();
    await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click();
    await expect(case_(page, DONNEES.interventions[0])).toHaveAttribute('aria-checked', 'true');
    await expect(case_(page, DONNEES.interventions[1])).toHaveAttribute('aria-checked', 'false');
  });

  test('VI-04 : les interventions cochées se reprennent dans la note, une fois', async ({ page }) => {
    await simuler(page);
    await ouvrirLaVisite(page);
    await expect(page.getByRole('button', { name: 'Ajouter les interventions cochées à la note' })).toHaveCount(0);
    await case_(page, DONNEES.interventions[1]).click();
    await case_(page, DONNEES.interventions[0]).click();
    await page.getByLabel('Texte de la note').fill('Plaie propre.');
    await page.getByRole('button', { name: 'Ajouter les interventions cochées à la note' }).click();
    await expect(page.getByLabel('Texte de la note'))
      .toHaveValue(`Plaie propre.\nInterventions faites : ${DONNEES.interventions.join('; ')}.`);
    await expect(page.getByRole('button', { name: 'Ajouter les interventions cochées à la note' })).toHaveCount(0);
  });

  test('VI-05 : couché, la visite reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page);
    await ouvrirLaVisite(page);
    await case_(page, DONNEES.interventions[0]).click();
    await verifierLEtat(page, 'visite — paysage');
  });

  test('VI-07 : une visite annulée se lit, mais n’offre rien à saisir', async ({ page }) => {
    await simuler(page, true);
    await ouvrirLaVisite(page);
    await expect(page.getByText('Visite annulée')).toBeVisible();
    for (const geste of ['Je suis sur place', 'Mettre la confirmation en file', 'Confirmer en ligne avec une preuve']) {
      await expect(page.getByRole('button', { name: geste })).toHaveCount(0);
    }
    await expect(page.getByLabel(/Texte de la note/)).toHaveCount(0);
    await verifierLEtat(page, 'visite — annulée');
  });

  test('VI-06 : la tournée défilée, la visite s’ouvre en haut — titre et retour à l’écran', async ({ page }) => {
    // US-610 : constaté sur l'API OVH — l'écran poussé reprenait le défilement de la tournée et s'ouvrait au milieu
    // de la fiche, titre et « Retour à ma tournée » hors de l'écran.
    await page.setViewportSize({ width: 390, height: 520 });
    await simuler(page);
    await page.goto('/');
    await page.getByLabel('Votre identifiant').fill('inf.roy');
    await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Me connecter' }).click();
    await page.getByRole('tab', { name: /Ma tournée/ }).click({ timeout: 20_000 });
    const ouvrir = page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ });
    await ouvrir.scrollIntoViewIfNeeded({ timeout: 20_000 });
    await page.mouse.wheel(0, 2000);
    await ouvrir.click();
    await expect(page.getByRole('heading', { name: 'Visite — Tremblay, Louise' })).toBeInViewport();
    await expect(page.getByRole('button', { name: 'Retour à ma tournée' })).toBeInViewport();
  });
});
