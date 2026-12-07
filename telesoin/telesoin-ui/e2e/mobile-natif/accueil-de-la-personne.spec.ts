import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-594 (ADR-0193; Devis 5.8, 4.3, 10.1, 4.2) — l'accueil de la personne suivie (M11) et l'onglet « Fiches » qui réunit
 * fiches et questionnaires (M15).
 *
 * <p>Cas : `telesoin-mobile/src/local/essais/cas-d-essai-accueil.md` (AC-01 à AC-08); données :
 * `donnees/accueil-de-la-personne.json`. Rendu web d'Expo à la taille d'un téléphone, serveur simulé, horloge fixée.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/accueil-de-la-personne.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

interface Simulation {
  readonly visites: unknown[] | 'indisponibles';
  readonly espace: unknown;
}

async function simuler(page: Page, simulation: Simulation): Promise<void> {
  await page.clock.setFixedTime(new Date(DONNEES.maintenant));
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((chemin: string) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(DONNEES.session));
    if (url.includes('/prochaines-visites')) {
      return simulation.visites === 'indisponibles' ? route.fulfill(json({}, 503)) : route.fulfill(json(simulation.visites));
    }
    if (url.includes('/messages')) {
      return route.fulfill(json({ elements: DONNEES.messages, page: 0, taille: 50, total: DONNEES.messages.length }));
    }
    if (url.includes('/remises')) return route.fulfill(json(DONNEES.fiches));
    if (url.includes('/questions-de-recuperation')) return route.fulfill(json({ definies: false, nombre: 0 }));
    if (url.includes('/profils/moi') || url.includes('/mon-compte')) return route.fulfill(json({}));
    if (/\/api\/espace-usager\/[^/?]+$/.test(new URL(url).pathname)) return route.fulfill(json(simulation.espace));
    return route.fulfill(json([]));
  });
}

async function seConnecter(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('louise.tremblay');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('heading', { name: 'Accueil' })).toBeVisible({ timeout: 20_000 });
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  const petites = await page.locator('[role="button"], [role="radio"], [role="tab"], input, textarea')
    .evaluateAll((elements) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
      .filter(({ b }) => b.height > 0 && b.height < 44)
      .map(({ element, b }) => `${element.getAttribute('aria-label')} ${Math.round(b.height)}`));
  expect(petites, `${etat} : cibles sous 44 px`).toEqual([]);
}

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-594 — accueil de la personne suivie (M11)', () => {
  test('AC-01 : l’accueil s’ouvre d’abord — prochaine visite, ce qui est attendu, messages, urgence', async ({ page }) => {
    await simuler(page, { visites: DONNEES.visites.deux, espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await expect(page.getByRole('tab', { name: /Accueil/ })).toHaveAttribute('aria-selected', 'true');
    await expect(page.getByText('Demain, vers 9 h')).toBeVisible();
    await expect(page.getByText('Infirmière ou infirmier')).toBeVisible();
    await expect(page.getByText('Soins infirmiers · Visite à domicile · 45 min')).toBeVisible();
    await expect(page.getByText(/L’heure est approximative/)).toBeVisible();
    await expect(page.getByText('• Tension artérielle — en retard')).toBeVisible();
    await expect(page.getByText('• Poids')).toBeVisible();
    await expect(page.getByText('2 nouveaux messages')).toBeVisible();
    await expect(page.getByText(/composez le 911.*Info-Santé 811/)).toBeVisible();
    await verifierLEtat(page, 'accueil — deux visites');
  });

  test('AC-02 : une visite annulée est écrite; la suivante dit son heure changée et l’intervenante à confirmer', async ({ page }) => {
    await simuler(page, { visites: DONNEES.visites.annuleeEtDeplacee, espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await expect(page.getByText('La visite de demain, vers 9 h, est annulée.')).toBeVisible();
    await expect(page.getByText('Mercredi 25 novembre, vers 11 h')).toBeVisible();
    await expect(page.getByText('L’heure a changé')).toBeVisible();
    await expect(page.getByText('Intervenante à confirmer')).toBeVisible();
    await verifierLEtat(page, 'accueil — annulée et déplacée');
  });

  test('AC-03 : « Toutes mes visites » déplie les suivantes, « Masquer mes visites » les replie', async ({ page }) => {
    await simuler(page, { visites: DONNEES.visites.trois, espace: DONNEES.espace.rienAFaire });
    await seConnecter(page);
    await expect(page.getByText('Ergothérapeute')).toHaveCount(0);
    await page.getByRole('button', { name: 'Toutes mes visites (3)' }).click();
    await expect(page.getByText('Mardi 1 décembre, vers 10 h')).toBeVisible();
    await expect(page.getByText('Ergothérapeute')).toBeVisible();
    await verifierLEtat(page, 'accueil — toutes les visites');
    await page.getByRole('button', { name: 'Masquer mes visites' }).click();
    await expect(page.getByText('Ergothérapeute')).toHaveCount(0);
  });

  test('AC-04 : sans visite ni mesure, l’accueil le dit; « Lire et répondre » ouvre les messages', async ({ page }) => {
    await simuler(page, { visites: [], espace: DONNEES.espace.rienAFaire });
    await seConnecter(page);
    await expect(page.getByText('Aucune visite prévue pour l’instant. Votre équipe vous appellera.')).toBeVisible();
    await expect(page.getByText('Rien n’est attendu de vous aujourd’hui.')).toBeVisible();
    await verifierLEtat(page, 'accueil — rien de prévu');
    await page.getByRole('button', { name: 'Lire et répondre' }).click();
    await expect(page.getByRole('tab', { name: /Messages/ })).toHaveAttribute('aria-selected', 'true');
  });

  test('AC-05 : les visites illisibles sont annoncées, le reste demeure; « Envoyer une mesure » ouvre les mesures', async ({ page }) => {
    await simuler(page, { visites: 'indisponibles', espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await expect(page.getByRole('alert').filter({ hasText: 'Vos visites n’ont pas pu être lues' })).toBeVisible();
    await expect(page.getByText('• Poids')).toBeVisible();
    await verifierLEtat(page, 'accueil — visites illisibles');
    await page.getByRole('button', { name: 'Envoyer une mesure' }).click();
    await expect(page.getByRole('tab', { name: /Mes mesures/ })).toHaveAttribute('aria-selected', 'true');
  });

  test('AC-06 : l’onglet « Fiches » réunit questionnaires et fiches, la section se choisit en tête', async ({ page }) => {
    await simuler(page, { visites: [], espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click();
    await expect(page.getByRole('heading', { name: 'Mes fiches et questionnaires' })).toBeVisible();
    await expect(page.getByRole('radio', { name: 'Questionnaires' })).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByRole('button', { name: 'Répondre au questionnaire « Votre qualité de vie »' })).toBeVisible();
    await verifierLEtat(page, 'fiches et questionnaires — questionnaires');
    const fiches = page.getByRole('radio', { name: 'Fiches d’information (1 à lire)' });
    await fiches.click();
    await expect(fiches).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByRole('button', { name: 'Lire la fiche « Bien prendre sa tension »' })).toBeVisible();
    await verifierLEtat(page, 'fiches et questionnaires — fiches');
  });

  test('AC-08 : les fiches s’ouvrent sur « À lire »; « Toutes » montre aussi les lues (US-595)', async ({ page }) => {
    await simuler(page, { visites: [], espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click();
    await page.getByRole('radio', { name: 'Fiches d’information (1 à lire)' }).click();
    await expect(page.getByRole('radio', { name: 'À lire (1)' })).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByRole('button', { name: 'Lire la fiche « Bien prendre sa tension »' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Lire la fiche « Réduire le sel »' })).toHaveCount(0);
    await verifierLEtat(page, 'fiches — à lire');
    await page.getByRole('radio', { name: 'Toutes (2)' }).click();
    await expect(page.getByRole('radio', { name: 'Toutes (2)' })).toHaveAttribute('aria-checked', 'true');
    await expect(page.getByRole('button', { name: 'Lire la fiche « Réduire le sel »' })).toBeVisible();
    await expect(page.getByText(/^Déjà lue · remise le/)).toBeVisible();
    await verifierLEtat(page, 'fiches — toutes');
  });

  test('AC-07 : couché, l’accueil reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page, { visites: DONNEES.visites.deux, espace: DONNEES.espace.avecMesures });
    await seConnecter(page);
    await expect(page.getByText('Demain, vers 9 h')).toBeVisible();
    await verifierLEtat(page, 'accueil — paysage');
  });
});
