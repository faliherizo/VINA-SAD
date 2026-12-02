import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/indicateurs-et-administration.json' with { type: 'json' };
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
 * US-579 (ADR-0181, note 12; maquettes E14 et E15) : la page Indicateurs et rapports, cibles en tête — une carte par
 * indicateur, écart et statut écrits —, chaque écran réuni à son adresse; l'espace Administration par familles, avec
 * sa recherche; la configuration des types et des gabarits de plan à sa nouvelle adresse. Cas :
 * `indicateurs-et-administration.cas.md`; données : `donnees/indicateurs-et-administration.json`.
 */
const INDICATEURS = DONNEES.indicateurs;
const ADMINISTRATION = DONNEES.administration;
const TYPES = DONNEES.typesDePlan;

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

async function ouvrir(page: Page, compte: NomDeCompte, adresse: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(adresse);
}

const rail = (page: Page) => page.getByRole('navigation', { name: 'Navigation principale' });
const vues = (page: Page) => page.getByRole('navigation', { name: INDICATEURS.navigation });
const cartes = (page: Page) => page.locator('article.carte-indicateur');

test.describe('Indicateurs et rapports, cibles en tête (E14)', () => {
  test('CE-579-01 à 04 — la rubrique s’ouvre sur les cibles; cartes, écart en mots, déclaration, rapports', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/accueil');
    await rail(page).getByRole('link', { name: INDICATEURS.rubrique, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`${INDICATEURS.adresse}$`));
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(INDICATEURS.titre);
    const liens = vues(page).getByRole('link');
    await expect(liens).toHaveText(INDICATEURS.vues);
    for (const [rang, adresse] of INDICATEURS.adresses.entries()) {
      await expect(liens.nth(rang)).toHaveAttribute('href', adresse);
    }
    await expect(liens.first()).toHaveAttribute('aria-current', 'page');

    await expect(cartes(page).getByRole('heading', { level: 3 })).toHaveText(INDICATEURS.cartes);
    for (const texte of Object.values(INDICATEURS.aFixer)) {
      await expect(cartes(page).first()).toContainText(texte);
    }
    await verifierLEtat(page, 'Indicateurs — cibles à fixer');

    await page.getByLabel('Valeur de la cible').fill(INDICATEURS.declaration.valeur);
    await page.getByLabel('Valide du').fill(INDICATEURS.declaration.du);
    await page.getByRole('button', { name: 'Déclarer la cible' }).click();
    await expect(page.getByText('Cible déclarée.')).toBeVisible();
    await expect(cartes(page).first()).toContainText(INDICATEURS.apresDeclaration.ecart);
    await expect(cartes(page).first()).toContainText(INDICATEURS.apresDeclaration.statut);
    await verifierLEtat(page, 'Indicateurs — cible déclarée, non atteinte');

    await page.getByRole('link', { name: INDICATEURS.ouvrirLesRapports }).click();
    await expect(page).toHaveURL(/\/rapports$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('Rapports');
    await expect(vues(page).getByRole('link', { name: 'Rapports', exact: true })).toHaveAttribute('aria-current', 'page');
    await expect(cartes(page)).toHaveCount(0);
  });

  test('CE-579-05 — chaque vue garde un seul h1, celui de l’écran réuni', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', INDICATEURS.adresse);
    for (const adresse of INDICATEURS.adresses.slice(1)) {
      await vues(page).locator(`a[href="${adresse}"]`).click();
      await expect(page).toHaveURL(new RegExp(`${adresse}$`));
      await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
      await expect(vues(page).locator('[aria-current="page"]')).toHaveAttribute('href', adresse);
      await verifierLEtat(page, `Indicateurs — ${adresse}`);
    }
  });
});

test.describe('Administration et paramétrage (E15)', () => {
  test('CE-579-06 à 09 — familles, recherche annoncée, divulgation au clavier', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'administration', '/accueil');
    await rail(page).getByRole('link', { name: ADMINISTRATION.rubrique, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`${ADMINISTRATION.adresse}$`));
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(ADMINISTRATION.rubrique);
    const ecrans = page.getByRole('navigation', { name: ADMINISTRATION.navigation });
    const familles = ecrans.getByRole('heading', { level: 2 }).getByRole('button');
    await expect(familles.first()).toHaveAttribute('aria-expanded', 'true');
    await verifierLEtat(page, 'Administration — familles');

    const recherche = page.getByLabel(ADMINISTRATION.recherche);
    await recherche.fill(ADMINISTRATION.terme);
    await expect(page.getByRole('status').filter({ hasText: /réglage\(s\) correspondent\./ })).toBeVisible();
    await expect(ecrans.getByRole('link', { name: new RegExp(`^${ADMINISTRATION.trouve}`) })).toBeVisible();
    await verifierLEtat(page, 'Administration — recherche');

    await recherche.fill(ADMINISTRATION.sansResultat.terme);
    await expect(page.getByRole('status').filter({ hasText: ADMINISTRATION.sansResultat.annonce })).toBeVisible();
    await expect(familles).toHaveCount(0);
    await verifierLEtat(page, 'Administration — recherche sans résultat');

    await recherche.fill('');
    const etablissement = familles.filter({ hasText: ADMINISTRATION.famille });
    await etablissement.click();
    await expect(etablissement).toHaveAttribute('aria-expanded', 'false');
    await verifierLEtat(page, 'Administration — famille repliée');
    await etablissement.focus();
    await page.keyboard.press('Space');
    await expect(etablissement).toHaveAttribute('aria-expanded', 'true');
  });

  test('CE-579-10 et 11 — les types et gabarits de plan, passés à l’administration', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/plans-d-intervention');
    await page.getByRole('link', { name: TYPES.lien }).click();
    await expect(page).toHaveURL(new RegExp(`${TYPES.adresse}$`));
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(TYPES.titre);
    for (const region of TYPES.regions) {
      await expect(page.getByRole('region', { name: region })).toBeVisible();
    }
    await expect(page.getByRole('navigation', { name: 'Fil d’Ariane' })).toContainText(ADMINISTRATION.rubrique);
    await verifierLEtat(page, 'Administration — types et gabarits de plan');

    await page.goto(ADMINISTRATION.adresse);
    const outils = page.getByRole('navigation', { name: ADMINISTRATION.navigation })
      .locator('section').filter({ hasText: TYPES.famille });
    await expect(outils.getByRole('link', { name: new RegExp(TYPES.titre) })).toHaveAttribute('href', TYPES.adresse);
  });
});
