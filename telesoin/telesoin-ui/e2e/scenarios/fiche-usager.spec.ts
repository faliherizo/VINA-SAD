import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { USAGER_DE_LA_FICHE } from '../librairie/fiche-usager-simulee';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot B1 — critères 3.2 à 3.5 du Devis (ADR-0026) : fiche synthèse unique, recherche multicritère,
 * historique de la fiche avec valeurs avant et après, consignes de sécurité mises en évidence sur la
 * fiche et sur les dossiers.
 *
 * <p>Chaque écran est éprouvé dans chacun de ses états (lecture, formulaire ouvert, retrait ouvert,
 * recherche dépliée) : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni
 * recouvrement, cibles d'au moins 44 px, aux quatre largeurs de référence.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const FICHE = `/usagers/${USAGER_DE_LA_FICHE}/fiche`;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

/**
 * @param cibleMinimale 44 px sur les écrans de ce lot; le dossier de santé, écran existant aux boutons
 *                      compacts (32 px), garde le minimum AA de 24 px que vérifient ses propres scénarios.
 */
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

test.describe('Fiche synthèse (critère 3.2)', () => {
  test('regroupe identité, coordonnées, adresses, personnes-ressources, préférences, langue, identifiants, allergies', async ({ page }) => {
    await ouvrir(page, 'intervenant', FICHE);

    await expect(page.getByRole('heading', { level: 1, name: 'Boucher, Sophie' })).toBeVisible();
    // Depuis US-570 (Q-E05-2), le NAM est masqué par défaut; son affichage entier est un geste journalisé.
    await expect(page.getByText('BOUS •••• 2012')).toBeVisible();
    await expect(page.getByText('BOUS-7306-2012')).toHaveCount(0);
    await expect(page.getByText('D-2026-0173')).toBeVisible();
    await expect(page.getByText('Français')).toBeVisible();
    await expect(page.getByText('Lieu de prestation')).toBeVisible();
    // Dans la fiche SAD : le bloc « Accès au portail » (US-642) nomme aussi la proche aidante liée.
    await expect(page.getByLabel('Fiche SAD').getByText('Julie Boucher')).toBeVisible();
    await expect(page.getByText('ICLSC-0173')).toBeVisible();
    // Les allergies et les problèmes de santé ne vivent plus qu'à l'onglet Santé (US-570, une seule source).
    await expect(page.getByRole('heading', { name: 'Allergies et problèmes de santé' })).toHaveCount(0);
    await verifierLEtat(page, 'Fiche de l’usager');
  });

  test('se modifie dans le flux de la page, et une adresse ajoutée entre à l’historique', async ({ page }) => {
    await ouvrir(page, 'intervenant', FICHE);
    await page.getByRole('button', { name: 'Modifier la fiche' }).click();
    await expect(page.getByLabel('Numéro de dossier')).toHaveValue('D-2026-0173');
    await verifierLEtat(page, 'Fiche de l’usager — modification');

    await page.getByLabel('Municipalité').first().fill('Percé');
    await page.getByRole('button', { name: 'Enregistrer la fiche' }).click();
    await expect(page.getByText('Fiche enregistrée.').first()).toBeVisible();
    await expect(page.getByText(/12, rue de la Mer, app\. 3, Percé/)).toBeVisible();

    await page.getByRole('link', { name: 'Historique de la fiche' }).click();
    await expect(page.getByRole('heading', { name: /Version 2/ })).toBeVisible();
    await expect(page.getByRole('cell', { name: '12, rue de la Mer, Percé' })).toBeVisible();
  });

  test('l’inscription tient la fiche sans lire le dossier de santé', async ({ page }) => {
    await ouvrir(page, 'inscription', FICHE);
    await expect(page.getByRole('button', { name: 'Modifier la fiche' })).toBeVisible();
    // Depuis US-570, la fiche ne porte plus le volet de santé : rien n'y est à taire, l'onglet Santé ne lui est pas offert.
    await expect(page.getByRole('heading', { name: 'Allergies et problèmes de santé' })).toHaveCount(0);
    await expect(page.getByRole('navigation', { name: 'Sections du dossier' })
      .getByRole('link', { name: 'Santé', exact: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Ajouter une consigne' })).toHaveCount(0);
  });
});

test.describe('Historique de la fiche (critère 3.4)', () => {
  test('dit qui, quand, et chaque champ avant et après', async ({ page }) => {
    await ouvrir(page, 'pilote', `${FICHE}/historique`);
    await expect(page.getByRole('heading', { name: /Version 1/ })).toBeVisible();
    await expect(page.getByText('par agent.inscription')).toBeVisible();
    await expect(page.getByRole('columnheader', { name: 'Avant' })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'D-2026-0173' })).toBeVisible();
    await verifierLEtat(page, 'Historique de la fiche');
  });
});

test.describe('Recherche multicritère (critère 3.3)', () => {
  test('cherche par critères distincts et mène à la fiche', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/registre-usagers');
    await page.getByRole('button', { name: 'Recherche détaillée' }).click();
    await expect(page.getByLabel('Identifiant source')).toBeVisible();
    await verifierLEtat(page, 'Usagers — recherche détaillée');

    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(page.getByText('Précisez au moins un critère.')).toBeVisible();

    await page.getByLabel('Numéro de dossier').fill('d-2026-0173');
    await page.getByLabel('Adresse', { exact: true }).fill('Gaspé');
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(page.getByText('1 usager(s) trouvé(s).')).toBeVisible();
    await verifierLEtat(page, 'Usagers — résultats de la recherche détaillée');

    await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('link', { name: 'Boucher, Sophie' }).click();
    await expect(page).toHaveURL(new RegExp(`${FICHE}$`));
  });

  test('dit quand aucun usager ne répond', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/registre-usagers');
    await page.getByRole('button', { name: 'Recherche détaillée' }).click();
    await page.getByLabel('Nom', { exact: true }).fill('zzz');
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(page.getByText('Aucun usager ne répond à tous ces critères.')).toBeVisible();
  });
});

test.describe('Consignes de sécurité (critère 3.5)', () => {
  test('mises en évidence en tête de la fiche et du dossier de santé', async ({ page }) => {
    await ouvrir(page, 'intervenant', FICHE);
    const bandeau = page.getByRole('region', { name: /consignes de sécurité en vigueur/ });
    await expect(bandeau).toContainText('Intervention à deux');
    await expect(bandeau).toContainText('Chien non attaché');

    await page.goto(`/usagers/${USAGER_DE_LA_FICHE}/sante`);
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ })).toContainText('Intervention à deux');
    await verifierLEtat(page, 'Dossier de santé — consignes en vigueur', 24);
  });

  test('se donne, puis se retire avec un motif et reste lisible', async ({ page }) => {
    await ouvrir(page, 'intervenant', FICHE);
    await page.getByRole('button', { name: 'Ajouter une consigne' }).click();
    await verifierLEtat(page, 'Fiche — consigne en saisie');
    await page.getByLabel('Catégorie').selectOption({ label: 'Risque au domicile' });
    await page.getByLabel('Consigne', { exact: true }).fill('Escalier extérieur sans rampe');
    await page.getByRole('button', { name: 'Enregistrer la consigne' }).click();
    await expect(page.getByText('Consigne de sécurité enregistrée.').first()).toBeVisible();
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ }))
      .toContainText('Escalier extérieur sans rampe');
    // Le message de confirmation appartient à la coquille, éprouvée par ses propres scénarios.
    await page.getByRole('button', { name: 'Fermer le message' }).click();

    await page.getByRole('button', { name: /Retirer la consigne « Chien non attaché/ }).click();
    await verifierLEtat(page, 'Fiche — retrait en saisie');
    await page.getByLabel('Motif du retrait').fill('Chien donné');
    await page.getByRole('button', { name: 'Confirmer le retrait' }).click();
    await expect(page.getByText('Consigne de sécurité retirée.').first()).toBeVisible();
    await expect(page.getByText(/Retirée par inf\.tremblay .* : Chien donné/)).toBeVisible();
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ }))
      .not.toContainText('Chien non attaché');
  });
});

test.describe('Heures autorisées CES/AAD au dossier (addenda 1, Q27 et Q37; ADR-0174)', () => {
  const CARTE = 'Heures autorisées en allocation directe (CES/AAD)';

  test('se lisent, s’inscrivent et se remplacent dans le flux, sans heure effectuée, aux quatre largeurs', async ({ page }) => {
    await ouvrir(page, 'intervenant', FICHE);
    const carte = page.getByRole('region', { name: CARTE });
    await expect(carte).toContainText('10 h par semaine — Aide à domicile');
    await expect(carte).toContainText('ni importées ni versées à I-CLSC');
    await expect(carte.getByLabel(/ffectu/)).toHaveCount(0);
    await verifierLEtat(page, 'Fiche — heures autorisées');

    await carte.getByRole('button', { name: 'Inscrire des heures autorisées' }).click();
    await carte.getByRole('button', { name: 'Enregistrer les heures autorisées' }).click();
    await expect(carte.getByRole('alert')).toContainText("Indiquez le nombre d'heures");
    await verifierLEtat(page, 'Fiche — heures autorisées en saisie, incomplète');
    await carte.getByRole('button', { name: 'Annuler' }).click();

    await carte.getByRole('button', { name: "Remplacer l'autorisation de 10 h par semaine (Aide à domicile)" }).click();
    await expect(carte.getByLabel("Nombre d'heures")).toHaveValue('10');
    await carte.getByLabel("Nombre d'heures").fill('15');
    await carte.getByLabel('Valide du').fill('2026-11-15');
    await carte.getByLabel('Décision rendue le').fill('2026-11-10');
    await verifierLEtat(page, 'Fiche — remplacement en saisie');
    await carte.getByRole('button', { name: 'Enregistrer les heures autorisées' }).click();
    await expect(page.getByText('Heures autorisées inscrites : 15 h par semaine — Aide à domicile.').first()).toBeVisible();
    await page.getByRole('button', { name: 'Fermer le message' }).click();
    const historique = carte.getByRole('list', { name: 'Historique des heures autorisées' });
    await expect(historique.getByRole('listitem').last()).toContainText('Remplacée par une décision plus récente');
    await verifierLEtat(page, 'Fiche — heures autorisées remplacées');
  });
});
