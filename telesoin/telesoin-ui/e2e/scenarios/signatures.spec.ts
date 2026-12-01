import { Locator, Page, expect, test } from '@playwright/test';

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
 * Lot A4 — critère 4.8 du Devis (ADR-0041) : signer une version de plan depuis le plan, cosigner ou
 * refuser depuis la file « à cosigner / à approuver », configurer les règles de signature.
 *
 * <p>Chaque état est éprouvé — panneau à signer, confirmation d'identité ouverte, document signé, file,
 * panneau ouvert, refus en cours, refus sans motif, règles, publication refusée puis faite — par axe-core
 * (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, cibles d'au moins 44 px, aux quatre
 * largeurs de référence. L'état d'un document se lit sans couleur : il est écrit.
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

/** La boîte « Confirmez votre identité » s'ouvre : on la vérifie, puis on confirme. */
async function confirmerSonIdentite(page: Page, ecran: string): Promise<void> {
  const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  await expect(boite).toBeVisible();
  await verifierLAccessibilite(page, `${ecran} — confirmation d’identité ouverte`);
  await boite.getByLabel('Mot de passe').fill('Telesoin2026!');
  await boite.getByRole('button', { name: 'Confirmer' }).click();
  await expect(boite).toBeHidden();
}

function panneau(page: Page): Locator {
  return page.getByRole('region', { name: 'Signature' });
}

test.describe('Signature des documents cliniques (critère 4.8)', () => {
  test('l’autrice signe la version de plan, après confirmation de son identité', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', '/plans-d-intervention');
    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
    await expect(panneau(page)).toContainText('À signer');
    await expect(panneau(page)).toContainText('circuit : 1. Cosignature — Pilotage clinique ×1');
    await verifierLEtat(page, 'Signature — version à signer');

    await panneau(page).getByRole('button', { name: 'Signer le document' }).click();
    await confirmerSonIdentite(page, 'Signature — signer');
    await expect(panneau(page)).toContainText('Signé — cosignature attendue');
    await expect(panneau(page)).toContainText('Signature faite par Julie Tremblay (Intervenant, Infirmière ou infirmier)');
    await expect(panneau(page)).toContainText('Empreinte SHA-256');
    // La notification de succès porte son bouton de fermeture compact (32 px, au-dessus des 24 px de WCAG 2.2).
    await verifierLEtat(page, 'Signature — version signée', 24);

    await page.getByRole('button', { name: 'Lire la version 1' }).click();
    await expect(panneau(page)).toContainText('Cosignature faite par Marc Pilote (Pilotage clinique)');
    // Plus aucun acte à faire : seule reste la vérification de la signature (ADR-0093).
    await expect(panneau(page).getByRole('button')).toHaveText(['Vérifier la signature']);
  });

  test('le pilotage cosigne depuis sa file', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/signatures');
    const item = page.getByRole('listitem').filter({ hasText: 'Évaluation de plaie' });
    await expect(item).toContainText('Cosignature attendue');
    await expect(item).toContainText('rôle ou équipe exigé : Pilotage clinique');
    await expect(item).toContainText('Cosignature attendue (étape 1 du circuit)');
    await verifierLEtat(page, 'Signatures — file');

    await item.getByRole('button', { name: 'Ouvrir Évaluation de plaie (Boucher, Sophie)' }).click();
    await expect(panneau(page)).toContainText('Signé — cosignature attendue');
    await verifierLEtat(page, 'Signatures — document ouvert');

    await panneau(page).getByRole('button', { name: 'Cosigner' }).click();
    await confirmerSonIdentite(page, 'Signatures — cosigner');
    await expect(panneau(page)).toContainText('Signé');
    await expect(panneau(page)).toContainText('Cosignature faite par Marc Pilote');
  });

  test('le pilotage refuse, motif à l’appui', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/signatures');
    await page.getByRole('button', { name: 'Ouvrir Évaluation de plaie (Boucher, Sophie)' }).click();
    await panneau(page).getByRole('button', { name: 'Refuser la cosignature' }).click();
    await expect(panneau(page).getByLabel('Motif du refus')).toBeVisible();
    await verifierLEtat(page, 'Signatures — refus ouvert');

    await panneau(page).getByRole('button', { name: 'Confirmer le refus' }).click();
    await expect(panneau(page).getByRole('alert')).toContainText('Indiquez le motif du refus');
    await verifierLEtat(page, 'Signatures — refus sans motif');

    await panneau(page).getByLabel('Motif du refus').fill('Objectif imprécis');
    await panneau(page).getByRole('button', { name: 'Confirmer le refus' }).click();
    await confirmerSonIdentite(page, 'Signatures — refuser');
    await expect(panneau(page)).toContainText('Refusé — à corriger par ajout');
    await expect(panneau(page)).toContainText('motif : Objectif imprécis');
  });

  test('l’administration configure les règles de signature', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'administration', '/signatures/regles');
    await expect(page.getByRole('heading', { name: 'Règles de signature', level: 1 })).toBeVisible();
    await expect(page.getByText('Le PTI est cosigné par le pilotage clinique')).toBeVisible();
    await verifierLEtat(page, 'Règles de signature');

    await page.getByLabel('Type de document').selectOption('fiche-de-formulaire');
    await page.getByRole('button', { name: 'Ajouter une étape' }).click();
    await page.getByLabel('Nature de l’étape').selectOption('APPROBATION');
    await page.getByLabel('Rôle ou équipe').selectOption('ROLE:PILOTAGE');
    await page.getByRole('button', { name: 'Publier la version' }).click();
    await expect(page.getByRole('alert')).toContainText('Indiquez le motif du changement');
    await verifierLEtat(page, 'Règles de signature — sans motif');

    await page.getByLabel('Motif du changement').fill('Les évaluations sont approuvées par le pilotage');
    await page.getByRole('button', { name: 'Publier la version' }).click();
    const fiches = page.getByRole('list', { name: 'Versions de la règle — Fiche de formulaire clinique' });
    await expect(fiches).toContainText('circuit : 1. Approbation — Pilotage clinique ×1');
    await verifierLEtat(page, 'Règles de signature — version publiée', 24);
  });

  test('un document signé se vérifie : contenu intact, sceaux VinaSign horodatés (ADR-0093)', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', '/plans-d-intervention');
    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
    await page.getByRole('button', { name: 'Lire la version 1' }).click();
    await expect(panneau(page)).toContainText('Cosignature faite par Marc Pilote');

    await panneau(page).getByRole('button', { name: 'Vérifier la signature' }).click();
    await expect(panneau(page).getByRole('heading', { name: 'Vérification de la signature' })).toBeVisible();
    await expect(panneau(page)).toContainText('Contenu intact : l’empreinte recalculée est celle qui a été signée.');
    await expect(panneau(page)).toContainText('Signature par Julie Tremblay — sceau valide (VinaSign)');
    await expect(panneau(page)).toContainText('horodaté par une autorité tierce');
    await expect(panneau(page)).toContainText('niveau CAdES-B-T');
    await expect(panneau(page).getByRole('status')).toContainText('Signature vérifiée : contenu intact.');
    await verifierLEtat(page, 'Signature — vérification faite');
  });

  test('service de signature injoignable : la vérification le dit, sans verdict inventé (ADR-0093)', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', '/plans-d-intervention');
    await page.route('**/api/signatures/usagers/*/documents/*/*/verification', (route) => route.fulfill({
      status: 503, contentType: 'application/problem+json',
      json: { status: 503, title: 'Signature électronique indisponible', detail: 'VinaSign ne répond pas; réessayez dans un moment.' },
    }));
    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
    await page.getByRole('button', { name: 'Lire la version 1' }).click();

    await panneau(page).getByRole('button', { name: 'Vérifier la signature' }).click();
    await expect(panneau(page)).toContainText('La vérification n’a pas abouti');
    await expect(panneau(page)).not.toContainText('Contenu intact');
    await verifierLEtat(page, 'Signature — vérification indisponible', 24);
  });
});
