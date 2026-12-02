import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/agenda-et-planification.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-575 (ADR-0181, note 8; maquette E09, Q-E01-2) : l'agenda refondu — bascule Jour/Semaine, colonnes nommées
 * (« À assigner » puis un intervenant), panneau de l'occurrence choisie dans le flux, gestes, anomalies à régler,
 * planification en trois groupes, occurrence dans l'adresse. Cas : `agenda-et-planification.cas.md`; données :
 * `donnees/agenda-et-planification.json`.
 */
const { visite: VISITE, rencontre: RENCONTRE } = DONNEES;

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page, compte: NomDeCompte, adresse = '/agenda'): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  // Le relevé désigne une occurrence de la doublure de la planification : « Régler » l'y retrouve.
  await page.route('**/api/planification/equipes/*/anomalies', (route) => route.fulfill({ json: DONNEES.anomalies }));
  await page.goto(adresse);
}

const bloc = (page: Page, identifiant: string) => page.locator(`[data-occurrence="${identifiant}"]`).first();
const panneau = (page: Page) => page.locator('ts-occurrence-choisie');
const titreDuPanneau = (page: Page) => panneau(page).getByRole('heading', { level: 2 });

async function agendaDeLEquipe(page: Page): Promise<void> {
  await page.getByLabel('Agenda de').selectOption('equipe');
  await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption(DONNEES.equipe);
  await page.getByRole('button', { name: 'Jour', exact: true }).click();
  await page.getByRole('button', { name: 'Suivant' }).click();
}

test.describe('Agenda de l’intervenante (E09)', () => {
  test('CE-575-01 à 03 — sa semaine en colonnes, le panneau au clavier, le focus rendu', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Agenda');
    await expect(page.getByRole('button', { name: 'Semaine', exact: true })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByLabel('Agenda de')).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Planifier une intervention' })).toHaveCount(0);
    const mardi = page.getByRole('list', { name: VISITE.colonne });
    const visite = mardi.getByRole('button');
    for (const fragment of VISITE.nomDuBloc) {
      await expect(visite).toHaveAccessibleName(new RegExp(fragment.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')));
    }
    await verifierLEtat(page, 'Agenda — intervenante, semaine');

    await visite.focus();
    await page.keyboard.press('Enter');
    await expect(titreDuPanneau(page)).toHaveText(VISITE.titreDuPanneau);
    await expect(titreDuPanneau(page)).toBeFocused();
    await expect(visite).toHaveAttribute('aria-current', 'true');
    await expect(page).toHaveURL(new RegExp(`/agenda\\?occurrence=${VISITE.identifiant}$`));
    await expect(panneau(page).getByRole('link', { name: 'Service rendu' })).toBeVisible();
    await expect(panneau(page).getByRole('button', { name: 'Assigner' })).toHaveCount(0);
    await verifierLEtat(page, 'Agenda — intervenante, occurrence ouverte');

    await panneau(page).getByRole('button', { name: 'Fermer l’occurrence et revenir à l’agenda' }).click();
    await expect(panneau(page)).toHaveCount(0);
    await expect(page).toHaveURL(/\/agenda$/);
    await expect(bloc(page, VISITE.identifiant)).toBeFocused();
  });

  test('CE-575-11 — une occurrence hors de sa portée est dite introuvable', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', `/agenda?occurrence=${RENCONTRE.identifiant}`);
    await expect(page.getByRole('alert').filter({ hasText: DONNEES.introuvable })).toBeVisible();
    await expect(page).toHaveURL(/\/agenda$/);
    await expect(page.getByRole('list', { name: VISITE.colonne })).toBeVisible();
    await verifierLEtat(page, 'Agenda — occurrence introuvable');
  });
});

test.describe('Agenda d’une équipe et planification (E09)', () => {
  test('CE-575-04 à 07 — colonnes par intervenant, anomalie réglée depuis l’agenda, annulation', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote');
    await agendaDeLEquipe(page);
    const colonnes = page.locator('ts-grille-de-l-agenda section h3');
    await expect(colonnes).toHaveCount(DONNEES.colonnesDuJour.length);
    for (const [rang, titre] of DONNEES.colonnesDuJour.entries()) {
      await expect(colonnes.nth(rang)).toContainText(titre);
    }
    await expect(bloc(page, RENCONTRE.identifiant)).toContainText(RENCONTRE.etat);
    await verifierLEtat(page, 'Agenda — équipe, jour');

    const anomalies = page.locator('ts-anomalies-a-regler');
    const regler = anomalies.getByRole('button', { name: DONNEES.regler });
    await expect(regler).toBeVisible();
    await regler.click();
    await expect(titreDuPanneau(page)).toHaveText(RENCONTRE.titreDuPanneau);
    await expect(titreDuPanneau(page)).toBeFocused();
    await expect(page).toHaveURL(new RegExp(`occurrence=${RENCONTRE.identifiant}`));
    await verifierLEtat(page, 'Agenda — équipe, occurrence ouverte par « Régler »');

    await panneau(page).getByRole('button', { name: 'Assigner', exact: true }).click();
    await verifierLEtat(page, 'Agenda — assignation ouverte dans le panneau');
    await panneau(page).getByRole('button', { name: 'Annuler', exact: true }).click();
    await panneau(page).getByLabel('Motif de l\'annulation').fill(DONNEES.annulation.motif);
    await panneau(page).getByRole('button', { name: 'Annuler l\'occurrence' }).click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annulation.annonce })).toBeAttached();
    await expect(panneau(page)).toContainText(`Annulée : ${DONNEES.annulation.motif}`);
    await expect(bloc(page, RENCONTRE.identifiant)).toContainText(`Annulée : ${DONNEES.annulation.motif}`);
    await expect(titreDuPanneau(page)).toBeFocused();
    await verifierLEtat(page, 'Agenda — occurrence annulée');
  });

  test('CE-575-08 et 09 — planifier dans le flux, en trois groupes', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote');
    const planifier = page.getByRole('button', { name: 'Planifier une intervention' });
    await planifier.click();
    await expect(planifier).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByRole('dialog')).toHaveCount(0);
    const formulaire = page.getByRole('form', { name: 'Planifier une intervention' });
    for (const groupe of DONNEES.planification.groupes) {
      await expect(formulaire.getByRole('group', { name: groupe, exact: true })).toBeVisible();
    }
    await expect(page.getByLabel('Équipe responsable')).toBeFocused();
    await verifierLEtat(page, 'Agenda — planification ouverte');

    await page.getByLabel('Équipe responsable').selectOption(DONNEES.equipe);
    await page.getByLabel('Mode', { exact: true }).selectOption({ label: DONNEES.planification.mode });
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.planification.service });
    await page.getByLabel('Priorité', { exact: true }).selectOption({ label: DONNEES.planification.priorite });
    await page.getByLabel('Lieu').fill(DONNEES.planification.lieu);
    await page.getByLabel('Premier jour').fill(DONNEES.planification.premierJour);
    await formulaire.getByRole('button', { name: 'Planifier', exact: true }).click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.planification.annonce })).toBeAttached();
    await expect(formulaire).toHaveCount(0);
    await expect(planifier).toBeFocused();
    // Planifiée sans intervenant, l'intervention n'entre à l'agenda de personne : elle se lit à celui de l'équipe.
    await page.getByLabel('Agenda de').selectOption('equipe');
    await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption(DONNEES.equipe);
    await expect(page.locator('ts-grille-de-l-agenda')).toContainText(DONNEES.planification.mode);
  });

  test('CE-575-10 — un lien gardé ouvre la journée de l’équipe sur l’occurrence', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', `/agenda?occurrence=${RENCONTRE.identifiant}`);
    await expect(titreDuPanneau(page)).toHaveText(RENCONTRE.titreDuPanneau);
    await expect(titreDuPanneau(page)).toBeFocused();
    await expect(page.getByRole('button', { name: 'Jour', exact: true })).toHaveAttribute('aria-pressed', 'true');
    await expect(bloc(page, RENCONTRE.identifiant)).toHaveAttribute('aria-current', 'true');
    await verifierLEtat(page, 'Agenda — occurrence ouverte par son adresse');
  });

  test('CE-575-12 — « Régler » au tableau de coordination ouvre l’agenda sur l’occurrence', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/accueil');
    await page.getByRole('link', { name: DONNEES.reglerALAccueil }).click();
    await expect(page).toHaveURL(new RegExp(`/agenda\\?occurrence=${RENCONTRE.identifiant}$`));
    await expect(titreDuPanneau(page)).toHaveText(RENCONTRE.titreDuPanneau);
    await expect(titreDuPanneau(page)).toBeFocused();
  });
});
