import { readFile } from 'node:fs/promises';

import { expect, Page, test } from '@playwright/test';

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
import donnees from './donnees/fin-de-contrat.json' with { type: 'json' };

/**
 * FONC-S05 (Contrat 10.05, 10.06) — à l'engagement de la clôture, l'échéance de l'extraction est
 * fixée (30 jours suivant l'expiration) et suivie; l'exploitation produit le paquet de réversibilité
 * et en consigne la remise; la clôture définitive est refusée avant la remise; l'organisme, sans
 * session, accuse réception sur l'empreinte de l'archive.
 *
 * <p>Que le paquet soit celui de l'export complet, que le refus et l'ajout seul tiennent en base, est
 * prouvé sur PostgreSQL (FinDeContratSurPostgresTest) : ici, ce que voient et font les personnes.
 */
test.describe('FONC-S05 — extraction de fin de contrat', () => {
  const code = donnees.etablissement;

  async function engagerLaCloture(page: Page): Promise<void> {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    const ligne = page.getByRole('row', { name: new RegExp(code) });
    await ligne.getByRole('button', { name: /^Engager la clôture/ }).click();
    await page.getByRole('dialog', { name: 'Engager la clôture' }).getByRole('button', { name: 'Engager la clôture' }).click();
    await expect(ligne.getByText('En clôture')).toBeVisible();
    await page.getByRole('button', { name: `Fin de contrat — ${code}` }).click();
    await expect(page.getByRole('heading', { name: `Fin de contrat — ${code}` })).toBeFocused();
  }

  async function produireEtRemettre(page: Page): Promise<void> {
    const panneau = page.locator('#panneau-fin-de-contrat');
    const telechargement = page.waitForEvent('download');
    await panneau.getByRole('button', { name: 'Produire le paquet de réversibilité (ZIP)' }).click();
    const fichier = await telechargement;
    expect(fichier.suggestedFilename()).toBe(donnees.fichier);
    expect((await readFile((await fichier.path())!)).subarray(0, 2).toString('latin1')).toBe('PK');
    await expect(panneau.getByRole('status')).toContainText(donnees.paquet.empreinte);

    await panneau.getByLabel('Moyen de remise').fill(donnees.moyen);
    const envoi = page.waitForRequest((r) => r.url().endsWith(`/${code}/fin-de-contrat/remise`));
    await panneau.getByRole('button', { name: 'Consigner la remise' }).click();
    expect((await envoi).postDataJSON()).toEqual({ paquet: donnees.paquet.identifiant, moyen: donnees.moyen });
  }

  async function cloturer(page: Page): Promise<void> {
    await page.getByRole('row', { name: new RegExp(code) }).getByRole('button', { name: /^Clôturer/ }).click();
    const confirmation = page.getByRole('dialog', { name: 'Clôturer' });
    await expect(confirmation.getByText(/remise consignée du paquet de fin de contrat/)).toBeVisible();
    await confirmation.getByRole('button', { name: 'Clôturer' }).click();
  }

  test('l’engagement fixe l’échéance à 30 jours; la clôture définitive est refusée sans remise', async ({ page }) => {
    await engagerLaCloture(page);
    const panneau = page.locator('#panneau-fin-de-contrat');

    await expect(panneau).toContainText("Échéance de l'extraction (30 jours, Contrat 10.06)");
    await expect(panneau).toContainText('30 jour(s) restant(s)');
    await expect(panneau).toContainText('La clôture définitive attend la remise consignée.');
    await verifierLAccessibilite(page, 'FONC-S05 — échéance de fin de contrat');

    await cloturer(page);
    await expect(page.getByText(donnees.refusDeCloture)).toBeVisible();
    await expect(page.getByRole('row', { name: new RegExp(code) }).getByText('En clôture')).toBeVisible();
  });

  test('le dépassement de l’échéance se voit', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.route('**/api/exploitation/etablissements/*/fin-de-contrat', async (route) => {
      await route.fulfill({
        json: {
          ...donnees.engagement, code, situation: 'ECHEANCE_DEPASSEE', joursRestants: donnees.depassement.joursRestants,
          remise: null, accuse: null, paquets: [],
        },
      });
    });
    await page.goto('/exploitation');
    const ligne = page.getByRole('row', { name: new RegExp(code) });
    await ligne.getByRole('button', { name: /^Engager la clôture/ }).click();
    await page.getByRole('dialog', { name: 'Engager la clôture' }).getByRole('button', { name: 'Engager la clôture' }).click();
    await page.getByRole('button', { name: `Fin de contrat — ${code}` }).click();

    await expect(page.locator('#panneau-fin-de-contrat')).toContainText(donnees.depassement.libelle);
    await verifierLAccessibilite(page, 'FONC-S05 — échéance dépassée');
  });

  test('l’exploitation produit le paquet, en consigne la remise, puis clôture', async ({ page }) => {
    await engagerLaCloture(page);
    await produireEtRemettre(page);

    const panneau = page.locator('#panneau-fin-de-contrat');
    await expect(panneau).toContainText('Remis dans le délai');
    await expect(panneau).toContainText(donnees.moyen);
    await expect(panneau).toContainText(donnees.paquet.empreinte);
    await expect(panneau).toContainText('En attente');
    await expect(panneau.getByRole('button', { name: /Produire le paquet/ })).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-S05 — remise consignée');

    await cloturer(page);
    await expect(page.getByRole('row', { name: new RegExp(code) }).getByText('Clôturé')).toBeVisible();
  });

  test('l’organisme accuse réception sans session, sur l’empreinte de l’archive reçue', async ({ page }) => {
    await simulerLApi(page);
    await page.goto('/fin-de-contrat');

    await expect(page.getByRole('heading', { level: 1, name: 'Accusé de réception — fin de contrat' })).toBeVisible();
    await page.getByLabel("Code de l'établissement").fill(code);
    await page.getByLabel("Empreinte SHA-256 de l'archive").fill(donnees.empreinteErronee);
    await page.getByLabel('Votre nom').fill(donnees.signataire);
    await page.getByLabel('Votre fonction').fill(donnees.fonction);
    await page.getByRole('button', { name: 'Accuser réception' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'recalculez l’empreinte' }).or(
      page.getByRole('alert').filter({ hasText: "recalculez l'empreinte" }))).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S05 — accusé refusé');

    await page.getByLabel("Empreinte SHA-256 de l'archive").fill(donnees.paquet.empreinte.toUpperCase());
    const envoi = page.waitForRequest((r) => r.url().endsWith('/api/fin-de-contrat/accuse-de-reception'));
    await page.getByRole('button', { name: 'Accuser réception' }).click();
    expect((await envoi).postDataJSON()).toEqual({
      etablissement: code, empreinte: donnees.paquet.empreinte.toUpperCase(), signataire: donnees.signataire, fonction: donnees.fonction,
    });
    await expect(page.getByRole('status').filter({ hasText: 'Réception consignée' }))
      .toContainText(`${donnees.signataire} (${donnees.fonction})`);
    await verifierLAccessibilite(page, 'FONC-S05 — accusé consigné');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`tient sans débordement ni recouvrement, remise consignée et accusé public — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await engagerLaCloture(page);
      await produireEtRemettre(page);
      await expect(page.locator('#panneau-fin-de-contrat')).toContainText('En attente');

      const ecran = `fin de contrat à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);

      await page.goto('/fin-de-contrat');
      await expect(page.getByRole('button', { name: 'Accuser réception' })).toBeVisible();
      const publique = `accusé de réception à ${largeur} px`;
      await verifierAucunDebordement(page, publique);
      await verifierAucunRecouvrementGeneral(page, publique);
      await verifierAucunTexteRecouvert(page, publique);
      await verifierLesCibles(page, publique);
    });
  }
});
