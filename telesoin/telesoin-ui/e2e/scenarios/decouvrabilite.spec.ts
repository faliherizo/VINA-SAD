import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Ce qui est livré doit être atteignable — sans lien à suivre ni identifiant à connaître.
 *
 * <p>Ces scénarios naissent d'un constat de l'utilisateur : « je ne les vois pas ». Les fonctions
 * existaient, branchées de bout en bout et couvertes par les essais ; elles étaient enfouies dans
 * des écrans qu'aucun menu n'annonçait. Aucune porte de qualité ne s'en était aperçue, parce
 * qu'aucune ne regardait ce lien-là : une fonction s'y jugeait sur son code, jamais sur le chemin
 * qui y mène.
 *
 * <p>Le cas de l'usagère était le plus grave. Le plan de navigation ne comportait <strong>aucune
 * entrée</strong> pour elle ni pour son proche : leur espace n'était accessible qu'au bout d'un
 * lien de l'accueil, et son adresse — « /mon-espace/{UUID} » — ne s'écrit pas de mémoire. C'est la
 * population la moins outillée pour deviner qu'il faut revenir en arrière.
 */

test.describe("L'usagère trouve son suivi", () => {
  test("l'accueil lui propose son suivi, et le menu aussi", async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/accueil');

    // L'accueil ne lui offrait rien : elle arrivait sur une page vide de toute proposition.
    await expect(page.getByRole('link', { name: /Mon suivi/ })).toBeVisible();

    // Depuis la refonte (US-568), son accueil est son espace même; l'entrée « Accueil » du rail l'y ramène de partout.
    await expect(page).toHaveURL(/\/mon-espace\//);
    await page.goto('/nouveautes');
    await page.getByRole('navigation', { name: 'Navigation principale' })
      .getByRole('link', { name: 'Accueil', exact: true }).click();
    await expect(page).toHaveURL(/\/mon-espace\//);
  });

  test('« /mon-suivi » ouvre son espace sans qu’elle connaisse son identifiant', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/mon-suivi');

    await expect(page.locator('.bloc').first()).toBeVisible();
    // L'assistant est la fonction que cette adresse doit rendre atteignable.
    await expect(page.getByRole('button', { name: 'Poser ma question' })).toBeVisible();
  });

  test('l’adresse courte reste conforme, assistant compris', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/mon-suivi');
    await expect(page.locator('.bloc').first()).toBeVisible();

    await verifierLAccessibilite(page, 'Mon suivi');
  });

  test('une soignante n’a rien à faire sur cette adresse', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/mon-suivi');

    // Refusée par la garde de rôle : l'adresse ne doit pas non plus lui être proposée au menu.
    await expect(page).not.toHaveURL(/mon-suivi/);
    await expect(page.getByRole('navigation', { name: 'Navigation principale' })
      .getByRole('link', { name: 'Mon suivi', exact: true })).toHaveCount(0);
  });
});

test.describe('Le proche aidant trouve les personnes qu’il accompagne', () => {
  test('le menu les lui annonce, et non le seul accueil', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/accueil');

    await expect(
      page.getByRole('navigation', { name: 'Navigation principale' })
        .getByRole('link', { name: /Les personnes que j’accompagne/ }),
    ).toBeVisible();
  });
});
