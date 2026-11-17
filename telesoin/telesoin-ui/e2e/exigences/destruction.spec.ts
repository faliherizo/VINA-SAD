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
import destruction from './donnees/destruction.json' with { type: 'json' };

const [EXECUTEE, A_EXECUTER] = destruction.instructions;

/**
 * FONC-S06 (Contrat 10.23.06 a) et FONC-S07 (10.23.06 b), annexes A et C — destruction des
 * renseignements.
 *
 * <p>Ce qui est éprouvé de bout en bout : l'exploitation consigne l'instruction de l'organisme (qui,
 * quand, quel usager, quel délai), l'exécute après confirmation, lit le journal d'effacement et
 * télécharge l'attestation; « tout l'établissement » n'est offert qu'à un établissement clôturé.
 * L'administration de l'établissement lit ses instructions, leur journal, et télécharge le compte rendu.
 * Que l'effacement atteigne réellement les lignes visées, elles seules, et que les verrous en ajout
 * seul ne cèdent qu'à une destruction de fin de contrat, est prouvé sur PostgreSQL
 * (DestructionSurPostgresTest).
 */
test.describe('FONC-S06, FONC-S07 — destruction des renseignements', () => {
  async function ouvrirLExploitation(page: Page): Promise<void> {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    // Le registre des établissements de cet essai : un établissement actif, un clôturé.
    await page.route('**/api/exploitation/etablissements', async (route) => {
      await route.fulfill({ json: destruction.etablissements });
    });
    await page.goto('/exploitation/destructions');
    await expect(page.getByRole('heading', { name: 'Destruction des renseignements', level: 1 })).toBeVisible();
  }

  test('l’administration lit ses instructions, le journal d’effacement, et télécharge le compte rendu', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/destructions');

    await expect(page.getByRole('heading', { name: 'Destruction des renseignements', level: 1 })).toBeVisible();
    const instructions = page.getByRole('list', { name: 'Instructions de l’organisme' }).getByRole('listitem');
    await expect(instructions.filter({ hasText: A_EXECUTER.usager! })).toContainText('À exécuter — 9 jour(s) restant(s)');
    const executee = instructions.filter({ hasText: EXECUTEE.usager! }).first();
    await expect(executee).toContainText('Exécutée dans le délai');
    await expect(executee).toContainText('418 ligne(s) effacée(s) dans 3 table(s)');
    await expect(executee).toContainText('conservé jusqu’au 2029-11-10');
    await verifierLAccessibilite(page, 'FONC-S06 — destructions de l’établissement');

    await executee.getByText(/^Journal d’effacement/).click();
    const journal = executee.getByRole('table', { name: /Tables effacées/ });
    for (const operation of EXECUTEE.execution!.operations) {
      await expect(journal.getByRole('row').filter({ hasText: operation.table })).toContainText(operation.empreinte);
    }
    await expect(executee).toContainText('journal_utilisation');
    await verifierLAccessibilite(page, 'FONC-S06 — journal d’effacement déplié');

    const telechargement = page.waitForEvent('download');
    await executee.getByRole('button', { name: /Télécharger le document \(PDF\)/ }).click();
    const fichier = await telechargement;
    expect(fichier.suggestedFilename()).toBe(destruction.attestation.fichier);
    expect((await readFile((await fichier.path())!)).subarray(0, 5).toString('latin1')).toBe('%PDF-');
    await expect(page.getByRole('status').filter({ hasText: `Document téléchargé : ${destruction.attestation.fichier}.` }))
      .toBeAttached();
  });

  test('l’exploitation consigne l’instruction de l’organisme, l’exécute après confirmation, puis télécharge l’attestation', async ({ page }) => {
    await ouvrirLExploitation(page);
    const { usager, donneePar, recueLe, echeance } = destruction.nouvelle;
    await verifierLAccessibilite(page, 'FONC-S06 — exploitation, formulaire');

    await page.getByLabel('Établissement', { exact: true }).selectOption('SQ-CN');
    await page.getByLabel('Identifiant de l’usager').fill(usager);
    await page.getByLabel('Délai fixé par l’organisme').fill(echeance);
    await page.getByLabel('Donnée pour l’organisme par (nom et fonction)').fill(donneePar);
    await page.getByLabel('Date de l’instruction').fill(recueLe);
    const envoi = page.waitForRequest((r) => r.url().endsWith('/api/exploitation/etablissements/SQ-CN/destructions') && r.method() === 'POST');
    await page.getByRole('button', { name: 'Consigner l’instruction' }).click();
    expect((await envoi).postDataJSON()).toEqual({ portee: 'USAGER', usager, donneePar, recueLe, echeance, finDuContrat: null });
    await expect(page.getByRole('status').filter({ hasText: 'Instruction consignée.' })).toBeAttached();

    const consignee = page.getByRole('list', { name: /^Instructions/ }).getByRole('listitem').filter({ hasText: usager });
    await expect(consignee).toContainText('À exécuter — 13 jour(s) restant(s)');
    await consignee.getByRole('button', { name: /Exécuter la destruction/ }).click();
    const confirmation = page.getByRole('dialog', { name: 'Confirmer la destruction' });
    await expect(confirmation).toContainText('cette action ne s’annule pas');
    await verifierLAccessibilite(page, 'FONC-S06 — confirmation de la destruction');
    await confirmation.getByRole('button', { name: 'Confirmer la destruction' }).click();

    await expect(confirmation).toBeHidden();
    await expect(page.getByRole('status').filter({ hasText: 'Destruction exécutée : 87 ligne(s) effacée(s).' })).toBeAttached();
    await expect(consignee).toContainText('Exécutée dans le délai');
    await expect(consignee).toContainText('Aucune réécriture des supports');
    await verifierLAccessibilite(page, 'FONC-S06 — destruction exécutée');

    const telechargement = page.waitForEvent('download');
    await consignee.getByRole('button', { name: /Télécharger l’attestation \(PDF\)/ }).click();
    expect((await telechargement).suggestedFilename()).toMatch(/^attestation-destruction-0d0d0d0d-.+\.pdf$/);
  });

  test('FONC-S07 — « tout l’établissement » n’est offert qu’à un établissement clôturé, avec la fin du contrat', async ({ page }) => {
    await ouvrirLExploitation(page);
    const toutLEtablissement = page.getByRole('radio', { name: /Tout l’établissement/ });

    await page.getByLabel('Établissement', { exact: true }).selectOption('SQ-CN');
    await expect(toutLEtablissement).toBeDisabled();
    await page.getByLabel('Établissement', { exact: true }).selectOption('ESSAI-CLOS');
    await expect(toutLEtablissement).toBeEnabled();
    await toutLEtablissement.check();
    await expect(page.getByLabel('Fin du contrat (si aucun contrat n’est inscrit)')).toBeVisible();
    await expect(page.getByLabel('Identifiant de l’usager')).toHaveCount(0);

    await page.getByLabel('Fin du contrat (si aucun contrat n’est inscrit)').fill('2026-10-31');
    await page.getByLabel('Donnée pour l’organisme par (nom et fonction)').fill(destruction.nouvelle.donneePar);
    await page.getByLabel('Date de l’instruction').fill(destruction.nouvelle.recueLe);
    const envoi = page.waitForRequest((r) => r.url().endsWith('/ESSAI-CLOS/destructions') && r.method() === 'POST');
    await page.getByRole('button', { name: 'Consigner l’instruction' }).click();
    expect((await envoi).postDataJSON()).toEqual(expect.objectContaining({ portee: 'ETABLISSEMENT', usager: null, finDuContrat: '2026-10-31' }));
    await verifierLAccessibilite(page, 'FONC-S07 — fin de contrat consignée');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`exploitation : tient sans débordement ni recouvrement, journal déplié — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await ouvrirLExploitation(page);
      await page.getByText(/^Journal d’effacement/).first().click();
      await expect(page.getByRole('table', { name: /Tables effacées/ }).first()).toBeVisible();

      await verifierLaMiseEnPage(page, `destruction (exploitation) à ${largeur} px`);
    });

    test(`établissement : tient sans débordement ni recouvrement, journal déplié — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/destructions');
      await page.getByText(/^Journal d’effacement/).first().click();
      await expect(page.getByRole('table', { name: /Tables effacées/ }).first()).toBeVisible();

      await verifierLaMiseEnPage(page, `destruction (établissement) à ${largeur} px`);
    });
  }
});

async function verifierLaMiseEnPage(page: Page, ecran: string): Promise<void> {
  await verifierAucunDebordement(page, ecran);
  await verifierAucunRecouvrementGeneral(page, ecran);
  await verifierAucunTexteRecouvert(page, ecran);
  await verifierLesCibles(page, ecran);
}
