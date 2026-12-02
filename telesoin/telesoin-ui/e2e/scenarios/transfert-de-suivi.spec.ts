import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/transfert-de-suivi.json' with { type: 'json' };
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
 * FONC-P10 (US-481, ADR-0119) : transfert d'un épisode de suivi à une autre équipe, depuis la gestion du suivi.
 * Cas : `telesoin-api/telesoin-application/src/bdd/cas-d-essai/US-481-transfert-d-un-episode-entre-equipes.md`.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

interface Transfert {
  readonly equipe: string;
  readonly motif: string;
}

async function ouvrir(page: Page, compte: NomDeCompte): Promise<Transfert[]> {
  const transferts: Transfert[] = [];
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.route(`**/api/suivis/${donnees.usager}/equipe`, async (route) => {
    transferts.push(route.request().postDataJSON() as Transfert);
    await route.fulfill({ status: 204 });
  });
  await page.goto(`/usagers/${donnees.usager}/notes-et-formulaires`);
  return transferts;
}

function formulaire(page: Page) {
  return page.locator('ts-transfert-de-suivi form');
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`);
  }
}

test.describe('Transfert d’un épisode de suivi à une autre équipe (FONC-P10)', () => {
  test('E2E-01 : le formulaire est offert au pilote, conforme à toutes les largeurs', async ({ page }) => {
    await ouvrir(page, 'pilote');

    await expect(formulaire(page).getByRole('heading', { name: donnees.titreDuFormulaire })).toBeVisible();
    await verifierLEtat(page, 'Transfert de suivi — formulaire');
  });

  test('E2E-02 : sans équipe ni motif, l’erreur dit quoi corriger et rien ne part', async ({ page }) => {
    const transferts = await ouvrir(page, 'pilote');

    await formulaire(page).getByRole('button', { name: 'Transférer le suivi' }).click();

    await expect(formulaire(page).getByRole('alert')).toContainText(donnees.erreurAttendue);
    expect(transferts).toHaveLength(0);
    await verifierLEtat(page, 'Transfert de suivi — erreur affichée');
  });

  test('E2E-03 : le transfert part une seule fois avec l’équipe et le motif', async ({ page }) => {
    const transferts = await ouvrir(page, 'pilote');
    const champs = formulaire(page);

    await champs.getByLabel('Équipe qui reçoit le suivi').selectOption(donnees.equipe.identifiant);
    await champs.getByLabel('Motif du transfert (exigé)').fill(donnees.motif);
    await champs.getByRole('button', { name: 'Transférer le suivi' }).click();

    await expect(page.getByText(`Suivi transféré à l'équipe ${donnees.equipe.libelle}.`).first()).toBeVisible();
    expect(transferts).toEqual([{ equipe: donnees.equipe.identifiant, motif: donnees.motif }]);
  });

  test('E2E-04 : l’intervenant, sans permission de réattribuer, ne voit aucun formulaire', async ({ page }) => {
    await ouvrir(page, 'intervenant');

    await expect(page.locator('.barre').first()).toBeVisible();
    await expect(formulaire(page)).toHaveCount(0);
  });

  test('E2E-05 : le transfert se fait au clavier seulement, focus visible', async ({ page }) => {
    const transferts = await ouvrir(page, 'pilote');
    const champs = formulaire(page);
    const equipe = champs.getByLabel('Équipe qui reçoit le suivi');
    await expect(equipe).toBeVisible();

    await equipe.focus();
    await equipe.selectOption(donnees.equipe.identifiant);
    await page.keyboard.press('Tab');
    await expect(champs.getByLabel('Motif du transfert (exigé)')).toBeFocused();
    await page.keyboard.type(donnees.motif);
    await page.keyboard.press('Tab');
    const bouton = champs.getByRole('button', { name: 'Transférer le suivi' });
    await expect(bouton).toBeFocused();
    await expect(bouton).toBeVisible();
    await page.keyboard.press('Enter');

    await expect.poll(() => transferts.length).toBe(1);
  });
});
