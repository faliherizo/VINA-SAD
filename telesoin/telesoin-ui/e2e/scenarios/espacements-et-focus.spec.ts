import { Page, expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { ECRANS, Ecran } from '../librairie/ecrans-de-la-navigation';
import {
  imposerLEspacementDuTexte,
  verifierAucunElementColle,
  verifierAucunTexteRogne,
  verifierContrasteDesLimites,
  verifierEspacementDesPetitesCibles,
  verifierFocusVisible,
  verifierLAccessibiliteWcag22,
} from '../librairie/espacements-et-focus';
import {
  deployerLesMenus,
  verifierAucunDebordement,
  verifierAucunTexteRecouvert,
} from '../librairie/mise-en-page';

/**
 * Espacements, focus, limites et texte espacé de chaque écran de la navigation (ADR-0146, US-544).
 *
 * <p>Cas : `espacements-et-focus.cas.md`. Les écrans viennent de la liste partagée avec la suite de
 * mise en page : un écran qui y entre est éprouvé ici sans autre déclaration, dans son état (dialogue
 * ouvert, saisie entamée) lorsque la liste en décrit un, aux quatre largeurs de référence et dans les
 * deux thèmes.
 */

const LARGEURS = [390, 768, 1280, 1680] as const;
const THEMES = ['light', 'dark'] as const;
const NOM_DU_THEME = { light: 'thème clair', dark: 'thème sombre' } as const;

async function ouvrirLEcran(page: Page, ecran: Ecran): Promise<void> {
  await seConnecter(page, ecran.compte);
  await simulerLApi(page, ecran.api);
  await page.goto(ecran.chemin);
  await expect(page.locator(ecran.pret).first()).toBeVisible();
  if (ecran.ouvrir) {
    await ecran.ouvrir(page);
  }
}

for (const ecran of ECRANS) {
  /*
   * Un seul scénario par écran, qui le charge une fois et le redimensionne.
   *
   * Recharger l'écran pour chaque largeur et chaque thème multipliait par huit le coût de la suite
   * sans rien vérifier de plus : la mise en page se recalcule au redimensionnement, les jetons de
   * couleur au changement de thème. Chaque constat reste nommé par sa largeur et son thème.
   */
  test(`Espacements et focus — ${ecran.nom} : rien de collé, focus visible, limites contrastées, texte espacé`, async ({
    page,
  }) => {
    test.setTimeout(300_000);
    await page.setViewportSize({ width: 1280, height: 900 });
    await ouvrirLEcran(page, ecran);

    for (const largeur of LARGEURS) {
      await page.setViewportSize({ width: largeur, height: largeur < 768 ? 844 : 900 });
      for (const theme of THEMES) {
        await page.emulateMedia({ colorScheme: theme });
        const intitule = `${ecran.nom} — ${largeur} px — ${NOM_DU_THEME[theme]}`;

        await verifierAucunElementColle(page, intitule);
        await verifierEspacementDesPetitesCibles(page, intitule, ecran.cibleMinimale ?? 24);
        await verifierContrasteDesLimites(page, intitule);
        if (largeur === 1280) {
          // axe-core est coûteux; le contraste du texte ne dépend pas de la largeur.
          await verifierLAccessibiliteWcag22(page, intitule);
        }
        await verifierFocusVisible(page, intitule);
      }
    }
    await page.emulateMedia({ colorScheme: 'light' });

    // Menus déployés : leurs entrées sont des contrôles voisins comme les autres. Un dialogue modal
    // rend la barre inerte : ses menus sont éprouvés sur l'écran nu.
    if (!ecran.ouvrir) {
      for (const largeur of [1280, 390]) {
        await page.setViewportSize({ width: largeur, height: 900 });
        await deployerLesMenus(page);
        await verifierAucunElementColle(page, `${ecran.nom} — ${largeur} px — menus déployés`);
      }
    }

    // 1.4.12 et 1.4.10 : l'espacement de texte imposé, à 320 px puis à 1280 px.
    await page.reload();
    await expect(page.locator(ecran.pret).first()).toBeVisible();
    if (ecran.ouvrir) {
      await ecran.ouvrir(page);
    }
    await imposerLEspacementDuTexte(page);
    for (const largeur of [320, 1280]) {
      await page.setViewportSize({ width: largeur, height: 720 });
      const intitule = `${ecran.nom} — texte espacé à ${largeur} px`;
      await verifierAucunDebordement(page, intitule);
      await verifierAucunTexteRecouvert(page, intitule);
      await verifierAucunTexteRogne(page, intitule);
    }
  });
}
