import { Page, expect } from '@playwright/test';

import { lireLeScenario } from '../moteur/scenario';
import { FILM_BASE, Scene, motif } from '../moteur/scene';
import type { Geste } from '../moteur/tournage';

/**
 * Ce que partagent les diapositives de l'intervenante : les données du scénario, le départ d'une diapositive tournée
 * seule, et les gestes répétés d'un écran à l'autre.
 */

const PARTAGE = lireLeScenario('intervenante').partage;

/** Une famille de données partagées du scénario (`partage` du JSON), exigée présente. */
export function partage(famille: string): Readonly<Record<string, string>> {
  const valeurs = PARTAGE[famille];
  if (typeof valeurs !== 'object' || valeurs === null) throw new Error(`Donnée partagée « ${famille} » absente du scénario.`);
  return valeurs as Readonly<Record<string, string>>;
}

export const USAGER = { identifiant: partage('usager')['identifiant']!, nom: partage('usager')['nom']! };
export const DOSSIER = `/usagers/${USAGER.identifiant}`;

export const JOUR_MS = 86_400_000;
export const FUSEAU = 'America/Montreal';
/** Aujourd'hui, au calendrier de l'établissement. */
export const AUJOURDHUI = jourCivil(new Date());

export function jourCivil(instant: Date): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU }).format(instant);
}

export const dansJours = (jours: number): string => jourCivil(new Date(Date.now() + jours * JOUR_MS));

/** Un instant d'un jour civil de l'établissement : le décalage du fuseau, heure avancée ou non, se lit à ce jour. */
export function instantDe(jour: string, heure: string): string {
  const decalage = new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU, timeZoneName: 'longOffset' })
    .formatToParts(new Date(`${jour}T14:00:00Z`)).find((partie) => partie.type === 'timeZoneName')!.value.replace('GMT', '');
  return new Date(`${jour}T${heure}:00${decalage}`).toISOString();
}

// ————— Départs et navigation —————

/** Hors champ : l'écran d'où part une diapositive tournée sans la précédente. */
export function depuis(chemin: string): Geste {
  return async ({ page }) => {
    await page.goto(chemin, { waitUntil: 'networkidle' });
    await expect(page).toHaveURL(new RegExp(`${motif(chemin)}$`));
  };
}

export const depuisLeDossier = (onglet: string): Geste => depuis(`${DOSSIER}/${onglet}`);

/** Un onglet du dossier de l'usagère, par son lien. */
export async function ouvrirLOnglet(scene: Scene, onglet: string): Promise<void> {
  const sections = scene.page.getByRole('navigation', { name: 'Sections du dossier' });
  const lien = sections.getByRole('link', { name: onglet, exact: true });
  const adresse = (await lien.getAttribute('href')) ?? '';
  await scene.cliquer(lien);
  // Le titre, au nom de l'usagère, est le même d'un onglet à l'autre : seule l'adresse dit que l'onglet a changé.
  await expect(scene.page).toHaveURL(new RegExp(`${motif(adresse)}$`));
  await expect(scene.titre(USAGER.nom)).toBeVisible();
  await scene.page.waitForLoadState('networkidle');
}

// ————— Lectures et messages —————

/** Les messages s'empilent et partent seuls après trois secondes : on constate leur passage, on montre le résultat. */
export async function messageAnnonce(scene: Scene, texte: string | RegExp): Promise<void> {
  await expect(scene.page.getByRole('region', { name: 'Messages' }).getByText(texte).first()).toBeVisible();
}

/** Un message survolé reste affiché et recouvre ce qui est dessous (pagination, bas de formulaire) : on s'en écarte. */
export async function laisserPartirLesMessages({ page }: Scene): Promise<void> {
  await page.mouse.move(640, 90);
  await expect(page.getByRole('region', { name: 'Messages' }).locator('.message')).toHaveCount(0);
}

// ————— Hors champ : l'API sous la session filmée —————

/** L'adresse entière : en mobile, l'application est servie par un autre port que l'API. */
export async function lire<T>(page: Page, chemin: string): Promise<T> {
  const reponse = await page.request.get(`${FILM_BASE}${chemin}`);
  expect(reponse.ok(), `GET ${chemin}`).toBe(true);
  return (await reponse.json()) as T;
}

