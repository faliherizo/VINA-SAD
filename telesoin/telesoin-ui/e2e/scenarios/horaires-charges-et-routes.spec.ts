import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/horaires-charges-et-routes.json' with { type: 'json' };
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
 * US-576 (ADR-0181, note 9; maquettes E10 et E11) : la page « Horaires, charges et continuité » — trois onglets, leurs
 * vues à l'adresse de chaque écran réuni, le panneau « Absences et continuité » —, puis les routes : la liste ordonnée
 * des visites avant la carte, qui n'est jamais la seule voie, les sections repliables, la bascule plan / route exécutée.
 * Cas : `horaires-charges-et-routes.cas.md`; données : `donnees/horaires-charges-et-routes.json`.
 */

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  while ((await fermer.count()) > 0) {
    await fermer.first().click({ timeout: 2_000 }).catch(() => undefined);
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

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

const onglets = (page: Page) => page.getByRole('navigation', { name: DONNEES.onglets.navigation, exact: true });
const vues = (page: Page, nom: string) => page.getByRole('navigation', { name: nom, exact: true });
const panneau = (page: Page) => page.getByRole('region', { name: DONNEES.panneau.titre });

test.describe('Horaires, charges et continuité (E10)', () => {
  test('CE-576-01 à 05 — onglets, vues à leur adresse, panneau des absences et de la continuité', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/charge-de-travail');

    await expect(onglets(page).getByRole('link')).toHaveText(DONNEES.onglets.liens);
    await expect(onglets(page).getByRole('link', { name: 'Charges' })).toHaveAttribute('aria-current', 'page');
    const vuesCharges = vues(page, DONNEES.onglets.vuesCharges.navigation);
    await expect(vuesCharges.getByRole('link')).toHaveText(DONNEES.onglets.vuesCharges.liens);
    await expect(vuesCharges.getByRole('link', { name: DONNEES.onglets.vuesCharges.liens[0] }))
      .toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.charge);

    await expect(panneau(page).getByRole('heading', { level: 3 })).toHaveText(DONNEES.panneau.semaine);
    await expect(panneau(page)).toContainText(DONNEES.panneau.absente);
    // US-584 : « Remplacer … » ouvre la continuité sur l'intervenant, avec la voie que propose le seuil de son absence.
    await expect(panneau(page).getByRole('link', { name: DONNEES.panneau.remplacer }))
      .toHaveAttribute('href', DONNEES.panneau.lienRemplacer);
    for (const geste of DONNEES.panneau.gestes) {
      await expect(panneau(page).getByRole('link', { name: geste })).toBeVisible();
    }
    await expect(panneau(page).getByRole('link', { name: new RegExp(DONNEES.panneau.changements) })).toBeVisible();
    await verifierLEtat(page, 'E10 — charges et panneau');

    await onglets(page).getByRole('link', { name: DONNEES.onglets.liens[0] }).click();
    await expect(page).toHaveURL(/\/disponibilites-de-l-equipe$/);
    await expect(vues(page, DONNEES.onglets.vuesHoraires.navigation).getByRole('link'))
      .toHaveText(DONNEES.onglets.vuesHoraires.liens);
    await expect(panneau(page)).toBeVisible();
    await verifierLEtat(page, 'E10 — semaine de l’équipe');

    await onglets(page).getByRole('link', { name: DONNEES.onglets.liens[2] }).click();
    await expect(page).toHaveURL(/\/continuite$/);
    await expect(vues(page, DONNEES.onglets.vuesContinuite.navigation).getByRole('link'))
      .toHaveText(DONNEES.onglets.vuesContinuite.liens);
    await expect(panneau(page)).toHaveCount(0);
    await verifierLEtat(page, 'E10 — continuité');

    await page.goto('/charges-de-cas');
    await panneau(page).getByRole('link', { name: DONNEES.panneau.remplacer }).click();
    await expect(page).toHaveURL(/\/continuite\?intervenant=inf\.tremblay$/);
    await expect(page.getByRole('heading', { name: DONNEES.titres.remplacer })).toBeVisible();
    await expect(page.getByRole('heading', { name: DONNEES.panneau.propositions })).toBeVisible();
  });

  test('CE-576-06 — l’intervenante n’a que son horaire : ni onglets ni panneau', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/mon-horaire');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(DONNEES.titres.monHoraire);
    await expect(onglets(page)).toHaveCount(0);
    await expect(panneau(page)).toHaveCount(0);
    await verifierLEtat(page, 'E10 — mon horaire');
  });
});

test.describe('Routes et carte (E11)', () => {
  const R = DONNEES.routes;

  async function optimiser(page: Page): Promise<void> {
    await ouvrir(page, 'pilote', '/routes');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
  }

  test('CE-576-07 à 09 — la liste précède la carte et en dit tout; sections et carte repliables', async ({ page }) => {
    test.slow();
    await optimiser(page);

    const titre = page.getByRole('button', { name: new RegExp(R.resume) });
    await expect(titre).toHaveAttribute('aria-expanded', 'true');
    const sequence = page.getByRole('table', { name: R.sequence });
    await expect(sequence.getByRole('row').last()).toContainText(R.retour);
    const carte = page.getByRole('img', { name: new RegExp(R.carte) });
    await expect(carte).toBeVisible();
    const avant = await page.evaluate(() => {
      const liste = document.querySelector('table');
      const image = document.querySelector('[role="img"][aria-label^="Carte de"]');
      return liste !== null && image !== null && (liste.compareDocumentPosition(image) & Node.DOCUMENT_POSITION_FOLLOWING) !== 0;
    });
    expect(avant, 'la liste ordonnée précède la carte dans le DOM').toBe(true);
    await expect(page.getByRole('list', { name: 'Légende de la carte des routes' })).toContainText(R.legende);
    await verifierLEtat(page, 'E11 — plan et carte');

    await titre.click();
    await expect(titre).toHaveAttribute('aria-expanded', 'false');
    await expect(sequence).toBeHidden();
    await titre.click();
    await expect(sequence).toBeVisible();

    await page.getByRole('button', { name: R.masquer }).click();
    await expect(carte).toHaveCount(0);
    await expect(page.getByRole('button', { name: R.afficher })).toHaveAttribute('aria-expanded', 'false');
    await expect(sequence).toBeVisible();
    await verifierLEtat(page, 'E11 — carte masquée');
    await page.getByRole('button', { name: R.afficher }).click();
    await expect(page.getByRole('img', { name: new RegExp(R.carte) })).toBeVisible();
  });

  test('CE-576-10 — sur un téléphone, la carte attend « Afficher la carte »', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await optimiser(page);
    await expect(page.getByRole('button', { name: R.afficher })).toHaveAttribute('aria-expanded', 'false');
    await expect(page.getByRole('img', { name: new RegExp(R.carte) })).toHaveCount(0);
    await expect(page.getByRole('table', { name: R.sequence })).toContainText('Rang');
    await verifierLEtat(page, 'E11 — téléphone');
  });

  test('CE-576-11 et 12 — bascule plan / route exécutée; un verrou dit en mots', async ({ page }) => {
    test.slow();
    await optimiser(page);
    await page.getByRole('button', { name: R.executee, exact: true }).click();
    await expect(page.getByRole('button', { name: R.executee, exact: true })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('button', { name: R.comparer })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Appliquer le plan aux assignations' })).toHaveCount(0);
    await verifierLEtat(page, 'E11 — route exécutée');
    await page.getByRole('button', { name: R.plan, exact: true }).click();
    await expect(page.getByRole('table', { name: R.sequence })).toBeVisible();

    await page.getByLabel('Verrouiller la visite 1 chez').selectOption(R.intervenante);
    await page.getByRole('button', { name: 'Relancer l’optimisation' }).click();
    await expect(page.getByRole('table', { name: R.sequence })).toContainText(R.verrouillee);
    await verifierLEtat(page, 'E11 — visite verrouillée');
  });
});
