import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/derogation-aux-conflits.json' with { type: 'json' };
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
 * US-585 (ADR-0184) : un conflit bloquant se lève par une dérogation motivée du pilotage, par un geste exprès distinct
 * de l'assignation; sans motif, rien ne part. Cas : `derogation-aux-conflits.cas.md`; données :
 * `donnees/derogation-aux-conflits.json`.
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

test.describe('US-585 — dérogation tracée à un conflit d’assignation', () => {
  test('CE-585-E1 à E3 — bloquée, offerte, refusée sans motif, puis levée et consignée', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto(`/agenda?occurrence=${DONNEES.rencontre.identifiant}`);
    await expect(panneau(page).getByRole('heading', { level: 2 })).toHaveText(DONNEES.rencontre.titreDuPanneau);

    await panneau(page).getByRole('button', { name: 'Assigner', exact: true }).click();
    await panneau(page).getByRole('checkbox', { name: DONNEES.intervenant }).check();
    await panneau(page).getByRole('button', { name: 'Assigner', exact: true }).last().click();
    const alerte = panneau(page).getByRole('alert').first();
    await expect(alerte).toContainText(DONNEES.alerte);
    await expect(alerte).toContainText(DONNEES.conflit);
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annonceDuBlocage })).toBeAttached();
    await expect(panneau(page).getByLabel('Motif d\'acceptation')).toHaveCount(0);
    const motif = panneau(page).getByRole('textbox', { name: 'Motif de la dérogation' });
    await expect(motif).toHaveAccessibleDescription(new RegExp(DONNEES.aideDeLaDerogation));
    const deroger = panneau(page).getByRole('button', { name: 'Déroger et assigner' });
    await expect(deroger).toBeVisible();
    await verifierLEtat(page, 'Agenda — dérogation offerte');

    await deroger.click();
    await expect(panneau(page).getByRole('alert').filter({ hasText: DONNEES.motifObligatoire })).toBeVisible();
    await verifierLEtat(page, 'Agenda — dérogation sans motif');

    await motif.fill(DONNEES.motif);
    await deroger.click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annonce })).toBeAttached();
    await expect(panneau(page)).toContainText(DONNEES.trace);
    await expect(panneau(page).getByRole('form')).toHaveCount(0);
    await verifierLEtat(page, 'Agenda — dérogation consignée');
  });
});
