import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/pagination-des-tableaux.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * ADR-0198 et ADR-0205 : tout tableau qui peut dépasser dix lignes se pagine, par un même pied `ts-pagination`, qu'il
 * découpe ce qu'il a reçu ou demande chaque page au serveur. Témoin : la liste
 * des jours fériés. Cas : `pagination-des-tableaux.cas.md`; données : `donnees/pagination-des-tableaux.json`.
 */

async function ouvrir(page: Page, nombre: number): Promise<void> {
  await seConnecter(page, 'exploitation');
  await simulerLApi(page);
  const jours = DONNEES.jours.slice(0, nombre);
  await page.route('**/api/exploitation/jours-feries**', (route) => route.fulfill({
    json: { jours, aujourdHui: DONNEES.aujourdHui, couvertJusquAu: jours.at(-1)?.jour ?? null },
  }));
  await page.goto('/exploitation/jours-feries');
  await expect(page.getByRole('heading', { name: 'Jours fériés du contrat', level: 1 })).toBeVisible();
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 24);
    const commandes = navigation(page).getByRole('button');
    for (let rang = 0; rang < (await commandes.count()); rang++) {
      const boite = (await commandes.nth(rang).boundingBox())!;
      expect(Math.min(boite.width, boite.height), `${etat} — ${nom} : cible de pagination`).toBeGreaterThanOrEqual(44);
    }
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const region = (page: Page): Locator => page.getByRole('region', { name: DONNEES.region });
const navigation = (page: Page): Locator => page.getByRole('navigation', { name: DONNEES.navigation });
const lignes = (page: Page): Locator => region(page).locator('tbody tr');

async function verifierLaPage(page: Page, attendue: (typeof DONNEES.pages)[number]): Promise<void> {
  await expect(lignes(page)).toHaveCount(attendue.lignes);
  await expect(lignes(page).first()).toContainText(attendue.premier);
  await expect(navigation(page).getByRole('status')).toHaveText(attendue.etat);
  await expect(navigation(page).getByRole('button', { name: `Page ${attendue.numero}`, exact: true }))
    .toHaveAttribute('aria-current', 'page');
}

test.describe('Pagination des tableaux (ADR-0198)', () => {
  test('CE-PAG-01 — dix lignes tiennent sur une page : aucune navigation', async ({ page }) => {
    await ouvrir(page, DONNEES.peuDeJours);
    await expect(lignes(page)).toHaveCount(DONNEES.peuDeJours);
    await expect(navigation(page)).toHaveCount(0);
  });

  test('CE-PAG-02 à 06 — vingt-trois lignes : trois pages, à la souris comme au clavier', async ({ page }) => {
    await ouvrir(page, DONNEES.jours.length);
    const [premiere, deuxieme, troisieme] = DONNEES.pages;

    await verifierLaPage(page, premiere);
    await expect(navigation(page).getByRole('button', { name: 'Précédente' })).toHaveAttribute('aria-disabled', 'true');
    await verifierLEtat(page, 'Pagination — page 1');

    await navigation(page).getByRole('button', { name: 'Page 3', exact: true }).click();
    await verifierLaPage(page, troisieme);
    const suivante = navigation(page).getByRole('button', { name: 'Suivante' });
    await expect(suivante).toHaveAttribute('aria-disabled', 'true');
    await verifierLEtat(page, 'Pagination — dernière page');

    await suivante.focus();
    await page.keyboard.press('Enter');
    await verifierLaPage(page, troisieme);
    await expect(suivante).toBeFocused();

    const precedente = navigation(page).getByRole('button', { name: 'Précédente' });
    await precedente.focus();
    await page.keyboard.press('Enter');
    await verifierLaPage(page, deuxieme);
    await expect(precedente).toBeFocused();
    await verifierLEtat(page, 'Pagination — page 2');
  });
  test('CE-PAG-07 — tableau de coordination : douze intervenants, « Non assignées » au pied de chaque page', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.route('**/api/charges/travail**', (route) => route.fulfill({ json: DONNEES.charge.reponse }));
    await page.goto('/accueil');
    const carte = page.locator('ts-carte-de-l-accueil', { has: page.getByRole('heading', { name: DONNEES.charge.region }) });
    const entetes = carte.locator('tbody th');
    const pages = carte.getByRole('navigation', { name: DONNEES.charge.navigation });

    await expect(entetes).toHaveCount(11);
    await expect(entetes.first()).toHaveText(DONNEES.charge.premierePage);
    await expect(entetes.last()).toHaveText('Non assignées');
    await verifierLAccessibilite(page, 'Coordination — charge paginée');
    await pages.getByRole('button', { name: 'Suivante' }).click();
    await expect(entetes).toHaveText(DONNEES.charge.secondePage);
  });

  test('CE-PAG-08 — historique de la fiche : douze versions, la plus récente en tête', async ({ page }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    const { usager, versions, navigation: nom, premiereVersion, derniereVersion } = DONNEES.historique;
    await page.route(`**/api/registre-usagers/${usager}/fiche/historique`, (route) => route.fulfill({ json: versions }));
    await page.goto(`/usagers/${usager}/fiche/historique`);
    const titres = page.locator('section.ts-carte h2');
    const pages = page.getByRole('navigation', { name: nom });

    await expect(titres).toHaveCount(10);
    await expect(titres.first()).toContainText(premiereVersion);
    await verifierLAccessibilite(page, 'Historique de la fiche — paginé');
    await pages.getByRole('button', { name: 'Suivante' }).click();
    await expect(titres).toHaveCount(2);
    await expect(titres.last()).toContainText(derniereVersion);
  });

  test('CE-PAG-09 — registre des usagers : vingt-trois fiches, chaque page demandée au serveur (ADR-0205)', async ({ page }) => {
    const { registre } = DONNEES.serveur;
    const demandes = await servirParPages(page, '**/api/registre-usagers?**', registre.fiches.length,
      (debut, fin) => registre.fiches.slice(debut, fin), (corps) => corps);
    await seConnecter(page, 'intervenant');
    await page.goto(registre.chemin);
    const pages = page.getByRole('navigation', { name: registre.navigation });
    const [premiere, derniere] = registre.pages;

    await verifierLaPageServie(page, pages, premiere, page.getByRole('table', { name: /Fiches du registre/ }).locator('tbody tr'));
    await verifierLAccessibilite(page, 'Registre — page 1 sur 3');
    await pages.getByRole('button', { name: `Page ${derniere.numero}`, exact: true }).click();
    await verifierLaPageServie(page, pages, derniere, page.getByRole('table', { name: /Fiches du registre/ }).locator('tbody tr'));
    expect(demandes).toEqual(registre.demandes);
  });

  test('CE-PAG-10 — file des alertes : trente-quatre alertes, la page suivante remplace la précédente (ADR-0205)', async ({ page }) => {
    const { alertes } = DONNEES.serveur;
    const demandes = await servirParPages(page, '**/api/tableau-bord/alertes**', alertes.total,
      (debut, fin) => Array.from({ length: fin - debut }, (_, rang) => alerte(debut + rang)),
      (corps) => ({ page: corps, indicateurs: { total: alertes.total, prioritaires: 0, nonConsultees: alertes.total, anciennetePlusVieilleMinutes: 18 } }));
    await seConnecter(page, 'intervenant');
    await page.goto(alertes.chemin);
    const pages = page.getByRole('navigation', { name: alertes.navigation });
    const [premiere, deuxieme] = alertes.pages;

    await verifierLaPageServie(page, pages, premiere, page.locator('.ligne'));
    const suivante = pages.getByRole('button', { name: 'Suivante' });
    await suivante.focus();
    await page.keyboard.press('Enter');
    await verifierLaPageServie(page, pages, deuxieme, page.locator('.ligne'));
    await expect(suivante).toBeFocused();
    await verifierLAccessibilite(page, 'File des alertes — page 2 sur 4');
    expect(demandes).toEqual(alertes.demandes);
  });

  test('CE-PAG-11 — file des demandes : vingt-trois demandes, chaque page demandée au serveur (ADR-0205)', async ({ page }) => {
    const { demandes: file } = DONNEES.serveur;
    const demandes = await servirParPages(page, '**/api/demandes?**', file.total,
      (debut, fin) => Array.from({ length: fin - debut }, (_, rang) => ({
        ...file.modele, identifiant: `d-${debut + rang + 1}`, nomUsager: `Usager ${debut + rang + 1}`,
      })), (corps) => corps);
    await seConnecter(page, 'pilote');
    await page.goto(file.chemin);
    const pages = page.getByRole('navigation', { name: file.navigation });
    const [premiere, derniere] = file.pages;
    const lignesDeLaFile = page.getByRole('region', { name: 'File de travail' }).locator('tbody tr');

    await verifierLaPageServie(page, pages, premiere, lignesDeLaFile);
    await pages.getByRole('button', { name: `Page ${derniere.numero}`, exact: true }).click();
    await verifierLaPageServie(page, pages, derniere, lignesDeLaFile);
    await verifierLAccessibilite(page, 'File des demandes — dernière page');
    expect(demandes).toEqual(file.demandes);
  });
});

/** Sert de vraies pages de dix et note chaque demande, pour vérifier que seule la page voulue est lue. */
async function servirParPages(
  page: Page,
  adresse: string,
  total: number,
  extraire: (debut: number, fin: number) => unknown[],
  envelopper: (corps: object) => object,
): Promise<string[]> {
  const demandes: string[] = [];
  await simulerLApi(page);
  await page.route(adresse, async (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const numeroPage = Number(parametres.get('page') ?? 0);
    const taillePage = Number(parametres.get('taille') ?? 0);
    demandes.push(`page=${numeroPage} taille=${taillePage}`);
    const debut = numeroPage * taillePage;
    const elements = extraire(debut, Math.min(total, debut + taillePage));
    await route.fulfill({ json: envelopper({ elements, numeroPage, taillePage, total }) });
  });
  return demandes;
}

function alerte(rang: number): object {
  return {
    identifiant: `a1000000-0000-4000-8000-${String(rang).padStart(12, '0')}`,
    usager: '11111111-1111-4111-8111-111111111111',
    niveau: 'VIGILANCE', etat: 'GENEREE', parametre: 'SATURATION_OXYGENE', valeurDeclenchante: 90, seuilApplique: '≥ 92',
    motif: `Alerte numéro ${rang + 1}`, genereeA: '2026-08-18T08:12:00Z', minutesEcoulees: 18, escaladeRequise: false,
  };
}

async function verifierLaPageServie(
  page: Page,
  pages: Locator,
  attendue: { numero: number; etat: string; lignes: number; premier: string },
  lignesMontrees: Locator,
): Promise<void> {
  await expect(lignesMontrees).toHaveCount(attendue.lignes);
  await expect(lignesMontrees.first()).toContainText(attendue.premier);
  await expect(pages.getByRole('status')).toHaveText(attendue.etat);
  await expect(pages.getByRole('button', { name: `Page ${attendue.numero}`, exact: true })).toHaveAttribute('aria-current', 'page');
}
