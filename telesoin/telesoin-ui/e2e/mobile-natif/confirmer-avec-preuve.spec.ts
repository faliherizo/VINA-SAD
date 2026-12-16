import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, Route, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * Critère 7.6 (ADR-0103) : confirmer une visite avec preuve, à l'écran de l'intervenant.
 *
 * <p>Cas : `telesoin-mobile/src/ecrans/essais/cas-d-essai-confirmer-avec-preuve.md`. Rendu web d'Expo, serveur simulé,
 * position du navigateur. Ces essais ne valent pas une démonstration sur appareil physique : elle reste à faire.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));
const TOUS: readonly string[] = DONNEES.mecanismes.tous;

interface Scenario {
  readonly mecanismes?: readonly string[];
  readonly dejaConfirme?: boolean;
  /** Répond à la lecture de l'occurrence, à la place de la doublure. */
  readonly lecture?: (route: Route) => Promise<void>;
  /** Répond à l'envoi de rang `rang` (0 : le premier), à la place du succès. */
  readonly envoi?: (route: Route, rang: number) => Promise<void>;
}

interface Serveur {
  readonly lectures: string[];
  readonly envois: { readonly mode: string; readonly preuve: never }[];
  readonly synchronisations: unknown[];
}

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

async function simuler(page: Page, scenario: Scenario): Promise<Serveur> {
  const serveur: Serveur = { lectures: [], envois: [], synchronisations: [] };
  const occurrence = { ...DONNEES.occurrence, mecanismes: scenario.mecanismes ?? TOUS,
    // Comme le vrai serveur, qui omet les champs vides.
    ...(scenario.dejaConfirme ? { serviceRendu: { version: 1 } } : {}) };
  await page.route('**/api/**', async (route) => {
    const url = route.request().url();
    if (url.includes('/api/services-rendus/occurrences/')) {
      if (route.request().method() === 'GET') {
        serveur.lectures.push(url);
        return scenario.lecture ? scenario.lecture(route) : route.fulfill(json(occurrence));
      }
      serveur.envois.push(route.request().postDataJSON());
      return scenario.envoi ? scenario.envoi(route, serveur.envois.length - 1) : route.fulfill(json(occurrence));
    }
    if (url.includes('/api/terrain/synchronisations')) {
      serveur.synchronisations.push(route.request().postDataJSON());
      return route.fulfill(json({ resultats: [] }));
    }
    if (url.includes('/api/terrain/tournee')) return route.fulfill(json(DONNEES.tournee));
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(['tournee', 'compte'].map((chemin) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(DONNEES.session));
    return route.fulfill(json(url.includes('/messages') ? { elements: [], page: 0, taille: 50, total: 0 } : []));
  });
  return serveur;
}

/** Connecte l'intervenant et ouvre la fiche de la visite. */
async function ouvrirLaFiche(page: Page, scenario: Scenario = {}): Promise<Serveur> {
  const serveur = await simuler(page, scenario);
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await page.getByRole('button', { name: /Tremblay, Louise.*Ouvrir la fiche/ }).click({ timeout: 20_000 });
  await expect(ouverture(page)).toBeVisible();
  return serveur;
}

const ouverture = (page: Page) => page.getByRole('button', { name: 'Confirmer en ligne avec une preuve' });
const confirmation = (page: Page) => page.getByRole('button', { name: 'Confirmer maintenant' });
const choix = (page: Page, nom: string) => page.getByRole('radio', { name: nom });
const zone = (page: Page) => page.getByLabel(/^Zone de signature/);
const alerte = (page: Page, texte: string | RegExp) => page.getByRole('alert').filter({ hasText: texte });

/** Ouvre les mécanismes, le statut de réalisation étant choisi. */
async function ouvrirLesPreuves(page: Page, scenario: Scenario = {}): Promise<Serveur> {
  const serveur = await ouvrirLaFiche(page, scenario);
  await choix(page, 'Réalisé').click();
  await ouverture(page).click();
  return serveur;
}

/** Trace un trait de `segments` segments au pointeur, dans la zone de signature. */
async function tracer(page: Page, segments = 12): Promise<void> {
  await zone(page).scrollIntoViewIfNeeded();
  const boite = (await zone(page).boundingBox())!;
  await page.mouse.move(boite.x + 20, boite.y + boite.height / 2);
  await page.mouse.down();
  for (let rang = 1; rang <= segments; rang++) {
    await page.mouse.move(boite.x + 20 + rang * 12, boite.y + boite.height / 2 + (rang % 2 ? -12 : 12));
  }
  await page.mouse.up();
}

const ecrireLeNom = (page: Page) => page.getByLabel('Nom de qui signe').fill(DONNEES.signataire);

async function confirmer(page: Page): Promise<void> {
  await confirmation(page).click();
}

async function attendreLeSucces(page: Page): Promise<void> {
  await expect(alerte(page, 'Service confirmé, avec sa preuve.')).toBeVisible();
  await expect(confirmation(page)).toHaveCount(0);
}

const envoye = (mode: string, preuve: unknown) => ({ mode, ...DONNEES.constat, preuve });
const signature = (plus: object = {}) =>
  ({ signature: { signataire: DONNEES.signataire, qualite: 'USAGER', trace: null, ...plus } });
const sansPosition = (indisponible: string) =>
  ({ position: { latitude: null, longitude: null, precisionMetres: null, indisponible } });

test.describe('7.6 — ouverture et mécanismes offerts', () => {
  test('CP-00 : l’intervenant entre droit dans sa tournée, sans relevé propre à l’usager', async ({ page }) => {
    const interdites: string[] = [];
    page.on('request', (requete) => {
      if (/\/api\/(espace-usager|appels|communication|education)\//.test(requete.url())) interdites.push(requete.url());
    });
    await ouvrirLaFiche(page);
    // La visite s'ouvre par-dessus la tournée (M04, US-593) : son retour y ramène.
    await expect(page.getByRole('heading', { name: 'Visite — Tremblay, Louise' })).toBeVisible();
    await page.getByRole('button', { name: 'Retour à ma tournée' }).click();
    await expect(page.getByRole('heading', { name: 'Ma tournée' })).toBeVisible();
    await expect(page.getByText('Qui accompagnez-vous ?')).toHaveCount(0);
    await expect(page.getByText(/n'offre pas de trousseau sécurisé/)).toBeVisible();
    expect(interdites).toEqual([]);
  });

  test('CP-01 : l’avis dit ce que fait le serveur et que la file garde la preuve, et rien n’est lu avant le geste', async ({ page }) => {
    const serveur = await ouvrirLaFiche(page);
    await expect(page.getByText(/Sans réseau, la confirmation et sa preuve se gardent en file/)).toBeVisible();
    expect(serveur.lectures).toEqual([]);
  });

  test('CP-02 : la lecture en cours est annoncée', async ({ page }) => {
    let repondre = () => {};
    const attente = new Promise<void>((resolution) => (repondre = resolution));
    await ouvrirLesPreuves(page, { lecture: async (route) => {
      await attente;
      await route.fulfill(json({ ...DONNEES.occurrence, mecanismes: TOUS }));
    } });
    const annonce = page.getByText('Lecture des mécanismes offerts…');
    await expect(annonce).toHaveAttribute('aria-live', 'polite');
    repondre();
    await expect(confirmation(page)).toBeVisible();
    await expect(annonce).toHaveCount(0);
  });

  test('CP-03 : seuls les mécanismes que l’appareil sait employer, dans l’ordre du serveur', async ({ page }) => {
    await ouvrirLesPreuves(page);
    const radios = page.getByRole('radiogroup', { name: 'Mécanisme de confirmation' }).getByRole('radio');
    await expect(radios).toHaveCount(3);
    expect(await radios.evaluateAll((elements) => elements.map((element) => element.getAttribute('aria-label'))))
      .toEqual(['Confirmation par l’intervenant', 'Signature de l’usager', 'Confirmation géolocalisée sur place']);
    await expect(radios.first()).toHaveAttribute('aria-checked', 'true');
    await expect(radios.nth(1)).toHaveAttribute('aria-checked', 'false');
  });

  for (const mecanismes of DONNEES.mecanismes.sansMobile as string[][]) {
    test(`CP-04 : aucun mécanisme mobile offert (${mecanismes.join(', ') || 'liste vide'})`, async ({ page }) => {
      await ouvrirLesPreuves(page, { mecanismes });
      await expect(page.getByText(/Aucun mécanisme de confirmation en ligne/)).toBeVisible();
      await expect(confirmation(page)).toHaveCount(0);
      await verifierLAccessibilite(page, 'preuve — aucun mécanisme');
    });
  }

  test('CP-05 : un service déjà confirmé ne se confirme pas deux fois', async ({ page }) => {
    await ouvrirLesPreuves(page, { dejaConfirme: true });
    await expect(alerte(page, 'Ce service est déjà confirmé.')).toBeVisible();
    await expect(confirmation(page)).toHaveCount(0);
  });

  for (const { nom, statut } of DONNEES.pannes as { nom: string; statut: number }[]) {
    test(`CP-06 : ${nom} à l’ouverture renvoie à la file hors ligne`, async ({ page }) => {
      await ouvrirLesPreuves(page, { lecture: (route) => route.fulfill(json({}, statut)) });
      await expect(alerte(page, 'Le serveur ne répond pas : confirmez hors ligne')).toBeVisible();
      await verifierLAccessibilite(page, 'preuve — indisponible');
    });
  }

  test('CP-06 : hors ligne à l’ouverture', async ({ page }) => {
    await ouvrirLaFiche(page, { lecture: (route) => route.abort('internetdisconnected') });
    await page.context().setOffline(true);
    await ouverture(page).click();
    await expect(alerte(page, 'Le serveur ne répond pas : confirmez hors ligne')).toBeVisible();
    await expect(confirmation(page)).toHaveCount(0);
    // US-477 : relire les mécanismes reste possible; la tournée de l'essai n'en emporte aucun, la file n'est pas offerte.
    await expect(page.getByRole('button', { name: 'Réessayer' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Mettre en file avec sa preuve' })).toHaveCount(0);
  });

  test('CP-07 : sans statut de réalisation, rien ne part', async ({ page }) => {
    const serveur = await ouvrirLaFiche(page);
    await ouverture(page).click();
    await confirmer(page);
    await expect(alerte(page, 'Choisissez le statut de réalisation.')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });

  test('CP-08 : par l’intervenant, le constat part sans preuve', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page);
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('PAR_L_INTERVENANT', null)]);
    expect(serveur.synchronisations.flatMap((s) => (s as { saisies?: unknown[] }).saisies ?? []),
      'une confirmation en ligne n’est jamais aussi en file').toEqual([]);
  });
});

test.describe('7.6 — signature de l’usager', () => {
  const SIGNATURE: Scenario = { mecanismes: DONNEES.mecanismes.signature };

  test('CP-09 : tracé, nom et qualité; le récapitulatif se lit avant de signer', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await expect(page.getByText(/Usager : Tremblay, Louise/)).toContainText('Statut : Réalisé');
    await expect(page.getByText(/Usager : Tremblay, Louise/)).toContainText('(45 min)');
    await expect(page.getByText(/Zone de signature vide/)).toBeVisible();

    await tracer(page);
    await expect(page.getByText('Signature tracée.')).toHaveAttribute('aria-live', 'polite');
    await ecrireLeNom(page);
    await choix(page, 'Son représentant').click();
    await confirmer(page);
    await attendreLeSucces(page);

    const trace = (serveur.envois[0]?.preuve as { signature: { trace: string } }).signature.trace;
    expect(serveur.envois).toEqual([envoye('SIGNATURE_DE_L_USAGER', signature({ qualite: 'REPRESENTANT', trace }))]);
    expect(trace).toMatch(/^M \d+ \d+( [ML] \d+ \d+)+$/);
    const points = [...trace.matchAll(/(\d+) (\d+)/g)].map(([, x, y]) => [Number(x), Number(y)]);
    expect(points.length).toBeGreaterThanOrEqual(6);
    expect(points.every(([x, y]) => x <= 300 && y <= 150), 'dans le cadre du serveur').toBe(true);
    expect(new Set(points.map(([x]) => x)).size, 'un trait, non un point').toBeGreaterThan(3);
  });

  test('CP-09 : retoucher la façon de signer déjà choisie garde le tracé', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await tracer(page);
    await ecrireLeNom(page);
    await choix(page, 'Tracer sa signature').click();
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois.length).toBe(1);
  });

  test('CP-10 : tracer après avoir écrit le nom ne l’efface pas', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await ecrireLeNom(page);
    await choix(page, 'Son représentant').click();
    await tracer(page);
    await expect(page.getByLabel('Nom de qui signe')).toHaveValue(DONNEES.signataire);
    await expect(choix(page, 'Son représentant')).toHaveAttribute('aria-checked', 'true');
    await confirmer(page);
    await attendreLeSucces(page);
    expect((serveur.envois[0]?.preuve as { signature: object }).signature)
      .toMatchObject({ signataire: DONNEES.signataire, qualite: 'REPRESENTANT' });
  });

  test('CP-11 : nom tapé, faute de pouvoir tracer', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await choix(page, 'Taper son nom (sans tracer)').click();
    await expect(page.getByText(/atteste par son nom tapé/)).toBeVisible();
    await expect(zone(page)).toHaveCount(0);
    await ecrireLeNom(page);
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('SIGNATURE_DE_L_USAGER', signature())]);
  });

  test('CP-12 : sans nom, puis d’un trait trop court, rien ne part', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await confirmer(page);
    await expect(alerte(page, 'Écrivez le nom de qui signe.')).toBeVisible();
    await ecrireLeNom(page);
    await tracer(page, 2);
    await expect(page.getByText(/tracé trop court/)).toBeVisible();
    await confirmer(page);
    await expect(alerte(page, 'Faites tracer la signature dans la zone')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });

  test('CP-13 : un tracé effacé ne part pas', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await tracer(page);
    await expect(page.getByText('Signature tracée.')).toBeVisible();
    await ecrireLeNom(page);
    await page.getByRole('button', { name: 'Effacer le tracé' }).click();
    await expect(page.getByText(/Zone de signature vide/)).toBeVisible();
    await confirmer(page);
    await expect(alerte(page, 'Faites tracer la signature dans la zone')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });

  test('CP-14 : un tracé qui ne se voit plus, la façon de signer changée, ne part pas', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, SIGNATURE);
    await tracer(page);
    await ecrireLeNom(page);
    await choix(page, 'Taper son nom (sans tracer)').click();
    await choix(page, 'Tracer sa signature').click();
    await expect(page.getByText(/Zone de signature vide/)).toBeVisible();
    await confirmer(page);
    await expect(alerte(page, 'Faites tracer la signature dans la zone')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });

  test('CP-15 : un tracé qui ne se voit plus, le mécanisme changé, ne part pas', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page);
    await choix(page, 'Signature de l’usager').click();
    await tracer(page);
    await ecrireLeNom(page);
    await choix(page, 'Confirmation géolocalisée sur place').click();
    await choix(page, 'Signature de l’usager').click();
    await expect(page.getByLabel('Nom de qui signe')).toHaveValue(DONNEES.signataire);
    await confirmer(page);
    await expect(alerte(page, 'Faites tracer la signature dans la zone')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });
});

test.describe('7.6 — géolocalisation', () => {
  const POSITION: Scenario = { mecanismes: DONNEES.mecanismes.position };
  const relever = (page: Page) => page.getByRole('button', { name: 'Relever ma position' }).click();

  test('CP-16 : permission accordée, la position part avec son incertitude', async ({ page, context }) => {
    await context.grantPermissions(['geolocation']);
    await context.setGeolocation(DONNEES.position);
    const serveur = await ouvrirLesPreuves(page, POSITION);
    await expect(page.getByText(/Avis : votre position sera relevée une seule fois/)).toBeVisible();
    await expect(page.getByText('Position non relevée.')).toHaveAttribute('aria-live', 'polite');
    await relever(page);
    await expect(page.getByText(/Position relevée \(incertitude 12 m\)/)).toBeVisible();
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('GEOLOCALISATION', { position: { latitude: DONNEES.position.latitude,
      longitude: DONNEES.position.longitude, precisionMetres: 12, indisponible: null } })]);
  });

  test('CP-17 : permission refusée au système, le refus est consigné sans coordonnée', async ({ page, context }) => {
    await context.clearPermissions();
    const serveur = await ouvrirLesPreuves(page, POSITION);
    await relever(page);
    await expect(page.getByText('Position non partagée : permission refusée.')).toBeVisible({ timeout: 15_000 });
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('GEOLOCALISATION', sansPosition('PERMISSION_REFUSEE'))]);
  });

  test('CP-18 : refuser de partager n’interroge pas l’appareil', async ({ page, context }) => {
    await context.grantPermissions(['geolocation']);
    await page.addInitScript(() => {
      const fenetre = window as unknown as { interrogations: number };
      fenetre.interrogations = 0;
      navigator.geolocation.getCurrentPosition = () => { fenetre.interrogations++; };
    });
    const serveur = await ouvrirLesPreuves(page, POSITION);
    await page.getByRole('button', { name: 'Confirmer sans partager ma position' }).click();
    await expect(page.getByText('Position non partagée : permission refusée.')).toBeVisible();
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('GEOLOCALISATION', sansPosition('PERMISSION_REFUSEE'))]);
    expect(await page.evaluate(() => (window as unknown as { interrogations: number }).interrogations)).toBe(0);
  });

  test('CP-19 : position indisponible, dite et consignée sans coordonnée', async ({ page, context }) => {
    await context.grantPermissions(['geolocation']);
    await page.addInitScript(() => {
      navigator.geolocation.getCurrentPosition = (_succes, echec) =>
        echec?.({ code: 2, message: 'indisponible', PERMISSION_DENIED: 1, POSITION_UNAVAILABLE: 2, TIMEOUT: 3 });
    });
    const serveur = await ouvrirLesPreuves(page, POSITION);
    await relever(page);
    await expect(page.getByText(/Position indisponible : l'appareil n'a pas pu la relever/)).toBeVisible();
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('GEOLOCALISATION', sansPosition('POSITION_INDISPONIBLE'))]);
  });

  test('CP-20 : sans relevé, rien ne part', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, POSITION);
    await confirmer(page);
    await expect(alerte(page, 'Relevez votre position, ou confirmez sans la partager.')).toBeVisible();
    expect(serveur.envois).toEqual([]);
  });
});

test.describe('7.6 — refus, pannes et envois', () => {
  test('CP-21 : l’explication du serveur est rendue, la saisie reste, la reprise réussit', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, { mecanismes: DONNEES.mecanismes.signature,
      envoi: (route, rang) => route.fulfill(rang === 0 ? json(DONNEES.refus, 422) : json(DONNEES.occurrence)) });
    await choix(page, 'Taper son nom (sans tracer)').click();
    await ecrireLeNom(page);
    await confirmer(page);
    await expect(alerte(page, DONNEES.refus.detail)).toBeVisible();
    await expect(page.getByLabel('Nom de qui signe')).toHaveValue(DONNEES.signataire);
    await verifierLAccessibilite(page, 'preuve — refus');
    await confirmer(page);
    await attendreLeSucces(page);
    expect(serveur.envois.length).toBe(2);
  });

  test('CP-22 : un refus sans explication reste lisible', async ({ page }) => {
    await ouvrirLesPreuves(page, { envoi: (route) => route.fulfill({ status: 500, body: '<html>' }) });
    await confirmer(page);
    await expect(alerte(page, 'Confirmation refusée (500)')).toBeVisible();
    await expect(confirmation(page)).toBeEnabled();
  });

  test('CP-23 : le réseau tombé avant l’envoi se dit en français, et rien n’est mis en file', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, { envoi: (route) => route.abort('internetdisconnected') });
    await confirmer(page);
    await expect(alerte(page, 'Le serveur ne répond pas : confirmez hors ligne')).toBeVisible();
    await expect(page.getByText(/failed to fetch/i)).toHaveCount(0);
    await expect(page.getByText('Aucune saisie depuis le téléchargement.')).toBeVisible();
    expect(serveur.envois.length).toBe(1);
  });

  test('CP-24 : deux touches pendant l’envoi ne confirment qu’une fois', async ({ page }) => {
    let repondre = () => {};
    const attente = new Promise<void>((resolution) => (repondre = resolution));
    const serveur = await ouvrirLesPreuves(page, { envoi: async (route) => {
      await attente;
      await route.fulfill(json(DONNEES.occurrence));
    } });
    await confirmer(page);
    await expect(confirmation(page)).toBeDisabled();
    await confirmation(page).click({ force: true });
    repondre();
    await attendreLeSucces(page);
    expect(serveur.envois.length).toBe(1);
  });
});

test.describe('7.6 — accessibilité et mise en page', () => {
  test('CP-25 : axe-core sans violation dans chaque état', async ({ page }) => {
    await ouvrirLaFiche(page);
    await verifierLAccessibilite(page, 'preuve — fermé');
    await choix(page, 'Réalisé').click();
    await ouverture(page).click();
    await expect(confirmation(page)).toBeVisible();
    await verifierLAccessibilite(page, 'preuve — choix du mécanisme');
    await choix(page, 'Signature de l’usager').click();
    await tracer(page);
    await verifierLAccessibilite(page, 'preuve — tracé');
    await choix(page, 'Taper son nom (sans tracer)').click();
    await verifierLAccessibilite(page, 'preuve — nom tapé');
    await choix(page, 'Confirmation géolocalisée sur place').click();
    await page.getByRole('button', { name: 'Confirmer sans partager ma position' }).click();
    await verifierLAccessibilite(page, 'preuve — position');
    await confirmer(page);
    await attendreLeSucces(page);
    await verifierLAccessibilite(page, 'preuve — confirmé');
  });

  for (const { nom, ...format } of DONNEES.formats as { nom: string; width: number; height: number }[]) {
    test(`CP-26 : ${nom} — sans débordement ni recouvrement, cibles de 44 px`, async ({ page }) => {
      await page.setViewportSize(format);
      await ouvrirLesPreuves(page);
      for (const mecanisme of ['Signature de l’usager', 'Confirmation géolocalisée sur place']) {
        await choix(page, mecanisme).click();
        await verifierAucunDebordement(page, `preuve — ${mecanisme} — ${nom}`);
        await verifierAucunRecouvrementGeneral(page, `preuve — ${mecanisme} — ${nom}`);
        const petites = await page.locator('[role="button"], [role="radio"], [role="tab"], input, textarea')
          .evaluateAll((elements, largeur) => elements.map((element) => ({ element, b: element.getBoundingClientRect() }))
            .filter(({ b }) => b.height > 0 && (b.height < 44 || b.width < 44 || b.x < 0 || b.right > largeur + 1))
            .map(({ element, b }) => `${element.getAttribute('aria-label')} ${Math.round(b.width)}×${Math.round(b.height)}`),
          format.width);
        expect(petites, 'cibles trop petites ou hors de la fenêtre').toEqual([]);
      }
    });
  }

  test('CP-27 : tourner l’appareil garde la saisie', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrirLesPreuves(page, { mecanismes: DONNEES.mecanismes.signature });
    await choix(page, 'Taper son nom (sans tracer)').click();
    await ecrireLeNom(page);
    await page.setViewportSize({ width: 844, height: 390 });
    await expect(page.getByLabel('Nom de qui signe')).toHaveValue(DONNEES.signataire);
    await expect(choix(page, 'Taper son nom (sans tracer)')).toHaveAttribute('aria-checked', 'true');
  });

  test('CP-28 : tout se fait au clavier', async ({ page }) => {
    const serveur = await ouvrirLesPreuves(page, { mecanismes: DONNEES.mecanismes.signature });
    const atteindre = async (nom: string) => {
      for (let pas = 0; pas < 40; pas++) {
        if (await page.evaluate(() => document.activeElement?.getAttribute('aria-label')) === nom) return;
        await page.keyboard.press('Tab');
      }
      throw new Error(`« ${nom} » n’est pas atteint au clavier`);
    };
    await expect(confirmation(page)).toBeVisible();
    await page.getByRole('radio', { name: 'Signature de l’usager' }).focus();
    await atteindre('Nom de qui signe');
    await page.keyboard.type(DONNEES.signataire);
    await atteindre('Taper son nom (sans tracer)');
    await page.keyboard.press('Enter');
    await expect(choix(page, 'Taper son nom (sans tracer)')).toHaveAttribute('aria-checked', 'true');
    await atteindre('Confirmer maintenant');
    await page.keyboard.press('Enter');
    await attendreLeSucces(page);
    expect(serveur.envois).toEqual([envoye('SIGNATURE_DE_L_USAGER', signature())]);
  });
});
