import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import grille from '../donnees/grille-tarifaire.json' with { type: 'json' };
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Factures des prestataires (lot G2, critère 9.1, ADR-0067) : le pilote choisit l'EÉSAD, lit son tarif, importe une
 * facture, lit le rapprochement — une ligne concorde, l'autre n'a pas été réalisée — et la conteste. Chaque état est
 * contrôlé : axe-core sans violation, aucun débordement ni recouvrement, aux quatre largeurs.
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

test.describe('Factures des prestataires (lot G2)', () => {
  test('lire le tarif, importer une facture, lire ses écarts, la contester avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/factures-des-prestataires');
    // Depuis US-577, les factures sont une vue de la page « Services rendus », à laquelle l'ancienne adresse mène.
    await expect(page).toHaveURL(/\/services-rendus\/factures-des-prestataires$/);
    await expect(page.getByRole('heading', { name: 'Services rendus', level: 1 })).toBeVisible();
    await expect(page.getByRole('navigation', { name: 'Vues de la page Services rendus' })
      .getByRole('link', { name: 'Factures des prestataires' })).toHaveAttribute('aria-current', 'page');
    await page.getByLabel('Prestataire', { exact: true }).selectOption({ label: 'EÉSAD de la Côte' });
    await expect(page.getByText(/40,00\s\$ par heure/)).toBeVisible();
    await verifierLEtat(page, 'Factures — prestataire choisi');

    await page.getByLabel('Numéro de la facture').fill('F-2026-11');
    await page.getByLabel('Période du').fill('2026-11-01');
    await page.getByLabel('au', { exact: true }).fill('2026-11-30');
    await page.getByLabel('Fichier de la facture').setInputFiles({ name: 'f.csv', mimeType: 'text/csv',
      buffer: Buffer.from('nam;date;service;quantite;montant\nTREL48531216;2026-11-18;SOINS_INFIRMIERS;1,5;60\n') });
    await page.getByRole('button', { name: 'Importer et rapprocher' }).click();
    const detail = page.getByRole('region', { name: 'Facture F-2026-11 : rapprochement' });
    await expect(detail.getByRole('table')).toContainText('Aucun service réalisé');
    await expect(detail.getByRole('table')).toContainText('Concorde');
    await verifierLEtat(page, 'Factures — rapprochement');

    await detail.getByLabel('Décision').selectOption('CONTESTEE');
    await detail.getByLabel('Motif').fill('Visite du 19 novembre non réalisée');
    await detail.getByRole('button', { name: 'Décider' }).click();
    await expect(detail).toContainText('Contestée par pilote.clinique — Visite du 19 novembre non réalisée');
    await verifierLEtat(page, 'Factures — contestée');
  });

  // Cas : telesoin-api/telesoin-application/src/bdd/cas-d-essai/US-469-grilles-tarifaires-importees.md (CE-02, CE-03).
  test('grille tarifaire : essai à blanc, refus ligne par ligne, mise en vigueur motivée (US-469)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    const versions: object[] = [];
    let premierEssai = true;
    await page.route('**/api/facturation/partenaires/*/grilles/essai', (route) => {
      const reponse = premierEssai ? grille.essaiRefuse : grille.essaiAccepte;
      premierEssai = false;
      return route.fulfill({ json: reponse });
    });
    await page.route('**/api/facturation/partenaires/*/grilles', (route) => {
      if (route.request().method() === 'POST') {
        versions.push(grille.version);
        return route.fulfill({ status: 201, json: grille.version });
      }
      return route.fulfill({ json: versions });
    });
    await page.goto('/factures-des-prestataires');
    await page.getByLabel('Prestataire', { exact: true }).selectOption({ label: 'EÉSAD de la Côte' });
    await page.getByLabel('Fichier de la grille').setInputFiles({ name: 'grille.csv', mimeType: 'text/csv',
      buffer: Buffer.from(grille.fichier) });
    await page.getByRole('button', { name: 'Essayer à blanc' }).click();
    await expect(page.getByText('Ligne 3 : Entente « E-9 » inconnue pour ce prestataire.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Mettre en vigueur' })).toHaveCount(0);
    await verifierLEtat(page, 'Factures — grille refusée');
    await page.getByRole('button', { name: 'Essayer à blanc' }).click();
    await page.getByLabel('Motif de la mise en vigueur').fill('Grille 2027');
    await page.getByRole('button', { name: 'Mettre en vigueur' }).click();
    await expect(page.getByText(/Version 1 : 1 tarif\(s\), par pilote\.clinique/)).toBeVisible();
    await verifierLEtat(page, 'Factures — grille en vigueur');
  });
});
