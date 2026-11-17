import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

const USAGER = '11111111-1111-4111-8111-111111111111';

/**
 * Les messages ne doivent jamais rendre inatteignable ce qu'ils recouvrent.
 *
 * <p>Ils ne disparaissaient pas : après quelques gestes, la pile occupait le coin inférieur droit
 * de façon permanente, et le bouton qui s'y trouvait cessait d'être cliquable. Le défaut a échappé
 * au balayage de mise en page, qui examine des écrans au repos — sans message, il n'y a rien à
 * recouvrir.
 *
 * <p>Trois garanties sont éprouvées ici : les messages de succès s'effacent seuls, la pile est
 * plafonnée, et ce qui se trouve dessous reste cliquable même pendant qu'un message est affiché.
 */

test.describe('Messages de la plateforme', () => {
  /**
   * Provoque un message de succès : retenir une suite d'une lecture relue ouvre une tâche.
   *
   * <p>La lecture est d'abord attendue à l'écran. `count()` ne patiente pas — interrogé trop tôt,
   * il rend zéro, la validation est sautée, et le bouton attendu ensuite n'apparaît jamais.
   */
  async function provoquerUnMessage(page: import('@playwright/test').Page): Promise<void> {
    const panneau = page.getByRole('region', { name: "Aide à l'interprétation" });
    await expect(panneau.getByRole('button', { name: 'Valider', exact: true })).toBeVisible({
      timeout: 15_000,
    });
    await panneau.getByRole('button', { name: 'Valider', exact: true }).first().click();
    await panneau.getByRole('button', { name: /Retenir et ouvrir une tâche/ }).first().click();
  }

  test('un message de succès s’efface de lui-même', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await provoquerUnMessage(page);

    const messages = page.locator('.messages .message');
    await expect(messages.first()).toBeVisible({ timeout: 10_000 });
    // Six secondes plus tard, l'écran est de nouveau dégagé — sans que personne n'ait cliqué.
    await expect(messages).toHaveCount(0, { timeout: 15_000 });
  });

  test('la pile de messages ne dépasse jamais trois', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);

    const panneau = page.getByRole('region', { name: "Aide à l'interprétation" });
    await expect(panneau.getByRole('button', { name: 'Valider', exact: true })).toBeVisible({
      timeout: 15_000,
    });
    await panneau.getByRole('button', { name: 'Valider', exact: true }).first().click();

    // Cinq gestes coup sur coup : sans plafond, la pile couvrirait un tiers de la hauteur d'écran.
    const retenir = panneau.getByRole('button', { name: /Retenir et ouvrir une tâche/ }).first();
    for (let tentative = 0; tentative < 5; tentative += 1) {
      await retenir.click();
      await page.waitForTimeout(200);
    }

    const nombre = await page.locator('.messages .message').count();
    expect(nombre, 'la pile de messages doit rester plafonnée').toBeLessThanOrEqual(3);
  });

  test('le conteneur des messages n’intercepte pas les clics', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${USAGER}/sante`);
    await provoquerUnMessage(page);
    await expect(page.locator('.messages .message').first()).toBeVisible({ timeout: 10_000 });

    /*
     * Le conteneur occupe le coin inférieur droit sur toute sa largeur, y compris là où aucun
     * message ne s'affiche. S'il captait les clics, ce qui se trouve dessous deviendrait
     * inatteignable sans que rien ne l'explique — le conteneur étant invisible.
     */
    const captures = await page.evaluate(() => {
      const conteneur = document.querySelector('.messages');
      const message = document.querySelector('.messages .message');
      return {
        conteneur: conteneur ? getComputedStyle(conteneur).pointerEvents : null,
        message: message ? getComputedStyle(message).pointerEvents : null,
      };
    });

    expect(captures.conteneur, 'le conteneur laisse passer les clics').toBe('none');
    expect(captures.message, 'un message reste fermable').toBe('auto');
  });
});
