import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-593 (ADR-0193; Devis 6.8, 6.9, 16.11) — le témoin des envois et l'écran « Envois et hors ligne » (M10).
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-envois.md` (EN-01 à EN-07); données :
 * `donnees/envois-et-hors-ligne.json`, tournée de `donnees/confirmer-avec-preuve.json`. Rendu web d'Expo à la taille
 * d'un téléphone, serveur simulé.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/envois-et-hors-ligne.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

type Issue = 'coupee' | 'appliquee' | 'conflit';

interface Simulation {
  /** Ce que la synchronisation répond aux saisies reçues. */
  synchronisation: Issue;
  readonly statutDeLaDecision?: number;
}

interface Envoi {
  readonly chemin: string;
  readonly corps: unknown;
}

async function simuler(page: Page, simulation: Simulation): Promise<Envoi[]> {
  const envois: Envoi[] = [];
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const chemin = new URL(requete.url()).pathname;
    if (chemin === '/api/terrain/synchronisations') {
      const saisies = ((requete.postDataJSON() ?? {}) as { saisies?: { identifiantClient: string }[] }).saisies ?? [];
      if (saisies.length > 0 && simulation.synchronisation === 'coupee') return route.abort('internetdisconnected');
      const conflit = simulation.synchronisation === 'conflit';
      return route.fulfill(json({ resultats: saisies.map((saisie) => ({
        identifiantClient: saisie.identifiantClient, issue: conflit ? 'EN_CONFLIT' : 'APPLIQUEE', dejaRecue: false,
        motif: conflit ? 'Le service a changé au bureau.' : null, tache: conflit ? DONNEES.tache : null,
      })) }));
    }
    if (chemin.startsWith('/api/terrain/reconciliations/')) {
      if (requete.method() === 'POST') {
        envois.push({ chemin, corps: requete.postDataJSON() });
        return route.fulfill(json({ ...DONNEES.reconciliation, tacheAchevee: true }, simulation.statutDeLaDecision ?? 200));
      }
      return route.fulfill(json(DONNEES.reconciliation));
    }
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((c: string) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (chemin === '/api/taches/compteurs') return route.fulfill(json({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }));
    if (chemin === '/api/echanges') return route.fulfill(json({ discussions: [], nonLus: 0 }));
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

/** Met la confirmation de la visite en file, depuis la tournée. */
async function confirmerLaVisite(page: Page): Promise<void> {
  await page.getByRole('tab', { name: /Ma tournée/ }).click();
  await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click({ timeout: 20_000 });
  await page.getByRole('radio', { name: 'Réalisé' }).click();
  await page.getByRole('button', { name: 'Mettre la confirmation en file' }).click();
}

const temoin = (page: Page, etat: string | RegExp) =>
  page.getByRole('button', { name: typeof etat === 'string' ? `État des envois : ${etat}` : etat });

async function ouvrirLesEnvois(page: Page, etat: string | RegExp): Promise<void> {
  await expect(temoin(page, etat)).toBeVisible({ timeout: 15_000 });
  await temoin(page, etat).click();
  await expect(page.getByRole('heading', { name: 'Envois et hors ligne' })).toBeVisible();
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

test.describe('US-593 — témoin et écran des envois (M10)', () => {
  test('EN-01 : tout est envoyé; l’écran dit le réseau, l’attente, les conflits et ce que garde l’appareil', async ({ page }) => {
    await simuler(page, { synchronisation: 'appliquee' });
    await seConnecter(page);
    await ouvrirLesEnvois(page, 'tout est envoyé');
    await expect(page.getByText('En ligne : vos saisies partent dès qu’elles sont enregistrées.')).toBeVisible();
    await expect(page.getByText('Rien n’attend sur l’appareil.')).toBeVisible();
    await expect(page.getByText('Aucune saisie à trancher.')).toBeVisible();
    await expect(page.getByRole('heading', { name: "Ce que garde l'appareil" })).toBeVisible();
    await expect(page.getByText(/^Effacement le .+, réseau ou non\.$/)).toBeVisible();
    await verifierLEtat(page, 'envois — tout est envoyé');
    await page.getByRole('button', { name: 'Retour' }).click();
    await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible();
  });

  test('EN-02 : une saisie attend, le témoin le dit, « Réessayer maintenant » l’envoie', async ({ page }) => {
    const simulation: Simulation = { synchronisation: 'coupee' };
    await simuler(page, simulation);
    await seConnecter(page);
    await confirmerLaVisite(page);
    await ouvrirLesEnvois(page, '1 saisie en attente');
    await expect(page.getByRole('heading', { name: "En attente sur l'appareil (1)" })).toBeVisible();
    await expect(page.getByText('Tremblay, Louise, 2026-11-20 09:00')).toBeVisible();
    await verifierLEtat(page, 'envois — en attente');
    simulation.synchronisation = 'appliquee';
    await page.getByRole('button', { name: 'Réessayer maintenant' }).click();
    await expect(page.getByText(/^Synchronisation terminée : 1 envoyée/)).toBeVisible();
    await expect(page.getByText('Rien n’attend sur l’appareil.')).toBeVisible();
  });

  test('EN-03 : un conflit se lit côte à côte; « Garder la mienne » l’applique sous la version lue', async ({ page }) => {
    const envois = await simuler(page, { synchronisation: 'conflit' });
    await seConnecter(page);
    await confirmerLaVisite(page);
    await ouvrirLesEnvois(page, /^État des envois : 1 à trancher/);
    await expect(page.getByText(/Le bureau a modifié la même visite pendant votre saisie/)).toBeVisible();
    await page.getByRole('button', { name: /^Voir le conflit : / }).click();
    await expect(page.getByText('Votre saisie', { exact: true })).toBeVisible();
    await expect(page.getByText('Statut : Reporté')).toBeVisible();
    await verifierLEtat(page, 'envois — conflit ouvert');
    await page.getByRole('button', { name: 'Garder la mienne' }).click();
    await expect(page.getByText('Décision consignée.')).toBeVisible();
    await expect(page.getByText('Aucune saisie à trancher.')).toBeVisible();
    expect(envois).toEqual([{ chemin: `/api/terrain/reconciliations/${DONNEES.tache}/application`, corps: { versionLue: 3 } }]);
  });

  test('EN-04 : écarter sa saisie exige un motif, transmis au serveur', async ({ page }) => {
    const envois = await simuler(page, { synchronisation: 'conflit' });
    await seConnecter(page);
    await confirmerLaVisite(page);
    await ouvrirLesEnvois(page, /^État des envois : 1 à trancher/);
    await page.getByRole('button', { name: /^Voir le conflit : / }).click();
    await page.getByRole('button', { name: 'Écarter ma saisie' }).click();
    await expect(page.getByText(/Dites pourquoi vous écartez votre saisie/)).toBeVisible();
    await verifierLEtat(page, 'envois — écart sans motif');
    expect(envois).toEqual([]);
    await page.getByLabel("Motif de l'écart (exigé)").fill(DONNEES.motifDEcart);
    await page.getByRole('button', { name: 'Écarter ma saisie' }).click();
    await expect(page.getByText('Décision consignée.')).toBeVisible();
    expect(envois).toEqual([{ chemin: `/api/terrain/reconciliations/${DONNEES.tache}/ecart`, corps: { motif: DONNEES.motifDEcart } }]);
    await expect(page.getByRole('heading', { name: 'Refusées par le serveur (1)' })).toBeVisible();
    await expect(page.getByText(`Écartée : ${DONNEES.motifDEcart}`)).toBeVisible();
  });

  test('EN-05 : la visite a encore changé — rien n’est consigné, la personne relit', async ({ page }) => {
    await simuler(page, { synchronisation: 'conflit', statutDeLaDecision: 409 });
    await seConnecter(page);
    await confirmerLaVisite(page);
    await ouvrirLesEnvois(page, /^État des envois : 1 à trancher/);
    await page.getByRole('button', { name: /^Voir le conflit : / }).click();
    await page.getByRole('button', { name: 'Garder la mienne' }).click();
    await expect(page.getByText(/relisez le conflit avant de décider/)).toBeVisible();
    await expect(page.getByRole('heading', { name: 'À trancher (1)' })).toBeVisible();
  });

  test('EN-06 : hors ligne, le témoin et l’écran le disent', async ({ page, context }) => {
    await simuler(page, { synchronisation: 'appliquee' });
    await seConnecter(page);
    await context.setOffline(true);
    await ouvrirLesEnvois(page, 'hors ligne, rien en attente');
    await expect(page.getByText('Hors ligne : la tournée reste lisible et vos saisies se gardent sur l’appareil.'))
      .toBeVisible();
    await verifierLEtat(page, 'envois — hors ligne');
    await context.setOffline(false);
  });

  test('EN-07 : couché, l’écran des envois reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page, { synchronisation: 'conflit' });
    await seConnecter(page);
    await confirmerLaVisite(page);
    await ouvrirLesEnvois(page, /^État des envois : 1 à trancher/);
    await page.getByRole('button', { name: /^Voir le conflit : / }).click();
    await verifierLEtat(page, 'envois — paysage');
  });
});
