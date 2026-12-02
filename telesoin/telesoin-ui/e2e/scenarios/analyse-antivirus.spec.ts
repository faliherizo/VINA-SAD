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
import { MARQUE_DE_MENACE, PREFIXE_NON_ANALYSE } from '../librairie/pieces-jointes-simulees';

/**
 * Analyse antivirus des pièces jointes (critère 3.7, ADR-0094, US-445) : l'intervenante joint un PDF sain — la pièce
 * dit « Antivirus : aucune menace détectée » —, se voit refuser un fichier infecté avec un message qui dit quoi faire,
 * puis joint une pièce que l'antivirus indisponible n'a pas analysée — elle le signale en texte. Chaque état est
 * contrôlé : axe-core sans violation, aucun débordement ni recouvrement, cibles de 24 px au moins (écran du personnel),
 * aux quatre largeurs.
 */
const USAGER = '11111111-1111-4111-8111-111111111111';
const PDF = Buffer.from('%PDF-1.7\nCompte rendu de visite', 'utf8');
const PDF_INFECTE = Buffer.from(`%PDF-1.7\n${MARQUE_DE_MENACE}`, 'utf8');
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

async function verifierLEtat(page: Page, ecran: string, garderLesMessages = false): Promise<void> {
  if (!garderLesMessages) {
    await fermerLesMessages(page);
  }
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

test.describe('Analyse antivirus des pièces jointes (critère 3.7, ADR-0094)', () => {
  test('un PDF sain dit son verdict; un fichier infecté est refusé; une pièce non analysée le signale', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/documents`);
    const section = page.locator('section').filter({ has: page.getByRole('heading', { name: 'Pièces jointes' }) });
    await expect(section).toContainText('analysé par l\'antivirus');

    await section.getByLabel('Type de pièce').selectOption({ label: 'Document clinique' });
    await section.getByLabel('Titre de la pièce').fill('Compte rendu de visite');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'compte-rendu.pdf', mimeType: 'application/pdf', buffer: PDF });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    const liste = section.getByRole('list', { name: 'Pièces jointes au dossier' });
    await expect(liste).toContainText('Antivirus : aucune menace détectée — ClamAV : aucune menace détectée.');
    await expect(liste.getByText('Non analysée', { exact: true })).toHaveCount(0);
    await verifierLEtat(page, 'Analyse antivirus — pièce saine');

    await section.getByLabel('Titre de la pièce').fill('Pièce suspecte');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'suspect.pdf', mimeType: 'application/pdf', buffer: PDF_INFECTE });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    await expect(page.getByText('L\'antivirus a détecté une menace dans ce fichier')).toBeVisible();
    await expect(page.getByText('signalez-le à la sécurité de l\'information')).toBeVisible();
    await verifierLEtat(page, 'Analyse antivirus — fichier infecté refusé', true);
    await fermerLesMessages(page);
    await expect(liste.getByRole('listitem')).toHaveCount(1);

    await section.getByLabel('Titre de la pièce').fill('Compte rendu non analysé');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: `${PREFIXE_NON_ANALYSE}.pdf`, mimeType: 'application/pdf', buffer: PDF });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    const nonAnalysee = liste.getByRole('listitem').filter({ hasText: 'Compte rendu non analysé' });
    await expect(nonAnalysee).toContainText('Non analysée');
    await expect(nonAnalysee).toContainText('Antivirus : non analysé — Service antivirus indisponible');
    await verifierLEtat(page, 'Analyse antivirus — pièce non analysée');
  });
});
