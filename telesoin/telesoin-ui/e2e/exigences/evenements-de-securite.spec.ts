import { expect, Page, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import securite from './donnees/evenements-de-securite.json' with { type: 'json' };

const { scenario } = securite;
const [A_SIGNALER, RAPPORTE] = securite.evenements;

/**
 * FONC-S08 — événements de sécurité (Contrat 10.23.05).
 *
 * <p>Ce qui est éprouvé de bout en bout : l'exploitation voit en tête ce qui n'est pas encore signalé,
 * ouvre un événement, le signale — une rubrique i) muette est refusée et la saisie reste ouverte —, y
 * ajoute un complément puis produit le rapport; elle qualifie une détection en l'écartant, motif à
 * l'appui. L'administration de l'établissement lit les événements de son établissement et n'y peut
 * qu'ajouter une observation. Les règles (ajout seul, cloisonnement, détection sur le journal, les
 * comptes et les trames) sont éprouvées sur PostgreSQL (EvenementsDeSecuriteSurPostgresTest).
 */
test.describe('FONC-S08 — événements de sécurité', () => {
  async function ouvrirLExploitation(page: Page): Promise<void> {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/evenements-de-securite');
    await expect(page.getByRole('heading', { name: 'Événements de sécurité', level: 1 })).toBeVisible();
  }

  test('l’exploitation ouvre, signale, complète et rapporte; un signalement incomplet est refusé', async ({ page }) => {
    await ouvrirLExploitation(page);
    await expect(page.getByText('1 événement(s) non signalé(s) à l’organisme.')).toBeVisible();
    await expect(page.getByText('Non signalé à l’organisme').first()).toBeVisible();
    await expect(page.getByText(RAPPORTE.rapport!.mesuresDePrevention)).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S08 — registre de l’exploitation');

    await page.getByRole('button', { name: 'Ouvrir un événement' }).click();
    const ouverture = page.getByRole('dialog', { name: 'Ouvrir un événement de sécurité' });
    await ouverture.getByLabel('Intitulé').fill(scenario.nouveau);
    await verifierLAccessibilite(page, 'FONC-S08 — ouverture d’un événement');
    await ouverture.getByRole('button', { name: 'Ouvrir l’événement' }).click();
    await expect(page.getByText('Événement ouvert').first()).toBeVisible();
    await expect(page.getByText('2 événement(s) non signalé(s) à l’organisme.')).toBeVisible();

    await page.getByRole('button', { name: `Signaler à l’organisme — ${scenario.nouveau}` }).click();
    const signalement = page.getByRole('dialog', { name: 'Signaler à l’organisme' });
    await signalement.getByLabel('ii) Circonstances').fill(scenario.circonstances);
    await signalement.getByLabel('iii) Survenu le, ou à partir du').fill('2026-11-17');
    await signalement.getByLabel('v) Nombre de personnes concernées').fill('1');
    await signalement.getByLabel('v) Dont résidant au Québec').fill('1');
    await signalement.getByLabel('v) Ces nombres sont une approximation').check();
    await verifierLAccessibilite(page, 'FONC-S08 — saisie du signalement');
    await signalement.getByRole('button', { name: 'Signaler', exact: true }).click();
    await expect(page.getByText(scenario.refusRubrique)).toBeVisible();
    await expect(signalement, 'la saisie reste ouverte après un refus').toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S08 — refus d’une rubrique muette');

    await signalement.getByLabel('i) Raison de ne pas pouvoir les décrire').fill(scenario.raison);
    await signalement.getByLabel('vi) Mesure prise ou envisagée (facultatif)').fill('Rappel de la procédure à l’usagère');
    await signalement.getByLabel('vi) Date de la mesure, ou délai envisagé').fill('2026-11-17');
    await signalement.getByRole('button', { name: 'Signaler', exact: true }).click();
    await expect(page.getByText('Événement signalé').first()).toBeVisible();
    await expect(page.getByText(`Non connus : ${scenario.raison}`)).toBeVisible();
    await expect(page.getByText('1 événement(s) non signalé(s) à l’organisme.')).toBeVisible();

    await page.getByRole('button', { name: `Ajouter un complément — ${scenario.nouveau}` }).click();
    const complement = page.getByRole('dialog', { name: 'Ajouter un complément' });
    await complement.getByLabel('Rubrique précisée').selectOption('PERSONNES_CONCERNEES');
    await complement.getByLabel('Complément').fill('Deux personnes, non une');
    await complement.getByRole('button', { name: 'Ajouter le complément' }).click();
    await expect(page.getByText('Deux personnes, non une')).toBeVisible();

    await page.getByRole('button', { name: `Produire le rapport — ${scenario.nouveau}` }).click();
    const rapport = page.getByRole('dialog', { name: 'Produire le rapport post-événement' });
    await rapport.getByLabel('i) Cause ou causes').fill('Hameçonnage téléphonique');
    await rapport.getByLabel('ii) Actions entreprises').fill('Usagère rappelée, compte vérifié');
    await rapport.getByLabel('iii) Mesures contre la récurrence').fill('Avis aux usagers sur les appels frauduleux');
    await verifierLAccessibilite(page, 'FONC-S08 — saisie du rapport');
    await rapport.getByRole('button', { name: 'Produire le rapport' }).click();
    await expect(page.getByText('Avis aux usagers sur les appels frauduleux')).toBeVisible();
    await expect(page.getByRole('button', { name: `Produire le rapport — ${scenario.nouveau}` })).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-S08 — registre après le rapport');
  });

  test('une détection se qualifie : écartée avec motif, elle quitte la file', async ({ page }) => {
    await ouvrirLExploitation(page);
    const [detection] = securite.detections;
    await expect(page.getByText(`— ${detection.sujet}`)).toBeVisible();
    await page.getByRole('button', { name: /^Qualifier — Compte verrouillé/ }).click();
    const qualification = page.getByRole('dialog', { name: 'Qualifier une détection' });
    await qualification.getByLabel('Décision').selectOption('ECARTEE');
    await qualification.getByLabel('Motif').fill(scenario.motifEcarte);
    await verifierLAccessibilite(page, 'FONC-S08 — qualification d’une détection');
    await qualification.getByRole('button', { name: 'Qualifier', exact: true }).click();
    await expect(page.getByText('Détection écartée').first()).toBeVisible();
    await expect(page.getByText('Aucune détection en attente.')).toBeVisible();
  });

  test('l’administration lit les événements de son établissement et y observe, sans rien d’autre', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/parametres');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('button', { name: /Administration/ }).click();
    await navigation.getByRole('link', { name: /Événements de sécurité/ }).click();
    await expect(page).toHaveURL(/\/evenements-de-securite$/);

    await expect(page.getByRole('heading', { name: A_SIGNALER.titre })).toBeVisible();
    await expect(page.getByText('Non signalé à l’organisme')).toBeVisible();
    await expect(page.getByText(RAPPORTE.signalement!.circonstances)).toBeVisible();
    const section = page.locator('section[aria-labelledby="titre-evenements"]');
    await expect(section.getByRole('button')).toHaveCount(2);
    await expect(section.getByRole('button', { name: /^Ajouter une observation/ })).toHaveCount(2);
    await verifierLAccessibilite(page, 'FONC-S08 — registre de l’établissement');

    await page.getByRole('button', { name: `Ajouter une observation — ${RAPPORTE.titre}` }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter une observation' });
    await dialogue.getByLabel('Observation').fill(scenario.observation);
    await verifierLAccessibilite(page, 'FONC-S08 — saisie d’une observation');
    await dialogue.getByRole('button', { name: 'Ajouter l’observation' }).click();
    await expect(page.getByText('Observation ajoutée').first()).toBeVisible();
    await expect(page.getByText(scenario.observation)).toBeVisible();
  });

  for (const compte of ['intervenant', 'usager'] as const) {
    test(`reste fermé à « ${compte} »`, async ({ page }) => {
      await seConnecter(page, compte);
      await simulerLApi(page);
      await page.goto('/evenements-de-securite');
      await expect(page).not.toHaveURL(/\/evenements-de-securite/);
      await page.goto('/exploitation/evenements-de-securite');
      await expect(page).not.toHaveURL(/\/exploitation\/evenements-de-securite/);
    });
  }

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`registres sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await ouvrirLExploitation(page);
      await expect(page.getByText('1 événement(s) non signalé(s) à l’organisme.')).toBeVisible();
      for (const [ecran, chemin] of [['exploitation', '/exploitation/evenements-de-securite'], ['établissement', '/evenements-de-securite']]) {
        if (ecran === 'établissement') {
          await seConnecter(page, 'administration');
          await page.goto(chemin);
          await expect(page.getByText('Non signalé à l’organisme')).toBeVisible();
        }
        const nomDEcran = `événements de sécurité (${ecran}) à ${largeur} px`;
        await verifierAucunDebordement(page, nomDEcran);
        await verifierAucunRecouvrementGeneral(page, nomDEcran);
        await verifierAucunTexteRecouvert(page, nomDEcran);
        await verifierLesCibles(page, nomDEcran);
      }
    });
  }
});
