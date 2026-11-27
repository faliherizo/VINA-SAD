import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/reprise-des-traces.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { Compte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Reprise des tracés manquants (critère 6.3, ADR-0144, US-539) : la personne qui détient la permission propre lance
 * la reprise depuis l'écran des routes; le bilan dit ce qui a été fait ou pourquoi rien ne l'a été, et la route d'un
 * plan antérieur au tracé dit « Tracé reconstitué le ». Cas : `reprise-des-traces.cas.md`.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Le pilote, avec les permissions résolues que la session rend — dont celle de la reprise. */
async function seConnecterAvecLaReprise(page: Page): Promise<void> {
  const pilote: Compte = await seConnecter(page, 'pilote');
  const identite = { ...pilote, permissions: donnees.permissions };
  await page.addInitScript((charge) => window.sessionStorage.setItem('telesoin.session', charge),
    JSON.stringify(identite));
  await simulerLApi(page);
  await page.route('**/api/session', (route) => route.fulfill({ json: { ...identite, motDePasseAChanger: false } }));
}

/** Le plan du 20 novembre, sans tracé jusqu'à ce que la reprise l'ait reconstitué; les bilans dans l'ordre. */
async function simulerLaReprise(page: Page, bilans: readonly unknown[]): Promise<void> {
  let passages = 0;
  await page.route('**/api/planification/equipes/*/routes?**', (route) => {
    const reconstitue = passages >= bilans.length;
    const plan = donnees.planAnterieur;
    return route.fulfill({ json: { ...plan, routes: plan.routes.map((une) => ({ ...une,
      trace: reconstitue ? donnees.traceReconstituee : null,
      traceReconstitueLe: reconstitue ? donnees.reconstitueLe : null })) } });
  });
  await page.route('**/api/planification/routes/traces/reprise', (route) => {
    const bilan = bilans[Math.min(passages, bilans.length - 1)];
    passages++;
    return route.fulfill({ json: bilan });
  });
}

test.describe('Reprise des tracés manquants (ADR-0144)', () => {
  test('sans la permission, aucune reprise n’est offerte', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await expect(page.getByRole('heading', { name: 'Routes de l\'équipe', level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Reprise des tracés manquants' })).toHaveCount(0);
  });

  test('un plan antérieur au tracé reçoit le sien, par lots, et l’écran dit quand', async ({ page }) => {
    test.slow();
    await seConnecterAvecLaReprise(page);
    await simulerLaReprise(page, donnees.bilans);
    await page.goto('/routes');
    await page.locator('#routes-jour').fill(donnees.jour);
    await page.getByRole('button', { name: 'Lire le plan' }).click();
    await expect(page.getByRole('heading', { name: 'Route de inf.tremblay' })).toBeVisible();
    await expect(page.getByText(donnees.attendus.reconstitue)).toHaveCount(0);
    const reprise = page.getByRole('region', { name: 'Reprise des tracés manquants' });
    await expect(reprise).toBeVisible();
    await verifierLEtat(page, 'Routes — plan antérieur au tracé');

    await reprise.getByRole('button', { name: 'Reprendre les tracés manquants' }).click();
    await expect(reprise.getByRole('status')).toHaveText(donnees.attendus.aPoursuivre);
    await verifierLEtat(page, 'Routes — reprise à poursuivre');

    await reprise.getByRole('button', { name: 'Reprendre les tracés manquants' }).click();
    await expect(reprise.getByRole('status')).toHaveText(donnees.attendus.terminee);
    await expect(page.getByText(new RegExp(`^${donnees.attendus.reconstitue} `))).toBeVisible();
    await verifierLEtat(page, 'Routes — tracé reconstitué');
  });

  test('sans service d’itinéraires, la reprise ne fait rien et le dit', async ({ page }) => {
    await seConnecterAvecLaReprise(page);
    await simulerLaReprise(page, [donnees.sansMoteur, donnees.sansMoteur]);
    await page.goto('/routes');
    const reprise = page.getByRole('region', { name: 'Reprise des tracés manquants' });
    await reprise.getByRole('button', { name: 'Reprendre les tracés manquants' }).click();
    await expect(reprise.getByRole('status')).toHaveText(donnees.attendus.sansMoteur);
    await verifierLEtat(page, 'Routes — reprise sans service d’itinéraires');
  });
});
