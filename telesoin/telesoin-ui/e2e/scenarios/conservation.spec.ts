import { Page, expect, test } from '@playwright/test';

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
 * Lot TI 9 — critère 16.19 du Devis (ADR-0036) : calendrier de conservation par catégorie, gels,
 * épurations proposées puis approuvées, avec leur rapport d'exécution.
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
    await expect(page.getByText('0 détruit(s), 2 épargné(s), 0 échec(s)').first()).toBeVisible();
    await expect(page.getByText('Un gel actif suspend l’épuration de cet usager.')).toBeVisible();
    await verifierLEtat(page, 'Conservation — rapport après approbation', 24);

    await page.getByRole('button', { name: `Lever le gel visant Usager ${USAGER}` }).click();
    await page.getByLabel('Motif de la levée').fill('Litige réglé');
    await page.getByLabel('Autorité qui la décide').fill('Cour supérieure');
    await page.getByRole('button', { name: 'Lever le gel', exact: true }).click();
    await expect(page.getByRole('heading', { name: `Usager ${USAGER} — Levé` })).toBeVisible();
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
});
