import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';

/**
 * Page publique du produit.
 *
 * <p>C'est la première chose qu'un visiteur voit, et la seule qu'il verra si elle est cassée. Elle
 * est donc éprouvée comme n'importe quel écran : accessibilité SGQRI 008 3.0 / WCAG 2.2 AA sans
 * violation, et aucun élément qui en recouvre un autre — ce dernier défaut n'apparaissant souvent
 * qu'à une largeur donnée.
 */

test.describe('Page du produit', () => {
  test('accueille un visiteur sans session, et le conduit à la connexion', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/');

    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    // Sans session, on ne propose pas d'« ouvrir l'application » : le clic mènerait à la connexion
    // sans le dire, ce qui ressemble à une panne.
    await expect(page.getByRole('link', { name: 'Se connecter' }).first()).toBeVisible();
    await expect(page.getByRole('link', { name: "Ouvrir l'application" })).toHaveCount(0);
  });

  test('propose d’ouvrir l’application à qui est déjà connecté', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/');

    await expect(page.getByRole('link', { name: "Ouvrir l'application" })).toBeVisible();
  });

  test('ne superpose pas son en-tête à celui de l’application', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/');

    // La coquille de l'application est masquée ici : deux en-têtes empilés annonceraient deux fois
    // la même marque et couperaient la page en son milieu.
    await expect(page.getByRole('navigation', { name: 'Navigation principale' })).toHaveCount(0);
    await expect(page.getByRole('navigation', { name: 'Sections de la page' })).toBeVisible();
  });

  test('présente le produit, non la démarche qui l’a fait naître', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/');

    // Un visiteur cherche à comprendre l'outil : les références d'appel d'offres n'y ont pas leur
    // place, et l'on doit pouvoir le vérifier autrement qu'à la relecture.
    await expect(page.getByText(/avis 20260459|appel d'intérêt|appel d’offres/i)).toHaveCount(0);
    await expect(page.getByRole('heading', { name: /Pour qui/ })).toBeVisible();
  });

  /*
   * Les ancres de la barre conduisent bien à leur section.
   *
   * Elles ne conduisaient nulle part : le routeur restaurait le défilement en haut de page sans
   * que « anchorScrolling » soit activé. Cliquer « Démonstration » remontait au sommet — un lien
   * qui paraît cassé, sur la page qui sert justement à convaincre.
   */
  const ANCRES = [
    { lien: 'Le produit', cible: 'produit' },
    { lien: 'Démonstration', cible: 'demonstration' },
    { lien: 'Pour qui', cible: 'pour-qui' },
    { lien: 'Confiance', cible: 'confiance' },
  ];

  for (const ancre of ANCRES) {
    test(`« ${ancre.lien} » conduit à sa section, sous l’en-tête`, async ({ page }) => {
      await page.goto('/');
      await page.getByRole('navigation', { name: 'Sections de la page' })
        .getByRole('link', { name: ancre.lien })
        .click();

      const section = page.locator(`#${ancre.cible}`);
      await expect(section).toBeInViewport({ timeout: 5_000 });

      /*
       * Et son titre est lisible, non glissé sous la barre collante.
       *
       * C'est la moitié du défaut qui survit à la réparation du défilement : la section est bien
       * atteinte, mais son premier mot se cache derrière l'en-tête.
       */
      const place = await section.evaluate((element) => {
        const entete = document.querySelector('.entete');
        return {
          hautDeLaSection: element.getBoundingClientRect().top,
          basDeLEntete: entete ? entete.getBoundingClientRect().bottom : 0,
        };
      });
      expect(
        place.hautDeLaSection,
        `« ${ancre.lien} » : le haut de la section passe sous l'en-tête`,
      ).toBeGreaterThanOrEqual(place.basDeLEntete - 1);
    });
  }

  test('une adresse portant l’ancre conduit à la section dès l’ouverture', async ({ page }) => {
    // Le pire cas, et celui qu'on partage par courriel : à l'ouverture directe, le navigateur
    // cherche la cible avant qu'Angular n'ait rendu la page, et ne la trouve pas.
    await page.goto('/#demonstration');

    await expect(page.locator('#demonstration')).toBeInViewport({ timeout: 10_000 });
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    await verifierLAccessibilite(page, 'Page du produit');
  });
});

test.describe('Démonstration commentée', () => {
  test('le film porte un sous-titrage actif d’emblée', async ({ page }) => {
    await simulerLApi(page);
    await page.goto('/');

    const piste = page.locator('video track[kind="captions"]');
    await expect(piste).toHaveCount(1);
    await expect(piste).toHaveAttribute('srclang', 'fr');
    // « default » : le sous-titrage s'affiche sans qu'on ait à le chercher dans un menu. Un film
    // commenté sans sous-titres serait moins accessible que le même film muet.
    await expect(piste).toHaveAttribute('default', '');
  });

  test('chaque chapitre porte la transcription de ce qui est dit', async ({ page }) => {
    await simulerLApi(page);
    await page.goto('/');

    /*
     * L'attente est nécessaire, et l'ignorance ne l'était pas.
     *
     * « count() » n'attend rien : interrogé avant que les chapitres ne soient lus, il rendait zéro
     * et le scénario s'ignorait lui-même. Il n'a donc jamais rien vérifié. Or « chapitres.json » est
     * versionné avec le film : son absence est une régression, pas une circonstance.
     */
    await expect(page.locator('.chapitres li').first()).toBeVisible({ timeout: 10_000 });

    // Au moins une transcription, et pas seulement le titre du chapitre : c'est le texte que
    // cherche une personne qui regarde sans le son.
    await expect(page.locator('.chapitres__transcription').first()).toBeVisible();
  });
});
