import { Locator, expect } from '@playwright/test';

import { Scene } from '../moteur/scene';

const messages = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Messages' });

/**
 * Un message de confirmation part seul après trois secondes : on constate son passage et on le laisse lire, sans y
 * amener le pointeur — il aurait disparu avant.
 */
export async function voirLeMessage(scene: Scene, texte: string | RegExp): Promise<void> {
  const message = messages(scene).getByText(texte).first();
  await expect(message).toBeVisible();
  await expect(message).toBeInViewport();
  await scene.tenir(1800);
}

/** Coche une case, ou la montre si l'écran la propose déjà cochée : un clic de trop la décocherait. */
export async function cocher(scene: Scene, caseACocher: Locator): Promise<void> {
  if (await caseACocher.isChecked()) await scene.montrer(caseACocher);
  else await scene.cliquer(caseACocher);
  await expect(caseACocher).toBeChecked();
}

/**
 * Hors champ : ferme les messages laissés par la diapositive précédente. Un message ne part pas tant que le pointeur
 * est dessus, et celui d'un refus montré juste avant couvrirait le bouton « Suivante » du tableau.
 */
export async function rangerLesMessages(scene: Scene): Promise<void> {
  // D'un seul tenant dans la page : un message qui part seul entre deux appels ferait attendre un bouton disparu.
  await messages(scene).getByRole('button').evaluateAll((boutons) => boutons.forEach((bouton) => (bouton as HTMLElement).click()));
}
