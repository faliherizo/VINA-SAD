import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Browser, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { MessageSimule, Personne, ServeurPartage } from '../librairie/appel-et-messagerie-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-633 — appel et messagerie entre l'usager (application mobile) et l'infirmière (application web).
 *
 * <p>Cas : `e2e/scenarios/appel-et-messagerie-usager-infirmiere.cas.md`; données :
 * `e2e/donnees/appel-et-messagerie-usager-infirmiere.json`. Deux contextes de navigateur — l'infirmière dans
 * l'application web, l'usager (ou son proche) dans le rendu web de l'application mobile, à la taille d'un téléphone —
 * partagent un seul serveur simulé qui publie ce que publie le serveur réel (fil du dossier et signal individuel,
 * ADR-0238). Le média est réel (LiveKit `--dev`) : sans serveur média joignable, les cas d'appel sont sautés.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, '../donnees/appel-et-messagerie-usager-infirmiere.json'), 'utf8'));
const ECRANS = JSON.parse(readFileSync(join(__dirname, '../mobile-natif/donnees/etats-des-ecrans-mobiles.json'), 'utf8'));
const URL_WEB = process.env['E2E_URL_WEB'] ?? 'http://localhost:4310';
const URL_MOBILE = process.env['E2E_URL_MOBILE'] ?? 'http://localhost:4320';
const USAGER: string = DONNEES.usager.identifiant;
/** Le conteneur LiveKit local que le cas AM-A8 gèle; sans lui, ce cas est sauté. */
const CONTENEUR_MEDIA = process.env['E2E_CONTENEUR_MEDIA'] ?? 'us633-livekit';
const ONGLETS_USAGER = ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];
/** Le signal individuel fait paraître en quelques secondes ce que le relevé n'apportait qu'à la minute. */
const EN_DIRECT = { timeout: 5_000 };

const INFIRMIERE: Personne = {
  identifiant: DONNEES.infirmiere.identifiant, nomAffichage: DONNEES.infirmiere.nomAffichage,
  roleAuteur: 'INTERVENANT', libelleRoleAuteur: DONNEES.libelles.roleEquipe,
};
const LOUISE: Personne = {
  identifiant: USAGER, nomAffichage: DONNEES.usager.nomAffichage, roleAuteur: 'USAGER',
  libelleRoleAuteur: DONNEES.libelles.roleUsager,
};
const MARC: Personne = {
  identifiant: DONNEES.proche.identifiant, nomAffichage: DONNEES.proche.nomAffichage, roleAuteur: 'PROCHE_AIDANT',
  libelleRoleAuteur: DONNEES.libelles.roleProche,
};

const json = (corps: unknown, status = 200) => ({ status, contentType: 'application/json', body: JSON.stringify(corps) });

async function mediaJoignable(): Promise<boolean> {
  try {
    const reponse = await fetch(DONNEES.media.adresse.replace(/^ws/, 'http'));
    return reponse.ok;
  } catch {
    return false;
  }
}

function nouveauServeur(): ServeurPartage {
  const natures = { [DONNEES.natures.suiviProgramme.id]: DONNEES.natures.suiviProgramme.libelle,
    [DONNEES.natures.demandeDeLUsager.id]: DONNEES.natures.demandeDeLUsager.libelle };
  return new ServeurPartage(DONNEES.usager, DONNEES.messages.historique as MessageSimule[], DONNEES.media, natures);
}

/** L'infirmière dans l'application web : le double d'API ordinaire, puis le serveur partagé par-dessus. */
async function ouvrirLInfirmiere(browser: Browser, serveur: ServeurPartage): Promise<Page> {
  const contexte = await browser.newContext({ baseURL: URL_WEB, viewport: { width: 1280, height: 800 } });
  const page = await contexte.newPage();
  await seConnecter(page, DONNEES.infirmiere.compte);
  await simulerLApi(page);
  await serveur.brancher(page, INFIRMIERE);
  return page;
}

/** L'usager (ou son proche) dans l'application mobile, rendue par le navigateur à la taille d'un téléphone. */
async function ouvrirLeTelephone(browser: Browser, serveur: ServeurPartage, personne: Personne): Promise<Page> {
  const contexte = await browser.newContext({ baseURL: URL_MOBILE, viewport: { width: 390, height: 844 } });
  const page = await contexte.newPage();
  const estLeProche = personne.roleAuteur === 'PROCHE_AIDANT';
  const session = estLeProche ? ECRANS.proche.session : ECRANS.usager.session;
  // Les écrans voisins de la messagerie : servis comme dans les autres scénarios mobiles, sans en être l'objet.
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/navigation')) return route.fulfill(json(ONGLETS_USAGER.map((c) => ({ chemin: c, module: 'simule' }))));
    if (url.includes('/api/session')) return route.fulfill(json(session));
    if (url.includes('/mes-acces')) return route.fulfill(json(ECRANS.proche.acces));
    if (url.includes('/consentement-aide')) return route.fulfill(json({}, 403));
    if (url.endsWith('/sante')) return route.fulfill(json(ECRANS.usager.sante));
    if (url.includes('/questions-de-recuperation')) return route.fulfill(json({ definies: false, nombre: 0 }));
    if (/\/api\/espace-usager\/[^/?]+$/.test(url)) return route.fulfill(json(ECRANS.usager.espace));
    if (url.includes('/api/referentiels/nature-d-appel')) {
      return route.fulfill(json([
        { id: DONNEES.natures.suiviProgramme.id, active: true, attributs: { reserveeALEquipe: 'true' } },
        { id: DONNEES.natures.demandeDeLUsager.id, active: true, attributs: { reserveeALEquipe: 'false' } },
      ]));
    }
    return route.fulfill(json([]));
  });
  await serveur.brancher(page, personne);
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill(estLeProche ? 'marc.tremblay' : 'louise.tremblay');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  if (estLeProche) {
    await page.getByRole('button', { name: 'Continuer avec Tremblay, Louise' }).click({ timeout: 20_000 });
  }
  await expect(page.getByRole('tab', { name: /^Messages/ })).toBeVisible({ timeout: 40_000 });
  return page;
}

async function verifierLEtat(page: Page, etat: string, cible = 24): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  const petites = await page.locator('button, [role="button"], [role="tab"], a[href], input, textarea')
    .evaluateAll((elements, minimum) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
      .filter(({ b }) => b.height > 0 && b.width > 0 && (b.height < minimum || b.width < minimum))
      .filter(({ element }) => !element.closest('.ts-lecteur-ecran'))
      .map(({ element, b }) => `${element.getAttribute('aria-label') ?? element.textContent?.trim()} `
        + `${Math.round(b.width)}×${Math.round(b.height)}`), cible);
  expect(petites, `${etat} : cibles sous ${cible} px`).toEqual([]);
}

const filDeLouise = (page: Page) => page.locator('ts-echanges section[aria-label="Messagerie"]');

async function ouvrirLeFilWeb(page: Page): Promise<void> {
  await page.goto('/messagerie');
  await page.getByRole('button', { name: new RegExp(DONNEES.usager.nomAffichage) }).first().click();
  await expect(filDeLouise(page)).toBeVisible();
}

async function ecrireDuTelephone(page: Page, texte: string): Promise<void> {
  await page.getByRole('tab', { name: /^Messages/ }).click();
  await page.getByLabel('Nouveau message').fill(texte);
  await page.getByRole('button', { name: 'Envoyer', exact: true }).click();
  await expect(page.getByLabel('Nouveau message')).toHaveValue('');
}

test.describe('US-633 — messagerie entre l’usager (mobile) et l’infirmière (web)', () => {
  test('AM-M1 à M8, M10 : écrit, reçu sans recharger, compté, lu, accusé des deux côtés', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    // AM-M2 : l'infirmière sur l'accueil, aucun non-lu; le message du téléphone monte le compte en direct.
    await web.goto('/accueil');
    const acces = web.locator('a.messagerie');
    await expect(acces.locator('.messagerie__compte')).toHaveCount(0);
    await verifierLEtat(web, 'web — accueil, aucun message');
    await ecrireDuTelephone(telephone, DONNEES.messages.deLUsager);
    await expect(telephone.getByText(DONNEES.libelles.pasEncoreLu)).toBeVisible();
    await verifierLEtat(telephone, 'mobile — message envoyé, pas encore lu', 44);
    await expect(acces.locator('.messagerie__compte')).toHaveText('1', EN_DIRECT);
    await verifierLEtat(web, 'web — accueil, un message de l’usager');

    // AM-M1, M3 : le fil ouvert montre le message, qui est lu de lui-même; le compte retombe.
    await ouvrirLeFilWeb(web);
    await expect(filDeLouise(web).getByText(DONNEES.messages.deLUsager)).toBeVisible();
    await expect(acces.locator('.messagerie__compte')).toHaveCount(0, EN_DIRECT);
    await verifierLEtat(web, 'web — fil de Louise ouvert');

    // AM-M4 : l'accusé du téléphone passe à « Lu par votre équipe » sans quitter l'écran.
    await expect(telephone.getByText(DONNEES.libelles.luParLEquipe).first()).toBeVisible(EN_DIRECT);
    await verifierLEtat(telephone, 'mobile — message lu par l’équipe', 44);

    // AM-M1 (sens inverse) et AM-M8 : l'infirmière répond pendant que le fil du téléphone est affiché.
    const redaction = filDeLouise(web).locator('textarea');
    await redaction.fill(DONNEES.messages.deLInfirmiere);
    await filDeLouise(web).getByRole('button', { name: 'Envoyer le message' }).click();
    await expect(filDeLouise(web).getByText(DONNEES.messages.deLInfirmiere)).toBeVisible();
    await expect(telephone.getByText(DONNEES.messages.deLInfirmiere)).toBeVisible(EN_DIRECT);

    // AM-M7 : le téléphone l'a lu de lui-même — l'accusé « Lu » paraît sous la réponse, sans recharger le web.
    const reponse = filDeLouise(web).locator('li.message').filter({ hasText: DONNEES.messages.deLInfirmiere });
    await expect(reponse.locator('.message__accuse')).toHaveText(DONNEES.libelles.luWeb, EN_DIRECT);
    await verifierLEtat(web, 'web — réponse lue par l’usager');

    // AM-M5, M6 : téléphone ailleurs que sur « Messages » — l'onglet et l'avis montent en direct.
    await telephone.getByRole('tab', { name: /^Accueil/ }).click();
    await filDeLouise(web).locator('textarea').fill('Avez-vous pris votre diurétique ?');
    await filDeLouise(web).getByRole('button', { name: 'Envoyer le message' }).click();
    await expect(telephone.getByRole('tab', { name: /^Messages, 1 en attente/ })).toBeVisible(EN_DIRECT);
    const avis = telephone.getByRole('button', { name: /Votre équipe vous a écrit\./ });
    await expect(avis).toBeVisible();
    await verifierLEtat(telephone, 'mobile — avis d’un message de l’équipe', 44);
    await avis.click();
    await expect(telephone.getByRole('tab', { name: /^Messages$/ })).toBeVisible(EN_DIRECT);

    // AM-M10 : aucune commande de pièce jointe dans ce fil, ni sur le web ni sur le téléphone.
    await expect(filDeLouise(web).getByRole('button', { name: /pièce jointe|joindre/i })).toHaveCount(0);
    await expect(telephone.getByRole('button', { name: /pièce jointe|joindre/i })).toHaveCount(0);
  });

  test('AM-M12 : le proche écrit du téléphone; l’infirmière le reçoit « Proche aidant » et sa réponse monte chez lui',
    async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    await ouvrirLeFilWeb(web);
    const telephone = await ouvrirLeTelephone(browser, serveur, MARC);

    await ecrireDuTelephone(telephone, DONNEES.messages.duProche);
    const recu = filDeLouise(web).locator('li.message').filter({ hasText: DONNEES.messages.duProche });
    await expect(recu).toBeVisible(EN_DIRECT);
    await expect(recu).toContainText(DONNEES.libelles.roleProche);
    await verifierLEtat(web, 'web — message du proche reçu');

    await telephone.getByRole('tab', { name: /^Accueil/ }).click();
    await filDeLouise(web).locator('textarea').fill('Merci Marc, je l’appelle cet après-midi.');
    await filDeLouise(web).getByRole('button', { name: 'Envoyer le message' }).click();
    await expect(telephone.getByRole('tab', { name: /^Messages, 1 en attente/ })).toBeVisible(EN_DIRECT);
    await verifierLEtat(telephone, 'mobile (proche) — réponse de l’équipe en attente', 44);
  });
});

test.describe('US-633 — messagerie sans réseau', () => {
  test('AM-M9 : réseau coupé, le message reste dans le champ; au retour, « Envoyer » le transmet', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    await ouvrirLeFilWeb(web);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);
    await telephone.getByRole('tab', { name: /^Messages/ }).click();

    // Le réseau coupé : la requête d'envoi échoue comme sans connexion (le mode hors ligne du navigateur ne
    // s'applique pas aux requêtes interceptées).
    const couper = (route: import('@playwright/test').Route) => route.request().method() === 'POST'
      ? route.abort('internetdisconnected') : route.fallback();
    await telephone.route('**/api/communication/usagers/*/messages**', couper);
    await telephone.getByLabel('Nouveau message').fill(DONNEES.messages.deLUsager);
    await telephone.getByRole('button', { name: 'Envoyer', exact: true }).click();
    await expect(telephone.getByRole('alert').filter({ hasText: 'Le réseau ne répond pas.' })).toBeVisible();
    await expect(telephone.getByLabel('Nouveau message')).toHaveValue(DONNEES.messages.deLUsager);
    await verifierLEtat(telephone, 'mobile — message non parti, réseau coupé', 44);

    await telephone.unroute('**/api/communication/usagers/*/messages**', couper);
    await telephone.getByRole('button', { name: 'Envoyer', exact: true }).click();
    await expect(telephone.getByLabel('Nouveau message')).toHaveValue('');
    await expect(filDeLouise(web).getByText(DONNEES.messages.deLUsager)).toBeVisible(EN_DIRECT);
  });
});

test.describe('US-633 — appel entre l’infirmière (web) et l’usager (mobile)', () => {
  test.beforeEach(async () => {
    test.skip(!(await mediaJoignable()), `serveur média ${DONNEES.media.adresse} injoignable : cas média sautés`);
  });

  async function appelerDuDossier(web: Page, video: boolean): Promise<void> {
    await web.goto(`/usagers/${USAGER}/notes-et-formulaires`);
    const nature = web.getByLabel("Nature de l'appel");
    await expect(nature).toBeVisible({ timeout: 20_000 });
    await nature.selectOption({ label: DONNEES.natures.suiviProgramme.libelle });
    await web.getByRole('button', { name: video ? 'Appel vidéo' : 'Appel audio' }).click();
    await expect(web.getByRole('region', { name: 'Appel en cours' })).toBeVisible({ timeout: 30_000 });
  }

  const sonnerie = (telephone: Page) => telephone.getByRole('alert').filter({ hasText: /Votre équipe vous appelle/ });

  test('AM-A1, A2, A5, A12 : le téléphone sonne en direct, répond, le média circule, l’infirmière raccroche',
    async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await appelerDuDossier(web, true);
    await expect(sonnerie(telephone)).toContainText('Votre équipe vous appelle en vidéo', EN_DIRECT);
    await verifierLEtat(telephone, 'mobile — le téléphone sonne', 44);
    await verifierLEtat(web, 'web — appel ouvert, en attente');

    await telephone.getByRole('button', { name: 'Répondre', exact: true }).click();
    await expect(telephone.getByText('Appel avec votre équipe')).toBeVisible();
    await expect(web.locator('.appel__etat')).toHaveText('En cours', EN_DIRECT);
    for (const [nom, page, selecteur] of [
      ['infirmière', web, '.appel__scene video, .appel__scene audio'],
      ['usager', telephone, '[data-piste]'],
    ] as const) {
      await expect.poll(() => page.locator(selecteur).count(), {
        timeout: 45_000, message: `aucune piste distante reçue côté ${nom}`,
      }).toBeGreaterThan(0);
    }
    await expect(telephone.getByText('Appel en cours')).toBeVisible();
    await verifierLEtat(telephone, 'mobile — appel en cours', 44);
    await verifierLEtat(web, 'web — appel en cours');

    // AM-A5 : l'infirmière raccroche — la salle du téléphone se ferme d'elle-même.
    await web.getByRole('button', { name: 'Raccrocher' }).click();
    await expect(telephone.getByText('Appel avec votre équipe')).toHaveCount(0, { timeout: 15_000 });
    // AM-A12 : l'appel est consigné « Terminé », avec ses gestes dans l'ordre (l'historique se lit par l'API du dossier).
    expect(serveur.etatDuDernierAppel()).toBe('TERMINE');
    expect(serveur.journal.filter((geste) => !geste.startsWith('message') && !geste.startsWith('lecture')))
      .toEqual([`appel ouvert par ${INFIRMIERE.identifiant}`, `entree par ${USAGER}`, `fin par ${INFIRMIERE.identifiant}`]);
    await verifierLEtat(web, 'web — appel terminé');
  });

  test('AM-A3 : l’usager refuse — la sonnerie cesse, l’infirmière l’apprend et quitte la salle', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await appelerDuDossier(web, false);
    await expect(sonnerie(telephone)).toContainText('Votre équipe vous appelle', EN_DIRECT);
    // AM-A9 : un appel audio s'annonce comme tel.
    await expect(sonnerie(telephone)).not.toContainText('vidéo');
    await telephone.getByRole('button', { name: "Refuser l'appel" }).click();
    await expect(sonnerie(telephone)).toHaveCount(0);

    await expect(web.getByText(DONNEES.libelles.refuseWeb)).toBeVisible(EN_DIRECT);
    await expect(web.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0);
    expect(serveur.etatDuDernierAppel()).toBe('REFUSE');
    expect(serveur.journal).toContain(`refus par ${USAGER}`);
    await verifierLEtat(web, 'web — appel refusé annoncé');
    await verifierLEtat(telephone, 'mobile — après le refus', 44);
  });

  test('AM-A7 : l’infirmière raccroche pendant la sonnerie — le téléphone cesse aussitôt de sonner', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await appelerDuDossier(web, true);
    await expect(sonnerie(telephone)).toBeVisible(EN_DIRECT);
    await web.getByRole('button', { name: 'Raccrocher' }).click();
    await expect(sonnerie(telephone)).toHaveCount(0, EN_DIRECT);
    expect(serveur.etatDuDernierAppel()).toBe('ANNULE');
  });

  test('AM-A6 : l’usager raccroche — l’appel se termine des deux côtés', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await appelerDuDossier(web, false);
    await telephone.getByRole('button', { name: 'Répondre', exact: true }).click();
    await expect(web.locator('.appel__etat')).toHaveText('En cours', EN_DIRECT);
    await telephone.getByRole('button', { name: 'Raccrocher' }).click();
    await expect(web.getByText(DONNEES.libelles.termineWeb)).toBeVisible(EN_DIRECT);
    await expect(web.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0);
    expect(serveur.etatDuDernierAppel()).toBe('TERMINE');
  });

  test('AM-A10 : l’usager appelle son équipe — l’infirmière en est avisée hors du dossier et rejoint',
    async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    await web.goto('/accueil');
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await telephone.getByRole('tab', { name: /^Messages/ }).click();
    await telephone.getByRole('button', { name: 'Appeler mon équipe' }).click();
    await expect(telephone.getByText('Appel avec votre équipe')).toBeVisible();
    await expect(telephone.getByText('En attente de votre équipe…')).toBeVisible({ timeout: 20_000 });
    await verifierLEtat(telephone, 'mobile — appel de l’usager en attente', 44);

    await expect(web.getByText(DONNEES.libelles.avisAppelDeLUsager).first()).toBeVisible(EN_DIRECT);
    await verifierLEtat(web, 'web — avis de l’appel de l’usager');
    await web.getByRole('link', { name: 'Ouvrir le dossier pour répondre' }).first().click();
    await expect(web).toHaveURL(new RegExp(`/usagers/${USAGER}/notes-et-formulaires`));
    await web.getByRole('button', { name: 'Rejoindre' }).first().click();
    await expect(web.getByRole('region', { name: 'Appel en cours' })).toBeVisible({ timeout: 30_000 });
    await expect(telephone.getByText('Appel en cours')).toBeVisible({ timeout: 30_000 });
  });

  test('AM-A8 : le réseau du téléphone tombe pendant l’appel — « Reconnexion… », puis l’appel reprend seul',
    async ({ browser }) => {
    let conteneur = false;
    try {
      conteneur = execFileSync('docker', ['ps', '-q', '-f', `name=${CONTENEUR_MEDIA}`]).toString().trim().length > 0;
    } catch {
      conteneur = false;
    }
    test.skip(!conteneur, `conteneur ${CONTENEUR_MEDIA} absent : la coupure ne peut être provoquée`);
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, LOUISE);

    await appelerDuDossier(web, false);
    await telephone.getByRole('button', { name: 'Répondre', exact: true }).click();
    await expect(telephone.getByText('Appel en cours')).toBeVisible({ timeout: 30_000 });

    // La coupure : le serveur média gelé dix secondes, ce que le téléphone vit comme une perte du réseau.
    execFileSync('docker', ['pause', CONTENEUR_MEDIA]);
    try {
      await expect(telephone.getByText('Reconnexion…')).toBeVisible({ timeout: 30_000 });
      await verifierLEtat(telephone, 'mobile — reconnexion en cours', 44);
    } finally {
      execFileSync('docker', ['unpause', CONTENEUR_MEDIA]);
    }
    await expect(telephone.getByText('Appel en cours')).toBeVisible({ timeout: 45_000 });
    expect(serveur.journal.filter((geste) => geste.startsWith('appel ouvert'))).toHaveLength(1);
  });

  test('AM-A13 : le téléphone du proche sonne aussi, et il répond dans la même salle', async ({ browser }) => {
    const serveur = nouveauServeur();
    const web = await ouvrirLInfirmiere(browser, serveur);
    const telephone = await ouvrirLeTelephone(browser, serveur, MARC);

    await appelerDuDossier(web, false);
    await expect(sonnerie(telephone)).toBeVisible(EN_DIRECT);
    await telephone.getByRole('button', { name: 'Répondre', exact: true }).click();
    await expect(web.locator('.appel__etat')).toHaveText('En cours', EN_DIRECT);
    expect(serveur.journal).toContain(`entree par ${MARC.identifiant}`);
    await verifierLEtat(telephone, 'mobile (proche) — appel en cours', 44);
  });
});
