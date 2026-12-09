import { Page, expect, test } from '@playwright/test';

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
 * Lot E5 — critères 5.6 et 3.5 du Devis (ADR-0051) : le pilotage suit les interventions de son équipe, chacune
 * avec son état en toutes lettres et les consignes de sécurité en vigueur de l'usager, lit le décompte par état,
 * filtre par état puis par intervenant, et se voit refuser une période inversée. L'agenda de l'intervenante
 * signale les mêmes consignes sous chaque visite. L'intervenante n'a pas accès au suivi.
 *
 * <p>Chaque état (suivi affiché, filtré par état, par intervenant, période refusée, agenda avec consignes) est
 * éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles
 * d'au moins 44 px, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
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
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Suivi des interventions (critères 5.6, 3.5)', () => {
  test('suit chaque état en toutes lettres avec les consignes, filtre par état et par intervenant',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'pilote', '/suivi-des-interventions');
      // Depuis US-577, le suivi est une vue de la page « Services rendus », à laquelle l'ancienne adresse mène.
      await expect(page).toHaveURL(/\/services-rendus\/suivi-des-interventions$/);
      await expect(page.getByRole('heading', { name: 'Services rendus', level: 1 })).toBeVisible();
      await expect(page.getByRole('navigation', { name: 'Vues de la page Services rendus' })
        .getByRole('link', { name: 'Suivi des interventions' })).toHaveAttribute('aria-current', 'page');
      const decompte = page.getByRole('list', { name: 'Nombre d\'interventions par état' });
      await expect(decompte.getByRole('listitem').filter({ hasText: 'Réalisée' }).first()).toContainText('1');
      await expect(decompte.getByRole('listitem').filter({ hasText: 'Non assignée' })).toContainText('1');
      await expect(decompte.getByRole('listitem').filter({ hasText: 'Reportée' })).toContainText('0');
      const interventions = page.getByRole('list', { name: 'Interventions suivies' });
      await expect(interventions.locator(':scope > li')).toHaveCount(5);
      await expect(interventions).toContainText('État : Réalisée (constat : Réalisé)');
      await expect(interventions).toContainText('État : Refusée (constat : Refusé)');
      await expect(interventions).toContainText('10:00–10:45, déplacée');
      await expect(interventions).toContainText('Participants : Aucun intervenant assigné');
      const premiere = interventions.locator(':scope > li').first();
      await expect(premiere).toContainText('Attention — consignes de sécurité en vigueur');
      await expect(premiere).toContainText('Risque au domicile : Chien à attacher avant d\'entrer');
      await verifierLEtat(page, 'Suivi des interventions — affiché');

      await page.getByLabel('État', { exact: true }).selectOption({ label: 'Non assignée' });
      await page.getByRole('button', { name: 'Afficher' }).click();
      await expect(interventions.locator(':scope > li')).toHaveCount(1);
      await expect(interventions).toContainText('État : Non assignée');
      // Le total reste celui de tous les états : il dit combien sont à l'état choisi, et affichées.
      await expect(page.locator('.totaux')).toContainText('dont 1 à l\'état « Non assignée », affichée(s) ci-dessous.');
      await verifierLEtat(page, 'Suivi des interventions — filtré par état');

      await page.getByLabel('État', { exact: true }).selectOption({ label: 'Tous les états' });
      await page.getByLabel('Intervenant', { exact: true }).selectOption('inf.gagnon');
      await page.getByRole('button', { name: 'Afficher' }).click();
      await expect(interventions.locator(':scope > li')).toHaveCount(2);
      await expect(page.locator('.totaux')).toContainText('2 intervention(s).');
      await verifierLEtat(page, 'Suivi des interventions — filtré par intervenant');

      await page.getByLabel('Du', { exact: true }).fill('2026-11-25');
      await page.getByLabel('Au', { exact: true }).fill('2026-11-24');
      await page.getByRole('button', { name: 'Afficher' }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'La période va du premier au dernier jour' }))
        .toBeVisible();
      await verifierLEtat(page, 'Suivi des interventions — période refusée');
    });

  test('l’intervenante n’atteint pas le suivi : l’écran ne lui est pas offert', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/suivi-des-interventions');
    await expect(page.getByRole('heading', { name: /^Ma journée/, level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Suivi des interventions', level: 1 })).toHaveCount(0);
  });
});

test.describe('Consignes de sécurité à l’agenda (critère 3.5)', () => {
  test('chaque visite de l’usagère rappelle sa consigne en vigueur, mot « Attention » compris', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', '/agenda');
    const mardi = page.getByRole('list', { name: 'Interventions, Mardi 24 novembre 2026' });
    // Depuis US-575, le bloc de la grille signale la consigne en mots; l'occurrence choisie la dit en entier.
    const visite = mardi.getByRole('button').filter({ hasText: 'Boucher, Sophie' });
    await expect(visite).toContainText('Consigne de sécurité');
    await visite.click();
    const panneau = page.locator('ts-occurrence-choisie');
    await expect(panneau).toContainText('Attention — consignes de sécurité en vigueur');
    await expect(panneau).toContainText('Risque au domicile : Chien à attacher avant d\'entrer');
    await verifierLEtat(page, 'Agenda — consignes de sécurité signalées');
  });
});
