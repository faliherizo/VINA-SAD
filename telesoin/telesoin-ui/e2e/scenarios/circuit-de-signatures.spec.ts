import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/circuit-de-signatures.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { remplacerLaVersion } from '../librairie/signatures-simulees';

/**
 * US-556 (addenda 1 Q18 et Q25, critères 4.8 et 4.2, ADR-0173) : la matrice des signatures par type de plan, et le
 * circuit par groupes ordonnés sur la version de plan. Cas : scenarios/circuit-de-signatures.cas.md; données :
 * donnees/circuit-de-signatures.json.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

type Cas = keyof typeof DONNEES.cas;
const PSI = DONNEES.dossiers[0].document;

function attendu(cas: Cas, cle: string): string {
  return (DONNEES.cas[cas].attendus as Record<string, string>)[cle];
}

function valeur(cas: Cas, cle: string): string {
  return ((DONNEES.cas[cas] as { valeurs?: Record<string, string> }).valeurs ?? {})[cle];
}

async function ouvrir(page: Page, cas: Cas): Promise<void> {
  await seConnecter(page, DONNEES.cas[cas].compte as NomDeCompte);
  await simulerLApi(page);
  await page.goto(DONNEES.cas[cas].chemin);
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

async function confirmerSonIdentite(page: Page): Promise<void> {
  const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  await expect(boite).toBeVisible();
  await boite.getByLabel('Mot de passe').fill(valeur('CE-C2', 'motDePasse'));
  await boite.getByRole('button', { name: 'Confirmer' }).click();
  await expect(boite).toBeHidden();
}

function panneau(page: Page): Locator {
  return page.getByRole('region', { name: 'Signature' });
}

function circuit(page: Page): Locator {
  return panneau(page).getByRole('list', { name: 'Circuit de signatures' });
}

test.describe('Circuit de signatures par groupes ordonnés (US-556, addenda 1 Q18 et Q25)', () => {
  test('CE-C1 et CE-C2 — le pilotage cosigne l’étape 1; l’étape 2 revient à l’équipe, sans lui', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'CE-C1');
    await expect(page.getByRole('listitem').filter({ hasText: 'PSI — maintien à domicile' }))
      .toContainText(attendu('CE-C1', 'file'));
    await page.getByRole('button', { name: valeur('CE-C1', 'document') }).click();
    await expect(circuit(page)).toContainText(attendu('CE-C1', 'etape1'));
    await expect(circuit(page)).toContainText(attendu('CE-C1', 'etape2'));
    await expect(panneau(page)).toContainText(attendu('CE-C1', 'acte'));
    await verifierLEtat(page, 'Circuit — étape 1 ouverte');

    await panneau(page).getByRole('button', { name: 'Cosigner' }).click();
    await confirmerSonIdentite(page);
    await expect(panneau(page)).toContainText(attendu('CE-C2', 'etat'));
    await expect(circuit(page)).toContainText(attendu('CE-C2', 'etape1'));
    await expect(circuit(page)).toContainText(attendu('CE-C2', 'etape2'));
    await expect(panneau(page).getByRole('button', { name: 'Approuver' })).toHaveCount(0);
    await verifierLEtat(page, 'Circuit — étape 2 ouverte', 24);
  });

  test('CE-C3 — une nouvelle version interrompt le circuit de l’ancienne', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'CE-C3');
    const item = page.getByRole('listitem').filter({ hasText: 'PSI — maintien à domicile' });
    await item.getByRole('button', { name: valeur('CE-C3', 'document') }).click();
    await expect(panneau(page).getByRole('button', { name: 'Cosigner' })).toBeVisible();

    remplacerLaVersion(page, 'version-de-plan', PSI);
    // Le même bouton ferme puis rouvre le document : le panneau relit alors son état.
    const basculer = item.getByRole('button', { name: valeur('CE-C3', 'document') });
    await basculer.click();
    await expect(panneau(page)).toHaveCount(0);
    await basculer.click();
    await expect(panneau(page)).toContainText(attendu('CE-C3', 'remplacee'));
    await expect(circuit(page)).toContainText(attendu('CE-C3', 'etape1'));
    await expect(panneau(page).getByRole('button', { name: 'Cosigner' })).toHaveCount(0);
    await verifierLEtat(page, 'Circuit — version remplacée');

    await page.getByRole('button', { name: 'Actualiser' }).click();
    await expect(page.getByRole('listitem').filter({ hasText: 'PSI — maintien à domicile' })).toHaveCount(0);
  });

  test('CE-C4 — la matrice montre une case par type de plan', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'CE-C4');
    const plans = page.getByRole('list', { name: 'Règles de la matrice — Version de plan d’intervention' });
    await expect(plans).toContainText('Règle générale (tout le type)');
    await expect(plans).toContainText(attendu('CE-C4', 'case'));
    await expect(plans).toContainText(attendu('CE-C4', 'sansRegle'));
    await expect(plans).toContainText(attendu('CE-C4', 'inactive'));
    await verifierLEtat(page, 'Matrice des signatures');
  });

  test('CE-C5 — l’administration publie le circuit du PSI', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'CE-C5');
    await page.getByLabel('Type de document').selectOption(valeur('CE-C5', 'type'));
    await page.getByLabel('Règle visée').selectOption(valeur('CE-C5', 'case'));
    await page.getByRole('button', { name: 'Ajouter une étape' }).click();
    await page.getByLabel('Rôle ou équipe').first().selectOption(valeur('CE-C5', 'groupe1'));
    await page.getByLabel('Signatures requises').first().fill(valeur('CE-C5', 'nombre1'));
    await page.getByRole('button', { name: 'Ajouter une étape' }).click();
    await expect(page.getByRole('status').filter({ hasText: attendu('CE-C5', 'ajoutee') })).toHaveCount(1);
    await page.getByLabel('Nature de l’étape').nth(1).selectOption(valeur('CE-C5', 'nature2'));
    await page.getByLabel('Motif du changement').fill(valeur('CE-C5', 'motif'));
    await verifierLEtat(page, 'Matrice — circuit en saisie');

    await page.getByRole('button', { name: 'Publier la version' }).click();
    await expect(page.getByRole('alert')).toContainText(attendu('CE-C5', 'sansGroupe'));
    await verifierLEtat(page, 'Matrice — étape sans groupe');

    await page.getByLabel('Rôle ou équipe').nth(1).selectOption(valeur('CE-C5', 'groupe2'));
    await page.getByRole('button', { name: 'Publier la version' }).click();
    const psi = page.getByRole('list', { name: 'Règles de la matrice — Version de plan d’intervention' })
      .getByRole('listitem').filter({ hasText: attendu('CE-C4', 'case') }).first();
    await expect(psi).toContainText(attendu('CE-C5', 'circuit'));
    await verifierLEtat(page, 'Matrice — circuit publié', 24);
  });

  test('CE-C6 — les étapes se réordonnent et se retirent au clavier', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'CE-C5');
    const ajouter = page.getByRole('button', { name: 'Ajouter une étape' });
    await ajouter.click();
    await ajouter.click();
    await page.getByLabel('Rôle ou équipe').first().selectOption(valeur('CE-C5', 'groupe1'));
    await page.getByRole('button', { name: 'Descendre l’étape 1' }).focus();
    await page.keyboard.press('Enter');
    await expect(page.getByRole('status').filter({ hasText: 'Étape déplacée au rang 2.' })).toHaveCount(1);
    await expect(page.getByLabel('Rôle ou équipe').nth(1)).toHaveValue(valeur('CE-C5', 'groupe1'));
    await page.getByRole('button', { name: 'Retirer l’étape 2' }).focus();
    await page.keyboard.press('Enter');
    await expect(page.getByRole('status').filter({ hasText: 'Étape 2 retirée.' })).toHaveCount(1);
    await expect(page.getByLabel('Rôle ou équipe')).toHaveCount(1);
    await verifierLEtat(page, 'Matrice — étape retirée');
  });
});
