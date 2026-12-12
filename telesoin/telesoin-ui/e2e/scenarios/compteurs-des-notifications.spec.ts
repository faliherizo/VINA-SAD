import { BrowserContext, Page, Route, expect, test } from '@playwright/test';

import DONNEES from '../donnees/compteurs-des-notifications.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { simulerLesEchanges } from '../librairie/echanges-simules';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-632 — compteurs des notifications justes à chaque geste (compteurs-des-notifications.cas.md).
 *
 * <p>Le serveur simulé tient un état unique, partagé par les onglets d'un même scénario : une tâche ouverte dans un
 * onglet l'est pour la personne, et l'autre onglet le relit du même état — comme du vrai serveur.
 */

type Tache = (typeof DONNEES.taches)[number];
type Message = (typeof DONNEES.messages)[number];

interface Etat {
  taches: Tache[];
  messages: Message[];
  readonly consultations: string[];
  readonly lectures: string[];
  /** Total annoncé par la file, pour faire paraître la pagination (CN-T6). */
  totalDeLaFile: number | null;
}

function nouvelEtat(): Etat {
  return {
    taches: DONNEES.taches.map((tache) => ({ ...tache })),
    messages: DONNEES.messages.map((message) => ({ ...message })),
    consultations: [],
    lectures: [],
    totalDeLaFile: null,
  };
}

const ouvertes = (etat: Etat) => etat.taches.filter((tache) => tache.etat === 'A_FAIRE' || tache.etat === 'EN_COURS');

/** Les tâches, leurs compteurs et leurs consultations, servis de l'état partagé. */
async function simulerLesTaches(page: Page, etat: Etat): Promise<void> {
  await page.route(/\/api\/taches(\/[^?]*)?(\?.*)?$/, async (route: Route) => {
    const requete = route.request();
    const chemin = new URL(requete.url()).pathname.replace(/^.*\/api\/taches/, '');
    if (chemin === '/compteurs') {
      await route.fulfill({ json: { ouvertes: ouvertes(etat).length, enRetard: 0, faitesTrenteJours: 0,
        aVoir: ouvertes(etat).filter((tache) => tache.aVoir).length } });
      return;
    }
    const consultation = /^\/([^/]+)\/consultation$/.exec(chemin);
    if (consultation && requete.method() === 'POST') {
      etat.consultations.push(consultation[1]);
      etat.taches = etat.taches.map((tache) => (tache.identifiant === consultation[1] ? { ...tache, aVoir: false } : tache));
      await route.fulfill({ status: 204 });
      return;
    }
    if (chemin === '' && requete.method() === 'POST') {
      // Créée par elle-même : jamais « à voir » pour son auteure.
      const saisie = requete.postDataJSON() as { libelle: string };
      etat.taches.push({ ...DONNEES.tacheArrivee, identifiant: `c0000632-0000-4000-8000-0000000000${10 + etat.taches.length}`,
        libelle: saisie.libelle, creePar: DONNEES.intervenante, aVoir: false });
      await route.fulfill({ status: 201, json: { identifiant: 'nouvelle', message: 'Tâche ouverte.' } });
      return;
    }
    if (chemin === '' && requete.method() === 'GET') {
      const elements = ouvertes(etat);
      await route.fulfill({ json: { elements, numeroPage: Number(new URL(requete.url()).searchParams.get('page') ?? 0),
        taillePage: 10, total: etat.totalDeLaFile ?? elements.length } });
      return;
    }
    await route.fallback();
  });
}

/** La messagerie avec l'usager, servie de l'état partagé : la lecture lève le drapeau, le compte relit. */
async function simulerLaMessagerie(page: Page, etat: Etat): Promise<void> {
  await page.route('**/api/communication/usagers/*/messages**', async (route) => {
    if (route.request().method() !== 'GET') {
      await route.fallback();
      return;
    }
    await route.fulfill({ json: { elements: etat.messages, numeroPage: 0, taillePage: 20, total: etat.messages.length } });
  });
  await page.route('**/api/communication/messages/*/lecture', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2)!;
    etat.lectures.push(identifiant);
    etat.messages = etat.messages.map((message) => (message.identifiant === identifiant ? { ...message, lu: true } : message));
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/communication/mes-conversations', async (route) => {
    const nonLus = etat.messages.filter((message) => !message.lu && message.auteur !== DONNEES.intervenante).length;
    const dernier = etat.messages.at(-1)!;
    await route.fulfill({
      json: {
        messagesNonLus: nonLus,
        conversationsAvecDuNonLu: nonLus > 0 ? 1 : 0,
        conversations: [{ usager: DONNEES.usager, nomAffichage: DONNEES.nomUsager, messagesNonLus: nonLus,
          dernierMessageA: dernier.envoyeA, dernierAuteur: dernier.auteur, nomDernierAuteur: dernier.nomAuteur,
          apercu: dernier.contenu }],
      },
    });
  });
}

/** Un onglet de la personne, sur l'état partagé du scénario. */
async function ouvrirUnOnglet(contexte: BrowserContext, etat: Etat, compte: NomDeCompte = 'intervenant'): Promise<Page> {
  const page = await contexte.newPage();
  await seConnecter(page, compte);
  await simulerLApi(page);
  await simulerLesTaches(page, etat);
  await simulerLaMessagerie(page, etat);
  return page;
}

const accesTaches = (page: Page, nom: string) => page.getByRole('link', { name: nom });
const accesMessages = (page: Page, nom: string) => page.getByRole('link', { name: nom });

/** Les contrôles de chaque état : accessibilité, débordement, recouvrement, et le compte publié dans une région. */
async function verifierLEtat(page: Page, ecran: string, annonce: string): Promise<void> {
  await expect(page.getByRole('status').filter({ hasText: annonce })).toHaveCount(1);
  await verifierLAccessibilite(page, ecran);
  await verifierAucunDebordement(page, ecran);
  await verifierAucunRecouvrementGeneral(page, ecran);
}

async function ouvrirLHistorique(page: Page, libelle: string): Promise<void> {
  await page.getByRole('button', { name: `Historique — ${libelle}` }).click();
  const dialogue = page.getByRole('dialog', { name: 'Historique de la tâche' });
  await expect(dialogue).toBeVisible();
  await dialogue.getByRole('button', { name: /Fermer/ }).first().click();
  await expect(dialogue).toBeHidden();
}

test.describe('US-632 — la pastille « Tâches » tombe à l’ouverture, monte à l’arrivée', () => {
  test('CN-T1 à CN-T3 — ouvrir une tâche à voir la retire du compte, sans recharger; une tâche vue ne renvoie rien',
    async ({ context }) => {
      const etat = nouvelEtat();
      const page = await ouvrirUnOnglet(context, etat);
      await page.goto('/taches');

      await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible();
      await expect(accesTaches(page, DONNEES.indicateursTaches.deux).locator('.taches__compte')).toHaveText('2');
      await expect(page.getByText(DONNEES.mentionAVoir)).toHaveCount(2);
      await verifierLEtat(page, 'Tâches — deux à voir', DONNEES.indicateursTaches.deux);

      await ouvrirLHistorique(page, DONNEES.taches[0].libelle);
      await expect(accesTaches(page, DONNEES.indicateursTaches.une)).toBeVisible({ timeout: 5_000 });
      await expect(page.getByText(DONNEES.mentionAVoir)).toHaveCount(1);
      expect(etat.consultations).toEqual([DONNEES.taches[0].identifiant]);
      await verifierLEtat(page, 'Tâches — une à voir', DONNEES.indicateursTaches.une);

      // CN-T2 : rouvrir la même tâche, CN-T3 : ouvrir une tâche déjà vue — rien ne part, rien ne bouge.
      await ouvrirLHistorique(page, DONNEES.taches[0].libelle);
      await ouvrirLHistorique(page, DONNEES.taches[2].libelle);
      await page.waitForTimeout(500);
      expect(etat.consultations).toEqual([DONNEES.taches[0].identifiant]);
      await expect(accesTaches(page, DONNEES.indicateursTaches.une)).toBeVisible();
    });

  test('CN-T4 — une tâche confiée par une autre personne fait monter la pastille au relevé suivant', async ({ context }) => {
    const etat = nouvelEtat();
    etat.taches = etat.taches.map((tache, rang) => ({ ...tache, aVoir: rang === 0 }));
    const page = await ouvrirUnOnglet(context, etat);
    await page.clock.install();
    await page.goto('/accueil');
    await expect(accesTaches(page, DONNEES.indicateursTaches.une)).toBeVisible();

    etat.taches.push({ ...DONNEES.tacheArrivee });
    await page.clock.fastForward('01:05');

    await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible({ timeout: 5_000 });
    await verifierLEtat(page, 'Accueil — tâche arrivée', DONNEES.indicateursTaches.deux);
  });

  test('CN-T5 — ouverte dans un onglet, la tâche quitte aussitôt la pastille de l’autre', async ({ context }) => {
    const etat = nouvelEtat();
    const a = await ouvrirUnOnglet(context, etat);
    const b = await ouvrirUnOnglet(context, etat);
    await b.goto('/accueil');
    await a.goto('/taches');
    await expect(accesTaches(b, DONNEES.indicateursTaches.deux)).toBeVisible();

    await ouvrirLHistorique(a, DONNEES.taches[1].libelle);

    // Sans recharger B, et bien avant son relevé d'une minute.
    await expect(accesTaches(b, DONNEES.indicateursTaches.une)).toBeVisible({ timeout: 5_000 });
    await verifierLEtat(b, 'Second onglet — après l’ouverture dans le premier', DONNEES.indicateursTaches.une);
  });

  test('CN-T6, CN-T7 — filtres et pages ne changent pas le compte; sa propre tâche n’est pas à voir', async ({ context }) => {
    const etat = nouvelEtat();
    etat.totalDeLaFile = 12;
    const page = await ouvrirUnOnglet(context, etat);
    await page.goto('/taches');
    await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible();

    await page.getByRole('button', { name: 'Toutes', exact: true }).click();
    await page.getByRole('button', { name: 'En retard seulement' }).click();
    await page.getByRole('button', { name: /Suivante/ }).first().click();
    await page.waitForTimeout(500);
    await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible();

    await page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }).click();
    await page.getByRole('searchbox', { name: /^Usager/ }).fill('11111111');
    await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('button').first().click();
    await page.getByLabel("Ce qu'il y a à faire").fill(DONNEES.tacheCreeeParMoi.libelle);
    await page.getByLabel('Échéance').fill(DONNEES.tacheCreeeParMoi.echeance);
    await page.getByRole('button', { name: 'Ouvrir la tâche', exact: true }).click();
    await page.waitForTimeout(500);
    await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible();
    await verifierLEtat(page, 'Tâches — après filtres, page et création', DONNEES.indicateursTaches.deux);
  });

  test('CN-T8 — le pilote tient sa propre pastille', async ({ context }) => {
    const etat = nouvelEtat();
    const page = await ouvrirUnOnglet(context, etat, 'pilote');
    await page.goto('/taches');
    await expect(accesTaches(page, DONNEES.indicateursTaches.deux)).toBeVisible();

    await ouvrirLHistorique(page, DONNEES.taches[0].libelle);

    await expect(accesTaches(page, DONNEES.indicateursTaches.une)).toBeVisible({ timeout: 5_000 });
    await verifierLEtat(page, 'Tâches du pilote — une à voir', DONNEES.indicateursTaches.une);
  });
});

test.describe('US-632 — la pastille « Messages » suit la lecture et l’arrivée, d’un onglet à l’autre', () => {
  test('CN-M1 — lire le fil fait tomber le compte; son propre message ne compte jamais', async ({ context }) => {
    const etat = nouvelEtat();
    const page = await ouvrirUnOnglet(context, etat);
    await page.goto('/messagerie');
    await expect(accesMessages(page, DONNEES.indicateursMessages.un)).toBeVisible();
    await verifierLEtat(page, 'Messagerie — un non lu', DONNEES.indicateursMessages.un);

    await page.locator('ts-messagerie .fil').filter({ hasText: DONNEES.nomUsager }).first().click();
    await expect(page.getByText(DONNEES.messages[0].contenu)).toBeVisible();

    await expect(accesMessages(page, DONNEES.indicateursMessages.aucun)).toBeVisible({ timeout: 5_000 });
    expect(etat.lectures).toEqual([DONNEES.messages[0].identifiant]);
    await verifierLEtat(page, 'Messagerie — fil lu', DONNEES.indicateursMessages.aucun);
  });

  test('CN-M2 — un message de l’usager fait monter la pastille au relevé suivant', async ({ context }) => {
    const etat = nouvelEtat();
    etat.messages = etat.messages.map((message) => ({ ...message, lu: true }));
    const page = await ouvrirUnOnglet(context, etat);
    await page.clock.install();
    await page.goto('/accueil');
    await expect(accesMessages(page, DONNEES.indicateursMessages.aucun)).toBeVisible();

    etat.messages.push({ ...DONNEES.messageArrive });
    await page.clock.fastForward('01:05');

    await expect(accesMessages(page, DONNEES.indicateursMessages.un)).toBeVisible({ timeout: 5_000 });
    await verifierLEtat(page, 'Accueil — message arrivé', DONNEES.indicateursMessages.un);
  });

  test('CN-M3 — lu dans un onglet, le fil quitte aussitôt la pastille de l’autre', async ({ context }) => {
    const etat = nouvelEtat();
    const a = await ouvrirUnOnglet(context, etat);
    const b = await ouvrirUnOnglet(context, etat);
    await b.goto('/accueil');
    await a.goto('/messagerie');
    await expect(accesMessages(b, DONNEES.indicateursMessages.un)).toBeVisible();

    await a.locator('ts-messagerie .fil').filter({ hasText: DONNEES.nomUsager }).first().click();
    await expect(accesMessages(a, DONNEES.indicateursMessages.aucun)).toBeVisible({ timeout: 5_000 });

    await expect(accesMessages(b, DONNEES.indicateursMessages.aucun)).toBeVisible({ timeout: 5_000 });
  });

  test('CN-M4 — lu sur un autre appareil, le compte est juste au retour sur l’onglet', async ({ context }) => {
    const etat = nouvelEtat();
    const page = await ouvrirUnOnglet(context, etat);
    await page.goto('/accueil');
    await expect(accesMessages(page, DONNEES.indicateursMessages.un)).toBeVisible();

    // L'autre appareil lit le fil : seul le serveur le sait.
    etat.messages = etat.messages.map((message) => ({ ...message, lu: true }));
    await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')));

    await expect(accesMessages(page, DONNEES.indicateursMessages.aucun)).toBeVisible({ timeout: 5_000 });
  });

  test('CN-E1 — ouvrir une discussion entre intervenants fait tomber le compte réuni', async ({ context }) => {
    const etat = nouvelEtat();
    etat.messages = etat.messages.map((message) => ({ ...message, lu: true }));
    const page = await ouvrirUnOnglet(context, etat);
    await simulerLesEchanges(page);
    await page.goto('/echanges');
    await expect(accesMessages(page, DONNEES.indicateursMessages.deux)).toBeVisible();
    await verifierLEtat(page, 'Échanges — deux non lus', DONNEES.indicateursMessages.deux);

    await page.getByRole('button', { name: new RegExp(DONNEES.echanges.discussion) }).first().click();

    await expect(accesMessages(page, DONNEES.indicateursMessages.aucun)).toBeVisible({ timeout: 5_000 });
    await verifierLEtat(page, 'Échanges — discussion lue', DONNEES.indicateursMessages.aucun);
  });
});
