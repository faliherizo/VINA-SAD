import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Navigation par ancre : les liens qui mènent à un endroit d'une page, non à une page.
 *
 * <p>Ils ne menaient nulle part. Le routeur restaurait le défilement en haut de page sans que
 * {@code anchorScrolling} soit activé : chaque lien à fragment remontait au sommet, en silence.
 * Trois usages en dépendaient, et aucun n'était vérifié :
 *
 * <ul>
 *   <li>les sections de la vitrine — le lien qui paraît cassé sur la page qui doit convaincre ;</li>
 *   <li>le lien d'évitement, première tabulation de chaque page, exigé par la WCAG ;</li>
 *   <li>« Ouvrir le dossier pour relire », qui doit déposer l'infirmière sur l'aide à
 *       l'interprétation, non en haut d'un dossier de santé qu'elle devra parcourir.</li>
 * </ul>
 */

test.describe('Navigation par ancre', () => {
  /*
   * Une ancre nue éjecte vers la page publique.
   *
   * « href="#chemins" » se résout contre la balise « base » du document — « / » — et vaut donc
   * « /#chemins » : la racine, c'est-à-dire la vitrine. Le défaut ne se voyait pas sur la vitrine
   * elle-même, qui *est* à la racine ; il frappait toutes les autres pages, dont le lien
   * d'évitement, première tabulation de chaque écran.
   */
  const SOMMAIRE: readonly [string, string][] = [
    ['Les deux chemins', 'chemins'],
    ['Appairage', 'appairage'],
    ['Déposer une trame', 'trame'],
    ['Déposer un lot', 'lot'],
    ["Réseau d'une passerelle", 'reseau'],
    ['Tables de référence', 'references'],
  ];

  for (const [libelle, cible] of SOMMAIRE) {
    test(`« ${libelle} » défile dans la page, sans en sortir`, async ({ page }) => {
      await seConnecter(page, 'magasinier');
      await simulerLApi(page);
      await page.goto('/integration');

      await page.locator('.sommaire').getByRole('link', { name: libelle, exact: true }).click();

      // Toujours sur la page : c'est ce qui manquait — le clic partait vers la vitrine.
      await expect(page).toHaveURL(/\/integration/);
      await expect(page.getByRole('heading', { name: 'Connecter un appareil' })).toBeVisible();

      const section = page.locator(`#${cible}`);
      await expect(section).toBeInViewport({ timeout: 5_000 });

      const place = await section.evaluate((element) => {
        const entete = document.querySelector('.entete');
        return {
          haut: element.getBoundingClientRect().top,
          basDeLEntete: entete ? entete.getBoundingClientRect().bottom : 0,
        };
      });
      expect(place.haut).toBeGreaterThanOrEqual(place.basDeLEntete - 1);
    });
  }

  test('le lien d’évitement ne quitte jamais l’écran courant', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/taches');
    // La première tabulation ne vaut qu'une fois la coquille rendue : avant, le focus n'a rien où aller.
    const evitement = page.getByRole('link', { name: /Aller au contenu principal/ });
    await expect(evitement).toBeAttached();
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    await page.keyboard.press('Tab');
    await expect(evitement).toBeFocused();
    await evitement.press('Enter');

    /*
     * L'essai précédent passait alors même que le lien éjectait vers la vitrine : la coquille
     * porte « #contenu » sur toutes les routes, le focus s'y posait donc quand même. Vérifier
     * qu'on est resté sur l'écran est ce qui manquait.
     */
    await expect(page).toHaveURL(/\/taches/);
    await expect(page.locator('#contenu')).toBeFocused();
  });

  test('le lien d’évitement conduit au contenu et lui donne le focus', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // Avant le rendu, une tabulation n'a rien où se poser : l'essai mesurerait sa propre précipitation.
    await expect(page.getByRole('link', { name: /Aller au contenu principal/ })).toBeAttached();
    // Première tabulation de la page : c'est tout l'intérêt du lien d'évitement.
    await page.keyboard.press('Tab');
    const evitement = page.getByRole('link', { name: /Aller au contenu principal/ });
    await expect(evitement).toBeFocused();

    await evitement.press('Enter');

    // Le focus doit suivre, pas seulement le défilement : sans cela, la tabulation suivante
    // repart de l'en-tête, et l'on retraverse la navigation qu'on venait d'éviter.
    await expect(page.locator('#contenu')).toBeFocused();
  });

  test('« Ouvrir le dossier pour relire » dépose sur l’aide à l’interprétation', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/interpretations');

    // « count() » n'attend pas : l'interroger avant que la file ne soit rendue rend toujours zéro,
    // et le scénario se serait ignoré lui-même en silence — un essai qui ne s'exécute jamais.
    const lien = page.getByRole('link', { name: /Ouvrir le dossier pour relire/ }).first();
    await expect(lien).toBeVisible({ timeout: 10_000 });
    await lien.click();

    await expect(page).toHaveURL(/\/sante#interpretation/);
    const panneau = page.locator('#interpretation');
    await expect(panneau).toBeInViewport({ timeout: 10_000 });

    // Et sous l'en-tête collant, non dessous : arriver avec le titre masqué se lit comme une
    // arrivée au mauvais endroit.
    const place = await panneau.evaluate((element) => {
      const entete = document.querySelector('.entete');
      return {
        haut: element.getBoundingClientRect().top,
        basDeLEntete: entete ? entete.getBoundingClientRect().bottom : 0,
      };
    });
    expect(place.haut).toBeGreaterThanOrEqual(place.basDeLEntete - 1);
  });
});
