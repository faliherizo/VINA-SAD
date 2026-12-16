import { Locator, Page, expect } from '@playwright/test';

import { ecrireParLApi } from './ecriture';
import { Scene } from '../moteur/scene';
import { cocher, voirLeMessage } from './gestes';
import { iso, jourLong, lundiDe } from './dates';

/** Planifier à l'écran et lire l'agenda d'une équipe : les gestes communs aux diapositives 7 à 10 et 20. */

export const EQUIPE_DU_FILM = 'Soutien à domicile — secteur Nord';
export const EQUIPE_DU_FILM_ID = 'ea000000-0000-4000-8000-000000000001';
export const INTERVENANTE = 'inf.tremblay';
export const REMPLACANTE = 'inf.cote';
const MOTIF_DE_NETTOYAGE = 'Nettoyage de la démonstration';

export interface Occurrence {
  readonly identifiant: string;
  readonly debut: string;
  readonly lieu: string;
  readonly statut: 'PREVUE' | 'DEPLACEE' | 'ANNULEE';
  readonly participants: readonly { readonly intervenant: string }[];
}

interface Agenda { readonly jours: readonly { readonly date: string; readonly occurrences: readonly Occurrence[] }[] }

// ————— Hors champ : par l'API —————

export async function lire<T>(page: Page, chemin: string): Promise<T> {
  const reponse = await page.request.get(chemin);
  expect(reponse.status(), `GET ${chemin}`).toBe(200);
  return (await reponse.json()) as T;
}

export async function occurrencesDuJour(page: Page, equipe: string, jour: string): Promise<readonly Occurrence[]> {
  const agenda = await lire<Agenda>(page, `/api/planification/equipes/${equipe}/agenda?vue=JOUR&jour=${jour}`);
  return agenda.jours.filter(({ date }) => date === jour).flatMap(({ occurrences }) => occurrences)
    .filter(({ statut }) => statut !== 'ANNULEE');
}

export async function annuler(page: Page, occurrences: readonly Occurrence[]): Promise<void> {
  for (const { identifiant } of occurrences) {
    await ecrireParLApi(page, `/api/planification/occurrences/${identifiant}/annulation`, { motif: MOTIF_DE_NETTOYAGE });
  }
}

/**
 * Annule ce que cette diapositive a planifié ces jours-là, tournage courant ou tournage interrompu : l'agenda se
 * retrouve par le lieu, que seul le film écrit ainsi.
 */
export async function retirerLesVisites(page: Page, lieu: string, ...jours: readonly Date[]): Promise<void> {
  for (const jour of jours) {
    const duFilm = (await occurrencesDuJour(page, EQUIPE_DU_FILM_ID, iso(jour))).filter((une) => une.lieu.startsWith(lieu));
    await annuler(page, duFilm);
  }
}

// ————— À l'écran : le formulaire de planification —————

export const formulaire = (page: Page): Locator => page.getByRole('form', { name: 'Planifier une intervention' });

export async function ouvrirLaPlanification(scene: Scene): Promise<void> {
  await scene.cliquer(scene.page.getByRole('button', { name: 'Planifier une intervention', exact: true }));
  await expect(formulaire(scene.page)).toBeVisible();
}

export async function choisirLaNature(scene: Scene): Promise<void> {
  const champs = formulaire(scene.page);
  await scene.choisir(champs.getByLabel('Équipe responsable'), EQUIPE_DU_FILM);
  await scene.choisir(champs.getByLabel('Mode', { exact: true }), scene.donnee('mode'));
  await scene.choisir(champs.getByLabel('Service', { exact: true }), scene.donnee('service'));
  await scene.choisir(champs.getByLabel('Priorité', { exact: true }), scene.donnee('priorite'));
}

export async function choisirLUsagere(scene: Scene): Promise<void> {
  const champs = formulaire(scene.page);
  await scene.taper(champs.getByRole('combobox', { name: /Usager/ }), scene.donnee('recherche'));
  const suggestion = champs.getByRole('option').filter({ hasText: scene.donnee('usager') });
  await expect(suggestion).toHaveCount(1);
  await scene.cliquer(suggestion);
}

export async function fixerLeMoment(scene: Scene, jour: Date): Promise<void> {
  const champs = formulaire(scene.page);
  await scene.taper(champs.getByLabel('Lieu'), scene.suffixe(scene.donnee('lieu')));
  await scene.fixer(champs.getByLabel('Premier jour'), iso(jour));
  await scene.fixer(champs.getByLabel('Fenêtre : de'), scene.donnee('de'));
  await scene.fixer(champs.getByLabel('Fenêtre : à'), scene.donnee('a'));
}

export async function fixerLaDuree(scene: Scene, minutes: string): Promise<void> {
  await scene.taper(formulaire(scene.page).getByLabel('Durée (minutes)'), minutes);
}

/** Envoie le formulaire et montre la confirmation. */
export async function envoyerLaPlanification(scene: Scene): Promise<void> {
  const reponse = scene.page.waitForResponse((une) => une.request().method() === 'POST'
    && new URL(une.url()).pathname === '/api/planification/interventions');
  await scene.cliquer(formulaire(scene.page).getByRole('button', { name: 'Planifier', exact: true }));
  expect((await reponse).status(), 'la planification est acceptée').toBe(201);
  await voirLeMessage(scene, 'Intervention planifiée.');
}

/** Toute la planification d'un trait, quand la diapositive démontre ce qui vient après elle. */
export async function planifier(scene: Scene, jour: Date): Promise<void> {
  await ouvrirLaPlanification(scene);
  await choisirLaNature(scene);
  await choisirLUsagere(scene);
  await fixerLeMoment(scene, jour);
  await fixerLaDuree(scene, scene.donnee('duree'));
  await envoyerLaPlanification(scene);
}

// ————— À l'écran : l'agenda de l'équipe —————

export const panneau = (page: Page): Locator => page.locator('ts-occurrence-choisie');
export const gestesDuPanneau = (page: Page): Locator => panneau(page).getByRole('group', { name: 'Gestes sur l’occurrence' });
export const colonne = (page: Page, jour: Date): Locator =>
  page.getByRole('list', { name: `Interventions, ${jourLong(jour)}` });

/** La visite à son heure, hors de celles qu'un tournage passé a annulées. */
export const visiteA = (page: Page, jour: Date, heure: string): Locator =>
  colonne(page, jour).getByRole('button', { name: new RegExp(`^${heure} à `) }).filter({ hasNotText: 'Annulée' });

export async function montrerLaSemaineDe(scene: Scene, jour: Date): Promise<void> {
  const { page } = scene;
  const equipe = page.getByRole('combobox', { name: 'Équipe', exact: true });
  if (!(await equipe.isVisible())) {
    await scene.choisir(page.getByLabel('Agenda de'), 'Une équipe');
    await scene.choisir(equipe, EQUIPE_DU_FILM);
    await page.waitForLoadState('networkidle');
  }
  await parcourirJusquALaSemaineDe(scene, jour);
}

async function parcourirJusquALaSemaineDe(scene: Scene, jour: Date): Promise<void> {
  const vise = iso(lundiDe(jour));
  // La période des anomalies s'écrit de la même façon, plus bas : seule celle de l'agenda nomme le fuseau.
  const periode = scene.page.getByText(/Du \d{4}-\d{2}-\d{2} au \d{4}-\d{2}-\d{2} · heures du fuseau/i).first();
  for (let semaine = 0; semaine < 12; semaine += 1) {
    // L'agenda se relit après une planification : la période lue avant la fin serait celle d'avant.
    await scene.page.waitForLoadState('networkidle');
    const avant = await periode.innerText();
    const affiche = /Du (\d{4}-\d{2}-\d{2})/i.exec(avant)?.[1] ?? '';
    if (affiche === vise) return;
    const sens = affiche < vise ? 'Suivant' : 'Précédent';
    await scene.cliquer(scene.page.getByRole('button', { name: sens, exact: true }));
    await expect(periode).not.toHaveText(avant);
  }
  throw new Error(`La semaine du ${vise} n'a pas été atteinte.`);
}

/** Ouvre la visite de la diapositive : le panneau porte son lieu suffixé, donc c'est bien elle. */
export async function ouvrirLaVisite(scene: Scene, jour: Date, heure = scene.donnee('de')): Promise<void> {
  const { page } = scene;
  const visites = visiteA(page, jour, heure);
  await expect(visites.first()).toBeVisible();
  const lieu = scene.suffixe(scene.donnee('lieu'));
  for (let rang = 0; rang < await visites.count(); rang += 1) {
    await scene.cliquer(visites.nth(rang));
    await expect(panneau(page)).toContainText(scene.donnee('lieu'));
    if ((await panneau(page).innerText()).includes(lieu)) return;
  }
  throw new Error(`Aucune visite « ${lieu} » à ${heure}.`);
}

/**
 * Assigne l'intervenante depuis le panneau. Un avertissement (charge, disponibilité) attend un motif; sans
 * avertissement, l'assignation passe aussitôt.
 */
export async function assignerLIntervenante(scene: Scene): Promise<void> {
  const { page } = scene;
  await scene.cliquer(gestesDuPanneau(page).getByRole('button', { name: 'Assigner' }));
  const assignation = panneau(page).getByRole('form', { name: 'Assigner des intervenants' });
  await cocher(scene, assignation.getByRole('checkbox', { name: INTERVENANTE }));
  await scene.cliquer(assignation.getByRole('button', { name: 'Assigner', exact: true }));
  const assignee = panneau(page).getByText(INTERVENANTE).first();
  const motif = assignation.getByLabel("Motif d'acceptation");
  await expect(motif.or(assignation.getByRole('alert')).or(assignee).first()).toBeVisible();
  if (await motif.isVisible()) {
    await scene.taper(motif, scene.donnee('acceptation'));
    await scene.cliquer(assignation.getByRole('button', { name: 'Accepter et assigner' }));
  }
  await expect(assignation).toBeHidden();
  await scene.montrer(assignee);
}
