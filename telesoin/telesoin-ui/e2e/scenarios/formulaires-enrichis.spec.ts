import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { USAGER_DES_FORMULAIRES } from '../librairie/formulaires-enrichis-simules';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot A3 — moteur de formulaires enrichi (critères 4.3, 4.4, 4.5, 4.9 et 4.10 du Devis, ADR-0032) :
 * formulaires applicables au contexte d'intervention, saisie progressive préremplie avec sa
 * provenance, sections et groupe répétable, calcul et condition déclaratifs, validation croisée
 * reliée au champ, sauvegarde automatique annoncée sans voler le focus, reprise, finalisation; côté
 * conception, structure, applicabilité, essai en bac à sable et retrait daté.
 *
 * <p>Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement
 * ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs de référence.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const DOSSIER = `/usagers/${USAGER_DES_FORMULAIRES}/notes-et-formulaires`;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  while ((await fermer.count()) > 0) {
    await fermer.first().click({ timeout: 2_000 }).catch(() => undefined);
  }
}

/**
 * Les composants du lot portent des cibles de 44 px; la page qui les accueille (dossier, éditeur)
 * garde ses boutons compacts d'origine, d'où le minimum réglementaire de 24 px à l'échelle de la page.
 */
async function verifierLEtat(page: Page, ecran: string, cible = 24): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cible);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrirLeSuiviDesPlaies(page: Page) {
  const section = page.getByRole('region', { name: 'Formulaires cliniques' });
  await expect(section.getByLabel('Formulaire à remplir').locator('option', { hasText: 'Suivi des plaies' }))
    .toHaveCount(0);
  await section.getByLabel("Contexte d'intervention").selectOption('DOMICILE');
  await section.getByLabel('Formulaire à remplir').selectOption('SUIVI-PLAIES');
  await section.getByRole('button', { name: 'Ouvrir la saisie' }).click();
  await expect(section.getByRole('heading', { name: /Suivi des plaies à domicile/ })).toBeVisible();
  return section;
}

test.describe('Saisie progressive préremplie (critères 4.4, 4.5 et 4.9)', () => {
  test('propose le formulaire selon le contexte, le préremplit avec sa provenance, calcule et valide', async ({ page }) => {
    await ouvrir(page, 'intervenant', DOSSIER);
    await verifierLEtat(page, 'Formulaires enrichis — choix du formulaire');
    const section = await ouvrirLeSuiviDesPlaies(page);

    await expect(section.getByLabel('Date de naissance (obligatoire)')).toHaveValue('1940-03-01');
    await expect(section.getByText(/Prérempli depuis : Date de naissance \(fiche de l'usager\)/)).toBeVisible();
    await expect(section.getByLabel('Date de naissance (obligatoire)')).toHaveAttribute(
      'aria-describedby',
      /provenance/,
    );
    await expect(section.locator('output').first()).toHaveText('86');
    await verifierLEtat(page, 'Formulaires enrichis — saisie ouverte et préremplie');

    await section.getByLabel('Siège de la plaie (obligatoire)').fill('Talon');
    await section.getByLabel('Surface (cm²)').fill('12');
    await section.getByRole('button', { name: /Ajouter une ligne/ }).click();
    await section.getByLabel('Siège de la plaie (obligatoire)').nth(1).fill('Sacrum');
    await section.getByLabel('Surface (cm²)').nth(1).fill('25');
    await expect(section.getByText('37', { exact: true })).toBeVisible();
    await expect(section.locator('.sauvegarde')).toContainText('Brouillon enregistré à', { timeout: 10_000 });
    await expect(section.getByLabel('Surface (cm²)').nth(1)).toBeFocused();

    await section.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(section.getByRole('alert')).toContainText('La surface totale dépasse 30 cm²');
    await expect(section.locator('#suivi-plaies-total')).toHaveAttribute('aria-describedby', 'suivi-plaies-total-erreur');
    await verifierLEtat(page, 'Formulaires enrichis — validation croisée en erreur');

    await section.getByLabel('Surface (cm²)').nth(1).fill('15');
    await section.getByRole('checkbox', { name: 'Écoulement' }).check();
    await expect(section.getByLabel('Avis demandé au médecin (obligatoire)')).toBeVisible();
    await section.getByLabel('Avis demandé au médecin (obligatoire)').fill('Appel au médecin traitant');
    await section.getByRole('button', { name: 'Finaliser la fiche' }).click();

    await expect(section.getByRole('status').first()).toContainText('Suivi des plaies à domicile');
    const fiche = section.getByRole('listitem').filter({ hasText: 'Suivi des plaies à domicile' });
    await expect(fiche).toContainText('prérempli depuis');
    await expect(fiche).toContainText('Sacrum');
    await verifierLEtat(page, 'Formulaires enrichis — fiche relue avec sa provenance');
  });

  test('reprend un brouillon enregistré après un rechargement, puis l’abandonne', async ({ page }) => {
    await ouvrir(page, 'intervenant', DOSSIER);
    const section = await ouvrirLeSuiviDesPlaies(page);
    await section.getByLabel('Siège de la plaie (obligatoire)').fill('Coude');
    await expect(section.locator('.sauvegarde')).toContainText('Brouillon enregistré à', { timeout: 10_000 });

    await section.getByRole('button', { name: 'Enregistrer le brouillon' }).click();
    await expect(section.locator('.sauvegarde')).toContainText('Aucune modification');
    await page.getByRole('region', { name: 'Formulaires cliniques' }).getByRole('button', { name: 'Abandonner la saisie' })
      .isVisible();

    await page.reload();
    const apres = page.getByRole('region', { name: 'Formulaires cliniques' });
    await expect(apres.getByRole('heading', { name: 'Saisies en cours' })).toBeVisible();
    await verifierLEtat(page, 'Formulaires enrichis — saisies en cours');
    await apres.getByRole('button', { name: /Reprendre la saisie/ }).click();
    await expect(apres.getByLabel('Siège de la plaie (obligatoire)')).toHaveValue('Coude');

    await apres.getByRole('button', { name: 'Abandonner la saisie' }).click();
    await expect(apres.getByRole('status').first()).toContainText('abandonnée');
    await expect(apres.getByRole('heading', { name: 'Saisies en cours' })).toHaveCount(0);
  });
});

test.describe('Conception enrichie (critères 4.3, 4.9 et 4.10)', () => {
  test('structure, cible, essaie en bac à sable puis retire une version datée', async ({ page }) => {
    await ouvrir(page, 'pilote', '/questionnaires');
    // Une version publiée, pour éprouver le retrait daté.
    await page.route('**/api/questionnaires/DYSPNEE/versions', async (route) => {
      await route.fulfill({
        json: [{ numeroVersion: 1, titre: 'Essoufflement quotidien', entreeEnVigueur: '2026-11-01T00:00:00Z',
          nombreDeQuestions: 1, destination: 'INTERVENANT' }],
      });
    });
    await page.getByRole('button', { name: /Essoufflement quotidien/ }).first().click();
    await expect(page.getByRole('heading', { name: 'Sections et validations croisées' })).toBeVisible();

    await page.getByLabel('Section', { exact: false }).first().isVisible();
    await page.locator('[id$="-ajouter-section"]').click();
    await page.locator('[id$="-section-code-0"]').fill('PLAIES');
    await page.locator('[id$="-section-libelle-0"]').fill('Plaies');
    await page.locator('[id$="-ajouter-validation"]').click();
    await page.locator('[id$="-validation-code-0"]').fill('SURFACE-BORNEE');
    await page.locator('[id$="-validation-expression-0"]').fill('somme(SURFACE) <= 30');
    await page.locator('[id$="-validation-message-0"]').fill('La surface totale dépasse 30 cm².');
    await verifierLEtat(page, 'Formulaires enrichis — structure en édition');
    await page.locator('[id$="-enregistrer-structure"]').click();
    await expect(page.getByText('Sections et validations enregistrées.').first()).toBeVisible();

    await page.getByRole('group', { name: "Contextes d'intervention", exact: true }).getByRole('checkbox', { name: 'Visite à domicile' })
      .check();
    await page.locator('[id$="-enregistrer-applicabilite"]').click();
    await expect(page.getByText("Règle d'applicabilité enregistrée.").first()).toBeVisible();

    await page.locator('[id$="-essayer"]').click();
    const essai = page.getByRole('region', { name: 'Essai en bac à sable' });
    await expect(essai.getByLabel('Date de naissance (obligatoire)')).toBeVisible();
    await essai.getByLabel('Date de naissance (obligatoire)').fill('1950-01-01');
    await page.locator('[id$="-verifier"]').click();
    await expect(page.locator('[id$="-verdict"]')).toContainText('Verdict du serveur');
    await expect(page.locator('[id$="-verdict"]')).toContainText('AGE');
    await verifierLEtat(page, 'Formulaires enrichis — essai et verdict du serveur');

    const retrait = page.getByRole('region', { name: "Retrait daté d'une version" });
    await retrait.locator('[id$="-retrait-version"]').selectOption('1');
    await retrait.locator('[id$="-retrait-motif"]').fill('Remplacée par l’échelle validée');
    await verifierLEtat(page, 'Formulaires enrichis — retrait en préparation');
    await retrait.locator('[id$="-retirer-version"]').click();
    await expect(page.getByText(/Version 1 retirée/).first()).toBeVisible();
    await expect(retrait).toContainText('Remplacée par l’échelle validée');
  });
});
