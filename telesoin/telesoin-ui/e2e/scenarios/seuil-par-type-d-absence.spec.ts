import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/seuil-par-type-d-absence.json' with { type: 'json' };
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
 * US-584 — seuil de durée par type d'absence (critères 2.7, 5.5, 5.11, 5.12; ADR-0186). Cas :
 * `seuil-par-type-d-absence.cas.md`; données : `donnees/seuil-par-type-d-absence.json`. Le pilotage voit, pour une
 * intervenante, ses absences et la voie que propose le seuil de leur type; il prépare le transfert temporaire
 * proposé, le confirme, puis le rend; il liste les interventions d'une courte absence pour les réaffecter.
 *
 * <p>Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni
 * recouvrement, cibles d'au moins 44 px, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const ATTENDU = DONNEES.attendu;

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto(`/continuite?intervenant=${DONNEES.intervenant}`);
  await expect(page.getByRole('heading', { name: ATTENDU.titre })).toBeVisible();
}

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const propositions = (page: Page) => page.getByRole('region', { name: ATTENDU.titre });

test.describe('Seuil de durée par type d’absence (US-584)', () => {
  test('CE-584-01 à 06 — propose, prépare le transfert temporaire, le confirme puis le rend', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(propositions(page)).toContainText(ATTENDU.longue);
    await expect(propositions(page)).toContainText(ATTENDU.courte);
    await expect(propositions(page)).toContainText(ATTENDU.aujourdHui);
    await expect(page.getByRole('list', { name: `Interventions à venir de ${DONNEES.intervenant}` })).toBeVisible();
    await verifierLEtat(page, 'US-584 — continuité proposée');

    await propositions(page).getByRole('button', { name: ATTENDU.preparer }).click();
    await expect(page.locator('#transfert-sortant')).toHaveValue(DONNEES.intervenant);
    await expect(page.locator('#transfert-date')).toHaveValue('2026-11-25');
    await expect(page.locator('#transfert-jusqu-au')).toHaveValue('2026-12-04');
    await expect(page.locator('#transfert-entrant')).toBeFocused();
    await expect(page.getByRole('status').filter({ hasText: 'préparé' })).toHaveCount(1);
    await verifierLEtat(page, 'US-584 — transfert temporaire préparé');

    await page.locator('#transfert-entrant').fill(DONNEES.recevant);
    await page.locator('#transfert-motif').selectOption({ label: 'Absence de l\'intervenant' });
    await page.getByRole('button', { name: 'Voir l\'aperçu' }).click();
    const apercu = page.getByRole('form', { name: /^Aperçu/ });
    await expect(apercu).toContainText(ATTENDU.temporaire);
    await expect(apercu.getByRole('list', { name: 'Éléments de la charge' })).toContainText('2026-11-25');
    await expect(apercu.getByRole('list', { name: 'Éléments de la charge' })).toContainText('2026-12-02');
    await verifierLEtat(page, 'US-584 — aperçu du transfert temporaire');

    await page.locator('#transfert-acceptation').fill('Seul disponible pendant les vacances');
    await page.getByRole('button', { name: 'Transférer', exact: true }).click();
    const faits = page.getByRole('list', { name: 'Transferts récents' });
    await expect(faits).toContainText(ATTENDU.temporaire);
    const rendre = faits.getByRole('button', { name: ATTENDU.rendre });
    await expect(rendre).toHaveAttribute('aria-expanded', 'false');

    await rendre.click();
    await expect(rendre).toHaveAttribute('aria-expanded', 'true');
    const retour = page.getByRole('form', { name: ATTENDU.rendre });
    await retour.getByRole('button', { name: 'Rendre', exact: true }).click();
    await expect(retour.getByRole('alert')).toContainText('Motifs de remplacement et de transfert');
    await verifierLEtat(page, 'US-584 — retour refusé sans motif');

    await retour.getByLabel('Motif', { exact: true }).selectOption({ label: 'Absence de l\'intervenant' });
    await retour.getByLabel('Précision (facultative)').fill('Retour de vacances');
    await retour.getByRole('button', { name: 'Rendre', exact: true }).click();
    await expect(page.getByRole('status').filter({ hasText: ATTENDU.annonceDuRetour })).toHaveCount(1);
    await expect(faits).toContainText(ATTENDU.rendu);
    await expect(faits).toContainText('Retour d’un transfert temporaire.');
    await expect(faits.getByRole('button', { name: /^Rendre la charge/ })).toHaveCount(0);
    await verifierLEtat(page, 'US-584 — transfert temporaire rendu');
  });

  test('CE-584-07 — liste les interventions d’une courte absence pour les réaffecter', async ({ page }) => {
    await ouvrir(page);
    await propositions(page).getByRole('button', { name: ATTENDU.reaffecterCourte }).click();
    await expect(page.locator('#remplacer-du')).toHaveValue('2026-12-14');
    await expect(page.locator('#remplacer-au')).toHaveValue('2026-12-15');
    await expect(page.getByRole('list', { name: `Interventions à venir de ${DONNEES.intervenant}` })).toBeVisible();
    await verifierLEtat(page, 'US-584 — interventions d’une courte absence');
  });
});
