import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-592 (ADR-0193; Devis 10.1, 6.5) — les messages de l'équipe sur le téléphone de l'intervenante (M09).
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-echanges.md` (ME-01 à ME-07); données :
 * `donnees/messages-de-l-equipe.json`. Rendu web d'Expo à la taille d'un téléphone, serveur simulé.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/messages-de-l-equipe.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

interface Envoi {
  readonly chemin: string;
  readonly corps: unknown;
}

interface Simulation {
  /** Les réponses ne partent pas : le réseau manque au moment d'envoyer. */
  envoisCoupes?: boolean;
  readonly statutDesDiscussions?: number;
}

async function simuler(page: Page, simulation: Simulation = {}): Promise<Envoi[]> {
  const envois: Envoi[] = [];
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const chemin = new URL(requete.url()).pathname;
    if (requete.method() === 'POST' && chemin.startsWith('/api/echanges/fils/')) {
      if (simulation.envoisCoupes && chemin.endsWith('/messages')) return route.abort('internetdisconnected');
      envois.push({ chemin, corps: requete.postDataJSON() });
      return route.fulfill(json({}, chemin.endsWith('/messages') ? 201 : 200));
    }
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((c: string) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (chemin.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    if (chemin === '/api/taches/compteurs') return route.fulfill(json({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }));
    if (chemin === '/api/echanges') {
      return route.fulfill(json({ discussions: DONNEES.discussions, nonLus: 2, peutCreerUnGroupe: false,
        peutEcrireADeux: true }, simulation.statutDesDiscussions ?? 200));
    }
    const fil = chemin.match(/^\/api\/echanges\/fils\/([^/]+)$/);
    if (fil) return route.fulfill(json(DONNEES.fils[decodeURIComponent(fil[1] ?? '')]));
    return route.fulfill(json([]));
  });
  return envois;
}

async function seConnecter(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible({ timeout: 20_000 });
}

async function ouvrirLesMessages(page: Page): Promise<void> {
  await seConnecter(page);
  await page.getByRole('tab', { name: /Messages de l'équipe/ }).click();
  await expect(page.getByRole('heading', { name: "Messages de l'équipe" })).toBeVisible();
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  const petites = await page.locator('[role="button"], [role="tab"], input, textarea')
    .evaluateAll((elements) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
      .filter(({ b }) => b.height > 0 && b.height < 44)
      .map(({ element, b }) => `${element.getAttribute('aria-label')} ${Math.round(b.height)}`));
  expect(petites, `${etat} : cibles sous 44 px`).toEqual([]);
}

const filADeux = (page: Page) => page.getByRole('button', { name: 'Gagnon, Rita, 2 non lus' });

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-592 — messages de l’équipe de l’intervenante (M09)', () => {
  test('ME-01 : les fils, non lus en tête et écrits, puis l’équipe; sans fil archivé', async ({ page }) => {
    await simuler(page);
    await ouvrirLesMessages(page);
    await expect(page.getByText(/Échanges réservés aux membres de chaque fil/)).toBeVisible();
    const fils = page.getByRole('button', { name: /^(Gagnon, Rita|Équipe SAD Gaspé|Comité des soins de plaie|Ancienne équipe)/ });
    await expect(fils).toHaveCount(3);
    expect(await fils.evaluateAll((elements) => elements.map((e) => e.getAttribute('aria-label')))).toEqual([
      'Gagnon, Rita, 2 non lus', 'Équipe SAD Gaspé', 'Comité des soins de plaie',
    ]);
    await expect(page.getByText(/^À deux · 2 non lus · /)).toBeVisible();
    await expect(page.getByText('Gagnon, Rita : Mme Tremblay passe à 15 h')).toBeVisible();
    await verifierLEtat(page, 'messages — fils');
  });

  test('ME-02 : lire un fil le marque lu; répondre l’envoie', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirLesMessages(page);
    await filADeux(page).click();
    await expect(page.getByText('Mme Tremblay est déplacée à 15 h, sa fille sera présente.')).toBeVisible();
    await expect(page.getByText('Message supprimé.')).toBeVisible();
    await expect.poll(() => envois.map((e) => e.chemin)).toEqual(['/api/echanges/fils/f-a-deux/lecture']);
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByText('Écrivez votre réponse avant de l’envoyer.')).toBeVisible();
    await verifierLEtat(page, 'messages — fil, réponse vide');
    await page.getByLabel('Votre réponse').fill(DONNEES.reponse);
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByText('Réponse envoyée.')).toBeVisible();
    expect(envois.find((e) => e.chemin.endsWith('/messages'))).toEqual({
      chemin: '/api/echanges/fils/f-a-deux/messages', corps: { texte: DONNEES.reponse },
    });
    await expect(page.getByLabel('Votre réponse')).toHaveValue('');
  });

  test('ME-03 : un fil en lecture seule le dit, sans champ de réponse', async ({ page }) => {
    await simuler(page);
    await ouvrirLesMessages(page);
    await page.getByRole('button', { name: 'Comité des soins de plaie' }).click();
    await expect(page.getByText('Rencontre jeudi', { exact: true })).toBeVisible();
    await expect(page.getByText('Ce fil se lit seulement : vous ne pouvez pas y écrire.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Envoyer' })).toHaveCount(0);
    await verifierLEtat(page, 'messages — lecture seule');
  });

  test('ME-04 : sans réseau, la réponse attend, le témoin le dit, puis elle part au retour', async ({ page }) => {
    const simulation: Simulation = { envoisCoupes: true };
    const envois = await simuler(page, simulation);
    await ouvrirLesMessages(page);
    await filADeux(page).click();
    await page.getByLabel('Votre réponse').fill(DONNEES.reponseHorsLigne);
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByText(/Pas de réseau : la réponse attend sur l’appareil/)).toBeVisible();
    await expect(page.getByText('1 réponse en attente du réseau : envoi au retour.')).toBeVisible();
    await verifierLEtat(page, 'messages — réponse en attente');
    simulation.envoisCoupes = false;
    await page.getByRole('button', { name: 'Retour aux fils' }).click();
    await expect(page.getByText('1 réponse en attente envoyée.')).toBeVisible();
    await expect(page.getByText(/en attente du réseau/)).toHaveCount(0);
    expect(envois.filter((e) => e.chemin.endsWith('/messages'))).toEqual([
      { chemin: '/api/echanges/fils/f-a-deux/messages', corps: { texte: DONNEES.reponseHorsLigne } },
    ]);
  });

  test('ME-05 : la liste ne répond pas, et le dit', async ({ page }) => {
    await simuler(page, { statutDesDiscussions: 503 });
    await ouvrirLesMessages(page);
    await expect(page.getByText("Les messages n'ont pas pu être lus. Ils exigent le réseau.")).toBeVisible();
    await verifierLEtat(page, 'messages — en panne');
  });

  test('ME-06 : le compteur « Messages » de la journée mène aux messages', async ({ page }) => {
    await simuler(page);
    await seConnecter(page);
    await page.getByRole('button', { name: 'Messages : 2 non lus' }).click();
    await expect(page.getByRole('tab', { name: /Messages de l'équipe/ })).toHaveAttribute('aria-selected', 'true');
  });

  test('ME-07 : couché, un fil reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page);
    await ouvrirLesMessages(page);
    await filADeux(page).click();
    await expect(page.getByText('Mme Tremblay est déplacée à 15 h, sa fille sera présente.')).toBeVisible();
    await verifierLEtat(page, 'messages — paysage');
  });

  test('ME-08 : la liste défilée, le fil s’ouvre en haut — titre et retour à l’écran', async ({ page }) => {
    // US-610 : garde du défaut vu sur la tournée, les fiches et les questionnaires (écran poussé ouvert au défilement
    // de la liste). Le fil y échappe parce qu'il se charge d'abord, court; ce cas le tient s'il venait à changer.
    await page.setViewportSize({ width: 390, height: 300 });
    await simuler(page);
    // Un fil long, comme celui de la démonstration : plus court que l'écran, le défaut ne se voit pas.
    const fil = DONNEES.fils['f-a-deux'];
    const messages = Array.from({ length: 30 }, (_, rang) => ({ ...fil.messages[0], identifiant: `m-long-${rang}` }));
    await page.route('**/api/echanges/fils/f-a-deux', (route) => route.fulfill(json({ ...fil, messages })));
    await ouvrirLesMessages(page);
    await filADeux(page).scrollIntoViewIfNeeded();
    await page.mouse.move(195, 150);
    await page.mouse.wheel(0, 2000);
    await expect(page.getByRole('heading', { name: "Messages de l'équipe" })).not.toBeInViewport();
    await filADeux(page).click();
    await expect(page.getByRole('heading', { name: 'Gagnon, Rita' })).toBeInViewport();
    await expect(page.getByRole('button', { name: 'Retour aux fils' })).toBeInViewport();
  });
});
