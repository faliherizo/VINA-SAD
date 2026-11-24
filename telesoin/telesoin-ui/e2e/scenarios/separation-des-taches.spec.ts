import { Page, expect, test } from '@playwright/test';

import donneesRoles from '../exigences/donnees/roles.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 18.8 (ADR-0082, US-434) — la séparation des tâches entre permissions, et la matrice des rôles.
 *
 * <p>L'administration exporte la matrice, déclare deux permissions incompatibles avec un motif, se voit
 * refuser une paire qu'un rôle réunit déjà puis un rôle qui réunirait la paire déclarée, et lève la règle.
 * Données : e2e/exigences/donnees/roles.json › separation.
 */
const { separation } = donneesRoles;

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

/** Écran d'administration : cibles de 24 px (WCAG 2.2 AA, 2.5.8), à chaque largeur de référence. */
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

async function declarer(page: Page, une: string, autre: string, motif: string): Promise<void> {
  await page.getByLabel('Première permission').selectOption(une);
  await page.getByLabel('Seconde permission').selectOption(autre);
  await page.getByLabel('Motif').fill(motif);
  await page.getByRole('button', { name: "Déclarer l'incompatibilité" }).click();
}

test.describe('Séparation des tâches et matrice des rôles (critère 18.8)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/roles');
    await expect(page.getByRole('heading', { name: 'Séparation des tâches' })).toBeVisible();
  });

  test('aucune règle n’est livrée; la matrice des rôles se télécharge en CSV', async ({ page }) => {
    await expect(page.getByText('Aucune incompatibilité déclarée.')).toBeVisible();
    await verifierLEtat(page, 'Rôles — séparation des tâches vide');

    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter la matrice des rôles (CSV)' }).click();
    const fichier = await telechargement;
    expect(fichier.suggestedFilename()).toBe('matrice-des-roles.csv');
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('Matrice exportée');
  });

  test('refuse une paire qu’un rôle réunit déjà; déclare une paire, refuse le rôle qui la réunirait, puis la lève', async ({ page }) => {
    const messages = page.getByRole('region', { name: 'Messages' });

    await page.getByRole('button', { name: "Déclarer l'incompatibilité" }).click();
    await expect(page.getByRole('alert')).toContainText('Choisissez deux permissions et donnez un motif.');
    await verifierLEtat(page, 'Rôles — déclaration incomplète');

    await declarer(page, separation.dejaReunies.une, separation.dejaReunies.autre, 'Essai');
    await expect(messages).toContainText('réunit déjà');
    await expect(page.getByLabel('Motif')).toHaveValue('Essai');
    await fermerLesMessages(page);

    await declarer(page, separation.paire.une, separation.paire.autre, separation.paire.motif);
    await expect(messages).toContainText('Incompatibilité déclarée');
    await expect(page.getByText(separation.paire.motif)).toBeVisible();
    await verifierLEtat(page, 'Rôles — une incompatibilité déclarée');

    await page.getByRole('button', { name: 'Créer un rôle' }).click();
    await page.getByLabel('Libellé').fill(separation.roleRefuse.libelle);
    await page.getByLabel('Code').fill(separation.roleRefuse.code);
    await page.getByRole('checkbox', { name: separation.paire.une }).check();
    await page.getByRole('checkbox', { name: separation.paire.autre }).check();
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(messages).toContainText(`« ${separation.paire.autre} » et « ${separation.paire.une} »`);
    // La boîte du rôle rend le reste de la page inerte : on la ferme avant les messages.
    await page.getByRole('button', { name: 'Annuler' }).click();
    await fermerLesMessages(page);

    await page.getByRole('button', { name: `Lever l'incompatibilité ${separation.paire.autre} et ${separation.paire.une}` }).click();
    await expect(messages).toContainText('Incompatibilité levée');
    await expect(page.getByText('Aucune incompatibilité déclarée.')).toBeVisible();
  });
});
