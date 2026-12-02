import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/onglets-sante-notes-et-formulaires.json' with { type: 'json' };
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
 * US-571 (ADR-0181, note 4; maquette E07; Q-E07-1) : l'onglet Santé — volets du dossier en sections désignées par
 * des liens d'ancrage qui placent le focus, médication en SAD, pièces jointes à l'onglet Documents seulement — et
 * l'onglet Notes et formulaires, dont l'ancienne adresse « …/formulaires » renvoie à la nouvelle. Cas :
 * `onglets-sante-notes-et-formulaires.cas.md`; données : `donnees/onglets-sante-notes-et-formulaires.json`.
 */
const { usager: USAGER, sante: SANTE, notes: NOTES } = DONNEES;

async function verifierLEtat(page: Page, etat: string, cibleMinimale = 24): Promise<void> {
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width, height });
}

async function ouvrir(page: Page, compte: NomDeCompte, onglet: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(`/usagers/${USAGER}/${onglet}`);
}

test.describe('Onglet Santé — volets en sections, désignés par ancre', () => {
  test('CE-571-01 à 03 — les volets se suivent; un lien d’ancrage mène au titre et y place le focus', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', 'sante');

    await expect(page.getByRole('heading', { level: 2, name: SANTE.titre, exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
    await expect(page.getByRole('tablist')).toHaveCount(0);
    const volets = page.getByRole('navigation', { name: SANTE.navigation });
    // L'aide à l'interprétation suit, si la personne peut la lire : les six premiers liens sont fixés.
    for (const [rang, lien] of SANTE.liens.entries()) {
      await expect(volets.getByRole('link').nth(rang)).toHaveText(lien.texte);
    }
    // Le bandeau de l'usager reprend les problèmes actifs, et la chronologie les redit : on lit le volet même.
    await expect(page.getByRole('region', { name: SANTE.liens[0].titre, exact: true }).getByText(SANTE.probleme))
      .toBeVisible();
    await expect(page.getByText(SANTE.allergieEcrite).first()).toBeVisible();
    await expect(page.getByText(SANTE.medicament).first()).toBeVisible();
    await expect(page.getByText(SANTE.consultation)).toBeVisible();
    await expect(page.getByRole('heading', { name: SANTE.piecesAbsentes, exact: true })).toHaveCount(0);
    await verifierLEtat(page, 'Santé — volets', 44);

    const allergies = SANTE.liens[1];
    await volets.getByRole('link', { name: allergies.texte, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`#${allergies.ancre}$`));
    await expect(page.getByRole('heading', { level: 2, name: allergies.titre })).toBeFocused();

    const medication = SANTE.liens[5];
    await volets.getByRole('link', { name: medication.texte, exact: true }).click();
    await expect(page.getByRole('heading', { level: 2, name: medication.titre })).toBeFocused();
  });

  test('CE-571-04 — sur téléphone, les liens d’ancrage passent à la ligne sans défilement horizontal', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrir(page, 'intervenant', 'sante');

    const volets = page.getByRole('navigation', { name: SANTE.navigation });
    await expect(volets).toBeVisible();
    await verifierAucunDebordement(page, 'Santé — téléphone');
    await verifierLesCibles(page, 'Santé — téléphone', 44);
  });

  test('CE-571-05 — le pilotage lit les volets sans pouvoir consigner', async ({ page }) => {
    await ouvrir(page, 'pilote', 'sante');

    await expect(page.getByRole('region', { name: SANTE.liens[0].titre, exact: true }).getByText(SANTE.probleme))
      .toBeVisible();
    await expect(page.getByRole('button', { name: /^Consigner/ })).toHaveCount(0);
    await verifierLEtat(page, 'Santé — pilotage', 44);
  });
});

test.describe('Onglet Notes et formulaires (Q-E07-1)', () => {
  test('CE-571-06 — l’onglet a son nom et son adresse; la note s’écrit en tête', async ({ page }) => {
    await ouvrir(page, 'intervenant', 'apercu');

    await page.getByRole('navigation', { name: 'Sections du dossier' })
      .getByRole('link', { name: NOTES.onglet, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/${NOTES.nouvelleAdresse}$`));
    await expect(page.getByRole('link', { name: NOTES.onglet, exact: true })).toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('heading', { level: 2, name: NOTES.interventions, exact: true })).toBeVisible();
    await verifierLEtat(page, 'Notes et formulaires');
  });

  test('CE-571-07 — l’ancienne adresse « …/formulaires » mène au nouvel onglet', async ({ page }) => {
    await ouvrir(page, 'intervenant', NOTES.ancienneAdresse);

    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/${NOTES.nouvelleAdresse}$`));
    await expect(page.getByRole('heading', { level: 2, name: NOTES.interventions, exact: true })).toBeVisible();
  });

  test('CE-571-08 — « Nouvelle note » du bandeau ouvre l’onglet', async ({ page }) => {
    await ouvrir(page, 'intervenant', 'sante');

    await page.getByRole('link', { name: NOTES.nouvelleNote, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/${NOTES.nouvelleAdresse}$`));
  });
});

test('CE-571-09 — les pièces jointes ne vivent plus qu’à l’onglet Documents', async ({ page }) => {
  await ouvrir(page, 'intervenant', 'documents');

  await expect(page.getByRole('heading', { name: SANTE.piecesAbsentes, exact: true })).toBeVisible();
});
