import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * US-590 (ADR-0193; Devis 6.4, 6.5, 6.9, 5.6, 4.8, 10.1) — « Ma journée », écran d'ouverture de l'intervenante (M01).
 *
 * <p>Cas : `telesoin-mobile/src/intervenant/essais/cas-d-essai-journee.md` (JO-01 à JO-07); données :
 * `donnees/journee-de-l-intervenante.json`. Rendu web d'Expo à la taille d'un téléphone, serveur simulé.
 */

const DONNEES = JSON.parse(readFileSync(join(__dirname, 'donnees/journee-de-l-intervenante.json'), 'utf8'));
const TOURNEE = JSON.parse(readFileSync(join(__dirname, 'donnees/confirmer-avec-preuve.json'), 'utf8'));

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

interface VisiteDecrite {
  readonly occurrence: string;
  readonly usager: string;
  readonly service: string;
  readonly decalageEnMinutes: number;
  readonly dureeEnMinutes: number;
  readonly annulee?: boolean;
}

const deux = (n: number) => String(n).padStart(2, '0');
const jourDe = (d: Date) => `${d.getFullYear()}-${deux(d.getMonth() + 1)}-${deux(d.getDate())}`;
const heureDe = (d: Date) => `${deux(d.getHours())}:${deux(d.getMinutes())}`;

/**
 * Les visites placées aujourd'hui, à l'heure de l'appareil (paquet sans fuseau). Deux paquets comparés partagent leur
 * instant de référence : sans quoi une minute écoulée entre les deux déplacerait toutes les visites.
 */
function paquet(visites: readonly VisiteDecrite[], maintenant = Date.now()): unknown {
  const { fuseau: _sansFuseau, ...base } = TOURNEE.tournee;
  return {
    ...base,
    dossiers: DONNEES.dossiers,
    visites: visites.map((visite) => {
      const debut = new Date(maintenant + visite.decalageEnMinutes * 60_000);
      const fin = new Date(debut.getTime() + visite.dureeEnMinutes * 60_000);
      return {
        occurrence: visite.occurrence, jour: jourDe(debut), debut: heureDe(debut), fin: heureDe(fin), mode: 'Domicile',
        service: visite.service, lieu: null, usager: visite.usager, annulee: visite.annulee ?? false, versionDuService: 0,
      };
    }),
  };
}

interface Simulation {
  /** Le paquet servi : celui du matin, puis celui de l'après-midi. */
  paquet: unknown;
  /** Adresses à refuser en 503. */
  readonly enPanne?: readonly string[];
  /**
   * Réseau coupé : toute requête échoue comme sans réseau. `context.setOffline` ne suffit pas : une route interceptée
   * répond encore, hors ligne ou non.
   */
  horsLigne?: boolean;
}

async function simuler(page: Page, simulation: Simulation): Promise<void> {
  const compteurs = DONNEES.compteurs;
  await page.route('**/api/**', async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    if (simulation.horsLigne) return route.abort('internetdisconnected');
    if ((simulation.enPanne ?? []).some((adresse) => chemin.startsWith(adresse))) return route.fulfill(json({}, 503));
    if (chemin.startsWith('/api/navigation')) {
      return route.fulfill(json(DONNEES.onglets.map((c: string) => ({ chemin: c, module: 'simule' }))));
    }
    if (chemin.startsWith('/api/session')) return route.fulfill(json(TOURNEE.session));
    if (chemin.startsWith('/api/terrain/tournee')) return route.fulfill(json(simulation.paquet));
    if (chemin.startsWith('/api/terrain/synchronisations')) return route.fulfill(json({ resultats: [] }));
    // Le compteur « Tâches » compte ce que « Mes tâches » montre (US-610) : ses tâches, lues par état.
    if (chemin === '/api/taches') {
      const etat = new URL(route.request().url()).searchParams.get('etat') ?? '';
      return route.fulfill(json({ elements: compteurs.mesTaches[etat] ?? [], page: 0 }));
    }
    if (chemin === '/api/signatures/a-traiter') return route.fulfill(json(compteurs.aTraiter));
    if (chemin === '/api/echanges') return route.fulfill(json(compteurs.echanges));
    return route.fulfill(json([]));
  });
}

async function seConnecter(page: Page): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('inf.roy');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('heading', { name: 'Ma journée' })).toBeVisible({ timeout: 20_000 });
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

const compteur = (page: Page, titre: string, detail: string) => page.getByLabel(`${titre} : ${detail}`);

test.use({ viewport: { width: 390, height: 844 } });

test.describe('US-590 — « Ma journée » de l’intervenante (M01)', () => {
  test('JO-01 : l’écran d’ouverture, la prochaine visite et sa consigne, les quatre compteurs', async ({ page }) => {
    await simuler(page, { paquet: paquet(DONNEES.matin) });
    await seConnecter(page);
    await expect(page.getByRole('tab', { name: /Ma journée/ })).toHaveAttribute('aria-selected', 'true');
    await expect(page.getByText('Tremblay, Louise')).toBeVisible();
    await expect(page.getByText('⚠ Consigne : chien à attacher')).toBeVisible();
    await expect(page.getByText('Soins de plaie · 12, rue des Érables, Gaspé')).toBeVisible();
    const a = DONNEES.attendus;
    await expect(compteur(page, 'Visites', a.visites)).toBeVisible();
    await expect(compteur(page, 'Tâches', a.taches)).toBeVisible();
    await expect(compteur(page, 'À signer', a.aSigner)).toBeVisible();
    await expect(compteur(page, 'Messages', a.messages)).toBeVisible();
    await expect(page.getByText('Aucun changement à votre tournée depuis ce matin.')).toBeVisible();
    await verifierLEtat(page, 'journée — matin');
  });

  test('JO-02 : la journée et ses compteurs mènent à la tournée et aux tâches', async ({ page }) => {
    await simuler(page, { paquet: paquet(DONNEES.matin) });
    await seConnecter(page);
    await page.getByRole('button', { name: 'Ouvrir la tournée' }).click();
    await expect(page.getByRole('tab', { name: /Ma tournée/ })).toHaveAttribute('aria-selected', 'true');
    await page.getByRole('tab', { name: /Ma journée/ }).click();
    await page.getByRole('button', { name: `Tâches : ${DONNEES.attendus.taches}` }).click();
    await expect(page.getByRole('tab', { name: /Mes tâches/ })).toHaveAttribute('aria-selected', 'true');
    await page.getByRole('tab', { name: /Ma journée/ }).click();
    await page.getByRole('button', { name: `Visites : ${DONNEES.attendus.visites}` }).click();
    await expect(page.getByRole('tab', { name: /Ma tournée/ })).toHaveAttribute('aria-selected', 'true');
  });

  test('JO-03 : les changements depuis le premier paquet du jour, dans l’ordre de l’horaire', async ({ page }) => {
    const reference = Date.now();
    const simulation: Simulation = { paquet: paquet(DONNEES.matin, reference) };
    await simuler(page, simulation);
    await seConnecter(page);
    simulation.paquet = paquet(DONNEES.apresMidi, reference);
    await page.getByRole('tab', { name: /Ma tournée/ }).click();
    await page.getByRole('tab', { name: /Ma journée/ }).click();
    const lignes = page.getByText(/· visite (annulée|ajoutée|déplacée)/);
    await expect(lignes).toHaveCount(3);
    const textes = await lignes.allTextContents();
    expect(textes[0]).toMatch(/visite annulée — Tremblay, Louise$/);
    expect(textes[1]).toMatch(/visite ajoutée — Côté, Gilles$/);
    expect(textes[2]).toMatch(/visite déplacée \(était à .+\) — Gagnon, Roger$/);
    // La visite de 30 min est annulée : la suivante est celle qui a été ajoutée.
    await expect(page.getByRole('heading', { name: /^Prochaine visite/ })).toBeVisible();
    await expect(page.getByText('Côté, Gilles', { exact: true })).toBeVisible();
    await verifierLEtat(page, 'journée — changements');
  });

  test('JO-04 : un compteur en panne le dit, les autres restent', async ({ page }) => {
    await simuler(page, { paquet: paquet(DONNEES.matin), enPanne: ['/api/signatures'] });
    await seConnecter(page);
    await expect(compteur(page, 'À signer', DONNEES.attendus.indisponible)).toBeVisible();
    await expect(compteur(page, 'Tâches', DONNEES.attendus.taches)).toBeVisible();
    await verifierLEtat(page, 'journée — compteur en panne');
  });

  test('JO-05 : hors ligne, la journée vient de l’appareil et le dit', async ({ page, context }) => {
    const simulation: Simulation = { paquet: paquet(DONNEES.matin) };
    await simuler(page, simulation);
    await seConnecter(page);
    simulation.horsLigne = true;
    await context.setOffline(true);
    await page.getByRole('tab', { name: /Ma tournée/ }).click();
    await page.getByRole('tab', { name: /Ma journée/ }).click();
    await expect(page.getByText('Hors ligne : la journée vient de la tournée gardée sur l’appareil.')).toBeVisible();
    await expect(page.getByText('Tremblay, Louise')).toBeVisible();
    await expect(compteur(page, 'Messages', DONNEES.attendus.indisponible)).toBeVisible();
    await verifierLEtat(page, 'journée — hors ligne');
    await context.setOffline(false);
  });

  test('JO-06 : plus aucune visite à venir', async ({ page }) => {
    await simuler(page, { paquet: paquet([DONNEES.matin[0]]) });
    await seConnecter(page);
    await expect(page.getByText('Aucune visite à venir aujourd’hui.')).toBeVisible();
    await verifierLEtat(page, 'journée — rien à venir');
  });

  test('JO-07 : couché, la journée reste lisible et sans recouvrement', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await simuler(page, { paquet: paquet(DONNEES.matin) });
    await seConnecter(page);
    await expect(page.getByText('Tremblay, Louise')).toBeVisible();
    await verifierLEtat(page, 'journée — paysage');
  });
});
