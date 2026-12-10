import { Browser, BrowserContext, Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-m.json' with { type: 'json' };
import COMPTES from './donnees/comptes-ovh.json' with { type: 'json' };
import { ecrireParLApi } from './librairie/api-ovh';
import { ADRESSE_MOBILE, Reseau, relayerVersLaDemonstration, servirLApplicationMobile } from './librairie/mobile-ovh';
import { EXECUTION, Role, casOvh, seConnecter } from './librairie/ovh';

/**
 * Campagne OVH, section M (campagne-ovh.md) : l'application mobile de l'intervenante contre la vraie API de la
 * démonstration, rendue par son export web à la taille d'un téléphone (mobile-ovh.ts dit pourquoi ses appels sont
 * relayés). Deux visites d'aujourd'hui sont planifiées par l'API et assignées à l'intervenante; leur demi-heure est
 * tirée du suffixe, pour qu'une exécution du même jour ne retrouve pas les visites d'une autre. Un service se confirme
 * une fois rendu : avant la fin de la seconde visite, la section attend.
 */

test.describe.configure({ mode: 'serial' });

const texte = (valeur: unknown): string => String(valeur);
const FUSEAU = 'America/Montreal';
const OVH = (process.env['OVH_BASE'] ?? 'https://telesoin.vinaitsolution.com').replace(/\/+$/, '');
const AUJOURDHUI = new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU }).format(new Date());

const heure = (minutes: number): string =>
  `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
/** Une demi-heure entre 01:00 et 07:30, tirée du suffixe. */
const DEBUT = 60 + ([...EXECUTION].reduce((somme, lettre) => somme + lettre.charCodeAt(0), 0) % 14) * 30;
const VISITES = {
  enLigne: { debut: heure(DEBUT), fin: heure(DEBUT + 30) },
  horsLigne: { debut: heure(DEBUT + 30), fin: heure(DEBUT + 60) },
} as const;
type Visite = keyof typeof VISITES;

const [HEURES, MINUTES] = new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU, hour: '2-digit', minute: '2-digit',
  hourCycle: 'h23' }).format(new Date()).split(':').map(Number);
const MAINTENANT = (HEURES ?? 0) * 60 + (MINUTES ?? 0);
const TROP_TOT = MAINTENANT < DEBUT + 65;

const occurrences = new Map<Visite, string>();
let arreterLeServeur: () => void = () => undefined;

async function enCompte<T>(browser: Browser, compte: Role, geste: (page: Page) => Promise<T>): Promise<T> {
  const contexte = await browser.newContext({ baseURL: OVH });
  try {
    const page = await contexte.newPage();
    await seConnecter(page, compte);
    return await geste(page);
  } finally {
    await contexte.close();
  }
}

async function valeur(page: Page, type: string, code: string): Promise<string> {
  const valeurs = (await (await page.request.get(`/api/referentiels/${type}`)).json()) as { id: string; code: string }[];
  return valeurs.find((choix) => choix.code === code)?.id ?? '';
}

async function planifier(page: Page, usager: string, visite: Visite): Promise<string> {
  const { debut, fin } = VISITES[visite];
  const planification = (await ecrireParLApi(page, '/api/planification/interventions', {
    equipe: DONNEES.equipe, usager,
    service: await valeur(page, 'service-offert', DONNEES.service),
    mode: await valeur(page, 'mode-d-intervention', DONNEES.mode),
    priorite: await valeur(page, 'priorite-d-intervention', DONNEES.priorite),
    dureeMinutes: DONNEES.dureeMinutes, fenetreDebut: debut, fenetreFin: fin,
    premierJour: AUJOURDHUI, recurrence: null, competences: [], demande: null, plan: null,
    lieu: `${DONNEES.lieu} (${EXECUTION})`,
  })) as { occurrences: readonly { identifiant: string }[] };
  const occurrence = planification.occurrences[0]?.identifiant ?? '';
  await ecrireParLApi(page, `/api/planification/occurrences/${occurrence}/assignation`, {
    intervenants: [DONNEES.intervenante], toutesLesOccurrencesAVenir: false,
    motifDAcceptation: DONNEES.motifDeNettoyage, derogation: false,
  });
  return occurrence;
}

test.beforeAll(async ({ browser }) => {
  test.skip(TROP_TOT, `les visites de la section (${VISITES.enLigne.debut}–${VISITES.horsLigne.fin}) ne sont pas encore passées`);
  test.setTimeout(360_000);
  arreterLeServeur = await servirLApplicationMobile();
  await enCompte(browser, 'pilote', async (page) => {
    const trouves = (await (await page.request.get(
      `/api/registre-usagers/recherche?nom=${encodeURIComponent(DONNEES.usager)}&page=0&taille=10`)).json()) as
      { elements: readonly { identifiant: string }[] };
    const usager = trouves.elements[0]?.identifiant ?? '';
    for (const visite of Object.keys(VISITES) as Visite[]) occurrences.set(visite, await planifier(page, usager, visite));
  });
});

test.afterAll(async ({ browser }) => {
  arreterLeServeur();
  if (TROP_TOT) return;
  await enCompte(browser, 'pilote', async (page) => {
    for (const occurrence of occurrences.values()) {
      // Une visite confirmée refuse l'annulation : elle reste à l'historique, comme toute visite rendue.
      await ecrireParLApi(page, `/api/planification/occurrences/${occurrence}/annulation`,
        { motif: DONNEES.motifDeNettoyage }).catch(() => undefined);
    }
  });
});

/** Le témoin de la première connexion : chaque cas le reprend, la démonstration bornant les ouvertures de session. */
let temoins: Parameters<BrowserContext['addCookies']>[0] = [];

/** Connexion de l'intervenante sur l'application, jusqu'à « Ma journée »; une session déjà ouverte se reprend. */
async function seConnecterAuMobile(page: Page): Promise<void> {
  const journee = page.getByRole('heading', { name: 'Ma journée' });
  if (temoins.length > 0) {
    await page.context().addCookies(temoins);
    await page.goto(ADRESSE_MOBILE);
    await expect(journee.or(page.getByLabel('Votre identifiant'))).toBeVisible({ timeout: 30_000 });
    if (await journee.isVisible()) return;
  } else {
    await page.goto(ADRESSE_MOBILE);
  }
  await page.getByLabel('Votre identifiant').fill(COMPTES.comptes.intervenante.identifiant);
  await page.getByLabel('Votre mot de passe').fill(COMPTES.motDePasse);
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(journee).toBeVisible({ timeout: 30_000 });
  temoins = await page.context().cookies(OVH);
}

const enTete = (visite: Visite): string =>
  `${VISITES[visite].debut}–${VISITES[visite].fin} · ${DONNEES.nomDeLUsager}`;

/** La visite dans « Ma tournée », fermée ou ouverte; une visite annulée d'une exécution antérieure n'en est pas une. */
const ligne = (page: Page, visite: Visite): Locator =>
  page.getByRole('button', { name: new RegExp(`^${enTete(visite).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\. (?!Visite annulée)`) });

async function ouvrirLaFiche(page: Page, visite: Visite): Promise<void> {
  await page.getByRole('tab', { name: /Ma tournée/ }).click();
  await ligne(page, visite).click({ timeout: 30_000 });
  await expect(page.getByText('Adresse', { exact: true })).toBeVisible();
}

async function confirmer(page: Page, statut: string): Promise<void> {
  await page.getByRole('radio', { name: statut, exact: true }).click();
  await page.getByRole('button', { name: 'Mettre la confirmation en file' }).click();
}

const temoin = (page: Page, etat: RegExp): Locator => page.getByRole('button', { name: etat });

/** Le service rendu de l'occurrence, lu au serveur sous la session de l'intervenante. */
/** La nature de la dernière version du service rendu de la visite, telle que le serveur la tient; null s'il n'y en a pas. */
async function serviceRendu(page: Page, visite: Visite): Promise<string | null> {
  const reponse = await page.context().request.get(`${OVH}/api/services-rendus/occurrences/${occurrences.get(visite)}`);
  if (!reponse.ok()) return null;
  const occurrence = await reponse.json() as { serviceRendu?: { versions: { nature: string }[] } };
  return occurrence.serviceRendu?.versions.at(-1)?.nature ?? null;
}

test.describe('Campagne OVH — section M : application mobile sur l’API de la démonstration (intervenante)', () => {
  test.use({ baseURL: ADRESSE_MOBILE, viewport: { width: 360, height: 800 }, isMobile: true, hasTouch: true });
  const reseau: Reseau = { horsLigne: false };

  test.beforeEach(async ({ page }) => {
    reseau.horsLigne = false;
    await relayerVersLaDemonstration(page, reseau);
    await seConnecterAuMobile(page);
  });

  casOvh(DONNEES, 'OVH-M-1', async ({ page, dire }) => {
    await dire('journee');
    await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible();
    await dire('tournee');
    await page.getByRole('tab', { name: /Ma tournée/ }).click();
    await expect(ligne(page, 'enLigne')).toBeVisible({ timeout: 30_000 });
    await expect(ligne(page, 'horsLigne')).toBeVisible();
    await dire('fiche');
    await ouvrirLaFiche(page, 'enLigne');
    await dire('consignes');
    await expect(page.getByText('Consignes de sécurité', { exact: true })).toBeVisible();
    await expect(page.getByText("Plan d'intervention en vigueur", { exact: true })).toBeVisible();
    await dire('confirmer');
    await expect(page.getByText('Confirmer le service rendu', { exact: true })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-M-3', async ({ page, donnees, dire }) => {
    await dire('fiche');
    await ouvrirLaFiche(page, 'enLigne');
    await dire('note');
    await page.getByLabel('Texte de la note').fill(texte(donnees['texte']));
    // Le brouillon se garde après un court délai de saisie : la fiche se referme ensuite.
    await page.waitForTimeout(1_500);
    await dire('retour');
    await page.getByRole('button', { name: 'Retour à ma tournée' }).click();
    await expect(page.getByLabel('Texte de la note')).toHaveCount(0);
    await dire('reprise');
    await ligne(page, 'enLigne').click();
    await expect(page.getByLabel('Texte de la note')).toHaveValue(texte(donnees['texte']));
  });

  casOvh(DONNEES, 'OVH-M-2', async ({ page, donnees, dire }) => {
    await dire('fiche');
    await ouvrirLaFiche(page, 'enLigne');
    await dire('confirmer');
    await confirmer(page, texte(donnees['statut']));
    await dire('saisies');
    await expect(page.getByText('Mes saisies', { exact: true })).toBeVisible();
    await expect.poll(() => serviceRendu(page, 'enLigne'), { timeout: 30_000 }).toBe('REALISE');
  });

  casOvh(DONNEES, 'OVH-6.8-1', async ({ page, donnees, dire }) => {
    const context = page.context();
    await dire('tournee');
    await page.getByRole('tab', { name: /Ma tournée/ }).click();
    await expect(ligne(page, 'horsLigne')).toBeVisible({ timeout: 30_000 });
    await dire('reseau');
    reseau.horsLigne = true;
    await context.setOffline(true);
    await expect(temoin(page, /^État des envois : hors ligne/)).toBeVisible({ timeout: 15_000 });
    await dire('fiche');
    await ouvrirLaFiche(page, 'horsLigne');
    await dire('confirmer');
    await confirmer(page, texte(donnees['statut']));
    // L'envoi tenté aussitôt échoue sans réseau : l'application dit ce qui attend, et que rien n'est perdu.
    await dire('attente');
    await expect(page.getByText(/^Hors ligne : 1 saisie attend sur l’appareil/)).toBeVisible();
    await expect(page.getByRole('alert').filter({ hasText: /^Pas de réseau : .*1 en attente\. Rien n’est perdu/ }))
      .toBeVisible({ timeout: 20_000 });
    await dire('envois');
    await temoin(page, /^État des envois : hors ligne/).click();
    await expect(page.getByRole('heading', { name: "En attente sur l'appareil (1)" })).toBeVisible();
    expect(await serviceRendu(page, 'horsLigne'), 'rien n’est parti').toBeNull();
    await context.setOffline(false);
  });

  casOvh(DONNEES, 'OVH-6.9-1', async ({ page, donnees, dire }) => {
    const context = page.context();
    await dire('tournee');
    await page.getByRole('tab', { name: /Ma tournée/ }).click();
    await expect(ligne(page, 'horsLigne')).toBeVisible({ timeout: 30_000 });
    await dire('horsLigne');
    reseau.horsLigne = true;
    await context.setOffline(true);
    await ouvrirLaFiche(page, 'horsLigne');
    await dire('confirmer');
    await confirmer(page, texte(donnees['statut']));
    await expect(temoin(page, /^État des envois : hors ligne/)).toBeVisible({ timeout: 15_000 });

    await dire('retour');
    reseau.horsLigne = false;
    await context.setOffline(false);
    await expect.poll(() => serviceRendu(page, 'horsLigne'), { timeout: 60_000 }).toBe('REALISE');
    await dire('envois');
    await temoin(page, /^État des envois : /).click();
    await expect(page.getByText('Rien n’attend sur l’appareil.')).toBeVisible({ timeout: 30_000 });
  });
});
