import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/onglet-plans.json' with { type: 'json' };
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
 * US-572 (ADR-0181, note 5; maquette E08) : l'onglet Plans — h2 de l'onglet, liens d'ancrage vers les sections
 * affichées qui placent le focus, étape du circuit de signatures écrite dans la liste, plan nommé par l'adresse, et
 * l'ancienne adresse « /plans-d-intervention?usager=…&plan=… » qui y renvoie. Cas : `onglet-plans.cas.md`;
 * données : `donnees/onglet-plans.json`.
 */
const { usager: USAGER, plan: PLAN } = DONNEES;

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

async function ouvrir(page: Page, chemin: string): Promise<void> {
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await page.goto(chemin);
}

function sections(page: Page) {
  return page.getByRole('navigation', { name: DONNEES.navigation });
}

test.describe('Onglet Plans de l’espace de l’usager', () => {
  test('CE-572-01 à 04 — la liste dit l’étape du circuit; un lien d’ancrage mène au titre de sa section', async ({ page }) => {
    test.slow();
    await ouvrir(page, `/usagers/${USAGER}/plans`);

    await expect(page.getByRole('heading', { level: 2, name: DONNEES.titre, exact: true })).toBeVisible();
    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1);
    for (const absent of DONNEES.absents) {
      await expect(page.getByRole('heading', { name: absent })).toHaveCount(0);
    }
    await expect(page.getByRole('search')).toHaveCount(0);
    await expect(sections(page).getByRole('link')).toHaveText(DONNEES.liensAvantLecture);
    await expect(page.getByText(DONNEES.versionEnVigueur)).toBeVisible();
    await expect(page.getByText(DONNEES.avancement)).toBeVisible();
    await verifierLEtat(page, 'Plans — liste');

    const lire = page.getByRole('button', { name: DONNEES.lireLePlan });
    await lire.click();
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.titreDuPlan })).toBeFocused();
    await expect(lire).toHaveAttribute('aria-current', 'true');
    await expect(sections(page).getByRole('link')).toHaveText(DONNEES.liensApresLecture.map((lien) => lien.texte));
    await verifierLEtat(page, 'Plans — plan affiché');

    const remise = DONNEES.liensApresLecture[3];
    await sections(page).getByRole('link', { name: remise.texte, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`#${remise.ancre}$`));
    await expect(page.getByRole('heading', { name: remise.titre })).toBeFocused();

    const circuit = DONNEES.liensApresLecture[2];
    await sections(page).getByRole('link', { name: circuit.texte, exact: true }).click();
    await expect(page.locator(`#${circuit.ancre}`).getByRole('heading', { name: circuit.titre, exact: true }))
      .toBeFocused();
  });

  test('CE-572-05 — l’adresse qui nomme un plan l’ouvre', async ({ page }) => {
    await ouvrir(page, `/usagers/${USAGER}/plans?plan=${PLAN}`);

    await expect(page.getByRole('heading', { level: 2, name: DONNEES.titreDuPlan })).toBeVisible();
  });

  test('CE-572-06 — l’ancienne adresse des plans d’un usager renvoie à l’onglet, le plan compris', async ({ page }) => {
    await ouvrir(page, `/plans-d-intervention?usager=${USAGER}&plan=${PLAN}`);

    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/plans\\?plan=${PLAN}$`));
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.titreDuPlan })).toBeVisible();
  });

  test('CE-572-07 — la carte « Plans en vigueur » de l’aperçu mène à l’onglet', async ({ page }) => {
    await ouvrir(page, `/usagers/${USAGER}/apercu`);

    await page.getByRole('link', { name: DONNEES.apercu.lien }).click();
    await expect(page).toHaveURL(new RegExp(`/usagers/${USAGER}/plans$`));
  });

  test('CE-572-08 — sur téléphone, les liens d’ancrage passent à la ligne sans défilement horizontal', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrir(page, `/usagers/${USAGER}/plans?plan=${PLAN}`);

    await expect(sections(page)).toBeVisible();
    await verifierAucunDebordement(page, 'Plans — téléphone');
    await verifierLesCibles(page, 'Plans — téléphone', 44);
  });
});
