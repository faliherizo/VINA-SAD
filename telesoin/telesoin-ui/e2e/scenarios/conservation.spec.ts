import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { DOSSIER_ARCHIVE, PIECES_ECHUES, reglerLArchivage } from '../librairie/conservation-simulee';
import archivage from '../donnees/conservation-archivage.json' with { type: 'json' };
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot TI 9 — critère 16.19 du Devis (ADR-0036) : calendrier de conservation par catégorie, gels,
 * épurations proposées puis approuvées, avec leur rapport d'exécution. Critère 16.19, suite (ADR-0091, US-442) :
 * une catégorie des pièces jointes vise une catégorie documentaire; seules ces pièces s'effacent, et le rapport
 * nomme chacune. Archivage (ADR-0092, US-443) : la version du dossier dit « archiver »; les dossiers archivés se
 * listent et leur paquet se télécharge. Critères 3.7 et 3.8 (ADR-0138, US-528, US-529; cas
 * `conservation-par-categorie-et-archivage.cas.md`, données `donnees/conservation-archivage.json`) : la règle fixée
 * d'une catégorie de pièces l'emporte sur celle du dossier; la durée et le lieu d'archivage se lisent, et leur absence
 * refuse l'archivage.
 *
 * <p>Chaque état est éprouvé — calendrier sans durée fixée, formulaire de version ouvert puis en
 * erreur, gel posé, proposition affichée, rapport après approbation, refus — par axe-core
 * (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement, cibles d'au moins 44 px, aux
 * quatre largeurs de référence.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const USAGER = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  await page.goto('/conservation');
  await expect(page.getByRole('heading', { name: 'Calendrier de conservation' })).toBeVisible();
}

/* Les messages de l'application se lisent dans leur région, puis se ferment : ils ne masquent rien au geste suivant. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('region', { name: 'Messages' }).getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

/* Les avis d'erreur de l'application (Notifications) gardent leurs boutons compacts de 32 px, au-dessus
   du seuil WCAG 2.2 AA (24 px); les cibles de l'écran, elles, sont vérifiées à 44 px à part. */
async function verifierLesCiblesDeLEcran(page: Page): Promise<void> {
  const petites = await page.locator('ts-conservation').evaluate((ecran) =>
    Array.from(ecran.querySelectorAll('button, input, select, textarea, summary'))
      .map((cible) => ({ cible: cible.outerHTML.slice(0, 60), hauteur: cible.getBoundingClientRect().height }))
      .filter(({ hauteur }) => hauteur > 0 && hauteur < 44));
  expect(petites, 'cibles de l’écran sous 44 px').toEqual([]);
}

test.describe('Conservation et épuration (critère 16.19)', () => {
  test('sans durée fixée rien n’est détruit; une version se consigne après correction', async ({ page }) => {
    await ouvrir(page);
    const dossier = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Dossier de l’usager' }) });
    await expect(dossier).toContainText('Durée à fixer par l’établissement : rien n’est détruit');
    await verifierLEtat(page, 'Conservation — calendrier à fixer');

    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Dossier de l’usager' }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('120');
    await page.getByLabel('Point de départ').selectOption({ label: 'La fin du dernier épisode de suivi' });
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez la référence de l’approbation du calendrier.' })).toBeVisible();
    await verifierLEtat(page, 'Conservation — version en erreur');

    await page.getByLabel('Référence de l’approbation du calendrier').fill('Calendrier 2026, règle 4.2');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(dossier).toContainText('Version 1 en vigueur');
    await expect(dossier).toContainText('Épurable 120 mois après la fin du dernier épisode de suivi');

    // Le journal ne descend pas sous 12 mois : le serveur refuse et dit pourquoi.
    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Journal d’utilisation' }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('6');
    await page.getByLabel('Référence de l’approbation du calendrier').fill('Règle 9.1');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByText(/au moins 12 mois/).first()).toBeVisible();
    await verifierLEtat(page, 'Conservation — refus du serveur affiché', 24);
    await verifierLesCiblesDeLEcran(page);
  });

  test('pose puis lève un gel; l’approbation épargne ce qui est gelé et laisse son rapport', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: 'Poser un gel' }).click();
    await page.getByLabel('Identifiant de l’usager').fill(USAGER);
    await page.getByLabel('Motif du gel').fill('Litige en cours');
    await page.getByLabel('Autorité qui l’ordonne').fill('Cour supérieure, dossier 200-17-000123-264');
    await page.getByRole('button', { name: 'Poser le gel' }).click();
    await expect(page.getByRole('heading', { name: `Usager ${USAGER} — Actif` })).toBeVisible();
    await verifierLEtat(page, 'Conservation — gel posé', 24);

    await page.getByRole('button', { name: 'Voir le détail de l’épuration proposée par ordonnanceur' }).click();
    await expect(page.getByRole('heading', { name: 'Ce qui est échu' })).toBeVisible();
    await expect(page.getByText(/détruit aussitôt, de façon définitive/)).toBeVisible();
    await verifierLEtat(page, 'Conservation — proposition affichée', 24);
    await verifierLesCiblesDeLEcran(page);

    await page.getByRole('button', { name: 'Approuver et détruire' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Je comprends que cette destruction est irréversible' })).toBeVisible();
    await page.getByRole('checkbox', { name: 'Je comprends que cette destruction est irréversible.' }).check();
    await page.getByRole('button', { name: 'Approuver et détruire' }).click();
    await expect(page.getByRole('heading', { name: 'Rapport d’exécution' })).toBeVisible();
    await expect(page.getByText('0 détruit(s), 3 épargné(s), 0 échec(s)').first()).toBeVisible();
    await expect(page.getByText('Un gel actif suspend l’épuration de cet usager.')).toBeVisible();
    await verifierLEtat(page, 'Conservation — rapport après approbation', 24);

    await page.getByRole('button', { name: `Lever le gel visant Usager ${USAGER}` }).click();
    await page.getByLabel('Motif de la levée').fill('Litige réglé');
    await page.getByLabel('Autorité qui la décide').fill('Cour supérieure');
    await page.getByRole('button', { name: 'Lever le gel', exact: true }).click();
    await expect(page.getByRole('heading', { name: `Usager ${USAGER} — Levé` })).toBeVisible();
  });

  test('les pièces jointes d’une catégorie documentaire : seules elles s’effacent, et le rapport nomme chacune', async ({ page }) => {
    await ouvrir(page);
    const photos = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Photos cliniques' }) });
    await expect(photos).toContainText('catégorie de pièce jointe « PHOTO_CLINIQUE »');
    await expect(photos).toContainText('Durée à fixer par l’établissement : rien n’est détruit');

    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Photos cliniques', exact: true }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('24');
    await page.getByLabel('Point de départ').selectOption({ label: 'Dépôt de la pièce jointe' });
    await page.getByLabel('Référence de l’approbation du calendrier').fill('Calendrier 2026, règle 300-04');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('consignée');
    await fermerLesMessages(page);
    await expect(photos).toContainText('Pièces « PHOTO_CLINIQUE » épurables 24 mois après leur dépôt');
    await expect(photos).toContainText('le reste du dossier n’est pas touché');
    await verifierLEtat(page, 'Conservation — règle des pièces jointes', 24);

    await page.getByRole('button', { name: 'Voir le détail de l’épuration proposée par ordonnanceur' }).click();
    await expect(page.getByText(/Pièces déposées avant le 2024-11-19 · 2 pièce\(s\)/)).toBeVisible();
    await expect(page.getByText(/le reste du dossier demeure/)).toBeVisible();
    await verifierLEtat(page, 'Conservation — pièces jointes proposées', 24);

    await page.getByRole('checkbox', { name: 'Je comprends que cette destruction est irréversible.' }).check();
    await page.getByRole('button', { name: 'Approuver et détruire', exact: true }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('Épuration approuvée et exécutée');
    await fermerLesMessages(page);
    await expect(page.getByText('3 détruit(s), 0 épargné(s), 0 échec(s)').first()).toBeVisible();
    await expect(page.getByText('Éléments effacés (2) :')).toBeVisible();
    for (const piece of PIECES_ECHUES) {
      await expect(page.getByText(`Pièce jointe ${piece}`)).toBeVisible();
    }
    await verifierLEtat(page, 'Conservation — pièces jointes effacées au rapport', 24);
    await verifierLesCiblesDeLEcran(page);
  });

  test('refuse une épuration avec son motif : rien n’est détruit', async ({ page }) => {
    await ouvrir(page);
    await page.getByRole('button', { name: 'Voir le détail de l’épuration proposée par ordonnanceur' }).click();
    await page.getByRole('button', { name: 'Refuser l’épuration' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez le motif du refus.' })).toBeVisible();
    await page.getByLabel('Motif de la décision (obligatoire pour refuser)').fill('Demande d’accès en cours');
    await page.getByRole('button', { name: 'Refuser l’épuration' }).click();
    await expect(page.getByText(/Refusée par admin\.capitale/)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Approuver et détruire' })).toHaveCount(0);
    await verifierLEtat(page, 'Conservation — épuration refusée', 24);
    await verifierLesCiblesDeLEcran(page);
  });
  test('ADR-0092 : le dossier s’archive à l’échéance; les dossiers archivés se listent et leur paquet se télécharge', async ({ page }) => {
    await ouvrir(page);
    const dossier = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Dossier de l’usager' }) });
    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Dossier de l’usager', exact: true }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('120');
    await page.getByLabel('Point de départ').selectOption({ label: 'La fin du dernier épisode de suivi' });
    await page.getByLabel('À l’échéance').selectOption({ label: 'Archiver (conservation semi-active)' });
    await verifierLEtat(page, 'Conservation — version qui archive, formulaire ouvert', 24);
    await page.getByLabel('Référence de l’approbation du calendrier').fill('Calendrier 2026, règle 4.2');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('consignée');
    await fermerLesMessages(page);
    await expect(dossier).toContainText('Archivé 120 mois après la fin du dernier épisode de suivi');
    await expect(dossier).toContainText('Archiver (conservation semi-active)');

    const archives = page.getByRole('region', { name: 'Dossiers archivés' });
    await expect(archives.getByRole('heading', { name: 'Gagnon, Robert' })).toBeVisible();
    await expect(archives).toContainText('18,0 Ko');
    await expect(archives).toContainText('non chiffré');
    await verifierLEtat(page, 'Conservation — dossiers archivés', 24);
    await verifierLesCiblesDeLEcran(page);

    const telechargement = page.waitForEvent('download');
    await archives.getByRole('button', { name: 'Télécharger le paquet d’archive de Gagnon, Robert', exact: true }).click();
    expect((await telechargement).suggestedFilename()).toBe(DOSSIER_ARCHIVE.paquet);
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('téléchargé');
    await fermerLesMessages(page);
    await verifierLEtat(page, 'Conservation — paquet téléchargé', 24);
  });

  test('ADR-0138 (3.7) : la règle fixée d’une catégorie de pièces l’emporte sur celle du dossier', async ({ page }) => {
    await ouvrir(page);
    const photos = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name: 'Photos cliniques' }) });
    await expect(photos).not.toContainText('l’emporte sur celle du dossier');
    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Photos cliniques', exact: true }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('120');
    await page.getByLabel('Point de départ').selectOption({ label: 'Dépôt de la pièce jointe' });
    await page.getByLabel('Référence de l’approbation du calendrier').fill('Calendrier 2026, règle 300-05');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('consignée');
    await fermerLesMessages(page);
    await expect(photos).toContainText('Cette règle l’emporte sur celle du dossier : un dossier n’est pas détruit tant qu’il porte une pièce de cette catégorie encore conservée.');
    await verifierLEtat(page, 'Conservation — catégorie de pièces qui l’emporte sur le dossier', 24);
    await verifierLesCiblesDeLEcran(page);
  });

  test('ADR-0138 (3.8) : durée et lieu d’archivage déclarés, inscrits à chaque archive', async ({ page }) => {
    await ouvrir(page);
    const reglages = page.getByRole('region', { name: 'Réglages d’archivage' });
    await expect(reglages).toContainText(archivage.reglagesDeclares.dureeEnClair);
    await expect(reglages).toContainText(archivage.reglagesDeclares.destination);
    await expect(reglages).toContainText('L’archivage d’un dossier inscrira cette durée et ce lieu');
    await expect(reglages.getByRole('link', { name: 'Paramètres, module « conservation »' })).toHaveAttribute('href', '/parametres');
    const archives = page.getByRole('region', { name: 'Dossiers archivés' });
    await expect(archives).toContainText(archivage.conservationDeLArchive.enClair);
    await verifierLEtat(page, 'Conservation — réglages d’archivage déclarés', 24);
    await verifierLesCiblesDeLEcran(page);
  });

  test('ADR-0138 (3.8) : sans durée ni lieu déclarés, l’écran dit ce qui manque et une règle « archiver » est refusée', async ({ page }) => {
    reglerLArchivage(page, false);
    await ouvrir(page);
    const reglages = page.getByRole('region', { name: 'Réglages d’archivage' });
    await expect(reglages).toContainText('Non déclaré');
    await expect(reglages).toContainText('L’archivage est refusé tant que ces réglages manquent');
    await verifierLEtat(page, 'Conservation — réglages d’archivage non déclarés', 24);

    await page.getByRole('button', { name: 'Consigner une nouvelle version pour Dossier de l’usager', exact: true }).click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill('120');
    await page.getByLabel('Point de départ').selectOption({ label: 'La fin du dernier épisode de suivi' });
    await page.getByLabel('À l’échéance').selectOption({ label: 'Archiver (conservation semi-active)' });
    await page.getByLabel('Référence de l’approbation du calendrier').fill('Calendrier 2026, règle 4.2');
    await page.getByRole('button', { name: 'Consigner la version' }).click();
    await expect(page.getByText(/réglages d’archivage de l’établissement sont incomplets|réglages d'archivage de l'établissement sont incomplets/).first()).toBeVisible();
    await verifierLEtat(page, 'Conservation — règle « archiver » refusée faute de réglages', 24);
    await verifierLesCiblesDeLEcran(page);
  });
});
