import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/services-rendus-et-conciliation.json' with { type: 'json' };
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
 * US-577 (ADR-0181, note 10; maquette E12) : la page Services rendus refondue — quatre vues à leur adresse, la file
 * des écarts en tableau légendé, le panneau de l'occurrence choisie dans le flux, l'occurrence dans l'adresse, les
 * corrections tranchées avec motif exigé, les anciennes adresses redirigées. Cas : `services-rendus-et-conciliation.cas.md`;
 * données : `donnees/services-rendus-et-conciliation.json`.
 */
const VISITE = DONNEES.visitePassee;

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await fermerLesMessages(page);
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

async function ouvrir(page: Page, adresse = '/services-rendus'): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto(adresse);
}

const vues = (page: Page) => page.getByRole('navigation', { name: 'Vues de la page Services rendus' });
// Par son nom accessible : la cloche de la barre porte aussi une « section.panneau », cachée tant qu'elle est fermée.
const panneau = (page: Page) => page.getByRole('region', { name: DONNEES.panneau });
const titreDuPanneau = (page: Page) => panneau(page).getByRole('heading', { level: 2, name: DONNEES.panneau });

test.describe('File des écarts et occurrence choisie (E12)', () => {
  test('CE-577-01 à 04 — vues, tableau des écarts, panneau au clavier, focus rendu', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titre);
    const liens = vues(page).getByRole('link');
    await expect(liens).toHaveText(DONNEES.vues);
    for (const [rang, adresse] of DONNEES.adresses.entries()) {
      await expect(liens.nth(rang)).toHaveAttribute('href', adresse);
    }
    await expect(liens.first()).toHaveAttribute('aria-current', 'page');

    await expect(page.getByRole('status').filter({ hasText: DONNEES.totaux })).toBeVisible();
    const tableau = page.getByRole('table', { name: DONNEES.legende });
    await expect(tableau.getByRole('columnheader')).toHaveText(DONNEES.entetes);
    const rangee = tableau.getByRole('row').filter({ hasText: VISITE.usagerEtService });
    for (const texte of [VISITE.planifie, VISITE.rendu, VISITE.facture, ...VISITE.ecarts]) {
      await expect(rangee).toContainText(texte);
    }
    await expect(page.getByRole('table', { name: 'Facturé sans occurrence planifiée' })).toContainText(DONNEES.factureSansOccurrence);
    await verifierLEtat(page, 'Services rendus — file des écarts');

    const voir = rangee.getByRole('button', { name: VISITE.bouton });
    await voir.focus();
    await page.keyboard.press('Enter');
    await expect(titreDuPanneau(page)).toBeFocused();
    await expect(rangee).toHaveAttribute('aria-current', 'true');
    await expect(page).toHaveURL(new RegExp(`/services-rendus\\?occurrence=${VISITE.occurrence}$`));
    await expect(panneau(page).getByRole('heading', { name: 'Ce qui était prévu' })).toBeVisible();
    await expect(panneau(page).getByRole('button', { name: 'Approuver la correction' })).toBeVisible();
    await verifierLEtat(page, 'Services rendus — occurrence choisie');

    await panneau(page).getByRole('button', { name: DONNEES.fermer }).click();
    await expect(panneau(page)).toHaveCount(0);
    await expect(page).toHaveURL(/\/services-rendus$/);
    await expect(voir).toBeFocused();
  });

  test('CE-577-05 — une occurrence nommée par l’adresse ouvre le panneau', async ({ page }) => {
    await ouvrir(page, `/services-rendus?occurrence=${VISITE.occurrence}`);
    await expect(titreDuPanneau(page)).toBeFocused();
    await expect(panneau(page).getByRole('link', { name: DONNEES.ouvrirDansLAgenda }))
      .toHaveAttribute('href', `/agenda?occurrence=${VISITE.occurrence}`);
  });
});

test.describe('Corrections à approuver (E12)', () => {
  test('CE-577-06 à 08 — la correction, le motif exigé pour refuser, le refus annoncé', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await vues(page).getByRole('link', { name: DONNEES.vues[1] }).click();
    await expect(page).toHaveURL(/\/services-rendus\/corrections$/);
    const correction = page.getByRole('form', { name: DONNEES.correction.trancher });
    await expect(page.getByRole('link', { name: "Voir l'occurrence du 2026-11-20" }))
      .toHaveAttribute('href', `/services-rendus?occurrence=${VISITE.occurrence}`);
    await verifierLEtat(page, 'Services rendus — corrections à approuver');

    await correction.getByRole('button', { name: 'Refuser' }).click();
    await expect(correction.getByRole('alert')).toHaveText(DONNEES.correction.motifExige);
    const motif = correction.getByLabel('Motif (obligatoire pour refuser)');
    await expect(motif).toHaveAttribute('aria-invalid', 'true');
    await expect(motif).toBeFocused();
    await verifierLEtat(page, 'Services rendus — motif du refus exigé');

    await motif.fill(DONNEES.correction.motifDuRefus);
    await correction.getByRole('button', { name: 'Refuser' }).click();
    await expect(page.locator('p[role="status"]').filter({ hasText: 'Correction refusée.' })).toHaveCount(1);
    await expect(page.getByText("Aucune correction n'attend d'approbation.")).toBeVisible();
    await expect(vues(page)).toContainText('Corrections à approuver (0)');
  });
});

test.describe('Anciennes adresses (ADR-0181, décision 5)', () => {
  for (const [ancienne, nouvelle] of Object.entries(DONNEES.anciennesAdresses)) {
    test(`CE-577-09/10 — ${ancienne} mène à la vue ${nouvelle}`, async ({ page }) => {
      await ouvrir(page, ancienne);
      await expect(page).toHaveURL(new RegExp(`${nouvelle}$`));
      await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titre);
      await expect(vues(page).getByRole('link', { name: /./ }).and(page.locator('[aria-current="page"]'))).toHaveAttribute('href', nouvelle);
      await verifierLEtat(page, `Services rendus — ${nouvelle}`);
    });
  }
});
