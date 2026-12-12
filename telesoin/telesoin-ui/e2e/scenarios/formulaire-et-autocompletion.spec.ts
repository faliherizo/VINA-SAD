import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/formulaire-et-autocompletion.json' with { type: 'json' };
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
 * US-635 (a) et (c), ADR-0239 — le formulaire « Ouvrir une tâche » de l'accueil garde une marge entre ses champs et
 * le cadre de sa carte; un usager ou un membre du personnel se choisit dès trois caractères, par la combobox partagée.
 * Cas : `formulaire-et-autocompletion.cas.md`.
 */

type Theme = 'clair' | 'sombre';

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

async function appliquerLeTheme(page: Page, theme: Theme): Promise<void> {
  await page.emulateMedia({ colorScheme: theme === 'sombre' ? 'dark' : 'light' });
  await page.evaluate((choisi) => { document.documentElement.dataset['theme'] = choisi; }, theme);
  // Les boutons passent d'un thème à l'autre par une transition de 140 ms : on contrôle les couleurs d'arrivée.
  await page.evaluate(() => Promise.all(document.getAnimations().map((animation) => animation.finished)));
}

/** Chaque état se contrôle dans les deux thèmes et aux cinq largeurs du signalement. */
async function verifierLEtat(page: Page, etat: string, cibleMinimale: number): Promise<void> {
  for (const theme of DONNEES.themes as Theme[]) {
    await appliquerLeTheme(page, theme);
    await verifierLAccessibilite(page, `${etat} — thème ${theme}`);
    for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
      await page.setViewportSize({ width: largeur, height: hauteur });
      const ecran = `${etat} — ${nom}, thème ${theme}`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran, cibleMinimale);
    }
  }
  await appliquerLeTheme(page, 'clair');
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Les marges, en pixels, d'une boîte enfant jusqu'au bord intérieur du cadre de son parent (bordure comprise). */
async function marges(parent: Locator, enfant: Locator): Promise<{ haut: number; droite: number; bas: number; gauche: number }> {
  const [cadre, boite] = await Promise.all([parent.boundingBox(), enfant.boundingBox()]);
  expect(cadre, 'le cadre est rendu').not.toBeNull();
  expect(boite, 'le contrôle est rendu').not.toBeNull();
  return {
    haut: boite!.y - cadre!.y,
    droite: cadre!.x + cadre!.width - (boite!.x + boite!.width),
    bas: cadre!.y + cadre!.height - (boite!.y + boite!.height),
    gauche: boite!.x - cadre!.x,
  };
}

async function verifierLesMarges(section: Locator, etat: string): Promise<void> {
  const conteneur = section.locator('.formulaire__champs');
  const controles = section.locator('input, button');
  const nombre = await controles.count();
  expect(nombre, 'des champs et des boutons à mesurer').toBeGreaterThan(2);
  const minimum = DONNEES.margeMinimale;
  const ecart = await marges(section, conteneur);
  // Le conteneur des champs ne touche jamais le cadre de la carte : c'était le défaut signalé.
  expect.soft(Math.min(ecart.gauche, ecart.droite, ecart.haut, ecart.bas),
    `${etat} : div.formulaire__champs collé au cadre de la section`).toBeGreaterThanOrEqual(minimum);
  for (let rang = 0; rang < nombre; rang++) {
    const controle = controles.nth(rang);
    const nom = (await controle.getAttribute('id')) || (await controle.textContent())?.trim() || `contrôle ${rang}`;
    const jusquALaSection = await marges(section, controle);
    expect.soft(Math.min(jusquALaSection.gauche, jusquALaSection.droite, jusquALaSection.haut, jusquALaSection.bas),
      `${etat} : « ${nom} » collé au cadre de la section`).toBeGreaterThanOrEqual(minimum);
  }
  // Les champs sont dans le conteneur, jamais à cheval sur son bord : ils en héritent la marge jusqu'à la carte.
  for (const champ of await conteneur.locator('input').all()) {
    const dedans = await marges(conteneur, champ);
    expect.soft(Math.min(dedans.gauche, dedans.droite, dedans.haut, dedans.bas),
      `${etat} : un champ déborde de div.formulaire__champs`).toBeGreaterThanOrEqual(0);
  }
}

test.describe('Ouvrir une tâche depuis l’accueil (US-635 a)', () => {
  test('CF-1 — les champs et le bouton gardent leur marge jusqu’au cadre, à chaque largeur et dans les deux thèmes',
    async ({ page }) => {
      test.slow();
      const { accueil } = DONNEES;
      await ouvrir(page, accueil.compte as NomDeCompte, '/accueil');
      await page.getByRole('button', { name: accueil.nouvelleTache, exact: true }).click();
      const section = page.locator('#ma-journee-nouvelle-tache');
      await expect(section.getByRole('heading', { name: accueil.formulaire })).toBeVisible();

      for (const theme of DONNEES.themes as Theme[]) {
        await appliquerLeTheme(page, theme);
        for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
          await page.setViewportSize({ width: largeur, height: hauteur });
          await verifierLesMarges(section, `${nom}, thème ${theme}`);
        }
      }
      await verifierLEtat(page, 'Accueil — formulaire « Ouvrir une tâche »', 44);
    });
});

test.describe('Personnes proposées dès trois caractères (US-635 c)', () => {
  test('CA-1 à 5 — le sélecteur d’usager de l’accueil : trop court, liste, clavier, aucune, échec', async ({ page }) => {
    test.slow();
    const { accueil } = DONNEES;
    const saisies: string[] = [];
    page.on('request', (requete) => {
      if (requete.url().includes('/api/tableau-bord/cohorte/suggestions')) {
        saisies.push(new URL(requete.url()).searchParams.get('saisie') ?? '');
      }
    });
    await ouvrir(page, accueil.compte as NomDeCompte, '/accueil');
    await page.getByRole('button', { name: accueil.nouvelleTache, exact: true }).click();
    const section = page.locator('#ma-journee-nouvelle-tache');
    const usager = section.getByRole('combobox', { name: accueil.usager });
    const etat = section.locator('#selecteur-usager-etat');

    await usager.fill(accueil.saisieCourte);
    await expect(etat).toContainText('au moins 3 caractères');
    await page.waitForTimeout(400);
    expect(saisies, 'deux caractères ne partent pas au serveur').toEqual([]);
    await verifierLEtat(page, 'Sélecteur d’usager — trop court', 44);

    await usager.fill(accueil.saisie);
    const option = section.getByRole('option', { name: new RegExp(accueil.suggestion) });
    await expect(option).toBeVisible();
    await expect(usager).toHaveAttribute('aria-expanded', 'true');
    await expect(etat).toContainText('suggestion(s)');
    expect(saisies).toEqual([accueil.saisie]);
    await verifierLEtat(page, 'Sélecteur d’usager — liste ouverte', 44);

    await usager.press('ArrowDown');
    await expect(usager).toHaveAttribute('aria-activedescendant', 'selecteur-usager-suggestion-0');
    await usager.press('Enter');
    await expect(section.locator('.choisi')).toContainText(accueil.choisi);
    await expect(usager).toHaveCount(0);
    await verifierLEtat(page, 'Sélecteur d’usager — usager retenu', 44);

    await section.getByRole('button', { name: 'Changer' }).click();
    await usager.fill(accueil.aucune);
    await expect(etat).toContainText('Aucune suggestion');
    await verifierLEtat(page, 'Sélecteur d’usager — aucune suggestion', 44);

    await page.route('**/api/tableau-bord/cohorte/suggestions?*', (route) => route.fulfill({ status: 500, json: {} }));
    await usager.fill(accueil.enEchec);
    await expect(etat).toContainText('La recherche n’a pas abouti');
    await verifierLEtat(page, 'Sélecteur d’usager — recherche en échec', 44);
  });

  test('CA-6 — l’administration choisit un compte du personnel plutôt que de taper son identifiant', async ({ page }) => {
    test.slow();
    const { consignation } = DONNEES;
    await ouvrir(page, consignation.compte as NomDeCompte, consignation.chemin);
    const compte = page.getByRole('combobox', { name: consignation.champ });

    await compte.fill(consignation.saisie);
    const option = page.getByRole('option', { name: new RegExp(consignation.suggestion) });
    await expect(option).toBeVisible();
    await verifierLEtat(page, 'Règles de consignation — personnel proposé', 24);

    await option.click();
    await expect(compte).toHaveValue(consignation.retenu);
    await expect(compte).toHaveAttribute('aria-expanded', 'false');
  });
});
