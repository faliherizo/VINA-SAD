import { expect, test } from '@playwright/test';

import {
  deployerLesMenus,
  LARGEURS_ET_PAYSAGES,
  verifierAlignement,
  verifierAucuneCollision,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunAvisColle,
  verifierAucuneCarteSansMarge,
  verifierAucunTexteRecouvert,
  verifierLesChampsAlignes,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { ECRANS } from '../librairie/ecrans-de-la-navigation';

/**
 * Mise en page de chaque écran, à chaque largeur de référence, debout comme couché (Devis 23.6).
 *
 * <p>Ces scénarios s'appliquent à tout écran ajouté par la suite : un nouvel écran s'inscrit dans la
 * liste ci-dessous et hérite des mêmes contrôles. C'est ce qui empêche la dérive progressive —
 * l'écran qui « passe » sur l'ordinateur du développeur et déborde sur le téléphone de l'usager.
 * La liste est partagée (`librairie/ecrans-de-la-navigation.ts`) avec la suite d'espacement et de
 * focus (ADR-0146).
 */

for (const ecran of ECRANS) {
  test.describe(`Mise en page — ${ecran.nom}`, () => {
    // Portrait et paysage : téléphone couché (844 × 390) et tablette couchée (1024 × 768), 23.6.
    for (const format of LARGEURS_ET_PAYSAGES) {
      test(`tient dans la largeur « ${format.nom} » sans débordement ni chevauchement`, async ({
        page,
      }) => {
        await page.setViewportSize({ width: format.largeur, height: format.hauteur });
        await seConnecter(page, ecran.compte);
        await simulerLApi(page, ecran.api);
        await page.goto(ecran.chemin);
        await expect(page.locator(ecran.pret).first()).toBeVisible();
        if (ecran.ouvrir) {
          await ecran.ouvrir(page);
        }

        const intitule = `${ecran.nom} — ${format.nom}`;

        await verifierAucunDebordement(page, intitule);
        await verifierAucunRecouvrementGeneral(page, intitule);
        await verifierAucunTexteRecouvert(page, intitule);
        await verifierAucunAvisColle(page, intitule);
        await verifierAucuneCarteSansMarge(page, intitule);
        await verifierLesCibles(page, intitule, ecran.cibleMinimale);
        await verifierLesChampsAlignes(page, intitule);

        /*
         * Puis le même écran, menus déployés.
         *
         * C'est l'état où le défaut se logeait : les panneaux déroulants sortaient de la fenêtre
         * entre 360 et 720 px, décalant la page entière et faisant se croiser la barre de
         * navigation et le bloc de droite. Replié, rien ne paraissait.
         *
         * Un dialogue modal ouvert rend la barre inerte : ses menus sont éprouvés sur l'écran nu.
         */
        if (!ecran.ouvrir) {
          await deployerLesMenus(page);
          await verifierAucunDebordement(page, `${intitule} — menus déployés`);
          await verifierAucunRecouvrementGeneral(page, `${intitule} — menus déployés`);
        }

        for (const rangee of ecran.rangees) {
          const conteneur = page.locator(rangee.conteneur).first();
          if ((await conteneur.count()) === 0 || !(await conteneur.isVisible())) {
            continue;
          }
          await verifierAucuneCollision(conteneur, rangee.enfants, intitule);
          await verifierAlignement(conteneur, rangee.enfants, intitule);
        }
      });
    }

    test('conserve son en-tête lisible et sans chevauchement sur téléphone', async ({ page }) => {
      await page.setViewportSize({ width: 360, height: 780 });
      await seConnecter(page, ecran.compte);
      await simulerLApi(page, ecran.api);
      await page.goto(ecran.chemin);
      await expect(page.locator(ecran.pret).first()).toBeVisible();

      await verifierAucunDebordement(page, `${ecran.nom} — petit téléphone`);
      await verifierAucuneCollision(
        page.locator('.entete').first(),
        ':scope > *',
        `${ecran.nom} — en-tête`,
      );

      await deployerLesMenus(page);
      await verifierAucunDebordement(page, `${ecran.nom} — petit téléphone, menus déployés`);
      await verifierAucunRecouvrementGeneral(page, `${ecran.nom} — petit téléphone, menus déployés`);
    });
  });
}
