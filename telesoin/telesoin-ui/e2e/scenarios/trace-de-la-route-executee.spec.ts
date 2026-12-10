import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/trace-de-la-route-executee.json' with { type: 'json' };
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
 * US-605 (critère 6.6, ADR-0207) : la route exécutée se compare au plan par son tracé quand l'établissement a allumé
 * le réglage `traceDeLaRouteExecutee`; éteint (par défaut), l'écran dit que rien n'est recueilli. Cas :
 * `trace-de-la-route-executee.cas.md`; données : `donnees/trace-de-la-route-executee.json`.
 */
type Reglage = { recueillie: boolean; avecPositions: boolean };

/** Remplace la réponse de la doublure des routes : enregistrée après elle, cette route a la priorité. */
async function simulerLExecution(page: Page, reglage: Reglage): Promise<void> {
  await page.route('**/api/planification/equipes/*/routes/execution?**', (route) => route.fulfill({ json: {
    version: 1, jour: '2026-11-24', toleranceMinutes: 15, traceRecueillie: reglage.recueillie, routes: [{
      intervenant: DONNEES.intervenant, ecartsNonJustifies: 0,
      tracePlanifie: DONNEES.tracePlanifie,
      traceExecutee: reglage.recueillie && reglage.avecPositions ? DONNEES.traceExecutee : null,
      etapes: [{ occurrence: 'o7000000-0000-4000-8000-000000000001', lieu: '12, rue des Érables, Rimouski', rangPrevu: 1,
        arriveePrevue: '2026-11-24T09:00', departPrevu: '2026-11-24T09:45', arriveeReelle: '2026-11-24T09:05',
        departReel: '2026-11-24T09:50', rangReel: 1, ponctualite: 'A_L_HEURE', enClair: 'À l\'heure', ecartMinutes: 5,
        horsSequence: false, aJustifier: false, justification: null }],
    }],
  } }));
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function comparerAuRealise(page: Page, reglage: Reglage): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await simulerLExecution(page, reglage);
  await page.goto('/routes');
  await page.getByRole('button', { name: 'Optimiser les routes' }).click();
  await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
  await page.getByRole('button', { name: 'Route exécutée', exact: true }).click();
  await page.getByRole('button', { name: 'Comparer au réalisé' }).click();
  await expect(page.getByRole('table', { name: `Route exécutée de ${DONNEES.intervenant}` })).toBeVisible();
}

test.describe('Tracé de la route exécutée (US-605, critère 6.6)', () => {
  test('CE-605-E1 : réglage éteint, l’écran dit que le tracé n’est pas recueilli', async ({ page }) => {
    test.slow();
    await comparerAuRealise(page, { recueillie: false, avecPositions: false });
    await expect(page.getByText(DONNEES.attendus.nonRecueillie)).toBeVisible();
    await expect(page.getByText(DONNEES.attendus.titre)).toHaveCount(0);
    await verifierLEtat(page, 'Routes — tracé non recueilli');
  });

  test('CE-605-E2 : réglage allumé, le tracé exécuté se superpose au planifié', async ({ page }) => {
    test.slow();
    await comparerAuRealise(page, { recueillie: true, avecPositions: true });
    await expect(page.getByText(DONNEES.attendus.nonRecueillie)).toHaveCount(0);
    await expect(page.getByText(DONNEES.attendus.titre)).toBeVisible();
    await expect(page.getByText(DONNEES.attendus.legendePlanifiee)).toBeVisible();
    await expect(page.getByText(DONNEES.attendus.legendeExecutee)).toBeVisible();
    await expect(page.getByRole('img', { name: DONNEES.attendus.resume })).toBeVisible();
    await verifierLEtat(page, 'Routes — tracé exécuté comparé');
  });

  test('CE-605-E3 : réglage allumé sans position, seule la route planifiée est dessinée', async ({ page }) => {
    test.slow();
    await comparerAuRealise(page, { recueillie: true, avecPositions: false });
    await expect(page.getByRole('img', { name: DONNEES.attendus.sansPosition })).toBeVisible();
    await verifierLEtat(page, 'Routes — tracé sans position');
  });
});
