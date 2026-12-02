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
import { RENCONTRE, VISITE_PASSEE } from '../librairie/services-rendus-simules';

/**
 * Lot G — critères 7.1 à 7.6 et 9.1 du Devis (ADR-0043) : l'intervenante ouvre une occurrence depuis
 * l'agenda et confirme le service; une justification manquante est refusée en clair; elle propose une
 * correction qui attend son approbation. Le pilotage saisit un service a posteriori en citant sa
 * provenance, tranche une correction (refus motivé, approbation) et lit la file des écarts.
 *
 * <p>Chaque état (formulaire ouvert, refus affiché, version confirmée, correction ouverte, correction en
 * attente, file des écarts, corrections à approuver) est éprouvé : axe-core sans violation (SGQRI 008 3.0
 * / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs.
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

test.describe('Confirmation par l’intervenante (critères 7.1, 7.2, 7.3, 7.5, 7.6)', () => {
  test('ouvre l’occurrence depuis l’agenda, se voit exiger un motif, confirme puis propose une correction',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'intervenant', '/agenda');
      const mardi = page.getByRole('list', { name: 'Interventions, Mardi 24 novembre 2026' });
      // Depuis US-575, « Service rendu » est un geste de l'occurrence choisie dans la grille.
      await mardi.getByRole('button').first().click();
      await page.locator('ts-occurrence-choisie').getByRole('link', { name: 'Service rendu' }).click();
      await expect(page.getByRole('heading', { name: 'Service rendu', level: 1 })).toBeVisible();
      await expect(page.getByText('Boucher, Sophie')).toBeVisible();
      await expect(page.getByLabel('Mécanisme de confirmation')).toHaveValue('PAR_L_INTERVENANT');
      await expect(page.getByLabel('Mécanisme de confirmation').locator('option'))
        .toHaveText(['Confirmation par l’intervenant']);
      await verifierLEtat(page, 'Service rendu — confirmation ouverte');

      await page.getByLabel('Statut de réalisation').selectOption({ label: 'Non réalisé' });
      await expect(page.getByLabel('Début')).toHaveCount(0);
      await expect(page.getByLabel('Motif (exigé)')).toBeVisible();
      await page.getByRole('button', { name: 'Confirmer le service' }).click();
      const refus = page.getByRole('alert').filter({ hasText: 'choisissez le motif qui le justifie' });
      await expect(refus).toBeVisible();
      await verifierLEtat(page, 'Service rendu — justification exigée affichée');

      await page.getByLabel('Motif (exigé)').selectOption({ label: 'Autre motif' });
      await expect(page.getByLabel('Précision du motif')).toBeVisible();
      await page.getByLabel('Précision du motif').fill('Usagère partie chez sa fille');
      await page.getByRole('button', { name: 'Confirmer le service' }).click();
      const versions = page.getByRole('list', { name: 'Versions du service rendu' });
      await expect(versions).toContainText('Version 1 — Non réalisé');
      await expect(versions).toContainText('En vigueur');
      await expect(versions).toContainText('Autre motif — Usagère partie chez sa fille');
      await expect(page.getByRole('list', { name: 'Écarts de l\'occurrence' }))
        .toContainText('Service qui n\'a pas été entièrement réalisé');
      await verifierLEtat(page, 'Service rendu — version confirmée');

      await page.getByRole('button', { name: 'Proposer une correction' }).click();
      await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
      // Critère 5.8 (ADR-0074) : l'appel tenu ce jour-là se relie, et ses heures passent au constat.
      await page.getByRole('button', { name: 'Relier l’appel ouvert à 09:02' }).click();
      const relies = page.getByRole('list', { name: 'Appels reliés à l\'occurrence' });
      await expect(relies).toContainText('Appel vidéo de 09:03 à 09:41 (38 min)');
      await relies.getByRole('button', { name: 'Reprendre ces heures' }).click();
      await expect(page.getByLabel('Début')).toHaveValue('2026-11-24T09:03');
      await expect(page.getByLabel('Fin')).toHaveValue('2026-11-24T09:41');
      await verifierLEtat(page, 'Service rendu — appel relié');
      // Critère 5.8 (ADR-0076) : la consultation consignée ce jour-là se relie aussi.
      await page.getByRole('button', { name: 'Relier la consultation de 09:45' }).click();
      await expect(page.getByRole('list', { name: 'Consultations reliées à l\'occurrence' }))
        .toContainText('Reliée : Consultation de 09:45 par inf.tremblay — Suivi de plaie');
      await page.getByLabel('Début').fill('2026-11-24T09:05');
      await page.getByLabel('Fin').fill('2026-11-24T09:50');
      await page.getByRole('checkbox', { name: 'Prise des signes vitaux' }).check();
      await verifierLEtat(page, 'Service rendu — correction ouverte');
      await page.getByRole('button', { name: 'Soumettre la correction' }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'le motif est obligatoire' })).toBeVisible();
      await page.getByLabel('Motif de la correction').fill('Visite faite : saisie sur la mauvaise occurrence');
      await page.getByRole('button', { name: 'Soumettre la correction' }).click();
      await expect(versions).toContainText('Version 2 — Réalisé');
      await expect(versions).toContainText('Correction en attente d’approbation');
      await expect(versions).toContainText('Tâches : Prise des signes vitaux');
      await expect(page.getByText('La version 2 attend son approbation par une autre personne.')).toBeVisible();
      await expect(page.getByRole('button', { name: 'Approuver la correction' })).toHaveCount(0);
      await verifierLEtat(page, 'Service rendu — correction en attente');
    });
});

test.describe('Saisie administrative et approbation (critères 7.5 et 7.6)', () => {
  test('le pilotage saisit a posteriori en citant sa provenance', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', `/agenda/occurrences/${RENCONTRE}/service-rendu`);
    await expect(page.getByLabel('Mécanisme de confirmation')).toHaveValue('SAISIE_ADMINISTRATIVE');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await expect(page.getByLabel('Lieu')).toHaveValue('CLSC de Charlesbourg, salle 2');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'cite sa provenance' })).toBeVisible();
    await verifierLEtat(page, 'Service rendu — provenance exigée affichée');
    await page.getByLabel('Provenance (feuille de route, appel…)').fill('Feuille de route du 24 novembre');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    const versions = page.getByRole('list', { name: 'Versions du service rendu' });
    await expect(versions).toContainText('Saisie administrative a posteriori par pilote.clinique');
    await expect(versions).toContainText('provenance : Feuille de route du 24 novembre');
  });

  test('refuse une correction avec un motif, depuis l’occurrence', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', `/agenda/occurrences/${VISITE_PASSEE}/service-rendu`);
    const versions = page.getByRole('list', { name: 'Versions du service rendu' });
    await expect(versions).toContainText('Correction en attente d’approbation');
    await verifierLEtat(page, 'Service rendu — correction à trancher');
    await page.getByRole('button', { name: 'Refuser la correction' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Un refus dit pourquoi' })).toBeVisible();
    await verifierLEtat(page, 'Service rendu — refus sans motif affiché');
    await page.getByLabel('Motif (obligatoire pour refuser)').fill('Feuille de route introuvable');
    await page.getByRole('button', { name: 'Refuser la correction' }).click();
    await expect(versions).toContainText('Correction refusée');
    await expect(versions).toContainText('Refusée par pilote.clinique — Feuille de route introuvable');
  });

  test('lit la file des écarts, la filtre, puis approuve la correction en attente', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/services-rendus');
    // Depuis US-577, la file des écarts est un tableau légendé, et les corrections une vue de la page.
    const ecarts = page.getByRole('table', { name: 'Occurrences en écart du 2026-11-18 au 2026-11-24' });
    await expect(ecarts).toContainText('Sans autorisation : aucune demande ni aucun plan en vigueur ne l\'autorise');
    await expect(ecarts).toContainText('Service qui n\'a pas été entièrement réalisé');
    await expect(page.getByText('le service facturé par les prestataires compris', { exact: false })).toBeVisible();
    await expect(ecarts)
      .toContainText('Facture F-2026-11 de EÉSAD de la Côte, ligne 1 : Quantité facturée au-delà de la quantité réalisée');
    await expect(page.getByRole('table', { name: 'Facturé sans occurrence planifiée' }))
      .toContainText('Aucun service réalisé pour cet usager, ce service et ce jour');
    await verifierLEtat(page, 'Services rendus — écarts');

    await page.getByLabel('Du', { exact: true }).fill('2026-11-25');
    await page.getByLabel('Au', { exact: true }).fill('2026-11-24');
    await page.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'La période va du premier au dernier jour' })).toBeVisible();
    await verifierLEtat(page, 'Services rendus — période refusée');
    await page.getByLabel('Du', { exact: true }).fill('2026-11-21');
    await page.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByText('Aucun écart sur cette période.')).toBeVisible();

    await page.getByRole('navigation', { name: 'Vues de la page Services rendus' })
      .getByRole('link', { name: /^Corrections à approuver/ }).click();
    const corrections = page.getByRole('region', { name: 'Corrections à approuver' });
    await expect(corrections).toContainText('Proposée : Réalisé · Soins infirmiers');
    await verifierLEtat(page, 'Services rendus — corrections');
    await corrections.getByRole('button', { name: 'Approuver' }).click();
    await expect(corrections).toContainText('Aucune correction n\'attend d\'approbation.');
    await verifierLEtat(page, 'Services rendus — correction approuvée');
  });
});
