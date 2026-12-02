import { Page, Route, expect, test } from '@playwright/test';

import DONNEES from '../donnees/regles-de-travail.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-583 (ADR-0185) : un écart à une règle de travail est un conflit d'assignation comme les autres — dit en clair
 * (la règle, la limite, de combien), accepté avec un motif, ou levé par dérogation si l'établissement le bloque. Cas :
 * `regles-de-travail.cas.md`; données : `donnees/regles-de-travail.json`.
 */
const panneau = (page: Page) => page.locator('ts-occurrence-choisie');

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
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

/** Le serveur tel que l'établissement l'a réglé : la règle de travail avertit, ou bloque. */
async function servirLAssignation(page: Page, bloque: boolean, recues: Record<string, unknown>[]): Promise<void> {
  await page.route(`**/api/planification/occurrences/${DONNEES.visite}/assignation`, async (route: Route) => {
    const corps = route.request().postDataJSON() as Record<string, unknown>;
    recues.push(corps);
    if (bloque) {
      return route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, title: 'Assignation bloquée', conflits: [DONNEES.conflitBloquant], derogeable: true } });
    }
    if (!corps['motifDAcceptation']) {
      return route.fulfill({ status: 409, contentType: 'application/problem+json',
        json: { status: 409, title: 'Avertissements à accepter', conflits: [DONNEES.conflit], derogeable: false } });
    }
    return route.fallback();
  });
}

async function assigner(page: Page): Promise<void> {
  await panneau(page).getByRole('button', { name: 'Assigner', exact: true }).click();
  await panneau(page).getByRole('checkbox', { name: DONNEES.intervenant }).check();
  await panneau(page).getByRole('button', { name: 'Assigner', exact: true }).last().click();
}

test.describe('US-583 — règles de travail à l’assignation', () => {
  test('CE-583-E1 et E2 — l’écart dit la règle et de combien; accepté avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    const recues: Record<string, unknown>[] = [];
    await servirLAssignation(page, false, recues);
    await page.goto(`/agenda?occurrence=${DONNEES.visite}`);
    await assigner(page);
    await expect(panneau(page).getByRole('alert').first()).toContainText(DONNEES.alerte);
    await verifierLEtat(page, 'Agenda — règle de travail franchie');

    await panneau(page).getByLabel('Motif d\'acceptation').fill(DONNEES.motif);
    await panneau(page).getByRole('button', { name: 'Accepter et assigner' }).click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annonce })).toBeAttached();
    expect(recues.at(-1)).toMatchObject({ motifDAcceptation: DONNEES.motif, derogation: false });
  });

  test('CE-583-E3 — bloquée par l’établissement, la règle s’offre à la dérogation', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await servirLAssignation(page, true, []);
    await page.goto(`/agenda?occurrence=${DONNEES.visite}`);
    await assigner(page);
    await expect(panneau(page).getByRole('alert').first()).toContainText('Bloquant — Règle de travail franchie');
    await expect(panneau(page).getByRole('textbox', { name: 'Motif de la dérogation' })).toBeVisible();
    await expect(panneau(page).getByRole('button', { name: 'Déroger et assigner' })).toBeVisible();
  });
});
