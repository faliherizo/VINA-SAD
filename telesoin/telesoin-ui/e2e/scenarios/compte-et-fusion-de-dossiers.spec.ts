import { Page, Request, expect, test } from '@playwright/test';

import DONNEES from '../donnees/compte-et-fusion-de-dossiers.json' with { type: 'json' };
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
 * Critère 19.7, US-647 (ADR-0244) — la fusion de deux dossiers emporte les accès de la personne : le personnel voit
 * l'effet de chaque décision, l'usager en est avisé à sa connexion. Cas : `compte-et-fusion-de-dossiers.cas.md`.
 */

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string, cible: number): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cible);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** L'usager ouvre son suivi avec ces avis; chaque prise de connaissance reçue est gardée. */
async function ouvrirMonSuivi(page: Page, avis: readonly unknown[]): Promise<Request[]> {
  const lus: Request[] = [];
  await seConnecter(page, 'usager');
  await simulerLApi(page);
  await page.route('**/api/mes-avis-de-compte', (route) => route.fulfill({ json: avis }));
  await page.route('**/api/mes-avis-de-compte/*/lu', async (route) => {
    lus.push(route.request());
    await route.fulfill({ status: 204, body: '' });
  });
  await page.goto('/mon-suivi');
  return lus;
}

test.describe('Compte de l’usager et fusion de dossiers (US-647)', () => {
  test('CF-1 à CF-3 — le personnel voit l’effet de la fusion sur les accès, puis de son annulation', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/doublons-d-usagers');
    const propose = page.getByRole('region', { name: 'Tremblay, Louise et Tremblay, Louise M.' });
    await propose.getByLabel('Motif de la décision').fill('Même personne à l’index');
    await propose.getByRole('button', { name: 'Fusionner' }).click();
    await expect(page.getByText(DONNEES.textes.redirige).first()).toBeVisible();
    await verifierLEtat(page, 'Fusion — effet annoncé', 24);

    await page.getByLabel('Afficher aussi les doublons déjà décidés').check();
    const fusionne = page.getByRole('region', { name: 'Tremblay, Louise et Gagnon, Paul' });
    await expect(fusionne.locator('.effet')).toContainText('Accès de la personne');
    await expect(fusionne.locator('.effet')).toContainText(DONNEES.textes.suspenduCote);
    await expect(fusionne.locator('.effet')).toContainText(DONNEES.textes.reportes);
    await verifierLEtat(page, 'Fusion — compte suspendu, consentement reporté', 24);

    await fusionne.getByLabel('Motif de la décision').fill('Deux personnes : jumeaux');
    await fusionne.getByRole('button', { name: 'Annuler la fusion' }).click();
    await expect(fusionne.locator('.effet')).toContainText(DONNEES.textes.retabli);
    await verifierLEtat(page, 'Fusion annulée — comptes rétablis', 24);
  });

  test('CF-4 et CF-5 — l’usager du dossier versé est avisé à sa connexion, puis en prend connaissance', async ({ page }) => {
    test.slow();
    const lus = await ouvrirMonSuivi(page, DONNEES.avisRegroupe);
    const encart = page.getByRole('region', { name: DONNEES.textes.titre });
    await expect(encart).toContainText(DONNEES.textes.regroupe);
    await verifierLEtat(page, 'Mon suivi — avis de regroupement', 44);

    await encart.getByRole('button', { name: /J'ai compris/ }).click();
    await expect(encart).toHaveCount(0);
    await expect(page.locator('ts-avis-du-compte [aria-live="polite"]')).toHaveText(DONNEES.textes.retire);
    expect(lus).toHaveLength(1);
    expect(lus[0].method()).toBe('POST');
    expect(lus[0].url()).toContain(`/api/mes-avis-de-compte/${DONNEES.avisRegroupe[0].identifiant}/lu`);
    await verifierLEtat(page, 'Mon suivi — avis retiré', 44);
  });

  test('CF-6 — l’usager du compte conservé lit la suspension de l’autre, puis l’annulation', async ({ page }) => {
    test.slow();
    await ouvrirMonSuivi(page, DONNEES.avisSuspenduPuisAnnule);
    const encart = page.getByRole('region', { name: DONNEES.textes.titre });
    await expect(encart.getByRole('listitem')).toHaveCount(2);
    await expect(encart).toContainText(DONNEES.textes.suspendu);
    await expect(encart).toContainText(DONNEES.textes.annule);
    await expect(encart.getByRole('button', { name: "J'ai compris cet avis du 2026-12-13" })).toBeVisible();
    await verifierLEtat(page, 'Mon suivi — deux avis', 44);
  });
});
