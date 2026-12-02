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
 * Pièces jointes au dossier (critère 3.7, ADR-0061) : l'intervenante joint un PDF au dossier de santé, voit refusé un
 * format que la catégorie n'accepte pas, télécharge la pièce, puis la retire avec un motif. Le pilotage clinique lit
 * sans déposer. Chaque état est contrôlé : axe-core sans violation, aucun débordement ni recouvrement, aux quatre
 * largeurs.
 */
const USAGER = '11111111-1111-4111-8111-111111111111';
const PDF = Buffer.from('%PDF-1.7\nRésumé de sortie', 'utf8');
const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46]);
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

test.describe('Pièces jointes au dossier (critère 3.7)', () => {
  test('joindre un PDF, se voir refuser un format, télécharger, puis retirer avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/documents`);
    const section = page.locator('section').filter({ has: page.getByRole('heading', { name: 'Pièces jointes' }) });
    await expect(section).toContainText('Aucune pièce jointe à ce dossier.');
    await verifierLEtat(page, 'Pièces jointes — vide');

    await section.getByLabel('Type de pièce').selectOption({ label: 'Document clinique' });
    await section.getByLabel('Titre de la pièce').fill('Résumé de sortie');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'plaie.jpg', mimeType: 'image/jpeg', buffer: JPEG });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    await expect(page.getByText('n\'accepte pas ce format de fichier')).toBeVisible();
    await verifierLEtat(page, 'Pièces jointes — format refusé');

    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'resume.pdf', mimeType: 'application/pdf', buffer: PDF });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    const liste = section.getByRole('list', { name: 'Pièces jointes au dossier' });
    await expect(liste).toContainText('Résumé de sortie');
    await expect(liste).toContainText('resume.pdf');
    await verifierLEtat(page, 'Pièces jointes — une pièce');

    const telechargement = page.waitForEvent('download');
    await liste.getByRole('button', { name: /^Télécharger/ }).click();
    expect((await telechargement).suggestedFilename()).toBe('resume.pdf');

    await liste.getByRole('button', { name: /^Retirer/ }).click();
    await liste.getByLabel('Motif du retrait').fill('Mauvais usager');
    await verifierLEtat(page, 'Pièces jointes — retrait ouvert');
    await liste.getByRole('button', { name: 'Retirer la pièce' }).click();
    await expect(liste).toContainText('Retirée par inf.tremblay');
    await expect(liste.getByRole('button', { name: /^Télécharger/ })).toHaveCount(0);
    await verifierLEtat(page, 'Pièces jointes — retirée');
  });

  test('le pilotage clinique lit les pièces sans pouvoir en joindre', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/documents`);
    const section = page.locator('section').filter({ has: page.getByRole('heading', { name: 'Pièces jointes' }) });
    await expect(section).toContainText('Aucune pièce jointe à ce dossier.');
    await expect(section.getByRole('button', { name: 'Joindre au dossier' })).toHaveCount(0);
  });
});
