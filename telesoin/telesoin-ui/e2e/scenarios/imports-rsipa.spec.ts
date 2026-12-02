import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { USAGER_DE_LA_FICHE } from '../librairie/fiche-usager-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Addenda 1, Q13 (ADR-0177) — évaluations du RSIPA lues d'un fichier CSV : l'écran d'import (fichier, essai à blanc,
 * compte rendu, ligne ambiguë tranchée, versement, format décrit) et la carte de la fiche (provenance).
 *
 * <p>Chaque état est éprouvé aux quatre largeurs de référence : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA),
 * aucun débordement ni recouvrement, cibles d'au moins 44 px.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const EXPORT = ['NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC',
  'BOUS73562012;R-0173;Boucher;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain',
  'BOUS73562012;R-1002;;2026-10-01;9;;;;',
  'GAGM52061505;R-1002;Gagnon;2026-11-03;15;;;;'].join('\n');

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  // Un message peut se fermer de lui-même entre le compte et le clic : essais bornés, clic sans attente indéfinie.
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3_000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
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

test.describe('Évaluations du RSIPA lues d’un fichier CSV (addenda 1, Q13; ADR-0177)', () => {
  test('l’import s’essaie, se tranche et se verse, et le format se décrit, aux quatre largeurs', async ({ page }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    await page.goto('/imports-rsipa');
    await expect(page.getByRole('heading', { level: 1, name: 'Évaluations du RSIPA' })).toBeVisible();
    await expect(page.getByText('gabarit d’hypothèse livré, à confirmer avec l’organisme')).toBeVisible();
    await verifierLEtat(page, 'Import du RSIPA — écran ouvert');

    await page.getByLabel('Fichier à lire').setInputFiles({ name: 'export-rsipa-2026-11.csv', mimeType: 'text/csv',
      buffer: Buffer.from(EXPORT, 'utf8') });
    await page.getByRole('button', { name: 'Essayer à blanc' }).click();
    const compteRendu = page.getByRole('region', { name: 'Compte rendu de « export-rsipa-2026-11.csv »' });
    await expect(compteRendu.getByRole('status')).toContainText('1 à verser');
    await verifierLEtat(page, 'Import du RSIPA — compte rendu');

    await compteRendu.getByLabel('Usager pour la ligne 3').selectOption('b5570000-0000-4000-8000-000000000002');
    await compteRendu.getByRole('button', { name: 'Verser aux dossiers' }).click();
    await expect(compteRendu.getByRole('status')).toContainText('2 évaluation(s) versée(s) aux dossiers.');
    await verifierLEtat(page, 'Import du RSIPA — versé');

    const format = page.getByRole('region', { name: 'Format du fichier' });
    await format.getByRole('button', { name: 'Décrire le format' }).click();
    await format.getByRole('button', { name: 'Enregistrer la version' }).click();
    await expect(format.getByRole('alert')).toContainText('Indiquez le système source');
    await verifierLEtat(page, 'Import du RSIPA — format en saisie, incomplet');
    await format.getByLabel('Motif de la version').fill('Export réel reçu de l’organisme');
    await format.getByRole('button', { name: 'Enregistrer la version' }).click();
    await expect(format).toContainText('Format en vigueur : Version 1');
    await expect(format.getByRole('list', { name: 'Versions décrites' })).toContainText('Export réel reçu de l’organisme');
    await verifierLEtat(page, 'Import du RSIPA — version décrite');
  });

  test('la fiche montre l’évaluation versée, la plus récente d’abord, avec sa provenance', async ({ page }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    await page.goto('/imports-rsipa');
    await page.getByLabel('Fichier à lire').setInputFiles({ name: 'export-rsipa-2026-11.csv', mimeType: 'text/csv',
      buffer: Buffer.from(EXPORT, 'utf8') });
    await page.getByRole('button', { name: 'Essayer à blanc' }).click();
    await page.getByRole('button', { name: 'Verser aux dossiers' }).click();
    await expect(page.getByRole('region', { name: /Compte rendu/ }).getByRole('status')).toContainText('versée(s)');

    await page.goto(`/usagers/${USAGER_DE_LA_FICHE}/fiche`);
    const carte = page.getByRole('region', { name: 'Évaluations du RSIPA' });
    await expect(carte.getByRole('listitem').first()).toContainText('Profil ISO-SMAF 7');
    await expect(carte.getByRole('listitem').first()).toContainText('fichier « export-rsipa-2026-11.csv », ligne 2');
    await expect(carte.getByRole('listitem').last()).toContainText('Profil ISO-SMAF 4');
    await verifierLEtat(page, 'Fiche — évaluations du RSIPA');
  });
});
