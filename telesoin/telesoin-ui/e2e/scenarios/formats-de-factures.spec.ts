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
 * Formats des factures (critère 9.1, ADR-0110, US-463) : le pilote décrit un format, voit une correspondance refusée,
 * l'essaie en échec puis avec succès, le met en vigueur et revient au format hérité. Chaque état est contrôlé : axe-core
 * sans violation, aucun débordement ni recouvrement, aux quatre largeurs.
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

const FICHIER = (contenu: string) => ({ name: 'eesad.txt', mimeType: 'text/plain', buffer: Buffer.from(contenu) });
const VERSION = 'Minutes, version 1 — EÉSAD de la Côte';

test.describe('Formats des factures (US-463)', () => {
  test('décrire, essayer à blanc, mettre en vigueur, revenir au format hérité', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/formats-de-factures');
    await expect(page.getByRole('heading', { name: 'Formats des factures', level: 1 })).toBeVisible();
    await expect(page.getByText('Aucun format décrit')).toBeVisible();
    await verifierLEtat(page, 'Formats — aucun');

    await page.getByLabel('Nom du format').fill('Minutes');
    await page.getByLabel('Prestataire visé').selectOption({ label: 'EÉSAD de la Côte' });
    await page.getByLabel('Codes de service (code').fill('A1 sans correspondance');
    await page.getByRole('button', { name: 'Enregistrer la version' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'A1 sans correspondance' })).toBeVisible();
    await verifierLEtat(page, 'Formats — correspondance illisible');
    await page.getByLabel('Codes de service (code').fill('A1 = SOINS_INFIRMIERS');
    await page.getByRole('button', { name: 'Enregistrer la version' }).click();

    await expect(page.getByRole('button', { name: `Mettre en vigueur : ${VERSION}` })).toBeDisabled();
    await page.getByRole('button', { name: `Essayer à blanc : ${VERSION}` }).click();
    await verifierLEtat(page, 'Formats — essai ouvert');
    await page.getByLabel('Fichier à essayer').setInputFiles(FICHIER('TREL48531216|30/02/2026|A1|90|6000'));
    await page.getByRole('button', { name: 'Lancer l’essai' }).click();
    await expect(page.getByText('Ligne 1 : date illisible')).toBeVisible();
    await verifierLEtat(page, 'Formats — essai en échec');
    await page.getByLabel('Fichier à essayer').setInputFiles(FICHIER('TREL48531216|18/11/2026|A1|90|6000'));
    await page.getByRole('button', { name: 'Lancer l’essai' }).click();
    await expect(page.getByRole('table')).toContainText('SOINS_INFIRMIERS');
    await verifierLEtat(page, 'Formats — essai réussi');

    await page.getByRole('button', { name: `Mettre en vigueur : ${VERSION}` }).click();
    await page.getByLabel('Motif', { exact: true }).fill('Fichier reçu de l’EÉSAD');
    await verifierLEtat(page, 'Formats — motif');
    await page.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByRole('region', { name: 'Historique des mises en vigueur' })).toContainText('Fichier reçu');
    await verifierLEtat(page, 'Formats — en vigueur');

    await page.getByRole('button', { name: `Revenir au format hérité : ${VERSION}` }).click();
    await page.getByLabel('Motif', { exact: true }).fill('Retour au format commun');
    await page.getByRole('button', { name: 'Confirmer' }).click();
    await expect(page.getByRole('region', { name: 'Historique des mises en vigueur' })).toContainText('Retour au format hérité');
    await page.getByRole('button', { name: `Reprendre dans une nouvelle version : ${VERSION}` }).click();
    await expect(page.getByRole('heading', { name: 'Décrire une nouvelle version' })).toBeFocused();
    await verifierLEtat(page, 'Formats — version reprise');
  });
});
