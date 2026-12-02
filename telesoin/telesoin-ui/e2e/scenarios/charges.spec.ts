import { Page, expect, test } from '@playwright/test';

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
 * Lot E4 — critères 5.9 et 5.10 du Devis (ADR-0045) : le pilotage lit la charge de travail de son équipe,
 * planifié contre réalisé, la filtre par type d'activité, se voit refuser une période inversée; il lit la charge
 * de cas, cherche un usager, l'attribue à une intervenante comme pivot, se voit refuser un second pivot en
 * clair, puis termine une attribution avec un motif. L'intervenante n'a pas accès à ces écrans.
 *
 * <p>Chaque état (charge affichée, filtrée, période refusée, charge de cas, usager trouvé, historique ouvert,
 * refus affiché, attribution terminée) est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA),
 * aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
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

test.describe('Charge de travail (critère 5.9)', () => {
  test('lit le planifié contre le réalisé, filtre par type d’activité et refuse une période inversée',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'pilote', '/charge-de-travail');
      await expect(page.getByRole('heading', { name: 'Charge de travail', level: 1 })).toBeVisible();
      const parIntervenant = page.getByRole('region', { name: 'Par intervenant' });
      await expect(parIntervenant.getByRole('row', { name: /inf\.gagnon/ })).toContainText('1 h 30');
      await expect(parIntervenant.getByRole('row', { name: /inf\.gagnon/ })).toContainText('1 h 15');
      await expect(parIntervenant.getByRole('row', { name: /inf\.gagnon/ })).toContainText('83 %');
      const totaux = page.getByText('Activités sans intervenant assigné', { exact: false });
      await expect(totaux).toContainText('directes avec l\'usager : 1 h 30 planifiées, 1 h 15 réalisées');
      await expect(totaux).toContainText('directes avec l\'usager : 0 min planifiées, 0 min réalisées');
      await verifierLEtat(page, 'Charge de travail — affichée');

      await page.getByLabel('Type d\'activité', { exact: true }).selectOption({ label: 'Appel' });
      await page.getByRole('button', { name: 'Afficher' }).click();
      await expect(page.getByRole('list', { name: 'Heures par type d\'activité' }))
        .toContainText('Aucune activité sur cette période.');
      await verifierLEtat(page, 'Charge de travail — filtrée');

      await page.getByLabel('Du', { exact: true }).fill('2026-11-25');
      await page.getByLabel('Au', { exact: true }).fill('2026-11-24');
      await page.getByRole('button', { name: 'Afficher' }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'La période va du premier au dernier jour' }))
        .toBeVisible();
      await verifierLEtat(page, 'Charge de travail — période refusée');
    });

  test('l’intervenante n’atteint pas la charge de travail : l’écran ne lui est pas offert', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/charge-de-travail');
    await expect(page.getByRole('heading', { name: /^Ma journée/, level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Charge de travail', level: 1 })).toHaveCount(0);
  });
});

test.describe('Charges de cas (critère 5.10)', () => {
  test('attribue un usager comme pivot, se voit refuser un second pivot, puis termine une attribution',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'pilote', '/charges-de-cas');
      await expect(page.getByRole('heading', { name: 'Charges de cas', level: 1 })).toBeVisible();
      const repartition = page.getByRole('region', { name: 'Charge par intervenant' });
      await expect(repartition.getByRole('row', { name: /inf\.gagnon/ })).toContainText('Cible atteinte');
      await expect(repartition.getByRole('row', { name: /pilote\.clinique/ })).toContainText('Aucune cible fixée');
      await expect(page.getByRole('list', { name: 'Charge de cas par territoire' }))
        .toContainText('1 avec un intervenant');
      await verifierLEtat(page, 'Charges de cas — affichées');

      await page.getByLabel('Nom ou NAM de l\'usager').fill('Boucher');
      await page.getByRole('button', { name: 'Rechercher' }).click();
      await page.getByRole('button', { name: 'Voir les attributions de Boucher, Sophie' }).click();
      const historique = page.getByRole('list', { name: 'Historique des attributions de Boucher, Sophie' });
      await expect(historique).toContainText('inf.gagnon — Professionnel au dossier (en cours)');
      await verifierLEtat(page, 'Charges de cas — historique ouvert');

      await page.getByLabel('Intervenant', { exact: true }).selectOption('inf.tremblay');
      await page.getByLabel('Rôle auprès de l\'usager').selectOption({ label: 'Intervenant pivot' });
      await page.getByRole('button', { name: 'Attribuer', exact: true }).click();
      await expect(historique).toContainText('inf.tremblay — Intervenant pivot (en cours)');
      await expect(repartition.getByRole('row', { name: /inf\.tremblay/ })).toContainText('Cible atteinte');

      await page.getByLabel('Intervenant', { exact: true }).selectOption('pilote.clinique');
      await page.getByRole('button', { name: 'Attribuer', exact: true }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'un titulaire à la fois' })).toBeVisible();
      await verifierLEtat(page, 'Charges de cas — second pivot refusé');

      const fin = page.getByRole('form', { name: 'Terminer l’attribution de inf.gagnon' });
      await fin.getByRole('button', { name: 'Terminer l\'attribution de inf.gagnon' }).click();
      await expect(fin.getByRole('alert').filter({ hasText: 'pourquoi l\'attribution prend fin' })).toBeVisible();
      await verifierLEtat(page, 'Charges de cas — fin sans motif refusée');
      await fin.getByLabel('Motif de la fin').fill('Réorientation vers le CLSC de Caplan');
      await fin.getByRole('button', { name: 'Terminer l\'attribution de inf.gagnon' }).click();
      await expect(historique).toContainText('inf.gagnon — Professionnel au dossier (terminée)');
      await expect(historique).toContainText('Réorientation vers le CLSC de Caplan');
      await verifierLEtat(page, 'Charges de cas — attribution terminée');
    });
});
