import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  EMPREINTE_DE_L_ARCHIVE_SIMULEE,
  EMPREINTE_DU_BUNDLE_SIMULE,
  USAGER_A_L_EXPORT_REFUSE,
} from '../librairie/export-du-dossier-simule';
import { USAGER_DE_LA_FICHE } from '../librairie/fiche-usager-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot B4 — critère 3.8 du Devis (ADR-0054) : depuis la fiche de l'usager, « Exporter le dossier » télécharge
 * l'archive ZIP (document lisible, contenu structuré, manifeste) et en dit le nom et l'empreinte; un refus
 * est dit en clair, avec ce qu'il faut faire. Le bouton n'apparaît qu'à qui a la permission d'exporter.
 * Critère 22.2 (ADR-0088, US-439) : le format « FHIR R4 », choisi dans la liste, télécharge le Bundle FHIR R4.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement,
 * aux quatre largeurs de référence, cibles d'au moins 44 px (écran de la fiche).
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, usager: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(`/usagers/${usager}/documents`);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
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

test.describe('Export complet du dossier (critère 3.8)', () => {
  test('le pilotage télécharge l’archive du dossier, et en lit le nom et l’empreinte', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', USAGER_DE_LA_FICHE);
    const bouton = page.getByRole('button', { name: 'Exporter le dossier' });
    await expect(bouton).toBeVisible();
    await verifierLEtat(page, 'Fiche de l’usager — export proposé');

    const telechargement = page.waitForEvent('download');
    await bouton.click();
    const archive = await telechargement;
    expect(archive.suggestedFilename()).toBe(`dossier-${USAGER_DE_LA_FICHE}-2026-11-20.zip`);
    await expect(page.getByRole('status').filter({ hasText: 'Dossier exporté' })).toContainText(
      EMPREINTE_DE_L_ARCHIVE_SIMULEE,
    );
    await expect(bouton).toBeEnabled();
    await verifierLEtat(page, 'Fiche de l’usager — dossier exporté');
  });

  test('au format FHIR R4, le pilotage télécharge le Bundle, et en lit le nom et l’empreinte', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', USAGER_DE_LA_FICHE);
    const format = page.getByLabel("Format de l'export");
    await expect(format).toHaveValue('ARCHIVE');
    await format.selectOption('FHIR_R4');
    await verifierLEtat(page, 'Fiche de l’usager — format FHIR R4 choisi');

    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter le dossier' }).click();
    const bundle = await telechargement;
    expect(bundle.suggestedFilename()).toBe(`dossier-${USAGER_DE_LA_FICHE}-2026-11-20.fhir.json`);
    await expect(page.getByRole('status').filter({ hasText: 'Dossier exporté' })).toContainText(
      EMPREINTE_DU_BUNDLE_SIMULE,
    );
    await verifierLEtat(page, 'Fiche de l’usager — dossier exporté en FHIR R4');

    // Un second export, à l'archive cette fois : la liste reste offerte, et aucun message n'est ouvert devant le
    // bouton (la réussite ne lève aucune notification de la coquille).
    await format.selectOption('ARCHIVE');
    const archive = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter le dossier' }).click();
    expect((await archive).suggestedFilename()).toBe(`dossier-${USAGER_DE_LA_FICHE}-2026-11-20.zip`);
  });

  test('un refus est dit en clair, avec ce qu’il faut faire', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', USAGER_A_L_EXPORT_REFUSE);
    await page.getByRole('button', { name: 'Exporter le dossier' }).click();
    const alerte = page.getByRole('alert').filter({ hasText: "L'export du dossier a échoué" });
    await expect(alerte).toContainText("Vous n'avez pas la permission d'exporter ce dossier");
    await expect(alerte).toContainText("l'administration de votre établissement");
    // Le refus est aussi annoncé par la notification commune (intercepteur d'erreurs), dont le bouton de
    // fermeture compact (32 px) relève du minimum AA de 24 px : éprouvée à ce seuil, puis fermée. Le message
    // en clair, lui, reste sous le bouton et s'éprouve au seuil de 44 px de la fiche.
    await verifierLAccessibilite(page, 'Fiche de l’usager — export refusé, notification ouverte');
    await verifierLesCibles(page, 'Fiche de l’usager — export refusé, notification ouverte', 24);
    await page.getByRole('button', { name: 'Fermer le message' }).click();
    await verifierLEtat(page, 'Fiche de l’usager — export refusé');
  });

  test('sans la permission d’exporter, le bouton n’est pas proposé', async ({ page }) => {
    await ouvrir(page, 'intervenant', USAGER_DE_LA_FICHE);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Exporter le dossier' })).toHaveCount(0);
  });
});
