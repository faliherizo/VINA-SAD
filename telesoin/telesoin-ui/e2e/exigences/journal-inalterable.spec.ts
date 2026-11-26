import { readFile } from 'node:fs/promises';

import { expect, test } from '@playwright/test';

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
import donnees from './donnees/journal-inalterable.json' with { type: 'json' };

/**
 * FONC-S02 (Contrat 10.12, 10.23.03 d) v)) et FONC-T02 — le journal se prouve lui-même.
 *
 * <p>L'écran dit si la chaîne d'empreintes est intacte, et où elle se rompt sinon; il exporte la
 * période pour l'organisme; il montre ce que la plateforme a fait dans l'établissement. Que la
 * vérification détecte réellement une altération faite en base est prouvé sur PostgreSQL
 * (JournalInalterableSurPostgresTest) : ici, c'est ce que voit et peut faire l'administration.
 */
test.describe('FONC-S02 — journal inaltérable, exportable, plateforme comprise', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
  });

  test("l'intégrité vérifiée est annoncée, avec le nombre d'entrées, l'antérieur et l'empreinte de tête", async ({ page }) => {
    await page.goto('/journal');

    const integrite = page.getByRole('region', { name: 'Intégrité du journal' });
    await expect(integrite.getByRole('status')).toContainText('Vérifiée');
    await expect(integrite).toContainText(`${donnees.integre.entreesVerifiees} entrée(s) scellée(s) vérifiée(s)`);
    await expect(integrite).toContainText(`${donnees.integre.entreesAnterieures} entrée(s) antérieure(s) au scellement`);
    await expect(integrite.locator('code')).toHaveText(donnees.integre.empreinteDeTete);
    await verifierLAccessibilite(page, 'FONC-S02 — journal, intégrité vérifiée');
  });

  test('une chaîne rompue est signalée en alerte, à son entrée, avec sa date et son motif', async ({ page }) => {
    await page.route('**/api/utilisation/journal/integrite', (route) => route.fulfill({ json: donnees.rompu }));
    await page.goto('/journal');

    const alerte = page.getByRole('region', { name: 'Intégrité du journal' }).getByRole('alert');
    await expect(alerte).toContainText('Rompue');
    await expect(alerte).toContainText(`Rompue à l'entrée n° ${donnees.rompu.rupture.rang}, du 2026-11-17`);
    await expect(alerte).toContainText(donnees.rompu.rupture.libelleMotif);
    await verifierLAccessibilite(page, 'FONC-S02 — journal, chaîne rompue');
  });

  test('16.14 — la confrontation aux témoins externes se fait sur demande; concordante, puis discordante en alerte', async ({ page }) => {
    await page.goto('/journal');
    const integrite = page.getByRole('region', { name: 'Intégrité du journal' });
    await expect(integrite.getByRole('heading', { name: 'Témoins externes' })).toBeVisible();

    await page.getByRole('button', { name: 'Confronter aux témoins' }).click();
    await expect(integrite.getByRole('status').filter({ hasText: 'Concordants' }))
      .toContainText(`jusqu’au rang ${donnees.temoinsConcordants.dernierRang}`);
    await verifierLAccessibilite(page, '16.14 — journal, témoins concordants');

    await page.route('**/api/utilisation/journal/ancrages', (route) => route.fulfill({ json: donnees.temoinsDiscordants }));
    await page.getByRole('button', { name: 'Confronter aux témoins' }).click();
    const alerte = integrite.getByRole('alert');
    await expect(alerte).toContainText('Discordants');
    await expect(alerte).toContainText(`Rang ${donnees.temoinsDiscordants.ecarts[0].rang} : ${donnees.temoinsDiscordants.ecarts[0].libelle}`);
    await verifierLAccessibilite(page, '16.14 — journal, témoins discordants');
    const ecran = 'journal, témoins discordants';
    await verifierAucunDebordement(page, ecran);
    await verifierAucunTexteRecouvert(page, ecran);
    await verifierLesCibles(page, ecran);
  });

  test("la vérification se relance sur demande", async ({ page }) => {
    await page.goto('/journal');
    const etat = page.getByRole('region', { name: 'Intégrité du journal' }).getByRole('status');
    await expect(etat).toContainText('Vérifiée');

    const relance = page.waitForRequest((r) => r.url().endsWith('/api/utilisation/journal/integrite'));
    await page.getByRole('button', { name: 'Vérifier de nouveau' }).click();
    await relance;
    await expect(etat).toContainText('Vérifiée');
  });

  test("l'export emporte la période choisie, dans un fichier CSV à remettre à l'organisme", async ({ page }) => {
    await page.goto('/journal');
    await page.getByLabel('Du', { exact: true }).fill('2026-11-01');
    await page.getByLabel('Au (inclus)').fill('2026-11-17');

    const requete = page.waitForRequest((r) => r.url().includes('/api/utilisation/journal/export'));
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter la période (CSV)' }).click();

    const url = new URL((await requete).url());
    expect(url.searchParams.get('du')).toBe('2026-11-01');
    expect(url.searchParams.get('au')).toBe('2026-11-17');
    const fichier = await telechargement;
    await expect(page.getByRole('status').filter({ hasText: `Journal exporté : ${donnees.export.fichier}.` })).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S02 — journal, export confirmé');
    expect(fichier.suggestedFilename()).toBe(donnees.export.fichier);
    const contenu = await readFile((await fichier.path())!, 'utf8');
    expect(contenu).toContain('survenu_a;auteur;roles;acte');
    expect(contenu).toContain(';inf.tremblay;');
  });

  test("DYN-SA-09 — l'acte de la plateforme paraît au journal de l'établissement, marqué comme tel", async ({ page }) => {
    await page.route(/\/api\/utilisation\/journal\?/, (route) => route.fulfill({ json: donnees.plateforme }));
    await page.goto('/journal');

    const ligne = page.getByRole('row').filter({ hasText: 'Activation ou désactivation d\'un module' });
    await expect(ligne).toContainText('exploitation');
    await expect(ligne).toContainText('Plateforme');
    await expect(page.getByRole('row').filter({ hasText: 'inf.tremblay' })).not.toContainText('Plateforme');
    await verifierLAccessibilite(page, 'DYN-SA-09 — journal, acte de la plateforme');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`tient sans débordement ni recouvrement, chaîne rompue — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.route('**/api/utilisation/journal/integrite', (route) => route.fulfill({ json: donnees.rompu }));
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/journal');
      await expect(page.getByRole('alert').filter({ hasText: 'Rompue' })).toBeVisible();

      const ecran = `journal à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});
