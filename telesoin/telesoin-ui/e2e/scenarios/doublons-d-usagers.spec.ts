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
 * Doublons d'usagers (lot J3, critère 19.7, ADR-0065) : la personne au registre fusionne un doublon proposé par l'index
 * patient, puis annule une fusion, chaque geste motivé. Chaque état est contrôlé : axe-core sans violation, aucun
 * débordement ni recouvrement, aux quatre largeurs.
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

test.describe('Doublons d’usagers (lot J3)', () => {
  test('fusionner un doublon proposé par l’index, puis annuler une fusion, avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/doublons-d-usagers');
    await expect(page.getByRole('heading', { name: 'Doublons d\'usagers', level: 1 })).toBeVisible();
    const propose = page.getByRole('region', { name: 'Tremblay, Louise et Tremblay, Louise M.' });
    await expect(propose).toContainText('NAM TREL 4853 1217');
    await expect(propose.getByRole('button', { name: 'Fusionner' })).toBeDisabled();
    await verifierLEtat(page, 'Doublons — à décider');

    await propose.getByLabel('Motif de la décision').fill('Même personne à l’index');
    await propose.getByRole('button', { name: 'Fusionner' }).click();
    await expect(page.getByText('Aucun doublon à décider.')).toBeVisible();

    await page.getByLabel('Afficher aussi les doublons déjà décidés').check();
    const fusionne = page.getByRole('region', { name: 'Tremblay, Louise et Gagnon, Paul' });
    await expect(fusionne).toContainText('Même NAM au DCI');
    await fusionne.getByLabel('Motif de la décision').fill('Deux personnes : jumeaux');
    await fusionne.getByRole('button', { name: 'Annuler la fusion' }).click();
    await expect(fusionne).toContainText('Fusion annulée');
    await verifierLEtat(page, 'Doublons — décidés');
  });
});
