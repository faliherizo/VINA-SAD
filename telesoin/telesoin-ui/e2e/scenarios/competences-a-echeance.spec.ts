import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/competences-a-echeance.json' with { type: 'json' };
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
 * US-582 (ADR-0185) : compétences à échéance — relevé des échéances à l'agenda d'équipe, horizon et export CSV;
 * compétence échue au jour d'une visite, avertie à l'assignation; date de validité saisie et dite en mots. Cas :
 * `competences-a-echeance.cas.md`; données : `donnees/competences-a-echeance.json`.
 */
async function verifierLEtat(page: Page, etat: string): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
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

async function ouvrir(page: Page, adresse = '/agenda'): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto(adresse);
}

const lignes = (page: Page) => page.locator('ts-echeances-des-competences tbody tr');

test.describe('US-582 — compétences à échéance', () => {
  test('CE-582-E1 et E2 — le relevé des échéances, son horizon et son export', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await page.getByLabel('Agenda de').selectOption('equipe');
    await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption(DONNEES.equipe);
    const carte = page.locator('ts-echeances-des-competences');
    await expect(carte.getByRole('heading', { level: 2 })).toHaveText('Échéances des compétences');
    await expect(carte.getByRole('table', { name: DONNEES.legende60 })).toBeVisible();
    await expect(lignes(page)).toHaveCount(DONNEES.lignes60.length);
    for (const [rang, cellules] of DONNEES.lignes60.entries()) {
      await expect(lignes(page).nth(rang).locator('th, td')).toHaveText(cellules);
    }
    await expect(carte.getByRole('link', { name: 'Exporter les échéances en CSV' }))
      .toHaveAttribute('href', new RegExp(`${DONNEES.csv60.replace(/[?]/g, '\\?')}$`));
    await verifierLEtat(page, 'Agenda — échéances des compétences');

    await carte.getByLabel('Horizon').selectOption({ label: '30 jours' });
    await expect(carte.getByRole('table', { name: DONNEES.legende30 })).toBeVisible();
    await expect(lignes(page)).toHaveCount(DONNEES.lignes30.length);
    await expect(carte.getByRole('link', { name: 'Exporter les échéances en CSV' }))
      .toHaveAttribute('href', new RegExp(`${DONNEES.csv30.replace(/[?]/g, '\\?')}$`));
  });

  test('CE-582-E3 — échue au jour de la visite, la compétence avertit à l’assignation', async ({ page }) => {
    test.slow();
    await ouvrir(page, `/agenda?occurrence=${DONNEES.rencontre.identifiant}`);
    const panneau = page.locator('ts-occurrence-choisie');
    await panneau.getByRole('button', { name: 'Assigner', exact: true }).click();
    await panneau.getByRole('checkbox', { name: 'pilote.clinique' }).check();
    await panneau.getByRole('button', { name: 'Assigner', exact: true }).last().click();
    await expect(panneau.getByRole('alert').first()).toContainText(DONNEES.echue);
    await expect(panneau.getByLabel('Motif d\'acceptation')).toBeVisible();
  });

  test('CE-582-E4 et E5 — la date de validité se dit, se saisit et se renouvelle', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await page.getByLabel('Agenda de').selectOption('intervenant');
    await page.getByRole('combobox', { name: 'Intervenant' }).selectOption(DONNEES.intervenante);
    const liste = page.getByRole('list', { name: 'Compétences reconnues' });
    await expect(liste).toContainText(DONNEES.metaExistante);
    const date = page.getByLabel('Valide jusqu’au (facultatif)');
    await expect(date).toHaveAccessibleDescription(/Dernier jour de validité/);
    await verifierLEtat(page, 'Agenda — compétences avec leur validité');

    await page.getByLabel('Compétence', { exact: true }).selectOption({ label: DONNEES.competence });
    await date.fill(DONNEES.valideJusquau);
    await page.getByRole('button', { name: 'Reconnaître' }).click();
    await expect(page.getByRole('status').filter({ hasText: DONNEES.annonce })).toBeAttached();
    await expect(liste.getByRole('listitem').filter({ hasText: DONNEES.competence })).toContainText(DONNEES.metaNouvelle);
  });
});
