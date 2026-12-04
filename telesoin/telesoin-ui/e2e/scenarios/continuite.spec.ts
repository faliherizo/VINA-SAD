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
 * Lot E3 — critères 2.7, 5.5, 5.11 et 5.12 du Devis (ADR-0044) : le pilotage liste les interventions à venir
 * d'une intervenante absente, voit les remplaçants et leurs conflits, se voit demander un motif d'acceptation
 * puis remplace; il suspend les services d'une usagère, se voit refuser une reprise antérieure, puis reprend;
 * il voit l'aperçu d'un transfert en bloc — ce qui passe, ce qui reste et pourquoi — avant de l'exécuter.
 * L'intervenante n'a pas accès à l'écran.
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


test.describe('Continuité des suivis (critères 2.7, 5.5, 5.11, 5.12)', () => {
  test('remplace une intervenante absente : remplaçants et conflits, motif d’acceptation exigé, puis remplacement',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'pilote', '/continuite');
      await expect(page.getByRole('heading', { name: 'Continuité des suivis', level: 1 })).toBeVisible();
      await verifierLEtat(page, 'Continuité — ouverte');

      await page.getByLabel('Intervenant à remplacer').selectOption('inf.tremblay');
      await page.getByRole('button', { name: 'Afficher ses interventions' }).click();
      const aVenir = page.getByRole('list', { name: 'Interventions à venir de inf.tremblay' });
      await expect(aVenir.getByRole('listitem')).toHaveCount(2);
      await expect(aVenir).toContainText('Indisponible à ce moment');
      await verifierLEtat(page, 'Continuité — interventions à remplacer');

      await page.getByRole('button', { name: 'Remplaçants pour le 2026-11-25 à 09:00' }).click();
      const proposes = page.getByRole('list', { name: 'Remplaçants possibles' });
      await expect(proposes).toContainText('inf.gagnon — proposable');
      await expect(proposes).toContainText('pilote.clinique — bloqué');
      await expect(proposes).toContainText('Compétence ou qualification manquante');
      // US-585 : le remplaçant bloqué ne se choisit que par dérogation, à part des proposables.
      await expect(page.getByLabel('Remplaçant', { exact: true })
        .locator('optgroup[label="Bloqués — par dérogation seulement"] option', { hasText: 'pilote.clinique' }))
        .toHaveCount(1);
      await page.getByLabel('Remplaçant', { exact: true }).selectOption('inf.gagnon');
      await page.getByLabel('Motif', { exact: true }).first().selectOption({ label: 'Absence de l\'intervenant' });
      await page.getByRole('button', { name: 'Remplacer', exact: true }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'acceptez les avertissements' })).toBeVisible();
      await expect(page.getByRole('list', { name: 'Conflits du remplacement' })).toContainText('Hors de sa disponibilité');
      await verifierLEtat(page, 'Continuité — avertissement à accepter');

      await page.getByLabel('Motif d\'acceptation des avertissements').fill('Seule disponible, heures ajustées');
      await page.getByRole('button', { name: 'Remplacer', exact: true }).click();
      await expect(aVenir.getByRole('listitem')).toHaveCount(1);
      await expect(page.getByRole('heading', { name: /^Remplacer inf\.tremblay/ })).toHaveCount(0);
      await verifierLEtat(page, 'Continuité — remplacement fait');
    });

  test('suspend les services d’une usagère, refuse une reprise antérieure, puis reprend', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/continuite');
    await page.getByLabel('Nom de l\'usager').fill('Boucher');
    await page.getByRole('button', { name: 'Rechercher' }).click();
    await page.getByRole('button', { name: 'Choisir Boucher, Sophie' }).click();
    const historique = page.getByRole('list', { name: 'Suspensions des services de Boucher, Sophie' });
    await expect(historique).toContainText('Aucune suspension pour cet usager.');
    await verifierLEtat(page, 'Continuité — usagère choisie');

    await page.getByLabel('À compter du').first().fill('2026-11-20');
    await page.getByRole('button', { name: 'Suspendre les services' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'motif-de-suspension' })).toBeVisible();
    await page.locator('#suspension-motif').selectOption({ label: 'Hospitalisation' });
    await page.getByRole('button', { name: 'Suspendre les services' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'ne commence pas dans le passé' })).toBeVisible();
    await verifierLEtat(page, 'Continuité — suspension refusée');

    await page.locator('#suspension-du').fill('2026-11-25');
    await page.getByRole('checkbox', { name: 'Soins infirmiers' }).check();
    await page.getByRole('button', { name: 'Suspendre les services' }).click();
    await expect(historique).toContainText('Hospitalisation — à compter du 2026-11-25, jusqu\'à la reprise');
    await expect(historique).toContainText('Soins infirmiers (en cours)');
    await expect(historique).toContainText('2 intervention(s) tenue(s) en attente');

    const reprise = page.getByRole('form', { name: 'Reprendre les services suspendus le 2026-11-25' });
    await reprise.getByLabel('Reprise le').fill('2026-11-24');
    await reprise.getByRole('button', { name: 'Reprendre les services' }).click();
    await expect(reprise.getByRole('alert').filter({ hasText: 'pas avant le début de la suspension' })).toBeVisible();
    await verifierLEtat(page, 'Continuité — reprise refusée');
    await reprise.getByLabel('Reprise le').fill('2026-12-01');
    await reprise.getByLabel('Note (facultative)').fill('Retour à domicile');
    await reprise.getByRole('button', { name: 'Reprendre les services' }).click();
    await expect(historique).toContainText('(reprise)');
    await expect(historique).toContainText('Reprise le 2026-12-01 par pilote.clinique : Retour à domicile');
    await verifierLEtat(page, 'Continuité — services repris');
  });

  test('voit l’aperçu d’un transfert en bloc, puis l’exécute avec le motif d’acceptation', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/continuite');
    await page.getByLabel('Intervenant qui part').selectOption('inf.tremblay');
    await page.getByLabel('Intervenant qui reçoit').selectOption('inf.tremblay');
    await page.locator('#transfert-date').fill('2026-11-24');
    await page.locator('#transfert-motif').selectOption({ label: 'Départ de l\'intervenant' });
    await page.getByRole('button', { name: 'Voir l\'aperçu' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'd\'un intervenant à un autre' })).toBeVisible();
    await verifierLEtat(page, 'Continuité — transfert refusé');

    await page.getByLabel('Intervenant qui reçoit').selectOption('inf.gagnon');
    await page.getByRole('button', { name: 'Voir l\'aperçu' }).click();
    const elements = page.getByRole('list', { name: 'Éléments de la charge' });
    await expect(page.getByRole('heading', { name: /Aperçu : transfert en bloc de inf\.tremblay à inf\.gagnon/ }))
      .toBeVisible();
    await expect(elements).toContainText('Tâche — Rappeler la fille de l\'usagère');
    // Critère 5.12 (ADR-0058) : le plan confié à l'intervenant qui part passe lui aussi; en bloc, aucun épisode.
    await expect(elements).toContainText('Plan d\'intervention — PTI de Mme Tremblay');
    await expect(elements).not.toContainText('Épisode de suivi');
    await expect(elements).toContainText('Reste en place : inf.gagnon n\'est pas membre de l\'équipe');
    await expect(page.getByText('4 élément(s) passent, 1 reste(nt) en place, 2 avertissement(s).')).toBeVisible();
    await expect(page.getByRole('list', { name: 'Transferts récents' })).toContainText('Aucun transfert.');
    await verifierLEtat(page, 'Continuité — aperçu du transfert');

    await page.locator('#transfert-acceptation').fill('Départ à la retraite, horaires ajustés');
    await page.getByRole('button', { name: 'Transférer', exact: true }).click();
    const faits = page.getByRole('list', { name: 'Transferts récents' });
    await expect(faits).toContainText('inf.tremblay → inf.gagnon, à compter du 2026-11-24 (en bloc)');
    await expect(faits).toContainText('4 élément(s) transféré(s), 1 laissé(s) en place');
    await expect(page.getByRole('heading', { name: /^Aperçu/ })).toHaveCount(0);
    await verifierLEtat(page, 'Continuité — transfert exécuté');
  });

  test('l’intervenante n’atteint pas la continuité : l’écran ne lui est pas offert', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/continuite');
    await expect(page.getByRole('heading', { name: /^Ma journée/, level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Continuité des suivis', level: 1 })).toHaveCount(0);
  });
});
