import { Locator, Page, expect } from '@playwright/test';

/**
 * Gestes de la coquille refondue (US-568, ADR-0181) que plusieurs suites d'exigences partagent.
 *
 * <p>Le mode d'emploi de l'écran, les nouveautés et la déconnexion ont quitté la barre pour le panneau du
 * compte; les groupes déroulants du menu ont cédé la place à un rail de rubriques, chacune menant à une page qui
 * liste ses écrans. Une exigence se démontre donc par ces chemins-là, ceux qu'emprunte la personne.
 */

/** Le rail de navigation principal. */
export function rail(page: Page): Locator {
  return page.getByRole('navigation', { name: 'Navigation principale' });
}

/** Ouvre le panneau du compte s'il ne l'est pas, et le rend. */
export async function ouvrirLePanneauDuCompte(page: Page): Promise<Locator> {
  // L'identifiant plutôt que le nom : le bouton porte le nom de la personne, puis « Votre compte » dans sa langue.
  const bouton = page.locator('#bouton-compte');
  if ((await bouton.getAttribute('aria-expanded')) !== 'true') {
    await bouton.click();
  }
  await expect(bouton).toHaveAttribute('aria-expanded', 'true');
  return page.locator('#panneau-du-compte');
}

/** Active, dans le panneau du compte, le lien du mode d'emploi de l'écran affiché. */
export async function ouvrirLeModeDEmploiDeLEcran(page: Page, nom = "Mode d'emploi de cet écran"): Promise<void> {
  const panneau = await ouvrirLePanneauDuCompte(page);
  await panneau.getByRole('link', { name: nom }).click();
}

/**
 * Atteint un écran par le menu, comme la personne : la rubrique dans le rail, puis l'écran parmi ceux que la page de la
 * rubrique présente (page d'atterrissage, espace Administration, vues des indicateurs). Une rubrique d'une seule
 * destination y mène tout droit : `chemin`, s'il est donné, le reconnaît.
 */
export async function ouvrirParLeRail(page: Page, rubrique: string, ecran: RegExp | string, chemin?: string): Promise<void> {
  const avant = new URL(page.url()).pathname;
  await rail(page).getByRole('link', { name: rubrique, exact: true }).click();
  await page.waitForURL((adresse) => adresse.pathname !== avant);
  if (chemin !== undefined && new URL(page.url()).pathname === chemin) {
    return;
  }
  await page.getByRole('main').getByRole('link', { name: ecran }).first().click();
}

/** Les écrans qu'une rubrique présente sur sa page, une fois ouverte depuis le rail. */
export async function ecransDeLaRubrique(page: Page, rubrique: string): Promise<Locator> {
  await rail(page).getByRole('link', { name: rubrique, exact: true }).click();
  await expect(page.getByRole('heading', { level: 1, name: rubrique })).toBeVisible();
  return page.getByRole('main');
}
