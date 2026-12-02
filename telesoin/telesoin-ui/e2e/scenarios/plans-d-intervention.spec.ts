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
 * Lot D1 — critères 4.2 et 4.11 du Devis (ADR-0030) : plans d'intervention SAD (PTI, plans de soins, PI,
 * PII, PSI), leurs versions en ajout seul, la chronologie et la comparaison de deux versions.
 *
 * <p>Chaque état est éprouvé — usager choisi, plan lu, version antérieure, comparaison, formulaire
 * d'ouverture, formulaire de révision, refus du serveur — par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA),
 * sans débordement ni recouvrement, cibles d'au moins 44 px, aux quatre largeurs de référence. La
 * comparaison se lit sans couleur : « ajouté », « modifié », « atteint », « cessé » sont écrits.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto('/plans-d-intervention');
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

async function lireLePti(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
  await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
  await expect(page.getByRole('heading', { name: 'PTI — soins de plaie' })).toBeVisible();
}

test.describe('Plans d’intervention (critères 4.2 et 4.11)', () => {
  test('lit un plan : version en vigueur et chronologie', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await verifierLEtat(page, 'Plans — recherche');

    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await expect(page.getByText('Version 2 en vigueur')).toBeVisible();
    await verifierLEtat(page, 'Plans — usager choisi');

    await page.getByRole('button', { name: 'Lire le plan PTI — soins de plaie' }).click();
    await expect(page.getByText('Infirmière ou infirmier')).toBeVisible();
    await expect(page.getByText('Version 2 — En vigueur').first()).toBeVisible();
    await expect(page.getByText('Version 1 — Remplacée')).toBeVisible();
    await expect(page.getByText(/1 ajouté, 1 modifié/)).toBeVisible();
    await verifierLEtat(page, 'Plans — plan lu');
  });

  test('lit une version antérieure et compare deux versions, en mots', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await lireLePti(page);
    await page.getByRole('button', { name: 'Lire la version 1' }).click();
    await expect(page.getByRole('heading', { name: /Version 1 — Remplacée, en vigueur le/ })).toBeVisible();
    await verifierLEtat(page, 'Plans — version antérieure');

    await page.getByLabel('Version la plus ancienne').selectOption({ label: 'Version 1' });
    await page.getByLabel('Version la plus récente').selectOption({ label: 'Version 2' });
    await page.getByRole('button', { name: 'Comparer', exact: true }).click();
    const comparaison = page.locator('.changements');
    await expect(page.getByRole('heading', { name: 'De la version 1 à la version 2' })).toBeVisible();
    await expect(comparaison).toContainText('Modifié : Cicatrisation complète de la plaie');
    await expect(comparaison).toContainText('Objectif — avant : Cicatrisation de la plaie; après : Cicatrisation complète de la plaie');
    await expect(comparaison).toContainText('Ajouté : Prévenir les chutes à domicile');
    await verifierLEtat(page, 'Plans — comparaison');
  });

  test('ouvre un PSI avec un partenaire nommé; un partenaire est refusé dans un PTI', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
    await page.getByLabel('Type de plan').selectOption({ label: 'Plan thérapeutique infirmier (PTI)' });
    await page.getByLabel('Titre du plan').fill('PTI — nutrition');
    await page.getByLabel('Problématique').fill('Perte de poids');
    await page.getByLabel('Objectif', { exact: true }).fill('Stabiliser le poids');
    await page.getByLabel('Moyens et interventions').fill('Suivi nutritionnel hebdomadaire');
    await page.getByLabel('Ajouter : sorte de responsable').selectOption({ label: 'Partenaire (hors établissement)' });
    await page.getByLabel('Nom du partenaire').fill('Popote roulante du quartier');
    await page.getByRole('button', { name: 'Ajouter le responsable à l’élément 1' }).click();
    await expect(page.getByText('Partenaire : Popote roulante du quartier')).toBeVisible();
    await verifierLEtat(page, 'Plans — ouverture en saisie');

    await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(page.getByText(/n'engage pas de partenaire hors de l'établissement/).first()).toBeVisible();
    // L'avis d'erreur commun (Notifications) a des boutons compacts de 32 px, au-dessus du seuil WCAG 2.2 AA.
    await verifierLEtat(page, 'Plans — refus du serveur affiché', 24);

    await page.getByLabel('Type de plan').selectOption({ label: 'Plan de services individualisé (PSI)' });
    await expect(page.getByText(/peut engager des partenaires/)).toBeVisible();
    await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'PTI — nutrition' })).toBeVisible();
    await expect(page.getByText('Partenaire : Popote roulante du quartier')).toBeVisible();
    await expect(page.getByText('Version 1 — En vigueur').first()).toBeVisible();
  });

  test('révise : un élément atteint et un élément cessé, motivés; la comparaison les nomme', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await lireLePti(page);
    await page.getByRole('button', { name: 'Réviser le plan' }).click();
    await expect(page.getByRole('heading', { name: 'Version 3 du plan' })).toBeVisible();
    await page.getByLabel('Motif de la révision').fill('Bilan de fin d’épisode');
    await page.locator('#etat-0').selectOption({ label: 'Atteint' });
    await page.locator('#atteint-0').fill('Plaie refermée le 18 novembre');
    await page.locator('#etat-1').selectOption({ label: 'Cessé' });
    await page.locator('#motif-cessation-1').fill('Hébergement en CHSLD');
    await verifierLEtat(page, 'Plans — révision en saisie');

    await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(page.getByText('Version 3 enregistrée.').first()).toBeVisible();
    await expect(page.getByText(/1 atteint, 1 cessé/)).toBeVisible();

    await page.getByLabel('Version la plus ancienne').selectOption({ label: 'Version 2' });
    await page.getByLabel('Version la plus récente').selectOption({ label: 'Version 3' });
    await page.getByRole('button', { name: 'Comparer', exact: true }).click();
    const comparaison = page.locator('.changements');
    await expect(comparaison).toContainText('Atteint : Cicatrisation complète de la plaie');
    await expect(comparaison).toContainText('Cessé : Prévenir les chutes à domicile');
    await expect(comparaison).toContainText('Motif de cessation — avant : (vide); après : Hébergement en CHSLD');
  });

  test('n’offre que les types permis et ciblés, dit pourquoi les autres ne le sont pas (critères 4.1 et 4.9)',
    async ({ page }) => {
      await ouvrir(page, 'intervenant');
      await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
      await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
      const nonProposes = page.locator('.non-proposes');
      await expect(nonProposes).toContainText('Plan d\'intervention (PI) : réservé par l\'établissement à d\'autres '
        + 'champs d\'exercice');
      await expect(nonProposes).toContainText('contexte d\'intervention hors de : DOMICILE');
      await expect(page.getByLabel('Type de plan').locator('option', { hasText: 'Plan d\'intervention (PI)' }))
        .toHaveCount(0);
      await verifierLEtat(page, 'Plans — types non proposés expliqués');

      await page.getByLabel('Contexte d\'intervention (facultatif)').selectOption({ label: 'Visite à domicile' });
      await expect(nonProposes).not.toContainText('interdisciplinaire');
      await expect(page.getByLabel('Type de plan').locator('option',
        { hasText: 'Plan d\'intervention interdisciplinaire (PII)' })).toHaveCount(1);
      await verifierLEtat(page, 'Plans — contexte déclaré');
    });

  test('un refus de champ d’exercice se lit sous le formulaire, qui garde la saisie', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
    await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
    await page.getByLabel('Type de plan').selectOption({ label: 'Plan thérapeutique infirmier (PTI)' });
    // Le type réservé n'est pas proposé : la doublure rejoue le refus que le serveur oppose à qui l'enverrait.
    await page.evaluate(() => {
      const liste = document.querySelector<HTMLSelectElement>('#plan-type')!;
      const option = document.createElement('option');
      option.value = '00000077-0000-4000-8000-000000000003';
      option.textContent = 'PI (envoyé malgré tout)';
      liste.append(option);
      liste.value = option.value;
      liste.dispatchEvent(new Event('change'));
    });
    await page.getByLabel('Titre du plan').fill('PI — retour à domicile');
    await page.getByLabel('Problématique').fill('Isolement');
    await page.getByLabel('Objectif', { exact: true }).fill('Briser l’isolement');
    await page.getByLabel('Moyens et interventions').fill('Visites d’amitié');
    await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(page.locator('form [role="alert"]')).toContainText('ne vous permet pas de rédiger ce type de plan');
    await expect(page.getByLabel('Titre du plan')).toHaveValue('PI — retour à domicile');
    await verifierLEtat(page, 'Plans — refus de champ d’exercice en clair', 24);
  });

  test('le pilotage cible un type de plan; un code inconnu est refusé en clair', async ({ page }) => {
    // Depuis US-579, le ciblage des types de plan est rangé au paramétrage de l'administration.
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/parametrage/types-de-plan');
    const ciblage = page.getByRole('region', { name: 'Ciblage des types de plan' });
    await expect(ciblage).toContainText('Contextes d’intervention : Visite à domicile');
    await expect(ciblage).toContainText('Proposé à tous.');
    await verifierLEtat(page, 'Plans — ciblage des types');

    await ciblage.getByLabel('Type de plan', { exact: true }).selectOption({ label: 'Plan thérapeutique infirmier (PTI)' });
    await ciblage.getByRole('checkbox', { name: 'Infirmière ou infirmier' }).check();
    await ciblage.getByRole('checkbox', { name: 'Téléconsultation' }).check();
    await verifierLEtat(page, 'Plans — ciblage en saisie');
    await ciblage.getByRole('button', { name: 'Enregistrer le ciblage' }).click();
    await expect(ciblage.getByRole('list', { name: 'Ciblage de chaque type de plan' }))
      .toContainText('Professions : Infirmière ou infirmier · Contextes d’intervention : Téléconsultation');

    await page.route('**/api/plans-d-intervention/ciblages/*', async (route) => {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier',
        status: 422, detail: 'Valeur(s) inconnue(s) de l\'établissement pour « professions » : PLOMBIER.' } });
    });
    await ciblage.getByRole('button', { name: 'Enregistrer le ciblage' }).click();
    await expect(ciblage.getByRole('alert')).toContainText('PLOMBIER');
    await verifierLEtat(page, 'Plans — ciblage refusé', 24);
  });

  test('le pilotage lit sans ouvrir ni réviser', async ({ page }) => {
    await ouvrir(page, 'pilote');
    await lireLePti(page);
    await expect(page.getByRole('button', { name: 'Ouvrir un plan' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Réviser le plan' })).toHaveCount(0);
  });
});
