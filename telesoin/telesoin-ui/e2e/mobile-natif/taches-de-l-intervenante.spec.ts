import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-589 (ADR-0193; Devis 5.6, 5.7) — les tâches de l'intervenante sur le téléphone, maquette M08.
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-taches.md` (TA-01 à TA-12; TA-10 à TA-12 : US-597, hors
 * ligne, Devis 5.6, 6.8, addenda 2 Q10); données :
 * `donnees/taches-de-l-intervenante.json`. Rendu web d'Expo à la taille d'un téléphone, serveur simulé.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/taches-de-l-intervenante.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));
const MOI: string = TOURNEE.session.identifiant;

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

interface TacheDecrite {
  readonly decalageEnJours: number;
  readonly heure: string;
  readonly etat: string;
  readonly [cle: string]: unknown;
}

/** Échéance locale « dans n jours à hh:mm », en instant : le groupement dépend du jour où l'essai s'exécute. */
function dansNJours(jours: number, heure: string): Date {
  const [h, m] = heure.split(':').map(Number);
  const date = new Date();
  date.setDate(date.getDate() + jours);
  date.setHours(h ?? 0, m ?? 0, 0, 0);
  return date;
}

function jourIso(date: Date): string {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

const TACHES = (DONNEES.taches as TacheDecrite[]).map(({ decalageEnJours, heure, ...tache }) =>
  ({ ...tache, echeance: dansNJours(decalageEnJours, heure).toISOString() }));

interface Simulation {
  readonly onglets?: readonly string[];
  readonly taches?: readonly unknown[];
  /** La file répond-elle? Faux : 503, comme un serveur injoignable derrière son mandataire. */
  readonly fileDisponible?: () => boolean;
  /** Refus rendu à une transition. */
  readonly refus?: { readonly statut: number; readonly detail: string };
  /** Réseau coupé (US-597) : la requête des tâches échoue sans réponse, comme en mode avion. */
  readonly reseauCoupe?: () => boolean;
}

interface Envoi {
  readonly adresse: string;
  readonly corps: unknown;
}

/** Serveur simulé; rend les écritures reçues sur `/api/taches`, dans l'ordre. */
async function simuler(page: Page, simulation: Simulation = {}): Promise<Envoi[]> {
  const envois: Envoi[] = [];
  const taches = simulation.taches ?? TACHES;
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    if (url.pathname.startsWith('/api/navigation')) {
      return route.fulfill(json((simulation.onglets ?? DONNEES.onglets).map((chemin: string) => ({ chemin, module: 'simule' }))));
    }
    if (url.pathname.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (url.pathname.startsWith('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (url.pathname.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    // Les compteurs servent la journée (US-590), rendue un instant avant que le serveur dise quels onglets il offre.
    if (url.pathname === '/api/taches/compteurs') return route.fulfill(json({ ouvertes: 3, enRetard: 1, faitesTrenteJours: 0 }));
    if (url.pathname.startsWith('/api/taches')) {
      if (simulation.reseauCoupe?.()) return route.abort('internetdisconnected');
      if (requete.method() === 'POST') {
        envois.push({ adresse: url.pathname, corps: requete.postDataJSON() });
        if (simulation.refus && url.pathname.includes('/transitions/')) {
          return route.fulfill({ status: simulation.refus.statut, contentType: 'application/problem+json',
            body: JSON.stringify({ title: 'Conflit', status: simulation.refus.statut, detail: simulation.refus.detail }) });
        }
        return route.fulfill(json({ identifiant: 't-nouvelle', message: 'Tâche ouverte.' }, 201));
      }
      if (simulation.fileDisponible && !simulation.fileDisponible()) return route.fulfill(json({}, 503));
      expect(url.searchParams.get('assigneA'), 'la file est lue au nom de l’intervenante').toBe(MOI);
      const etat = url.searchParams.get('etat');
      return route.fulfill(json({ elements: taches.filter((t) => (t as { etat: string }).etat === etat), page: 0 }));
    }
    if (url.pathname.startsWith('/api/mon-compte')) return route.fulfill(json({ identifiant: MOI, roles: [] }));
    return route.fulfill(json([]));
  });
  return envois;
}

async function ouvrirMesTaches(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await page.getByRole('tab', { name: /Mes tâches/ }).click({ timeout: 20_000 });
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

/** Changer d'onglet aller-retour : l'écran des tâches se monte de nouveau et relit sa file. */
async function relireMesTaches(page: Page): Promise<void> {
  await page.getByRole('tab', { name: /Ma tournée/ }).click();
  await page.getByRole('tab', { name: /Mes tâches/ }).click();
}

/** Lit la file en ligne, coupe le réseau, relit, puis reporte « Rappeler la pharmacie » hors ligne. */
async function reporterHorsLigne(page: Page, coupe: { valeur: boolean }): Promise<void> {
  await ouvrirMesTaches(page);
  await expect(page.getByText(/^À jour à /)).toBeVisible();
  coupe.valeur = true;
  await relireMesTaches(page);
  await expect(alerte(page, /^Hors ligne : vos tâches telles que lues à /)).toBeVisible();
  await changerLEtat(page, 'Rappeler la pharmacie');
  await page.getByRole('radio', { name: 'Reportée' }).click();
  await page.getByLabel('Motif (exigé)').fill(DONNEES.saisies.motif);
  await page.getByRole('button', { name: "Enregistrer l'état" }).click();
}

const alerte = (page: Page, texte: string | RegExp) => page.getByRole('alert').filter({ hasText: texte });
const changerLEtat = (page: Page, libelle: string) =>
  page.getByRole('button', { name: `Changer l'état : ${libelle}` }).click();

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-589 — « Mes tâches » de l’intervenante (M08)', () => {
  test('TA-01 : la file groupée en retard, aujourd’hui, plus tard', async ({ page }) => {
    await simuler(page);
    await ouvrirMesTaches(page);
    for (const groupe of ['En retard (1)', "Aujourd'hui (1)", 'Plus tard (1)']) {
      await expect(page.getByRole('heading', { name: groupe })).toBeVisible();
    }
    await expect(page.getByText('Rappeler la pharmacie')).toBeVisible();
    await expect(page.getByText(/Tremblay, Louise · échéance aujourd'hui 23 h/)).toBeVisible();
    await expect(page.getByText('État : En cours')).toBeVisible();
    await verifierLEtat(page, 'tâches — file');
  });

  test('TA-02 : sans l’offre du serveur, pas d’onglet « Tâches »', async ({ page }) => {
    await simuler(page, { onglets: ['tournee', 'compte'] });
    await page.goto('/');
    await page.getByLabel('Votre identifiant').fill('inf.roy');
    await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Me connecter' }).click();
    await expect(page.getByRole('tab', { name: /Ma tournée/ })).toBeVisible({ timeout: 20_000 });
    await expect(page.getByRole('tab', { name: /Mes tâches/ })).toHaveCount(0);
  });

  test('TA-03 et TA-04 : les états du serveur; le motif exigé est demandé, puis seul envoyé', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirMesTaches(page);
    await changerLEtat(page, 'Rappeler la pharmacie');
    const proposes = await page.getByRole('radio').evaluateAll((radios) => radios.map((r) => r.getAttribute('aria-label')));
    expect(proposes).toEqual(['Réalisée', 'Reportée']);

    await page.getByRole('radio', { name: 'Reportée' }).click();
    await page.getByRole('button', { name: "Enregistrer l'état" }).click();
    await expect(alerte(page, 'Indiquez le motif')).toBeVisible();
    expect(envois).toEqual([]);
    await verifierLEtat(page, 'tâches — motif manquant');

    await page.getByLabel('Motif (exigé)').fill(DONNEES.saisies.motif);
    await page.getByRole('button', { name: "Enregistrer l'état" }).click();
    await expect(page.getByText('État enregistré.')).toBeVisible();
    expect(envois).toEqual([{ adresse: '/api/taches/t-retard/transitions/reporter', corps: { motif: DONNEES.saisies.motif } }]);
  });

  test('TA-05 : achever la tâche demande ce qui a été fait; la durée en chiffres', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirMesTaches(page);
    await changerLEtat(page, 'Commander le matériel de plaie');
    await page.getByRole('radio', { name: 'Réalisée' }).click();
    await page.getByLabel('Ce qui a été fait (exigé)').fill(DONNEES.saisies.constat);
    await page.getByLabel('Durée en minutes (facultatif)').fill(DONNEES.saisies.dureeInvalide);
    await page.getByRole('button', { name: "Enregistrer l'état" }).click();
    await expect(alerte(page, 'Saisissez la durée en minutes')).toBeVisible();
    await verifierLEtat(page, 'tâches — durée invalide');

    await page.getByLabel('Durée en minutes (facultatif)').fill(DONNEES.saisies.duree);
    await page.getByRole('button', { name: "Enregistrer l'état" }).click();
    await expect(page.getByText('État enregistré.')).toBeVisible();
    expect(envois).toEqual([{
      adresse: '/api/taches/t-jour/transitions/realiser',
      corps: { realisation: { constat: DONNEES.saisies.constat, dureeEnMinutes: Number(DONNEES.saisies.duree) } },
    }]);
  });

  test('TA-06 : le refus du serveur est dit tel quel, la saisie reste', async ({ page }) => {
    await simuler(page, { refus: DONNEES.refus });
    await ouvrirMesTaches(page);
    await changerLEtat(page, 'Rappeler la pharmacie');
    await page.getByRole('radio', { name: 'Reportée' }).click();
    await page.getByLabel('Motif (exigé)').fill(DONNEES.saisies.motif);
    await page.getByRole('button', { name: "Enregistrer l'état" }).click();
    await expect(alerte(page, DONNEES.refus.detail)).toBeVisible();
    await expect(page.getByLabel('Motif (exigé)')).toHaveValue(DONNEES.saisies.motif);
    await verifierLEtat(page, 'tâches — refus du serveur');
  });

  test('TA-03 : une tâche sans transition le dit', async ({ page }) => {
    await simuler(page);
    await ouvrirMesTaches(page);
    await changerLEtat(page, 'Réévaluer le risque de chute');
    await expect(page.getByText("Aucun changement d'état n'est permis pour cette tâche.")).toBeVisible();
  });

  test('TA-07 : serveur injoignable, puis « Réessayer »', async ({ page }) => {
    let disponible = false;
    await simuler(page, { fileDisponible: () => disponible });
    await ouvrirMesTaches(page);
    await expect(alerte(page, "Vos tâches n'ont pas pu être lues.")).toBeVisible();
    await verifierLEtat(page, 'tâches — serveur injoignable');
    disponible = true;
    await page.getByRole('button', { name: 'Réessayer' }).click();
    await expect(page.getByRole('heading', { name: 'En retard (1)' })).toBeVisible();
  });

  test('TA-08 : aucune tâche ouverte', async ({ page }) => {
    await simuler(page, { taches: [] });
    await ouvrirMesTaches(page);
    await expect(page.getByText('Aucune tâche ouverte à votre nom.')).toBeVisible();
    await verifierLEtat(page, 'tâches — vide');
  });

  test('TA-09 : une tâche ponctuelle, assignée à soi, pour une personne de sa tournée', async ({ page }) => {
    const envois = await simuler(page);
    await ouvrirMesTaches(page);
    await page.getByRole('button', { name: 'Ajouter une tâche' }).click();
    await page.getByRole('button', { name: 'Ajouter la tâche' }).click();
    await expect(alerte(page, 'Choisissez la personne concernée.')).toBeVisible();
    await verifierLEtat(page, 'tâches — ajout incomplet');

    const jour = dansNJours(DONNEES.saisies.nouvelle.decalageEnJours, '17:00');
    await page.getByRole('radio', { name: 'Tremblay, Louise' }).click();
    await page.getByLabel('Ce qu’il faut faire').fill(DONNEES.saisies.nouvelle.libelle);
    await page.getByLabel('Échéance (AAAA-MM-JJ)').fill(jourIso(jour));
    await page.getByRole('button', { name: 'Ajouter la tâche' }).click();
    await expect(page.getByText('Tâche ajoutée.')).toBeVisible();
    expect(envois).toEqual([{
      adresse: '/api/taches',
      corps: { usager: 'u-1', libelle: DONNEES.saisies.nouvelle.libelle, echeance: jour.toISOString(), assigneA: MOI },
    }]);
  });

  test('TA-01 : couché, la file reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page);
    await ouvrirMesTaches(page);
    await expect(page.getByRole('heading', { name: 'En retard (1)' })).toBeVisible();
    await verifierLEtat(page, 'tâches — paysage');
  });

  test('TA-10 : hors ligne, la dernière lecture se consulte et un changement se garde', async ({ page }) => {
    const coupe = { valeur: false };
    const envois = await simuler(page, { reseauCoupe: () => coupe.valeur });
    await reporterHorsLigne(page, coupe);
    await expect(page.getByText('Changement gardé sur l’appareil : il partira au retour du réseau.')).toBeVisible();
    await expect(page.getByText('En attente d’envoi : Reportée')).toBeVisible();
    await expect(page.getByRole('heading', { name: "Aujourd'hui (1)" })).toBeVisible();
    expect(envois).toEqual([]);
    await verifierLEtat(page, 'tâches — hors ligne, changement gardé');

    await changerLEtat(page, 'Rappeler la pharmacie');
    await expect(page.getByText("Aucun changement d'état n'est permis pour cette tâche.")).toBeVisible();
  });

  test('TA-11 : au retour du réseau, le changement part une fois, dans l’ordre', async ({ page }) => {
    const coupe = { valeur: false };
    const envois = await simuler(page, { reseauCoupe: () => coupe.valeur });
    await reporterHorsLigne(page, coupe);
    await expect(page.getByText('En attente d’envoi : Reportée')).toBeVisible();
    coupe.valeur = false;
    await relireMesTaches(page);
    await expect(page.getByText('1 changement fait hors ligne a été envoyé.')).toBeVisible();
    await expect(page.getByText(/^À jour à /)).toBeVisible();
    await expect(page.getByText('En attente d’envoi : Reportée')).toHaveCount(0);
    expect(envois).toEqual([{ adresse: '/api/taches/t-retard/transitions/reporter', corps: { motif: DONNEES.saisies.motif } }]);
    await verifierLEtat(page, 'tâches — changement envoyé au retour du réseau');

    await relireMesTaches(page);
    await expect(page.getByText(/^À jour à /)).toBeVisible();
    expect(envois, 'rien n’est renvoyé').toHaveLength(1);
  });

  test('TA-12 : au retour du réseau, un changement refusé est dit, non renvoyé', async ({ page }) => {
    const coupe = { valeur: false };
    const envois = await simuler(page, { reseauCoupe: () => coupe.valeur, refus: DONNEES.refus });
    await reporterHorsLigne(page, coupe);
    await expect(page.getByText('En attente d’envoi : Reportée')).toBeVisible();
    coupe.valeur = false;
    await relireMesTaches(page);
    await expect(alerte(page, 'Refusé par le serveur : « Reportée » pour « Rappeler la pharmacie ».')).toBeVisible();
    await expect(page.getByText('En attente d’envoi : Reportée')).toHaveCount(0);
    await verifierLEtat(page, 'tâches — changement refusé au retour du réseau');

    await relireMesTaches(page);
    await expect(page.getByText(/^À jour à /)).toBeVisible();
    expect(envois, 'le refusé n’est pas renvoyé').toHaveLength(1);
  });
});
