import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-632 — les compteurs du téléphone tombent à l'ouverture, sans attendre le relevé suivant.
 *
 * <p>Cas : `e2e/scenarios/compteurs-des-notifications.cas.md` (CM-I1, CM-U1, CM-P1); données :
 * `e2e/donnees/compteurs-des-notifications.json` (bloc `mobile`). Rendu web d'Expo à la taille d'un téléphone,
 * serveur simulé dont l'état change sous l'effet des requêtes reçues.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, '../donnees/compteurs-des-notifications.json'), 'utf8')).mobile;
const ECRANS = JSON.parse(readFileSync(join(__dirname, 'donnees/etats-des-ecrans-mobiles.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const ONGLETS_USAGER = ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];
const ONGLETS_INTERVENANTE = ['journee', 'tournee', 'taches-intervenante', 'compte'];

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

interface Message {
  readonly identifiant: string;
  readonly auteur: string;
  lu: boolean;
}

interface TacheDecrite {
  readonly identifiant: string;
  readonly etat: string;
  readonly decalageEnJours: number;
  readonly heure: string;
  aVoir?: boolean;
}

function echeance(jours: number, heure: string): string {
  const [h, m] = heure.split(':').map(Number);
  const date = new Date();
  date.setDate(date.getDate() + jours);
  date.setHours(h ?? 0, m ?? 0, 0, 0);
  return date.toISOString();
}

/** Le serveur de l'intervenante : la consultation retire la tâche des « à voir », comme le serveur réel. */
async function simulerLIntervenante(page: Page, consultations: string[]): Promise<void> {
  const taches: TacheDecrite[] = DONNEES.intervenante.taches.map((tache: TacheDecrite) => ({ ...tache }));
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = url.pathname;
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(ONGLETS_INTERVENANTE.map((c) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (chemin.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    const consultation = /^\/api\/taches\/([^/]+)\/consultation$/.exec(chemin);
    if (consultation && requete.method() === 'POST') {
      consultations.push(consultation[1] ?? '');
      taches.forEach((tache) => { if (tache.identifiant === consultation[1]) tache.aVoir = false; });
      return route.fulfill({ status: 204 });
    }
    if (chemin === '/api/taches') {
      const etat = url.searchParams.get('etat');
      const elements = taches.filter((tache) => tache.etat === etat)
        .map(({ decalageEnJours, heure, ...tache }) => ({ ...tache, echeance: echeance(decalageEnJours, heure) }));
      return route.fulfill(json({ elements, page: 0 }));
    }
    return route.fulfill(json([]));
  });
}

/** Le serveur de l'usager ou du proche : un seul drapeau « lu » par message, levé par la lecture. */
async function simulerLaPersonne(page: Page, session: unknown, messages: Message[], lectures: string[]): Promise<void> {
  await page.route('**/api/**', async (route) => {
    const requete = route.request();
    const url = requete.url();
    if (url.includes('/api/navigation')) return route.fulfill(json(ONGLETS_USAGER.map((c) => ({ chemin: c, module: 'simule' }))));
    if (url.includes('/api/session')) return route.fulfill(json(session));
    if (url.includes('/mes-acces')) return route.fulfill(json(ECRANS.proche.acces));
    const lecture = /\/messages\/([^/]+)\/lecture$/.exec(url);
    if (lecture && requete.method() === 'POST') {
      lectures.push(lecture[1] ?? '');
      messages.forEach((message) => { if (message.identifiant === lecture[1]) message.lu = true; });
      return route.fulfill(json({}));
    }
    if (url.includes('/messages') && requete.method() === 'GET') {
      return route.fulfill(json({ elements: messages, page: 0, taille: 50, total: messages.length }));
    }
    if (url.includes('/consentement-aide')) return route.fulfill(json({}, 403));
    if (url.endsWith('/sante')) return route.fulfill(json(ECRANS.usager.sante));
    if (url.includes('/questions-de-recuperation')) return route.fulfill(json({ definies: false, nombre: 0 }));
    if (/\/api\/espace-usager\/[^/?]+$/.test(url)) return route.fulfill(json(ECRANS.usager.espace));
    return route.fulfill(json([]));
  });
}

async function seConnecter(page: Page, identifiant: string): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill(identifiant);
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
}

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-632 — les compteurs du téléphone suivent l’ouverture', () => {
  test('CM-I1 : ouvrir une tâche à voir la retire du compte de « Ma journée »', async ({ page }) => {
    const consultations: string[] = [];
    await simulerLIntervenante(page, consultations);
    await seConnecter(page, 'inf.roy');
    const avant = page.getByLabel(`Tâches : ${DONNEES.intervenante.avant}`);
    await expect(avant).toBeVisible({ timeout: 20_000 });
    await verifierLEtat(page, 'journée — deux tâches à voir');

    await page.getByRole('tab', { name: /Mes tâches/ }).click();
    const premiere = DONNEES.intervenante.taches[0];
    await expect(page.getByText('À voir — jamais ouverte')).toHaveCount(2);
    await page.getByRole('button', { name: `Changer l'état : ${premiere.libelle}` }).click();
    await expect(page.getByText('À voir — jamais ouverte')).toHaveCount(1);
    expect(consultations).toEqual([premiere.identifiant]);
    await verifierLEtat(page, 'mes tâches — une tâche ouverte');

    await page.getByRole('tab', { name: /Ma journée/ }).click();
    await expect(page.getByLabel(`Tâches : ${DONNEES.intervenante.apres}`)).toBeVisible();
    await verifierLEtat(page, 'journée — une tâche à voir');
  });

  test('CM-U1 : l’usager ouvre « Messages » — ceux de l’équipe sont lus, le sien jamais, l’onglet tombe aussitôt',
    async ({ page }) => {
    const session = ECRANS.usager.session;
    const messages: Message[] = DONNEES.usager.messages.map((message: Message) =>
      ({ ...message, auteur: message.auteur === '__MOI__' ? session.identifiant : message.auteur }));
    const lectures: string[] = [];
    await simulerLaPersonne(page, session, messages, lectures);
    await seConnecter(page, 'louise.tremblay');
    await expect(page.getByRole('tab', { name: /^Messages, 2 en attente/ })).toBeVisible({ timeout: 40_000 });

    await page.getByRole('tab', { name: /^Messages/ }).click();
    await expect.poll(() => [...lectures].sort()).toEqual(['mm-632-1', 'mm-632-2']);
    // Bien avant le relevé de trente secondes.
    await expect(page.getByRole('tab', { name: /^Messages$/ })).toBeVisible({ timeout: 5_000 });
    await expect(page.getByRole('button', { name: /^Marquer comme lu/ })).toHaveCount(0);
    await verifierLEtat(page, 'usager — messages lus à l’ouverture');
  });

  test('CM-P1 : le proche ne lit que les messages de l’équipe; celui de l’usager reste non lu pour elle',
    async ({ page }) => {
    const messages: Message[] = DONNEES.proche.messages.map((message: Message) => ({ ...message }));
    const lectures: string[] = [];
    await simulerLaPersonne(page, ECRANS.proche.session, messages, lectures);
    await seConnecter(page, 'marc.tremblay');
    await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click({ timeout: 20_000 });
    await expect(page.getByRole('tab', { name: /^Messages, 1 en attente/ })).toBeVisible({ timeout: 40_000 });

    await page.getByRole('tab', { name: /^Messages/ }).click();
    await expect.poll(() => lectures).toEqual(['mp-632-1']);
    await expect(page.getByRole('tab', { name: /^Messages$/ })).toBeVisible({ timeout: 5_000 });
    expect(messages.find((message) => message.identifiant === 'mp-632-2')?.lu, 'le message de l’usager reste à l’équipe')
      .toBe(false);
    await verifierLEtat(page, 'proche — message de l’équipe lu');
  });
});
