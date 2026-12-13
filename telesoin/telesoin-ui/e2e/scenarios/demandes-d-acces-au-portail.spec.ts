import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/demandes-d-acces-au-portail.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { GesteRecu, OptionsDeLaFile, simulerLesDemandesDAcces } from '../librairie/demandes-d-acces-simulees';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-650 (ADR-0244) — le personnel rapproche d'une fiche, accepte ou rejette les demandes d'accès faites par les
 * usagers. Cas : `demandes-d-acces-au-portail.cas.md`.
 */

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

async function ouvrir(page: Page, options: OptionsDeLaFile = {}): Promise<GesteRecu[]> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  const gestes = await simulerLesDemandesDAcces(page, options);
  await page.route('**/api/registre-usagers?*', (route) =>
    route.fulfill({ json: { elements: DONNEES.fiches, numeroPage: 0, taillePage: 10, total: DONNEES.fiches.length } }));
  await page.goto('/demandes-d-acces-au-portail');
  await expect(page.getByRole('heading', { level: 1, name: "Demandes d'accès au portail" })).toBeVisible();
  return gestes;
}

const lignes = (page: Page) => page.locator('tbody tr');
const accepterRita = (page: Page) => page.getByRole('button', { name: 'Rapprocher et accepter la demande de Rita Tremblay' });

async function choisirLaFiche(page: Page): Promise<void> {
  await page.getByRole('combobox', { name: /Fiche de l’usager/ }).fill('Trem');
  await expect(page.getByRole('option')).toHaveCount(DONNEES.fiches.length);
}

test.describe('File des demandes d’accès au portail (US-650)', () => {
  test('CF-1 — la file liste les demandes; chaque geste nomme la personne', async ({ page }) => {
    await ouvrir(page);
    await expect(lignes(page)).toHaveCount(2);
    await expect(accepterRita(page)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Rejeter la demande de Gérald Côté' })).toBeVisible();
    await expect(page.getByRole('table')).toContainText(DONNEES.demandes[0].courriel);
    await verifierLEtat(page, 'Demandes d’accès — file');
  });

  test('CF-2 — rapprocher d’une fiche puis accepter retire la demande', async ({ page }) => {
    const gestes = await ouvrir(page);
    await accepterRita(page).click();
    await expect(page.getByRole('heading', { level: 2, name: 'Accepter la demande de Rita Tremblay' })).toBeFocused();
    const confirmer = page.getByRole('button', { name: 'Accepter et inviter' });
    await expect(confirmer).toBeDisabled();
    await choisirLaFiche(page);
    await verifierLEtat(page, 'Demandes d’accès — fiches proposées');
    await page.getByRole('option').first().click();
    await expect(confirmer).toBeEnabled();
    await confirmer.click();

    await expect(page.getByText('Demande acceptée').first()).toBeVisible();
    expect(gestes).toEqual([{
      adresse: `/api/demandes-d-acces/${DONNEES.demandes[0].identifiant}/acceptation`,
      corps: { usager: DONNEES.fiches[0].identifiant },
    }]);
    await expect(lignes(page)).toHaveCount(1);
    await verifierLEtat(page, 'Demandes d’accès — demande acceptée');
  });

  test('CF-3 — un refus est affiché; la demande reste et « Annuler » rend le focus', async ({ page }) => {
    await ouvrir(page, { refusDAcceptation: DONNEES.refusSansCourriel });
    await accepterRita(page).click();
    await choisirLaFiche(page);
    await page.getByRole('option').first().click();
    await page.getByRole('button', { name: 'Accepter et inviter' }).click();

    await expect(page.getByText(DONNEES.refusSansCourriel.detail).first()).toBeVisible();
    await expect(lignes(page)).toHaveCount(2);
    await verifierLEtat(page, 'Demandes d’accès — refus affiché');
    await page.getByRole('button', { name: 'Annuler', exact: true }).click();
    await expect(page.getByRole('heading', { level: 2, name: /Accepter la demande de/ })).toHaveCount(0);
    await expect(accepterRita(page)).toBeFocused();
  });

  test('CF-4 — rejeter exige un motif, puis retire la demande', async ({ page }) => {
    const gestes = await ouvrir(page);
    await page.getByRole('button', { name: 'Rejeter la demande de Gérald Côté' }).click();
    await page.getByRole('button', { name: 'Rejeter la demande', exact: true }).click();
    await expect(page.getByLabel(/Motif du rejet/)).toHaveAttribute('aria-invalid', 'true');
    expect(gestes).toEqual([]);
    await verifierLEtat(page, 'Demandes d’accès — motif exigé');

    await page.getByLabel(/Motif du rejet/).fill(DONNEES.motif);
    await page.getByRole('button', { name: 'Rejeter la demande', exact: true }).click();
    await expect(page.getByText('Demande rejetée').first()).toBeVisible();
    expect(gestes).toEqual([{
      adresse: `/api/demandes-d-acces/${DONNEES.demandes[1].identifiant}/rejet`, corps: { motif: DONNEES.motif },
    }]);
    await expect(lignes(page)).toHaveCount(1);
  });

  test('CF-5 — une file vide le dit', async ({ page }) => {
    await ouvrir(page, { demandes: [] });
    await expect(page.getByText('Aucune demande en attente.')).toBeVisible();
    await verifierLEtat(page, 'Demandes d’accès — file vide');
  });
});
