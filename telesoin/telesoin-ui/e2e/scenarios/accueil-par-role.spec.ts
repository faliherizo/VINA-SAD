import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/accueil-par-role.json' with { type: 'json' };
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
 * US-573 (ADR-0181, note 6; maquette E01, Q-E01-1) : l'accueil par rôle — « Ma journée » pour l'intervenante, le
 * tableau de coordination pour la coordination. Tuiles dont le nom porte le nombre, cartes qui échouent seules,
 * « Nouvelle tâche » dans le flux, brouillons à terminer tous usagers confondus, décompte par état en boutons
 * bascule. Cas : `accueil-par-role.cas.md`; données : `donnees/accueil-par-role.json`.
 */
const { journee: JOURNEE, coordination: COORDINATION } = DONNEES;

async function verifierLEtat(page: Page, etat: string): Promise<void> {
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

async function ouvrir(page: Page, compte: NomDeCompte): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  // Le scénario sert ses brouillons : la doublure ne connaît que ceux ouverts pendant l'essai.
  await page.route('**/api/interventions/brouillons/miens', (route) => route.fulfill({ json: JOURNEE.brouillons }));
  await page.goto('/accueil');
}

function carte(page: Page, titre: string) {
  return page.locator('section').filter({ has: page.getByRole('heading', { level: 2, name: titre, exact: true }) });
}

test.describe('Accueil par rôle — Ma journée', () => {
  test('CE-573-01 à 03 — tuiles, cartes et brouillons à terminer', async ({ page }) => {
    test.slow();
    await ouvrir(page, JOURNEE.compte as NomDeCompte);

    await expect(page.getByRole('heading', { level: 1 })).toHaveText(new RegExp(`^${JOURNEE.prefixeDuTitre}`));
    const tuiles = page.getByRole('navigation', { name: JOURNEE.resume }).getByRole('link');
    await expect(tuiles).toHaveCount(JOURNEE.tuiles.length);
    for (const [rang, libelle] of JOURNEE.tuiles.entries()) {
      await expect(tuiles.nth(rang)).toHaveAccessibleName(new RegExp(`^${libelle} : \\d+`));
    }
    for (const titre of JOURNEE.cartes) {
      await expect(page.getByRole('heading', { level: 2, name: titre, exact: true })).toBeVisible();
    }
    const aTerminer = carte(page, 'À terminer');
    for (const nom of [JOURNEE.lienDuBrouillon, JOURNEE.lienDuFormulaire]) {
      await expect(aTerminer.getByRole('link', { name: new RegExp(nom) }))
        .toHaveAttribute('href', `/usagers/${JOURNEE.brouillons[0].usager}/notes-et-formulaires`);
    }
    await verifierLEtat(page, 'Ma journée — lue');

    await tuiles.nth(3).click();
    await expect(page).toHaveURL(/#a-terminer-carte$/);
    await expect(aTerminer).toBeInViewport();
  });

  test('CE-573-04 et 05 — « Nouvelle tâche » s’ouvre dans le flux, « Annuler » rend le focus', async ({ page }) => {
    await ouvrir(page, JOURNEE.compte as NomDeCompte);
    const bouton = page.getByRole('button', { name: JOURNEE.nouvelleTache, exact: true });

    await bouton.click();
    await expect(bouton).toHaveAttribute('aria-expanded', 'true');
    const formulaire = page.locator('#ma-journee-nouvelle-tache');
    await expect(formulaire.getByRole('heading', { name: JOURNEE.formulaire })).toBeVisible();
    await expect(formulaire.locator('input').first()).toBeFocused();
    await verifierLEtat(page, 'Ma journée — formulaire ouvert');

    await formulaire.getByRole('button', { name: JOURNEE.annuler, exact: true }).click();
    await expect(formulaire).toHaveCount(0);
    await expect(bouton).toBeFocused();
    await expect(bouton).toHaveAttribute('aria-expanded', 'false');
  });

  test('CE-573-06 — une carte refusée le dit seule, avec le motif et « Réessayer »', async ({ page }) => {
    await ouvrir(page, JOURNEE.compte as NomDeCompte);
    await page.route('**/api/signatures/a-traiter', (route) => route.fulfill({
      status: 403, contentType: 'application/problem+json', json: { status: 403, detail: JOURNEE.motifDuRefus } }));
    await page.reload();

    const aDecider = carte(page, 'À cosigner ou approuver');
    await expect(aDecider).toContainText(JOURNEE.aDeciderIllisible);
    await expect(aDecider).toContainText(JOURNEE.motifDuRefus);
    await expect(aDecider.getByRole('button', { name: JOURNEE.reessayer })).toBeVisible();
    await expect(carte(page, 'À terminer').getByRole('link').first()).toBeVisible();
    await verifierLEtat(page, 'Ma journée — carte en échec');
  });
});

test.describe('Accueil par rôle — Tableau de coordination', () => {
  test('CE-573-07 à 09 — charge, décompte par état en boutons bascule, période', async ({ page }) => {
    test.slow();
    await ouvrir(page, COORDINATION.compte as NomDeCompte);

    await expect(page.getByRole('heading', { level: 1, name: COORDINATION.titre })).toBeVisible();
    const tuiles = page.getByRole('navigation', { name: COORDINATION.resume }).getByRole('link');
    for (const [rang, libelle] of COORDINATION.tuiles.entries()) {
      await expect(tuiles.nth(rang)).toHaveAccessibleName(new RegExp(`^${libelle} : \\d+`));
    }
    for (const titre of COORDINATION.cartes) {
      await expect(page.getByRole('heading', { level: 2, name: titre, exact: true })).toBeVisible();
    }
    const legende = page.locator('table caption');
    await expect(legende).toContainText(COORDINATION.legende);
    for (const raccourci of COORDINATION.raccourcis) {
      await expect(page.getByRole('link', { name: new RegExp(`^${raccourci} \\d+$`) })).toBeVisible();
    }
    await verifierLEtat(page, 'Coordination — lue');

    const etat = page.getByRole('group', { name: COORDINATION.groupe }).getByRole('button').first();
    await etat.click();
    await expect(etat).toHaveAttribute('aria-pressed', 'true');
    await expect(page.locator('[aria-live="polite"]').filter({ hasText: 'affichée(s) sur' })).toBeVisible();
    await verifierLEtat(page, 'Coordination — filtre par état');
    await etat.click();
    await expect(etat).toHaveAttribute('aria-pressed', 'false');

    const avant = await legende.textContent();
    await page.getByRole('combobox', { name: COORDINATION.periode }).selectOption({ label: COORDINATION.ceMoisCi });
    await expect(legende).not.toHaveText(avant ?? '');
  });

  test('CE-573-10 — sur téléphone, la charge devient une carte par intervenant, sans défilement', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrir(page, COORDINATION.compte as NomDeCompte);

    await expect(page.locator('table caption')).toBeVisible();
    await verifierAucunDebordement(page, 'Coordination — téléphone');
    await verifierLesCibles(page, 'Coordination — téléphone', 44);
  });
});
