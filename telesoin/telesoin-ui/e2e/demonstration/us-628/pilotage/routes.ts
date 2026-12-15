import { Locator, Page, expect } from '@playwright/test';

import { ecrireParLApi } from './ecriture';
import { Scene } from '../moteur/scene';
import { MARDI, iso, jourDuFilm } from './dates';
import { annuler, lire, occurrencesDuJour } from './planification';

/**
 * La journée des routes : cinq visites de l'équipe de Rimouski, dont une à une adresse qui n'existe pas. Les adresses
 * sont publiques (OpenStreetMap); aucune donnée d'usager.
 */

export const EQUIPE_DES_ROUTES = 'Soutien à domicile — Rimouski (démonstration des routes)';
const EQUIPE_DES_ROUTES_ID = 'eb000000-0000-4000-8000-000000000203';
const ROUTES = `/api/planification/equipes/${EQUIPE_DES_ROUTES_ID}/routes`;
export const ADRESSES = [
  '300, avenue de la Cathédrale, Rimouski', '150, avenue Rouleau, Rimouski',
  '1, rue Saint-Germain Est, Rimouski', "35, rue de l'Évêché Ouest, Rimouski",
] as const;
export const INTROUVABLE = '1, rue Inexistante, Nulle-Part-sur-Mer';
/** L'optimisation interroge le géocodeur, le moteur de trajets et l'optimiseur. */
const DELAI_DE_L_OPTIMISEUR = { timeout: 90_000 };

export const jourDesRoutes = (): string => iso(jourDuFilm(MARDI));

interface Choix { readonly id: string; readonly code: string | null }

export async function valeur(page: Page, type: string, code: string): Promise<string> {
  const trouvee = (await lire<readonly Choix[]>(page, `/api/referentiels/${type}`)).find((une) => une.code === code);
  if (!trouvee) throw new Error(`Référentiel ${type} : « ${code} » absent.`);
  return trouvee.id;
}

export async function planifierUneVisiteDesRoutes(page: Page, lieu: string, jour: string): Promise<void> {
  await ecrireParLApi(page, '/api/planification/interventions', {
    equipe: EQUIPE_DES_ROUTES_ID, usager: null, lieu, premierJour: jour,
    service: await valeur(page, 'service-offert', 'SOINS_INFIRMIERS'),
    mode: await valeur(page, 'mode-d-intervention', 'VISITE_A_DOMICILE'),
    priorite: await valeur(page, 'priorite-d-intervention', 'REGULIERE'),
    dureeMinutes: 30, fenetreDebut: '09:00', fenetreFin: '15:00',
    recurrence: null, competences: [], demande: null, plan: null,
  });
}

export async function retirerLesVisitesDesRoutes(page: Page, jour: string, lieu = ''): Promise<void> {
  const visites = await occurrencesDuJour(page, EQUIPE_DES_ROUTES_ID, jour);
  await annuler(page, visites.filter((une) => une.lieu.startsWith(lieu)));
}

/** Une journée neuve : celle d'un tournage précédent est annulée, sans quoi ses visites s'ajouteraient aux cinq. */
export async function preparerLaJournee(page: Page): Promise<void> {
  await retirerLesVisitesDesRoutes(page, jourDesRoutes());
  for (const lieu of [...ADRESSES, INTROUVABLE]) await planifierUneVisiteDesRoutes(page, lieu, jourDesRoutes());
}

/** Diapositive tournée seule : la journée et son plan existent déjà, ou se font par l'API. */
export async function exigerUnPlan(page: Page): Promise<void> {
  const visites = await occurrencesDuJour(page, EQUIPE_DES_ROUTES_ID, jourDesRoutes());
  const lu = await page.request.get(`${ROUTES}?jour=${jourDesRoutes()}`);
  if (visites.length === ADRESSES.length + 1 && lu.ok() && (await lu.text()).includes('"version"')) return;
  await preparerLaJournee(page);
  await ecrireParLApi(page, `${ROUTES}/optimisation`, { jour: jourDesRoutes(), motif: null });
}

export async function choisirLaJournee(scene: Scene): Promise<void> {
  await scene.choisir(scene.page.getByLabel('Équipe', { exact: true }), EQUIPE_DES_ROUTES);
  await scene.fixer(scene.page.getByLabel('Jour', { exact: true }), jourDesRoutes());
}

/** L'écran des routes sur le plan du jour, laissé par la diapositive précédente ou rouvert hors champ. */
export async function ouvrirLePlan({ page }: Scene): Promise<void> {
  await page.goto('/routes', { waitUntil: 'networkidle' });
  await page.getByLabel('Équipe', { exact: true }).selectOption({ label: EQUIPE_DES_ROUTES });
  await page.getByLabel('Jour', { exact: true }).fill(jourDesRoutes());
  await page.getByRole('button', { name: 'Lire le plan' }).click();
  await expect(sequences(page).first()).toBeVisible();
}

export const sequences = (page: Page): Locator => page.getByRole('table', { name: /^Séquence de la route de / });

export const etatDuPlan = (page: Page): Locator => page.getByRole('status').filter({ hasText: /Version \d+ — / }).first();

export async function versionAffichee(page: Page): Promise<number> {
  await expect(etatDuPlan(page)).toBeVisible();
  return Number(/Version (\d+) — /.exec(await etatDuPlan(page).innerText())?.[1]);
}

/** Attend, puis montre, la version que le dernier geste a produite. */
export async function montrerLaVersion(scene: Scene, texte: string | RegExp): Promise<void> {
  await expect(etatDuPlan(scene.page)).toContainText(texte, DELAI_DE_L_OPTIMISEUR);
  await scene.montrer(etatDuPlan(scene.page));
}
