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
 * Lot TI 12 — critère 16.7 du Devis (ADR-0037) : accès de soutien demandé par la plateforme, autorisé,
 * refusé ou révoqué par l'établissement, signalé par un bandeau, limité dans le temps et à sa portée.
 *
 * <p>Chaque état est éprouvé — demande en attente, formulaire d'approbation ouvert puis en erreur,
 * accès en cours avec bandeau, actes affichés, refus, révocation; côté exploitation, demande en erreur,
 * demande refusée par le serveur, lectures affichées — par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans
 * débordement ni recouvrement, aux quatre largeurs de référence, cibles d'au moins 44 px.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string, titre: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
  await expect(page.getByRole('heading', { name: titre })).toBeVisible();
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

/* Les avis de l'application gardent leurs boutons compacts (≥ 24 px); les cibles de l'écran, 44 px. */
async function verifierLesCiblesDeLEcran(page: Page, selecteur: string): Promise<void> {
  const petites = await page.locator(selecteur).evaluate((ecran) =>
    Array.from(ecran.querySelectorAll('button, input, select, textarea, summary, a'))
      .map((cible) => ({ cible: cible.outerHTML.slice(0, 60), hauteur: cible.getBoundingClientRect().height }))
      .filter(({ hauteur }) => hauteur > 0 && hauteur < 44));
  expect(petites, 'cibles de l’écran sous 44 px').toEqual([]);
}

test.describe('Accès de soutien — établissement (critère 16.7)', () => {
  test('approuve une demande : l’accès court, le bandeau le signale, puis l’établissement le révoque', async ({ page }) => {
    await ouvrir(page, 'administration', '/soutien', 'Accès de soutien');
    const demande = page.getByRole('listitem').filter({ hasText: 'soutien.diane' });
    await expect(demande).toContainText('En attente — demandé par soutien.diane');
    await expect(demande).toContainText('billet BIL-2026-311');
    await expect(page.getByText('Accès de soutien en cours')).toHaveCount(0);
    await verifierLEtat(page, 'Soutien — demande en attente');
    await verifierLesCiblesDeLEcran(page, 'ts-soutien');

    await page.getByRole('button', { name: 'Approuver l’accès demandé par soutien.diane' }).click();
    await page.getByLabel('Durée accordée (heures)').fill('9');
    await page.getByRole('button', { name: 'Confirmer l’approbation' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez une durée entière de 1 à 4 heures' })).toBeVisible();
    await verifierLEtat(page, 'Soutien — approbation en erreur');
    await verifierLesCiblesDeLEcran(page, 'ts-soutien');

    await page.getByLabel('Durée accordée (heures)').fill('2');
    await page.getByRole('button', { name: 'Confirmer l’approbation' }).click();
    await expect(demande).toContainText('En cours — demandé par soutien.diane');
    await expect(demande).toContainText('heure de l’établissement, America/Toronto');

    // Le bandeau se lit à l'ouverture de la page : il paraît dès le chargement suivant, sur toute page.
    await page.goto('/journal');
    const bandeau = page.getByRole('status').filter({ hasText: 'Accès de soutien en cours' });
    await expect(bandeau).toContainText('soutien.diane, jusqu’au 19 novembre 2026, 12 h 00');
    await verifierLEtat(page, 'Soutien — bandeau sur une autre page', 24);
    await bandeau.getByRole('link', { name: 'Voir les accès de soutien' }).click();
    await expect(page.getByRole('heading', { name: 'Accès de soutien', exact: true })).toBeVisible();

    await page.getByRole('button', { name: 'Voir les actes faits sous l’accès de soutien.diane' }).click();
    await expect(page.getByText('Aucune lecture faite sous cet accès.')).toBeVisible();
    await verifierLEtat(page, 'Soutien — actes affichés, bandeau visible', 24);

    await page.getByRole('button', { name: 'Révoquer l’accès de soutien.diane' }).click();
    await page.getByRole('button', { name: 'Confirmer la révocation' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez le motif de la révocation.' })).toBeVisible();
    await verifierLEtat(page, 'Soutien — révocation en erreur', 24);
    await page.getByLabel('Motif de la révocation').fill('Intervention terminée');
    await page.getByRole('button', { name: 'Confirmer la révocation' }).click();
    await expect(page.getByRole('listitem').filter({ hasText: 'soutien.diane' })).toContainText('Révoqué — demandé par soutien.diane');
    await expect(page.getByText('motif : Intervention terminée')).toBeVisible();
  });

  test('refuse une demande avec son motif : rien n’est ouvert', async ({ page }) => {
    await ouvrir(page, 'administration', '/soutien', 'Accès de soutien');
    await page.getByRole('button', { name: 'Refuser l’accès demandé par soutien.diane' }).click();
    await page.getByRole('button', { name: 'Confirmer le refus' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez le motif du refus.' })).toBeVisible();
    await page.getByLabel('Motif du refus').fill('Aucun billet ouvert chez nous');
    await page.getByRole('button', { name: 'Confirmer le refus' }).click();
    const demande = page.getByRole('listitem').filter({ hasText: 'soutien.diane' });
    await expect(demande).toContainText('Refusé — demandé par soutien.diane');
    await expect(page.getByRole('button', { name: 'Approuver l’accès demandé par soutien.diane' })).toHaveCount(0);
    await verifierLEtat(page, 'Soutien — demande refusée', 24);
    await verifierLesCiblesDeLEcran(page, 'ts-soutien');
  });
});

test.describe('Accès de soutien — exploitation (critère 16.7)', () => {
  test('demande un accès; le serveur refuse ce qui dépasse le plafond; la demande attend l’établissement', async ({ page }) => {
    await ouvrir(page, 'exploitation', '/exploitation/soutien', 'Accès de soutien (exploitation)');
    await expect(page.getByRole('heading', { name: 'SQ-EST — En cours' })).toBeVisible();
    await verifierLEtat(page, 'Soutien exploitation — demandes');
    await verifierLesCiblesDeLEcran(page, 'ts-soutien-exploitation');

    await page.getByRole('button', { name: 'Envoyer la demande' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez le code de l’établissement.' })).toBeVisible();
    await verifierLEtat(page, 'Soutien exploitation — demande en erreur');

    await page.getByLabel('Code de l’établissement').fill('SQ-CN');
    await page.getByLabel('Motif').fill('Les rappels ne partent plus');
    await page.getByLabel('Référence du billet de soutien').fill('BIL-2026-320');
    await page.getByRole('checkbox', { name: 'Paramètres en vigueur de l’établissement' }).check();
    await page.getByLabel('Durée demandée (heures)').fill('12');
    await page.getByRole('button', { name: 'Envoyer la demande' }).click();
    await expect(page.getByText(/dépasse le plafond fixé par l’établissement/).first()).toBeVisible();
    await verifierLEtat(page, 'Soutien exploitation — plafond refusé par le serveur', 24);

    await page.getByLabel('Durée demandée (heures)').fill('3');
    await page.getByRole('button', { name: 'Envoyer la demande' }).click();
    await expect(page.getByRole('heading', { name: 'SQ-CN — En attente' }).first()).toBeVisible();
    await expect(page.getByLabel('Code de l’établissement')).toHaveValue('');
  });

  test('lit les paramètres et le journal sous un accès en cours', async ({ page }) => {
    await ouvrir(page, 'exploitation', '/exploitation/soutien', 'Accès de soutien (exploitation)');
    await page.getByRole('button', { name: 'Lire les paramètres de SQ-EST' }).click();
    await expect(page.getByRole('heading', { name: 'Paramètres en vigueur' })).toBeVisible();
    await expect(page.getByText('soutienDureeMaximaleHeures')).toBeVisible();
    await verifierLEtat(page, 'Soutien exploitation — paramètres lus', 24);
    await verifierLesCiblesDeLEcran(page, 'ts-soutien-exploitation');

    await page.getByRole('button', { name: 'Lire le journal de SQ-EST' }).click();
    await expect(page.getByRole('heading', { name: 'Journal d’utilisation (2 entrées)' })).toBeVisible();
    await expect(page.getByText(/pilote\.clinique · refusé/)).toBeVisible();
    await verifierLEtat(page, 'Soutien exploitation — journal lu', 24);
  });
});
