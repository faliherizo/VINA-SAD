import { Page, expect, test } from '@playwright/test';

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
 * Routes de l'équipe (lot H, critères 6.1 à 6.7, ADR-0062) : le répartiteur optimise, lit la route et son schéma,
 * voit l'intervention non affectée avec sa raison, verrouille une visite, puis réaffecte avec un motif. Chaque état
 * est contrôlé : axe-core sans violation, aucun débordement ni recouvrement, aux quatre largeurs.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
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

test.describe('Routes de l’équipe (lot H)', () => {
  test('optimiser, lire la route et ses exceptions, verrouiller, puis réaffecter avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await expect(page.getByRole('heading', { name: 'Routes de l\'équipe', level: 1 })).toBeVisible();
    await page.getByRole('button', { name: 'Lire le plan' }).click();
    await expect(page.getByText('Aucun plan pour cette équipe')).toBeVisible();
    await verifierLEtat(page, 'Routes — sans plan');

    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
    const tableau = page.getByRole('table', { name: /Séquence de la route de inf\.tremblay/ });
    await expect(tableau).toContainText('12, rue des Érables');
    await expect(page.getByRole('img', { name: /Schéma des routes/ })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Interventions non affectées' })).toContainText('n\'a pas pu être localisée');
    await verifierLEtat(page, 'Routes — plan optimisé');

    await page.getByLabel('Verrouiller la visite 1 chez').selectOption('inf.tremblay');
    await page.getByLabel('Motif de réaffectation (facultatif)').fill('Absence imprévue');
    await page.getByRole('button', { name: 'Relancer l’optimisation' }).click();
    await expect(page.getByText(/Version 2 — Réaffectation/)).toBeVisible();
    await verifierLEtat(page, 'Routes — réaffectation');
  });
});
