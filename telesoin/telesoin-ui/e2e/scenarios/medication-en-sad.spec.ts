import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-561 — addenda no 1, réponse 40 (critères 4.1 et 3.2, ADR-0176) : la médication en SAD au dossier de santé —
 * administrations prévues, données, non données, corrigées par addendum; suivi infirmier avec réaction versée au volet
 * allergique et tâche de suivi. Le circuit pharmaceutique n'y est pas.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, aux
 * quatre largeurs de référence, cibles d'au moins 24 px (écran du personnel).
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const SANTE = '/usagers/11111111-1111-4111-8111-111111111111/sante';
const CARTE = 'Médication en SAD : administrations et suivi infirmier';

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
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

async function ouvrir(page: Page, compte: NomDeCompte): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(SANTE);
}

test.describe('Médication en SAD (addenda 1, Q40; ADR-0176)', () => {
  test('l’intervenante documente une prise, la corrige par addendum et consigne un suivi, aux quatre largeurs', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    const carte = page.getByRole('region', { name: CARTE });
    await expect(carte).toContainText('Tiotropium 18 µg, inhalateur — Prise prévue');
    await expect(carte).toContainText('ne sont pas tenues ici');
    await verifierLEtat(page, 'Médication en SAD — lecture');

    await carte.getByRole('button', { name: /^Documenter la prise prévue/ }).click();
    await expect(carte.getByLabel('Médicament du profil')).toBeDisabled();
    await verifierLEtat(page, 'Médication en SAD — prise à documenter');
    await carte.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(carte).toContainText('Documentée');

    await carte.getByRole('button', { name: /^Corriger l'administration de/ }).first().click();
    await carte.getByLabel("Issue de l'administration").selectOption({ label: 'Non donnée' });
    await verifierLEtat(page, 'Médication en SAD — addendum en saisie');
    await carte.getByRole('button', { name: 'Annuler' }).click();

    await carte.getByRole('button', { name: 'Consigner un suivi' }).click();
    await carte.getByLabel('Verser la réaction au volet allergique').check();
    await carte.getByLabel('Ouvrir une tâche de suivi').check();
    await expect(carte.getByLabel('Substance en cause')).toBeVisible();
    await verifierLEtat(page, 'Médication en SAD — suivi avec réaction versée et tâche');
  });

  test('le pilotage lit sans consigner', async ({ page }) => {
    await ouvrir(page, 'pilote');
    const carte = page.getByRole('region', { name: CARTE });
    await expect(carte).toContainText('Tiotropium 18 µg, inhalateur — Prise prévue');
    await expect(carte.getByRole('button')).toHaveCount(0);
    await verifierLEtat(page, 'Médication en SAD — lecture du pilotage');
  });
});
