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
 * US-562 — addenda no 1, réponse 18 (critères 4.2 et 8.2, ADR-0178) : au PSI, l'équipe nomme des partenaires externes
 * et leur ouvre le plan en lecture seule, borné par une date de fin; au portail, le partenaire le lit sans pouvoir
 * l'écrire, ses éléments seulement.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, aux
 * quatre largeurs de référence, cibles d'au moins 24 px.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const CARTE = 'Partenaires externes du plan';
const PORTAIL = 'Plans partagés, en lecture seule';

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

async function ouvrirUnPsi(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Voir les plans de Boucher, Sophie' }).click();
  await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
  await page.getByLabel('Type de plan').selectOption({ label: 'Plan de services individualisé (PSI)' });
  await page.getByLabel('Titre du plan').fill('PSI — maintien à domicile');
  await page.getByLabel('Problématique').fill('Perte d’autonomie pour l’hygiène');
  await page.getByLabel('Objectif', { exact: true }).fill('Hygiène assurée deux fois par semaine');
  await page.getByLabel('Moyens et interventions').fill('Aide au bain');
  await page.getByLabel('Ajouter : sorte de responsable').selectOption({ label: 'Partenaire (hors établissement)' });
  await page.getByLabel('Nom du partenaire').fill('EÉSAD de la Côte');
  await page.getByRole('button', { name: 'Ajouter le responsable à l’élément 1' }).click();
  await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
}

test.describe('Partenaires du PSI et plans partagés au portail (addenda 1, Q18; ADR-0178)', () => {
  test('l’équipe nomme un partenaire, lui ouvre le plan, puis retire l’accès, aux quatre largeurs', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/plans-d-intervention');
    await ouvrirUnPsi(page);
    const carte = page.getByRole('region', { name: CARTE });
    await expect(carte).toContainText('Aucun partenaire externe n’est nommé à ce plan.');
    await verifierLEtat(page, 'Partenaires du plan — aucun nommé');

    await carte.getByLabel('Partenaire du répertoire').selectOption({ label: 'Résidence du Phare · Résidence privée pour aînés (RPA)' });
    await carte.getByLabel('Rôle au plan').fill('Hébergement et repas');
    await carte.getByRole('button', { name: 'Nommer au plan' }).click();
    await expect(carte).toContainText('Rôle au plan : Hébergement et repas');
    await expect(carte.getByRole('option', { name: 'Le plan complet (non permis à son type)' })).toBeDisabled();
    await verifierLEtat(page, 'Partenaires du plan — nommé, plan complet non permis');

    await carte.getByLabel('Dernier jour de l’accès').fill('2027-03-01');
    await carte.getByRole('button', { name: 'Ouvrir en lecture seule' }).click();
    await expect(carte.getByText('En vigueur', { exact: true })).toBeVisible();
    await verifierLEtat(page, 'Partenaires du plan — accès en vigueur');

    await carte.getByLabel('Motif du retrait').first().fill('Service terminé');
    await carte.getByRole('button', { name: 'Retirer l’accès de Résidence du Phare' }).click();
    await expect(carte).toContainText('Service terminé');
    await verifierLEtat(page, 'Partenaires du plan — accès retiré');
  });

  test('le partenaire lit le plan en lecture seule, sans rien pouvoir y écrire', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    const portail = page.getByRole('region', { name: PORTAIL });
    await expect(portail).toContainText('PSI — maintien à domicile');
    await verifierLEtat(page, 'Plans partagés — liste');

    await portail.getByRole('button', { name: 'Lire le plan « PSI — maintien à domicile »' }).click();
    await expect(portail).toContainText('Hygiène assurée deux fois par semaine');
    await expect(portail).not.toContainText('Repas livrés cinq jours par semaine');
    await expect(portail.locator('input, textarea, select')).toHaveCount(0);
    await verifierLEtat(page, 'Plans partagés — plan lu');
  });
});
