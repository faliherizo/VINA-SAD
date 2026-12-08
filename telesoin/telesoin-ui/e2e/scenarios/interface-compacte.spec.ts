import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/interface-compacte.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter, seDeconnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
} from '../librairie/mise-en-page';

/**
 * ADR-0195 : l'interface web sur un Samsung Galaxy S21, debout (fenêtre compacte) et couché. Barre d'application
 * d'une rangée, menu en tiroir modal, fil d'Ariane réduit, site vitrine replié derrière « Menu », connexion à une
 * seule marque. Cas : `interface-compacte.cas.md`; données : `donnees/interface-compacte.json`.
 */
const { formats: FORMATS, ecrans: ECRANS, barre: BARRE, vitrine: VITRINE, connexion: CONNEXION } = DONNEES;
const S21_DEBOUT = FORMATS.find((format) => format.compacte)!;

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  await verifierAucunTexteRecouvert(page, etat);
}

/** Cibles ≥ 44 px dans un conteneur : la barre et le tiroir se manipulent au doigt, en déplacement. */
async function verifierLesCiblesDe(page: Page, conteneur: string, etat: string): Promise<void> {
  const tropPetites = await page.locator(conteneur).first().evaluate((racine, minimum) =>
    Array.from(racine.querySelectorAll<HTMLElement>('button, a[href], input, select'))
      .filter((element) => {
        const boite = element.getBoundingClientRect();
        return boite.width > 0 && boite.height > 0 && (boite.height < minimum || boite.width < minimum);
      })
      .map((element) => {
        const boite = element.getBoundingClientRect();
        return `${(element.textContent ?? '').trim().slice(0, 30)} (${Math.round(boite.width)} × ${Math.round(boite.height)})`;
      }), DONNEES.cibleMinimale);
  expect(tropPetites, `Cibles sous ${DONNEES.cibleMinimale} px dans « ${conteneur} » — ${etat}`).toEqual([]);
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string, pret: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
  await expect(page.locator(pret).first()).toBeVisible();
}

for (const format of FORMATS) {
  test.describe(`Interface compacte — ${format.nom}`, () => {
    test.beforeEach(async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
    });

    for (const ecran of ECRANS) {
      test(`CE-195-01 à 05 — ${ecran.nom} : barre d'une rangée, tiroir modal, Échap et « Fermer »`, async ({ page }) => {
        await ouvrir(page, ecran.compte as NomDeCompte, ecran.chemin, ecran.pret);
        const etat = `${ecran.nom} — ${format.nom}`;
        const menu = page.locator('#bouton-menu');
        const entete = page.locator('header.entete--compacte');

        await expect(menu).toHaveAccessibleName(BARRE.menu);
        if (format.compacte) {
          const hauteur = (await entete.boundingBox())!.height;
          expect(hauteur, `hauteur de la barre — ${etat}`).toBeLessThanOrEqual(DONNEES.hauteurMaximaleDeLaBarre);
          await verifierLesCiblesDe(page, 'header.entete--compacte', etat);
          await expect(entete.getByRole('button', { name: BARRE.langue })).toBeHidden();
        }
        await verifierLEtat(page, `${etat} — tiroir fermé`);

        await menu.click();
        await expect(menu).toHaveAttribute('aria-expanded', 'true');
        await expect(page.getByRole('navigation', { name: 'Navigation principale' })).toBeVisible();
        await expect(entete).toHaveAttribute('inert', '');
        await expect(page.locator('main#contenu')).toHaveAttribute('inert', '');
        await expect(page.locator('#rail a').first()).toBeFocused();
        await verifierLesCiblesDe(page, '#rail', etat);
        if (format.compacte) {
          await expect(page.locator('#rail').getByRole('button', { name: BARRE.langue })).toBeVisible();
        }
        await verifierLEtat(page, `${etat} — tiroir ouvert`);

        await page.keyboard.press('Escape');
        await expect(menu).toHaveAttribute('aria-expanded', 'false');
        await expect(entete).not.toHaveAttribute('inert', '');
        await expect(menu).toBeFocused();

        await menu.click();
        await page.getByRole('button', { name: BARRE.fermer }).click();
        await expect(menu).toHaveAttribute('aria-expanded', 'false');
        await expect(menu).toBeFocused();
      });
    }
  });
}

test.describe(`Interface compacte — ${S21_DEBOUT.nom}, sans session et fil d'Ariane`, () => {
  test.beforeEach(async ({ page }) => {
    await page.setViewportSize({ width: S21_DEBOUT.largeur, height: S21_DEBOUT.hauteur });
  });

  test("CE-195-06 — le fil d'Ariane ne montre que le parent", async ({ page }) => {
    const taches = ECRANS.find((ecran) => ecran.chemin === '/taches')!;
    await ouvrir(page, taches.compte as NomDeCompte, taches.chemin, taches.pret);
    const fil = page.locator('ts-fil-d-ariane nav');
    await expect(fil).toBeVisible();
    await expect(fil.locator('.fil__maillon:visible')).toHaveCount(1);
    await expect(fil.getByRole('link')).toHaveCount(await fil.locator('.fil__lien').count());
  });

  test('CE-195-07 à 09 — site vitrine : en-tête d’une rangée, rubriques derrière « Menu »', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto(VITRINE.chemin);
    await expect(page.locator(VITRINE.pret)).toBeVisible();

    const menu = page.getByRole('button', { name: VITRINE.menu });
    const connexion = page.locator('.entete__interieur').getByRole('link', { name: VITRINE.connexion });
    const rubriques = page.getByRole('navigation', { name: 'Sections de la page' });
    await expect(menu).toHaveAttribute('aria-expanded', 'false');
    await expect(rubriques).toBeHidden();
    const boiteDuMenu = (await menu.boundingBox())!;
    const boiteDeLaConnexion = (await connexion.boundingBox())!;
    expect(Math.abs(boiteDuMenu.y - boiteDeLaConnexion.y), 'marque, « Menu » et « Se connecter » sur une rangée')
      .toBeLessThanOrEqual(8);
    await verifierLesCiblesDe(page, '.entete__interieur', 'vitrine — rubriques repliées');
    await verifierLEtat(page, 'vitrine — rubriques repliées');

    await menu.click();
    await expect(menu).toHaveAttribute('aria-expanded', 'true');
    for (const rubrique of VITRINE.rubriques) {
      await expect(rubriques.getByRole('link', { name: rubrique })).toBeVisible();
    }
    await verifierLesCiblesDe(page, '.entete__interieur', 'vitrine — rubriques dépliées');
    await verifierLEtat(page, 'vitrine — rubriques dépliées');

    await rubriques.getByRole('link', { name: VITRINE.rubriques[0] }).click();
    await expect(menu).toHaveAttribute('aria-expanded', 'false');
    await expect(rubriques).toBeHidden();
  });

  test('CE-195-10 — connexion : une seule marque, formulaire pleine largeur', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto(CONNEXION.chemin);
    await expect(page.locator(CONNEXION.pret)).toBeVisible();

    await expect(page.locator('.carte .entete > .marque')).toBeHidden();
    const champ = (await page.locator(CONNEXION.pret).boundingBox())!;
    expect(champ.width, 'champ pleine largeur (marges de 16 px)').toBeGreaterThanOrEqual(S21_DEBOUT.largeur - 2 * 16 - 2);
    await verifierLEtat(page, 'connexion — S21 debout');
  });
});
