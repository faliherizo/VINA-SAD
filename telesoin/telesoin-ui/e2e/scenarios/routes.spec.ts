import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesChampsAlignes,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Routes de l'équipe (lot H, critères 6.1 à 6.7, ADR-0062) : le répartiteur optimise, lit la route et son schéma,
 * voit l'intervention non affectée avec sa raison, verrouille une visite, puis réaffecte avec un motif; il applique
 * le plan aux assignations, et l'intervenante touchée lit son avis à l'agenda et en prend connaissance (critère 6.5,
 * ADR-0069). Chaque état est contrôlé : axe-core sans violation, aucun débordement ni recouvrement, aux quatre largeurs.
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
    await verifierLesChampsAlignes(page, `${ecran} — ${nom}`);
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
    await expect(tableau, 'critère 3.5 : la consigne suit la visite').toContainText('Attention — consignes de sécurité en vigueur');
    await expect(tableau).toContainText('Risque au domicile : Chien non attaché : sonner et attendre');
    // Depuis US-576 (maquette E11), la carte suit la liste ordonnée et se nomme par ce qu'elle montre.
    await expect(page.getByRole('img', { name: /^Carte de \d+ route\(s\) de l'équipe/ })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Interventions non affectées' })).toContainText('n\'a pas pu être localisée');
    await verifierLEtat(page, 'Routes — plan optimisé');

    await page.getByLabel('Verrouiller la visite 1 chez').selectOption('inf.tremblay');
    await page.getByLabel('Motif de réaffectation (facultatif)').fill('Absence imprévue');
    await page.getByRole('button', { name: 'Relancer l’optimisation' }).click();
    await expect(page.getByText(/Version 2 — Réaffectation/)).toBeVisible();
    await verifierLEtat(page, 'Routes — réaffectation');
  });

  test('appliquer le plan aux assignations, puis l’intervenante lit son avis et en prend connaissance (6.5)',
    async ({ page }) => {
      test.slow();
      await seConnecter(page, 'pilote');
      await simulerLApi(page);
      await page.goto('/routes');
      await page.getByRole('button', { name: 'Optimiser les routes' }).click();
      await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
      const appliquer = page.getByRole('button', { name: 'Appliquer aux assignations' });
      await expect(appliquer).toBeDisabled();
      await page.getByLabel('Motif de la réaffectation').selectOption({ label: 'Absence de l\'intervenant' });
      await page.getByLabel('Précision (facultative)').fill('Grippe');
      await appliquer.click();
      const resultat = page.getByRole('status').filter({ hasText: 'appliquée' });
      await expect(resultat).toContainText('2 intervention(s) réaffectée(s), 3 avis envoyé(s)');
      await expect(page.getByRole('list', { name: 'Interventions laissées telles quelles' }))
        .toContainText('à réaffecter à la main');
      await verifierLEtat(page, 'Routes — plan appliqué');

      await seConnecter(page, 'intervenant');
      await page.goto('/agenda');
      const avis = page.getByRole('list', { name: 'Avis d\'affectation' });
      await expect(avis).toContainText('Intervention qui vous est confiée — 2026-11-24 à 10 h 00');
      await expect(avis).toContainText('Plan de routes — Absence de l\'intervenant : Grippe');
      await expect(page.getByText('2 avis à lire')).toBeVisible();
      await verifierLEtat(page, 'Agenda — avis à lire');
      await page.getByRole('button', { name: /J’en prends connaissance : Intervention qui vous est confiée, 2026-11-24 à 10 h 00/ })
        .click();
      await expect(page.getByText('1 avis à lire')).toBeVisible();
      await verifierLEtat(page, 'Agenda — un avis lu');
    });

  test('comparer la route exécutée au plan, puis motiver le retard (6.6)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
    // Depuis US-576 (maquette E11), la comparaison au réalisé vit sous la bascule « Route exécutée ».
    await page.getByRole('button', { name: 'Route exécutée', exact: true }).click();
    await page.getByRole('button', { name: 'Comparer au réalisé' }).click();
    const tableau = page.getByRole('table', { name: 'Route exécutée de inf.tremblay' });
    await expect(tableau).toContainText('Arrivée en retard');
    await expect(tableau).toContainText('+40 min');
    await expect(tableau).toContainText('À motiver');
    await expect(page.getByText('1 écart(s) à motiver')).toBeVisible();
    await verifierLEtat(page, 'Routes — route exécutée');

    await page.getByLabel('Visite', { exact: true }).selectOption({ index: 1 });
    await page.getByLabel('Motif de l\'écart').selectOption({ label: 'Circulation ou conditions routières' });
    await page.getByLabel('Précision sur l\'écart (facultative)').fill('Pont fermé');
    await page.getByRole('button', { name: 'Motiver l’écart' }).click();
    await expect(tableau).toContainText('Circulation ou conditions routières — Pont fermé');
    await expect(page.getByText('0 écart(s) à motiver')).toBeVisible();
    await verifierLEtat(page, 'Routes — écart motivé');
  });

  test('relever les anomalies de planification de l’équipe (6.7)', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await page.getByRole('button', { name: 'Relever les anomalies' }).click();
    const anomalies = page.getByRole('list', { name: 'Anomalies de planification' });
    await expect(anomalies).toContainText('Aucune route n\'a pu accueillir l\'intervention — L\'adresse du lieu n\'a pas pu être localisée.');
    await expect(anomalies).toContainText('inf.tremblay (avec l\'intervention de 2026-11-24 à 09:30)');
    await expect(page.getByText('Du 2026-11-23 au 2026-11-29 : 2 anomalie(s).')).toBeVisible();
    await verifierLEtat(page, 'Routes — anomalies relevées');
  });

  test('modifier une route à la main : descendre une visite, sans glisser-déposer (6.2)', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    const tableau = page.getByRole('table', { name: /Séquence de la route de inf\.tremblay/ });
    await expect(tableau.getByRole('row').nth(1)).toContainText('12, rue des Érables');
    await page.getByRole('button', { name: 'Descendre la visite 1 de inf.tremblay' }).click();
    await expect(page.getByText(/Version 2 — Modification à la main/)).toBeVisible();
    await expect(tableau.getByRole('row').nth(1)).toContainText('150, avenue Rouleau');
    await verifierLEtat(page, 'Routes — route modifiée à la main');
  });
});
