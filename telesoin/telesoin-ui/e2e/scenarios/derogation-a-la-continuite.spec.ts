import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/derogation-a-la-continuite.json' with { type: 'json' };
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
 * US-585 (ADR-0184, note du 2026-12-04) : au remplacement comme au transfert d'une charge, un conflit bloquant se lève
 * par une dérogation motivée du pilotage, par un geste exprès; sans motif, rien ne part. Cas :
 * `derogation-a-la-continuite.cas.md`; données : `donnees/derogation-a-la-continuite.json`.
 */
async function verifierLEtat(page: Page, etat: string): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto('/continuite');
  await expect(page.getByRole('heading', { name: 'Continuité des suivis', level: 1 })).toBeVisible();
}

test.describe('US-585 — dérogation aux conflits bloquants au remplacement et au transfert', () => {
  test('CE-585-E4 à E6 — remplacement bloqué, dérogation offerte, refusée sans motif, puis faite', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await page.getByLabel('Intervenant à remplacer').fill(DONNEES.sortant);
    await page.getByRole('button', { name: 'Afficher ses interventions' }).click();
    await page.getByRole('button', { name: DONNEES.intervention }).click();
    const remplacant = page.getByLabel('Remplaçant', { exact: true });
    // US-635 : le remplaçant se choisit dès trois caractères; un bloqué le dit dans sa suggestion.
    await remplacant.fill(DONNEES.bloque);
    await expect(page.locator('#remplacement-entrant-suggestions').getByRole('option'))
      .toHaveText([new RegExp(`${DONNEES.bloque.replace('.', '\\.')}\\s*${DONNEES.detailDuBloque}`)]);
    await page.getByLabel('Motif', { exact: true }).first().selectOption({ label: DONNEES.motifDeRemplacement });
    await expect(page.getByRole('button', { name: 'Déroger et remplacer' })).toHaveCount(0);
    await page.getByRole('button', { name: 'Remplacer', exact: true }).click();

    await expect(page.getByRole('alert').filter({ hasText: DONNEES.alerteDerogeable })).toBeVisible();
    const motif = page.getByRole('textbox', { name: 'Motif de la dérogation' });
    await expect(motif).toHaveAccessibleDescription(new RegExp(DONNEES.aideDeLaDerogation));
    const deroger = page.getByRole('button', { name: 'Déroger et remplacer' });
    await expect(deroger).toBeVisible();
    await verifierLEtat(page, 'Continuité — dérogation offerte au remplacement');

    await deroger.click();
    await expect(page.getByRole('alert').filter({ hasText: DONNEES.motifObligatoire })).toBeVisible();
    await verifierLEtat(page, 'Continuité — dérogation au remplacement sans motif');

    await motif.fill(DONNEES.motifDeLaDerogation);
    await deroger.click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annonceDuRemplacement })).toBeAttached();
    await expect(page.getByRole('list', { name: `Interventions à venir de ${DONNEES.sortant}` }).getByRole('listitem'))
      .toHaveCount(1);
    await expect(page.getByRole('heading', { name: /^Remplacer inf\.tremblay/ })).toHaveCount(0);
    await verifierLEtat(page, 'Continuité — remplacement par dérogation fait');
  });

  test('CE-585-E7 à E9 — transfert : l’aperçu offre la dérogation; demandée, les visites passent; motivée, il se fait',
    async ({ page }) => {
      test.slow();
      await ouvrir(page);
      await page.getByLabel('Intervenant qui part').fill(DONNEES.sortant);
      await page.getByLabel('Intervenant qui reçoit').fill(DONNEES.bloque);
      await page.locator('#transfert-date').fill(DONNEES.dateDEffet);
      await page.locator('#transfert-motif').selectOption({ label: DONNEES.motifDeTransfert });
      await page.getByRole('button', { name: 'Voir l\'aperçu' }).click();
      const elements = page.getByRole('list', { name: 'Éléments de la charge' });
      await expect(elements.getByText(DONNEES.resteEnPlace)).toHaveCount(2);
      const caseADeroger = page.getByRole('checkbox', { name: 'Déroger aux conflits bloquants' });
      await expect(caseADeroger).not.toBeChecked();
      await expect(caseADeroger).toHaveAccessibleDescription(new RegExp(DONNEES.aideAuTransfert));
      await verifierLEtat(page, 'Continuité — dérogation offerte au transfert');

      await caseADeroger.check();
      await expect(page.getByRole('status').filter({ hasText: DONNEES.annonceDeLApercu })).toBeAttached();
      await expect(elements.getByText(DONNEES.passe)).toHaveCount(4);
      await expect(elements).toContainText('Soins de plaies');
      await expect(caseADeroger).toBeChecked();
      const motif = page.getByRole('textbox', { name: 'Motif de la dérogation' });
      await verifierLEtat(page, 'Continuité — aperçu par dérogation');

      await motif.fill(DONNEES.motifDuTransfert);
      await page.getByRole('button', { name: 'Transférer', exact: true }).click();
      await expect(page.getByRole('list', { name: 'Transferts récents' })).toContainText(DONNEES.transfertFait);
      await expect(page.getByRole('heading', { name: /^Aperçu/ })).toHaveCount(0);
      await verifierLEtat(page, 'Continuité — transfert par dérogation fait');
    });
});
