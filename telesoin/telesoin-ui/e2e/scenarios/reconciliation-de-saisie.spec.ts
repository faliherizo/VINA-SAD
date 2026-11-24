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
import {
  TACHE_DE_RECONCILIATION,
  TACHE_DEVANCEE,
  TACHE_SYNCHRONISATION,
} from '../librairie/reconciliation-simulee';

/**
 * Critère 6.9 du Devis (ADR-0084, US-436) : une saisie faite hors ligne, en conflit au retour du réseau, se
 * réconcilie depuis sa tâche. Le pilotage voit côte à côte ce que l'intervenant a saisi et l'état au serveur;
 * il applique sous la version lue — refusé si le service a encore changé —, ou écarte avec un motif.
 *
 * <p>Chaque état (conflit lu, écart ouvert, refus affiché, décision prise) est éprouvé : axe-core sans violation
 * (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs.
 * Les refus se lisent dans la région « Messages ».
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, chemin: string): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page, { taches: { elements: [TACHE_SYNCHRONISATION], numeroPage: 0, taillePage: 25, total: 1 } });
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

test.describe('Réconciliation d’une saisie de terrain (critère 6.9, US-436)', () => {
  test('depuis la tâche, lit les deux côtés, se voit refuser un écart sans motif, puis applique', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/taches');
    await page.getByRole('link', { name: /^Réconcilier la saisie — Saisie hors ligne à réconcilier/ }).click();
    await expect(page).toHaveURL(new RegExp(`/taches/${TACHE_DE_RECONCILIATION}/reconciliation$`));
    await expect(page.getByRole('heading', { name: 'Réconcilier une saisie de terrain', level: 1 })).toBeVisible();
    const saisi = page.getByRole('region', { name: 'Saisi hors ligne' });
    const serveur = page.getByRole('region', { name: 'Au serveur' });
    await expect(saisi).toContainText('Réalisé');
    await expect(saisi).toContainText('2026-11-24 09:35');
    await expect(serveur).toContainText('Non réalisé');
    await expect(serveur).toContainText('Version du service maintenant');
    await verifierLEtat(page, 'Réconciliation — conflit lu');

    await page.getByRole('button', { name: 'Écarter la saisie…' }).click();
    await expect(page.getByLabel('Motif de l\'écart')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Écarter', exact: true })).toBeDisabled();
    await verifierLEtat(page, 'Réconciliation — écart ouvert');

    await page.getByRole('button', { name: 'Appliquer la saisie' }).click();
    await expect(page.getByRole('region', { name: 'Décision' })).toContainText('Saisie appliquée sous la version 1');
    await expect(page.getByRole('button', { name: 'Appliquer la saisie' })).toHaveCount(0);
    await verifierLEtat(page, 'Réconciliation — saisie appliquée');
  });

  test('un service changé depuis la lecture est refusé en clair, et l’écran se relit', async ({ page }) => {
    await ouvrir(page, `/taches/${TACHE_DEVANCEE}/reconciliation`);
    await page.getByRole('button', { name: 'Appliquer la saisie' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('a changé depuis votre lecture');
    await expect(page.getByRole('region', { name: 'Au serveur' })).toContainText('2');
    await verifierLEtat(page, 'Réconciliation — état changé');
  });

  test('écarte avec un motif; la décision est montrée et ne se reprend pas', async ({ page }) => {
    await ouvrir(page, `/taches/${TACHE_DEVANCEE}/reconciliation`);
    await page.getByRole('button', { name: 'Écarter la saisie…' }).click();
    await page.getByLabel('Motif de l\'écart').fill('Visite annulée par la famille');
    await page.getByRole('button', { name: 'Écarter', exact: true }).click();
    const decision = page.getByRole('region', { name: 'Décision' });
    await expect(decision).toContainText('Saisie écartée par pilote.clinique');
    await expect(decision).toContainText('Visite annulée par la famille');
    await expect(page.getByRole('button', { name: 'Écarter la saisie…' })).toHaveCount(0);
    await verifierLEtat(page, 'Réconciliation — saisie écartée');
  });

  test('une tâche sans conflit le dit, sans rien proposer', async ({ page }) => {
    await ouvrir(page, '/taches/c0000000-0000-4000-8000-000000000999/reconciliation');
    await expect(page.getByText('Aucune saisie en conflit n\'est rattachée à cette tâche')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Appliquer la saisie' })).toHaveCount(0);
    await verifierLEtat(page, 'Réconciliation — tâche sans conflit');
  });
});
