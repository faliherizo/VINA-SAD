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
 * Lot D2 — critères 4.1, 4.6 et 4.7 du Devis (ADR-0039) : règles de consignation par champ d'exercice,
 * champs reconnus aux comptes, types de note permis, note tardive, addenda, rectification au motif réglé
 * par type, correction d'une fiche de formulaire par ajout.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni
 * recouvrement, aux quatre largeurs de référence; cibles d'au moins 44 px à l'écran d'administration, de
 * 24 px au dossier (dont les boutons compacts suivent la règle du dossier).
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const DOSSIER = '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires';

const NOTE = {
  identifiant: 'no000000-0000-4000-8000-000000000001',
  type: '0000000a-0000-4000-8000-000000000001',
  libelleType: 'Appel téléphonique',
  resume: 'Appel de suivi hebdomadaire',
  dureeMinutes: 12,
  alerteLiee: null,
  noteRectifiee: null,
  motifRectification: null,
  auteur: 'inf.tremblay',
  realiseeA: '2026-11-15T14:00:00Z',
  consigneeA: '2026-11-17T14:00:00Z',
  tardive: true,
  delaiDeConsignationMinutes: 2880,
  motifDeCorrectionExige: false,
  addenda: [{ identifiant: 'ad-1', texte: 'Résultat de laboratoire reçu : normal.', auteur: 'inf.lavoie',
    consigneA: '2026-11-17T16:00:00Z' }],
};

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string, options = {}): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page, options);
  await page.goto(chemin);
}

test.describe('Règles de consignation (critères 4.1 et 4.7)', () => {
  test('relit, définit une règle de formulaire, et administre les champs d’un compte', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'administration', '/regles-de-consignation');
    await expect(page.getByRole('heading', { name: 'Règles de consignation', level: 1 })).toBeVisible();
    const regles = page.getByRole('list', { name: 'Règles définies' });
    await expect(regles).toContainText('Visite à domicile');
    await expect(regles).toContainText('motif de correction facultatif');
    await verifierLEtat(page, 'Règles de consignation — lecture');

    await page.getByLabel('Type d\'information').selectOption('FICHE_DE_FORMULAIRE');
    await page.locator('#reference-de-la-regle').selectOption({ label: 'Grille retirée depuis la lecture' });
    await page.getByRole('checkbox', { name: 'Infirmière ou infirmier' }).check();
    await page.getByRole('button', { name: 'Enregistrer la règle' }).click();
    // Lot D3 (ADR-0056) : le code est vérifié contre le catalogue; le refus se lit sous le formulaire.
    await expect(page.locator('.formulaire [role="alert"]')).toContainText('n\'existe pas au catalogue');
    await verifierLEtat(page, 'Règles de consignation — formulaire refusé, refus en clair', 24);

    await page.locator('#reference-de-la-regle').selectOption({ label: 'Grille de risque de chute' });
    await verifierLEtat(page, 'Règles de consignation — définition d’un formulaire', 24);
    await page.getByRole('button', { name: 'Enregistrer la règle' }).click();
    await expect(regles).toContainText('Grille de risque de chute');

    await page.getByLabel('Type d\'information').selectOption('TYPE_DE_PLAN');
    await page.getByLabel('Type de plan d’intervention', { exact: true })
      .selectOption({ label: 'Plan thérapeutique infirmier (PTI)' });
    await page.getByRole('checkbox', { name: 'Infirmière ou infirmier' }).check();
    await verifierLEtat(page, 'Règles de consignation — définition d’un type de plan', 24);
    await page.getByRole('button', { name: 'Enregistrer la règle' }).click();
    await expect(regles).toContainText('Plan thérapeutique infirmier (PTI)');

    await page.getByLabel('Type d\'information').selectOption('PARAMETRE_DE_MESURE');
    await page.getByLabel('Paramètre mesuré', { exact: true }).selectOption({ label: 'Glycémie capillaire' });
    await page.getByRole('button', { name: 'Enregistrer la règle' }).click();
    await expect(regles).toContainText('Glycémie capillaire');
    await verifierLEtat(page, 'Règles de consignation — plan et paramètre réglés', 24);

    await page.getByLabel('Identifiant du compte').fill('inconnu.essai');
    await page.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByText('Compte introuvable dans cet établissement.').first()).toBeVisible();
    await verifierLEtat(page, 'Règles de consignation — compte introuvable', 24);

    await page.getByLabel('Identifiant du compte').fill('inf.tremblay');
    await page.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByRole('list', { name: 'Champs de inf.tremblay', exact: true })).toContainText('Infirmière ou infirmier');
    await page.getByLabel('Champ à reconnaître').selectOption({ label: 'Travailleuse ou travailleur social' });
    await page.getByRole('button', { name: 'Reconnaître ce champ' }).click();
    await expect(page.getByRole('list', { name: 'Registre des champs de inf.tremblay' }))
      .toContainText('Attribué : Travailleuse ou travailleur social');
    await verifierLEtat(page, 'Règles de consignation — champs d’un compte', 24);

    await page.getByRole('button', { name: 'Retirer le champ Infirmière ou infirmier à inf.tremblay' }).click();
    await expect(page.getByRole('list', { name: 'Registre des champs de inf.tremblay' }))
      .toContainText('Retiré : Infirmière ou infirmier');
  });
});

test.describe('Notes et fiches au dossier (critères 4.1, 4.6 et 4.7)', () => {
  test('types permis, note tardive en mots, addenda sous la note, rectification au motif facultatif', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', DOSSIER, {
      notes: { elements: [NOTE], numeroPage: 0, taillePage: 25, total: 1 },
      typesPermis: [{ identifiant: '0000000a-0000-4000-8000-000000000001', code: 'APPEL_TELEPHONIQUE',
        libelle: 'Appel téléphonique', motifDeCorrectionExige: false }],
    });
    const bloc = page.getByRole('region', { name: 'Interventions réalisées' });
    await expect(bloc.getByRole('combobox', { name: /^Nature/ }).locator('option')).toHaveText(['Appel téléphonique']);
    await expect(bloc.getByText('Note tardive')).toBeVisible();
    await expect(bloc).toContainText('2 jours après');
    await expect(bloc.getByRole('list', { name: 'Addenda de la note' })).toContainText('Résultat de laboratoire reçu');
    await verifierLEtat(page, 'Dossier — note tardive et addenda', 24);

    let addenda: unknown = null;
    await page.route('**/api/interventions/*/addenda', async (route) => {
      addenda = route.request().postDataJSON();
      await route.fulfill({ status: 201, json: { identifiant: 'ad-2', message: 'Addenda consigné.' } });
    });
    await bloc.getByRole('button', { name: /Ajouter un addenda/ }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter un addenda' });
    await expect(dialogue.getByRole('button', { name: 'Ajouter l’addenda' })).toBeDisabled();
    await verifierLEtat(page, 'Dossier — addenda, texte manquant', 24);
    await dialogue.getByRole('textbox', { name: 'Texte de l’addenda' }).fill('Fille rappelée : tout va bien.');
    await dialogue.getByRole('button', { name: 'Ajouter l’addenda' }).click();
    await expect(dialogue).toBeHidden();
    expect(addenda).toEqual({ texte: 'Fille rappelée : tout va bien.' });

    let rectification: unknown = null;
    await page.route('**/api/interventions/*/rectification', async (route) => {
      rectification = route.request().postDataJSON();
      await route.fulfill({ status: 201, json: { identifiant: 'n-2', message: 'Rectification consignée.' } });
    });
    await bloc.getByRole('button', { name: /Rectifier/ }).click();
    const rectifier = page.getByRole('dialog', { name: 'Rectifier la note' });
    const motif = rectifier.getByRole('textbox', { name: /Motif de la rectification \(facultatif\)/ });
    await expect(motif).not.toHaveAttribute('required', '');
    await rectifier.getByRole('textbox', { name: 'Texte rectifié' }).fill('Appel de suivi : dyspnée signalée');
    await verifierLEtat(page, 'Dossier — rectification à motif facultatif', 24);
    await rectifier.getByRole('button', { name: 'Rectifier', exact: true }).click();
    await expect(rectifier).toBeHidden();
    expect(rectification).toEqual({ resume: 'Appel de suivi : dyspnée signalée', motif: null });
  });

  test('aucun type permis : la liste est vide et le dit', async ({ page }) => {
    await ouvrir(page, 'intervenant', DOSSIER, { typesPermis: [] });
    await expect(page.getByText('Aucun type de note ne vous est permis')).toBeVisible();
    await verifierLEtat(page, 'Dossier — aucun type de note permis', 24);
  });

  test('corrige une fiche par une fiche nouvelle, motif exigé, l’originale lisible', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', DOSSIER);
    const formulaires = page.getByRole('region', { name: 'Formulaires cliniques' });
    // Une fiche remplie par la saisie directe de la doublure, puis relue.
    await page.evaluate(async () => {
      await fetch('/api/formulaires/GRILLE-CHUTE/usagers/44444444-4444-4444-8444-444444444444', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ reponses: { CHUTE: 'NON' } }),
      });
    });
    await page.reload();
    await formulaires.getByRole('button', { name: /Corriger la fiche Grille de risque de chute/ }).click();
    await expect(formulaires.getByText('Motif de la correction (obligatoire)')).toBeVisible();
    await verifierLEtat(page, 'Dossier — correction d’une fiche ouverte', 24);

    await formulaires.getByRole('button', { name: 'Enregistrer la correction' }).click();
    await expect(page.getByText('Le motif de la correction est obligatoire pour ce formulaire.')).toBeAttached();
    await verifierLEtat(page, 'Dossier — correction sans motif', 24);

    await formulaires.getByLabel(/Motif de la correction/).fill('Chute rapportée par la fille');
    await formulaires.getByRole('button', { name: 'Enregistrer la correction' }).click();
    await expect(formulaires.getByText('Corrigée par une fiche plus récente')).toBeVisible();
    await expect(formulaires.getByText(/Corrige une fiche antérieure, qui demeure lisible. Motif :/)).toBeVisible();
    await verifierLEtat(page, 'Dossier — fiche corrigée, originale lisible', 24);
  });
});
