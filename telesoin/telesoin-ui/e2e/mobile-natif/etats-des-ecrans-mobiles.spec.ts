import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { BrowserContext, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * États des écrans mobiles que la maquette exigeait et que l'application ne gérait pas (US-552, US-553, ADR-0149).
 *
 * <p>Cas : `telesoin-mobile/src/local/essais/cas-d-essai-ecrans-mobiles.md`; maquettes :
 * `docs/XX977349-261102/analyse/04_maquettes/mobile/`. Rendu web d'Expo, serveur simulé : la boîte de chaque élément
 * y est calculée par le même moteur (Yoga) que sur l'appareil; TalkBack et VoiceOver restent à éprouver sur appareil.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/etats-des-ecrans-mobiles.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

const ONGLETS_USAGER = ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];

const COMPTE = {
  identifiant: 'compte', nomAffichage: 'Compte', etablissement: 'Capitale-Nationale', estUnUsager: true,
  estUnProfessionnel: false, roles: [], equipes: [], accesAccordes: [],
};

interface Simulation {
  readonly session: unknown;
  readonly onglets: readonly string[];
  /** Le fil répond-il? Faux : 503, comme un serveur injoignable derrière son mandataire. */
  readonly filDisponible?: boolean;
  /** La liste des personnes accompagnées répond-elle? */
  readonly accesDisponibles?: boolean;
  /** L'accusé de lecture d'une fiche passe-t-il? */
  readonly accuseDisponible?: boolean;
  /** La lecture d'un message passe-t-elle? Faux : 503 — le message reste à lire (US-632). */
  readonly lectureDisponible?: boolean;
}

/** Serveur simulé; rend la liste des espaces d'usager lus, dans l'ordre. */
async function simuler(page: Page, simulation: Simulation): Promise<string[]> {
  const espacesLus: string[] = [];
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(simulation.onglets.map((chemin) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(simulation.session));
    if (url.includes('/api/terrain/tournee')) return route.fulfill(json(TOURNEE.tournee));
    if (url.includes('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    if (url.includes('/mes-acces')) {
      return simulation.accesDisponibles === false ? route.fulfill(json({}, 503)) : route.fulfill(json(DONNEES.proche.acces));
    }
    if (url.includes('/messages')) {
      if (simulation.filDisponible === false) return route.fulfill(json({}, 503));
      if (route.request().method() === 'GET') {
        return route.fulfill(json({ elements: DONNEES.usager.messages, page: 0, taille: 50, total: 2 }));
      }
      if (url.endsWith('/lecture') && simulation.lectureDisponible === false) return route.fulfill(json({}, 503));
      return route.fulfill(json({}));
    }
    if (url.includes('/mesures')) return route.fulfill(json({}, 201));
    if (url.includes('/lecture')) {
      return simulation.accuseDisponible === false ? route.fulfill(json({}, 503)) : route.fulfill(json({}));
    }
    if (url.includes('/remises')) return route.fulfill(json(DONNEES.usager.fiches));
    // Le choix sur l'aide automatisée est à la personne suivie : le serveur réel refuse le proche (403).
    if (url.includes('/consentement-aide')) return route.fulfill(json({}, 403));
    if (url.includes('/rapport-de-sante')) return route.fulfill(json([]));
    if (url.endsWith('/sante')) return route.fulfill(json(DONNEES.usager.sante));
    if (url.includes('/mon-compte')) return route.fulfill(json(COMPTE));
    if (url.includes('/questions-de-recuperation')) return route.fulfill(json({ definies: false, nombre: 0 }));
    if (url.includes('/profils/moi')) return route.fulfill(json({}));
    const espace = url.match(/\/api\/espace-usager\/([^/?]+)$/);
    if (espace) {
      espacesLus.push(decodeURIComponent(espace[1] ?? ''));
      return route.fulfill(json(DONNEES.usager.espace));
    }
    return route.fulfill(json([]));
  });
  return espacesLus;
}

async function seConnecter(page: Page, identifiant: string): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill(identifiant);
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
}

async function verifierLaMiseEnPage(page: Page, etat: string): Promise<void> {
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  const petites = await page.locator('[role="button"], [role="radio"], [role="tab"], input, textarea')
    .evaluateAll((elements) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
      .filter(({ b }) => b.height > 0 && b.height < 44)
      .map(({ element, b }) => `${element.getAttribute('aria-label')} ${Math.round(b.height)}`));
  expect(petites, `${etat} : cibles sous 44 px`).toEqual([]);
}

const alerte = (page: Page, texte: string | RegExp) => page.getByRole('alert').filter({ hasText: texte });

test.describe('US-552 — « Mes mesures » dit quoi corriger', () => {
  test.beforeEach(async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes mesures/ }).click({ timeout: 20_000 });
    await page.getByRole('button', { name: 'Saisir ma mesure' }).click({ timeout: 20_000 });
  });

  for (const { saisie, message } of DONNEES.valeurs.invalides as { saisie: string; message: string }[]) {
    test(`ME-02 à ME-04 : « ${saisie} » est refusé en le disant, la saisie reste`, async ({ page }) => {
      await page.getByLabel('Inscrivez votre pouls en bpm').fill(saisie);
      await page.getByRole('button', { name: 'Envoyer' }).click();
      await expect(alerte(page, message)).toBeVisible();
      await expect(page.getByLabel('Inscrivez votre pouls en bpm')).toHaveValue(saisie);
      await verifierLAccessibilite(page, `mesure — erreur « ${saisie} »`);
    });
  }

  test('ME-01 et ME-05 : une valeur décimale part; l’erreur ne survit pas à « Annuler »', async ({ page }) => {
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await page.getByRole('button', { name: 'Annuler' }).click();
    await page.getByRole('button', { name: 'Saisir ma mesure' }).click();
    await expect(alerte(page, DONNEES.valeurs.invalides[0].message)).toHaveCount(0);
    await page.getByLabel('Inscrivez votre pouls en bpm').fill(DONNEES.valeurs.valides[1]);
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(alerte(page, /Merci/)).toBeVisible();
  });
});

test.describe('US-552 — « Messages » sans réseau, boutons nommés', () => {
  test('MS-01 : l’indisponibilité est annoncée, et dit que le message reste dans le champ', async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER, filDisponible: false });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Messages/ }).click({ timeout: 20_000 });
    await expect(alerte(page, /reste\s+dans le champ/)).toBeVisible();
    await verifierLAccessibilite(page, 'messages — indisponible');
  });

  test('MS-02 : chaque « Marquer comme lu » annonce son message', async ({ page }) => {
    // Ouvrir ses messages les lit (US-632) : le bouton ne reste que si la lecture n'a pas pu être consignée.
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER, lectureDisponible: false });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Messages/ }).click({ timeout: 20_000 });
    const boutons = page.getByRole('button', { name: /^Marquer comme lu le message de Infirmière du / });
    await expect(boutons).toHaveCount(2);
    const noms = await boutons.evaluateAll((elements) => elements.map((element) => element.getAttribute('aria-label')));
    expect(new Set(noms).size).toBe(2);
  });

  test('MS-03 : son propre message, pas encore ouvert par l’équipe, n’est ni lu ni compté; ouvrir lit les autres',
    async ({ page }) => {
    // US-610 : constaté sur l'API OVH — le serveur tient un seul drapeau « lu » par message; l'usagère voyait son
    // propre message compté à la pastille et suivi de « Marquer comme lu ».
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    const sien = { ...DONNEES.usager.messages[0], identifiant: 'm-sien', auteur: DONNEES.usager.session.identifiant,
      libelleRoleAuteur: 'Usager', contenu: 'Mon message à l’équipe.', lu: false };
    const messages = [...DONNEES.usager.messages, sien];
    await page.route(/\/messages/, (route) => (route.request().method() === 'GET'
      ? route.fulfill(json({ elements: messages, page: 0, taille: 50, total: messages.length }))
      : route.fallback()));
    const lectures: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && requete.url().endsWith('/lecture')) lectures.push(requete.url());
    });
    await seConnecter(page, 'louise.tremblay');
    await expect(page.getByRole('tab', { name: /^Messages, 2 en attente/ })).toBeVisible({ timeout: 40_000 });
    await page.getByRole('tab', { name: /Messages/ }).click();
    await expect(page.getByText('Mon message à l’équipe.')).toBeVisible();
    await expect(page.getByRole('button', { name: /^Marquer comme lu/ })).toHaveCount(0);
    expect(lectures.some((adresse) => adresse.includes('m-sien')), 'son propre message n’est jamais marqué').toBe(false);
    expect(lectures).toHaveLength(2);
  });
});

test.describe('US-552, US-594 — « Mes fiches et questionnaires », boutons nommés, accusé en échec dit', () => {
  test('FI-01 : chaque « Lire » nomme sa fiche', async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click({ timeout: 20_000 });
    await page.getByRole('radio', { name: /Fiches d’information/ }).click();
    for (const fiche of DONNEES.usager.fiches as { titre: string }[]) {
      await expect(page.getByRole('button', { name: `Lire la fiche « ${fiche.titre} »` })).toBeVisible();
    }
  });

  test('FI-02 : un accusé de lecture qui ne part pas est annoncé, et s’efface en revenant', async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER, accuseDisponible: false });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click({ timeout: 20_000 });
    await page.getByRole('radio', { name: /Fiches d’information/ }).click();
    await page.getByRole('button', { name: `Lire la fiche « ${DONNEES.usager.fiches[0].titre} »` }).click();
    await page.getByRole('button', { name: "J'ai lu cette fiche" }).click();
    await expect(alerte(page, /accusé de lecture n'a pas pu partir/)).toBeVisible();
    await verifierLAccessibilite(page, 'fiche — accusé en échec');
    await page.getByRole('button', { name: 'Revenir' }).click();
    await page.getByRole('button', { name: `Lire la fiche « ${DONNEES.usager.fiches[0].titre} »` }).click();
    await expect(alerte(page, /accusé de lecture/)).toHaveCount(0);
  });

  test('QU-01 : chaque « Répondre » nomme son questionnaire', async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click({ timeout: 20_000 });
    for (const questionnaire of DONNEES.usager.espace.questionnaires as { titre: string }[]) {
      await expect(page.getByRole('button', { name: `Répondre au questionnaire « ${questionnaire.titre} »` })).toBeVisible();
    }
  });

  // US-610 : constaté sur l'API OVH — l'écran poussé reprenait le défilement de la liste et s'ouvrait au milieu.
  async function ouvrirApresDefilement(page: Page, bouton: RegExp | string): Promise<void> {
    const cible = page.getByRole('button', { name: bouton });
    await cible.scrollIntoViewIfNeeded();
    await page.mouse.wheel(0, 2000);
    await expect(page.getByRole('heading', { name: 'Mes fiches et questionnaires' })).not.toBeInViewport();
    await cible.click();
  }

  test('FI-03 : la liste défilée, la fiche s’ouvre en haut, son titre à l’écran', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 360 });
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    // Une fiche longue : plus courte que l'écran, le défaut ne se voit pas.
    const fiches = DONNEES.usager.fiches.map((f: { contenu: string }) => ({ ...f, contenu: `${f.contenu}\n`.repeat(60) }));
    await page.route(/\/remises/, (route) => route.fulfill(json(fiches)));
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click({ timeout: 20_000 });
    await page.getByRole('radio', { name: /Fiches d’information/ }).click();
    const fiche = DONNEES.usager.fiches.at(-1) as { titre: string };
    await ouvrirApresDefilement(page, `Lire la fiche « ${fiche.titre} »`);
    await expect(page.getByRole('heading', { name: fiche.titre })).toBeInViewport();
  });

  test('QU-03 : la liste défilée, le questionnaire s’ouvre en haut, son titre à l’écran', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 360 });
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    // Un questionnaire long : plus court que l'écran, le défaut ne se voit pas.
    const questions = Array.from({ length: 12 }, (_, rang) => ({
      code: `q-${rang}`, libelle: `Question ${rang + 1}`, type: 'TEXTE', choix: [], obligatoire: false,
    }));
    const espace = { ...DONNEES.usager.espace,
      questionnaires: DONNEES.usager.espace.questionnaires.map((q: object) => ({ ...q, questions })) };
    await page.route(/\/api\/espace-usager\/[^/?]+$/, (route) => route.fulfill(json(espace)));
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mes fiches et questionnaires/ }).click({ timeout: 20_000 });
    const questionnaire = DONNEES.usager.espace.questionnaires.at(-1) as { titre: string };
    await ouvrirApresDefilement(page, `Répondre au questionnaire « ${questionnaire.titre} »`);
    await expect(page.getByRole('heading', { name: questionnaire.titre })).toBeInViewport();
  });
});

test.describe('US-552 — « Ma tournée » hors ligne en cours de route', () => {
  async function ouvrirLaTournee(page: Page): Promise<void> {
    await simuler(page, { session: TOURNEE.session, onglets: ['tournee', 'compte'] });
    await seConnecter(page, 'inf.roy');
    await expect(page.getByText('Tournée à jour, téléchargée à l’instant.')).toBeVisible({ timeout: 20_000 });
  }

  async function couperLeReseau(context: BrowserContext): Promise<void> {
    await context.setOffline(true);
  }

  test('TO-01 et TO-02 : aucun bandeau en ligne; le bandeau paraît quand le réseau tombe', async ({ page, context }) => {
    await ouvrirLaTournee(page);
    await expect(page.getByText(/^Hors ligne : la tournée reste lisible/)).toHaveCount(0);
    await couperLeReseau(context);
    await expect(page.getByText(/^Hors ligne : la tournée reste lisible/)).toBeVisible();
    await verifierLAccessibilite(page, 'tournée — hors ligne');
    await context.setOffline(false);
    await expect(page.getByText(/^Hors ligne : la tournée reste lisible/)).toHaveCount(0);
  });

  test('TO-03 : une note mise en file hors ligne est comptée au bandeau', async ({ page, context }) => {
    await ouvrirLaTournee(page);
    await couperLeReseau(context);
    await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click();
    await page.getByRole('radio', { name: 'Visite' }).click();
    await page.getByLabel('Texte de la note').fill('Pansement refait.');
    await page.getByRole('button', { name: 'Signer et mettre la note en file' }).click();
    await expect(page.getByText(/^Hors ligne : 1 saisie attend sur l’appareil/)).toBeVisible();
    // Addenda 1 Q24 (ADR-0171) : la note est signée sur l'appareil, et « Mes saisies » le dit.
    await expect(page.getByText('Signée sur l’appareil : la signature part avec la note.')).toBeVisible();
  });
});

test.describe('US-553 — le proche aidant change de personne sans se déconnecter', () => {
  async function ouvrirCommeProche(page: Page, simulation: Partial<Simulation> = {}): Promise<string[]> {
    const lus = await simuler(page, { session: DONNEES.proche.session, onglets: ONGLETS_USAGER, ...simulation });
    await seConnecter(page, 'marc.tremblay');
    await expect(page.getByRole('heading', { name: 'Qui accompagnez-vous ?' })).toBeVisible({ timeout: 20_000 });
    return lus;
  }

  test('PA-02 : à la connexion, chaque bouton nomme sa personne; les suivis ouverts d’abord', async ({ page }) => {
    await ouvrirCommeProche(page);
    const noms = await page.getByRole('button', { name: /^Continuer avec / })
      .evaluateAll((elements) => elements.map((element) => element.getAttribute('aria-label')));
    expect(noms).toEqual(['Continuer avec Tremblay, Louise', 'Continuer avec Gagnon, Roger']);
    await verifierLAccessibilite(page, 'proche — choix à la connexion');
  });

  test('PA-03, PA-04, PA-06 : depuis « Mon compte », la personne affichée en tête; changer ouvre l’autre', async ({ page }) => {
    const lus = await ouvrirCommeProche(page);
    await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click();
    await page.getByRole('tab', { name: /Mon compte/ }).click({ timeout: 20_000 });
    await page.getByRole('button', { name: 'Changer de personne accompagnée' }).click();
    await expect(page.getByRole('button', { name: 'Continuer avec Tremblay, Louise, affichée en ce moment' })).toBeVisible();
    await expect(page.getByText('Affichée en ce moment')).toBeVisible();
    await verifierLAccessibilite(page, 'proche — changer de personne');
    await page.getByRole('button', { name: 'Revenir' }).click();
    await expect(page.getByRole('tablist')).toBeVisible();
    await page.getByRole('button', { name: 'Changer de personne accompagnée' }).click();
    await page.getByRole('button', { name: 'Continuer avec Gagnon, Roger' }).click();
    await expect(page.getByRole('tab', { name: /Accueil/ })).toHaveAttribute('aria-selected', 'true');
    // L'espace s'ouvre par l'identifiant du dossier; la personne s'est choisie par son nom (US-610).
    await expect.poll(() => lus.at(-1)).toBe('22222222-2222-4222-8222-222222222222');
  });

  test('PA-05 : la liste indisponible est annoncée, et « Revenir » ramène au compte', async ({ page }) => {
    await simuler(page, { session: DONNEES.proche.session, onglets: ONGLETS_USAGER });
    await seConnecter(page, 'marc.tremblay');
    await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click({ timeout: 20_000 });
    await page.unrouteAll({ behavior: 'ignoreErrors' });
    await simuler(page, { session: DONNEES.proche.session, onglets: ONGLETS_USAGER, accesDisponibles: false });
    await page.getByRole('tab', { name: /Mon compte/ }).click();
    await page.getByRole('button', { name: 'Changer de personne accompagnée' }).click();
    await expect(alerte(page, /ne répond pas/)).toBeVisible();
    await verifierLAccessibilite(page, 'proche — liste indisponible');
    await page.getByRole('button', { name: 'Revenir' }).click();
    await expect(page.getByRole('tablist')).toBeVisible();
  });

  test('PA-08 : « Ma santé » se lit pour le proche; le choix sur l’aide reste à la personne suivie', async ({ page }) => {
    await ouvrirCommeProche(page);
    await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click();
    await page.getByRole('tab', { name: /Ma santé/ }).click({ timeout: 20_000 });
    await expect(page.getByText('Pénicilline')).toBeVisible({ timeout: 20_000 });
    await expect(page.getByText(/Seule la personne suivie peut demander un rapport de santé/)).toBeVisible();
    await expect(page.getByText('Vous avez refusé cette aide', { exact: false })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Demander un rapport de santé' })).toHaveCount(0);
    await verifierLAccessibilite(page, 'proche — Ma santé');
    await verifierLaMiseEnPage(page, 'proche — Ma santé');
  });

  test('PA-01 : l’usagère n’a pas de bouton pour changer de personne', async ({ page }) => {
    await simuler(page, { session: DONNEES.usager.session, onglets: ONGLETS_USAGER });
    await seConnecter(page, 'louise.tremblay');
    await page.getByRole('tab', { name: /Mon compte/ }).click({ timeout: 20_000 });
    await expect(page.getByRole('button', { name: 'Changer de personne accompagnée' })).toHaveCount(0);
  });

  for (const { nom, ...format } of DONNEES.formats as { nom: string; width: number; height: number }[]) {
    test(`PA-07 : ${nom} — choix de la personne et erreur de mesure sans débordement, cibles de 44 px`, async ({ page }) => {
      await page.setViewportSize(format);
      await ouvrirCommeProche(page);
      await verifierLaMiseEnPage(page, `proche — choix — ${nom}`);
      await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click();
      await page.getByRole('tab', { name: /Mes mesures/ }).click({ timeout: 20_000 });
      await page.getByRole('button', { name: 'Saisir ma mesure' }).click({ timeout: 20_000 });
      await page.getByRole('button', { name: 'Envoyer' }).click();
      await expect(alerte(page, DONNEES.valeurs.invalides[0].message)).toBeVisible();
      await verifierLaMiseEnPage(page, `mesure — erreur — ${nom}`);
    });
  }
});
