import { Locator, expect } from '@playwright/test';

import { Scene } from '../moteur/scene';
import type { Geste, MiseEnScene } from '../moteur/tournage';
import { Liaison, montrerLaLiaison, revenirATelesoin } from './console';

/** Trois temps par diapositive : la connexion, le geste dans Télésoin, puis ce que le système simulé en a consigné. */

/** Un nouvel écran part de Télésoin : la diapositive précédente finit chez un système simulé. */
export const partirDe = (route: string, preparer?: Geste): Pick<MiseEnScene, 'avant' | 'depart'> => ({
  avant: async (scene) => {
    if (preparer) await preparer(scene);
    await scene.page.goto(route, { waitUntil: 'networkidle' });
    await expect(scene.titre()).toBeVisible();
  },
  depart: dejaEnPlace,
});

/** « avant » a déjà amené l'écran : le départ par défaut le remplacerait par la route générique du scénario. */
export const dejaEnPlace: Geste = async () => undefined;

export const liaison = (decrite: Liaison): Geste => (scene) => montrerLaLiaison(scene, decrite);

/** Retour à l'écran de la diapositive, celui que son scénario nomme. */
export const ouvrir = (apres?: Geste): Geste => async (scene) => {
  const { route, titre } = scene.diapositive.ecran;
  await revenirATelesoin(scene, route, titre ?? /.+/);
  await scene.page.waitForLoadState('networkidle');
  if (apres) await apres(scene);
};

/** Au suivi des interfaces : le message le plus récent d'un flux, en clair. */
export async function lireLeDernierMessage(scene: Scene, flux: string): Promise<void> {
  const messages = scene.page.getByRole('region', { name: 'Messages' });
  await scene.choisir(messages.getByLabel('Flux'), flux);
  await scene.cliquer(messages.getByRole('button', { name: 'Afficher les messages' }));
  const message: Locator = messages.locator('li.message').first();
  await scene.montrer(message, 2000);
  await scene.cliquer(message.getByRole('button', { name: 'Lire le contenu' }));
  await scene.montrer(message.locator('pre'), 3000);
}

export async function montrerLeFlux(scene: Scene, flux: string): Promise<void> {
  const ligne = scene.page.getByRole('region', { name: 'Flux' }).getByRole('row')
    .filter({ has: scene.page.getByRole('cell', { name: flux, exact: true }) });
  await scene.montrer(ligne, 2500);
}
