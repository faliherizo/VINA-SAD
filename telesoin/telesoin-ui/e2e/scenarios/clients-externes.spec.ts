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
 * Critères 8.4 et 19.2 du Devis (ADR-0096, US-447) : l'administration de l'établissement enregistre le système d'un
 * partenaire comme client de l'API d'échange externe — client de l'émetteur, compte de service, scopes, liaison au
 * certificat —, le consulte et le révoque, motif à l'appui. Les refus du serveur se lisent dans la région « Messages ».
 *
 * <p>Chaque état (liste, formulaire de révocation ouvert, refus affiché, client révoqué) est éprouvé : axe-core sans
 * violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 24 px, aux quatre
 * largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  await page.goto('/clients-externes');
  await expect(page.getByRole('heading', { name: 'Clients de l’API externe', level: 1 })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'partenaire-alpha', level: 3 })).toBeVisible();
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de cliquer ou de mesurer. */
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

test.describe('Clients de l’API d’échange externe (critères 8.4 et 19.2, US-447)', () => {
  test('enregistre un client avec ses scopes et la liaison au certificat, puis le révoque motif à l’appui', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(page.getByText('Émetteur de jetons exigé')).toContainText('telesoin-bac-a-sable');
    await expect(page.getByRole('status').filter({ hasText: /enregistrés?\./ })).toContainText('1 client enregistré.');
    await verifierLEtat(page, 'Clients externes — liste');

    await page.getByLabel('Identifiant du client chez l’émetteur').fill('partenaire-gamma');
    await page.getByLabel('Compte de service').fill('svc.residence-du-phare');
    const scopes = page.getByRole('group', { name: 'Scopes accordés' });
    await scopes.getByRole('checkbox', { name: /telesoin\.demandes\.lire/ }).check();
    await scopes.getByRole('checkbox', { name: /telesoin\.pieces\.deposer/ }).check();
    await page.getByRole('checkbox', { name: /Exiger que chaque jeton soit lié au certificat/ }).check();
    await page.getByRole('button', { name: 'Enregistrer le client' }).click();

    const gamma = page.getByRole('region', { name: 'partenaire-gamma' });
    await expect(gamma).toBeVisible();
    await expect(gamma).toContainText('svc.residence-du-phare');
    await expect(gamma).toContainText('telesoin.pieces.deposer — Déposer une pièce');
    await expect(gamma).toContainText('Exigée');
    await expect(page.getByRole('status').filter({ hasText: /enregistrés?\./ })).toContainText('2 clients enregistrés.');

    await fermerLesMessages(page);
    await page.getByRole('button', { name: 'Révoquer — partenaire-gamma', exact: true }).click();
    await expect(page.getByLabel('Motif de la révocation')).toBeFocused();
    await verifierLEtat(page, 'Clients externes — révocation ouverte');

    await page.getByLabel('Motif de la révocation').fill('Système remplacé par le fournisseur');
    await page.getByRole('button', { name: 'Confirmer la révocation — partenaire-gamma', exact: true }).click();
    await expect(gamma).toContainText('Révoqué');
    await expect(gamma).toContainText('Système remplacé par le fournisseur');
    await expect(page.getByRole('button', { name: 'Révoquer — partenaire-gamma', exact: true })).toHaveCount(0);
    await verifierLEtat(page, 'Clients externes — client révoqué');
  });

  test('un compte qui n’est pas un compte de service partenaire est refusé en clair, rien n’est enregistré', async ({ page }) => {
    await ouvrir(page);
    await page.getByLabel('Identifiant du client chez l’émetteur').fill('partenaire-delta');
    await page.getByLabel('Compte de service').fill('inf.tremblay');
    await page.getByRole('group', { name: 'Scopes accordés' }).getByRole('checkbox').first().check();
    await page.getByRole('button', { name: 'Enregistrer le client' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('rôle partenaire');
    await expect(page.getByRole('region', { name: 'partenaire-delta' })).toHaveCount(0);
    await verifierLEtat(page, 'Clients externes — refus du compte');
  });

  test('annuler une révocation referme le formulaire sans rien changer', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: 'Révoquer — partenaire-alpha', exact: true }).click();
    await page.getByRole('button', { name: 'Annuler' }).click();
    await expect(page.getByLabel('Motif de la révocation')).toHaveCount(0);
    await expect(page.getByRole('region', { name: 'partenaire-alpha' })).toContainText('Actif');
  });
});
