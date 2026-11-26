import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { DONNEES_DU_DEMARRAGE } from '../librairie/import-de-demarrage-simule';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 19.13 du Devis (ADR-0128, US-501) : l'administration dépose un fichier de démarrage, le simule, l'exécute,
 * puis relit et télécharge ses rapports. Cas : `import-de-demarrage.cas.md`; données : `donnees/import-de-demarrage.json`.
 *
 * <p>Chaque état (écran ouvert, simulation, exécution, rapport consulté, refus affiché) est éprouvé : axe-core sans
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
  await page.goto('/import-de-demarrage');
  await expect(page.getByRole('heading', { name: 'Import des dossiers de démarrage', level: 1 })).toBeVisible();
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

async function deposer(page: Page, nom: string, contenu: string): Promise<void> {
  await page.getByLabel('Fichier CSV de démarrage').setInputFiles({ name: nom, mimeType: 'text/csv', buffer: Buffer.from(contenu) });
  await expect(page.getByText(`Fichier choisi : ${nom}.`)).toBeVisible();
}

test.describe('Import des dossiers de démarrage (critère 19.13, US-501)', () => {
  test('E2E-19.13-1 à 3 — documente le format, simule sans écrire, puis exécute et liste l’import', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    const format = page.getByRole('table', { name: 'Colonnes du format de démarrage' });
    await expect(format.getByRole('row')).toHaveCount(10);
    await expect(format.getByRole('row', { name: /equipe Si un protocole est donné/ })).toBeVisible();
    const imports = page.getByRole('table', { name: 'Imports exécutés' });
    await expect(imports).toContainText(DONNEES_DU_DEMARRAGE.importExecute.nomFichier);
    await expect(page.getByRole('button', { name: 'Simuler' })).toBeDisabled();
    await expect(page.getByRole('button', { name: 'Exécuter l’import' })).toBeDisabled();
    await verifierLEtat(page, 'Import de démarrage — écran ouvert');

    await deposer(page, DONNEES_DU_DEMARRAGE.fichier.nom, DONNEES_DU_DEMARRAGE.fichier.contenu);
    await page.getByRole('button', { name: 'Simuler' }).click();
    const rapport = page.getByRole('region', { name: /Simulation de cohorte-demarrage\.csv/ });
    await expect(rapport).toBeVisible();
    await expect(page.getByRole('heading', { name: /rien n’a été écrit/ })).toBeFocused();
    const aRevoir = rapport.getByRole('table', { name: 'Lignes à revoir' });
    await expect(aRevoir.getByRole('row')).toHaveCount(3);
    await expect(aRevoir.getByRole('row', { name: /^3 À trancher/ })).toContainText('Champs qui diffèrent : nom, téléphone.');
    await expect(aRevoir.getByRole('link', { name: 'Ouvrir la fiche de la ligne 3' }))
      .toHaveAttribute('href', '/usagers/44444444-4444-4444-8444-444444444444/fiche');
    await expect(aRevoir.getByRole('row', { name: /^4 Refusée/ })).toContainText('Date de naissance illisible');
    await expect(rapport.getByRole('button', { name: 'Télécharger le rapport (CSV)' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Exécuter l’import' })).toBeEnabled();
    await verifierLEtat(page, 'Import de démarrage — simulation');

    await page.getByRole('button', { name: 'Exécuter l’import' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('Import exécuté');
    const execute = page.getByRole('region', { name: /Import de cohorte-demarrage\.csv du/ });
    await expect(execute.getByRole('button', { name: 'Télécharger le rapport (CSV)' })).toBeVisible();
    await expect(imports.getByRole('row').nth(1)).toContainText('cohorte-demarrage.csv');
    await expect(page.getByRole('button', { name: 'Exécuter l’import' })).toBeDisabled();
    await verifierLEtat(page, 'Import de démarrage — exécution');
  });

  test('E2E-19.13-4 et 6 — consulte et télécharge un import exécuté, télécharge le gabarit', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: /^Consulter le rapport du/ }).click();
    const rapport = page.getByRole('region', { name: /Import de premier-lot\.csv du/ });
    await expect(rapport.getByRole('table', { name: 'Lignes à revoir' })).toContainText('Date de naissance illisible');
    await verifierLEtat(page, 'Import de démarrage — rapport consulté');

    const csv = page.waitForEvent('download');
    await page.getByRole('button', { name: /^Télécharger le rapport du .* \(CSV\)$/ }).click();
    expect((await csv).suggestedFilename()).toBe(`rapport-import-de-demarrage-${DONNEES_DU_DEMARRAGE.importExecute.identifiant}.csv`);
    await expect(page.getByRole('status').filter({ hasText: 'Rapport téléchargé' })).toHaveCount(1);

    const gabarit = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Télécharger le gabarit' }).click();
    expect((await gabarit).suggestedFilename()).toBe('gabarit-import-de-demarrage.csv');
  });

  test('E2E-19.13-5 — un fichier avec une colonne inconnue est refusé en clair, sans rapport', async ({ page }) => {
    await ouvrir(page);
    await deposer(page, 'avec-adresse.csv', 'nam;nom;prenom;date_de_naissance;adresse\nTREL48031212;Tremblay;Louise;1948-03-12;1 rue Saint-Jean\n');
    await page.getByRole('button', { name: 'Simuler' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('« adresse »');
    await expect(page.getByRole('region', { name: /Simulation de/ })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Exécuter l’import' })).toBeDisabled();
    await verifierLEtat(page, 'Import de démarrage — refus');
  });
});
