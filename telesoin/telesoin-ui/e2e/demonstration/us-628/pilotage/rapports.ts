import { readFileSync } from 'node:fs';

import { Locator, Page, expect } from '@playwright/test';

import COMPTES from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import { Scene } from '../moteur/scene';
import { ecrireParLApi } from './ecriture';

/** Le rapport des délais des demandes : le produire, le lire, l'exporter. */

const resultat = (page: Page): Locator => page.getByRole('region', { name: 'Résultat du rapport' });
export const tableauDuRapport = (scene: Scene): Locator => scene.page.getByRole('region', { name: `Tableau : ${scene.donnee('rapport')}` });
export const lignesDuRapport = (scene: Scene): Locator => tableauDuRapport(scene).locator('tbody tr');
export const exportDuRapport = (page: Page): Locator => resultat(page).getByRole('link', { name: /Exporter en CSV/ });

const boutonDuRapport = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Rapports offerts' })
  .getByRole('button', { name: new RegExp(`^${scene.donnee('rapport')}`) });
const boutonDeLaPeriode = (scene: Scene): Locator => scene.page.getByRole('group', { name: 'Période du rapport' })
  .getByRole('button', { name: scene.donnee('periode') });

export const choisirLaPeriode = (scene: Scene): Promise<void> => scene.cliquer(boutonDeLaPeriode(scene));

export async function produireLeRapport(scene: Scene): Promise<void> {
  await scene.cliquer(boutonDuRapport(scene));
  await expect(tableauDuRapport(scene)).toBeVisible();
  await scene.page.waitForLoadState('networkidle');
}

/** Le rapport affiché, hors champ : l'écran que la diapositive précédente laisse. */
export async function ouvrirLeRapport(scene: Scene): Promise<void> {
  await scene.page.goto('/rapports', { waitUntil: 'networkidle' });
  await boutonDeLaPeriode(scene).click();
  await boutonDuRapport(scene).click();
  await expect(tableauDuRapport(scene)).toBeVisible();
}

/**
 * L'export d'un rapport exige une preuve d'identité récente, et son lien ne la redemande pas : le pilote, connecté
 * depuis le début de l'acte, la renouvelle hors champ.
 */
export const confirmerLIdentite = ({ page }: Scene): Promise<unknown> =>
  ecrireParLApi(page, '/api/session/reauthentification', { motDePasse: COMPTES.motDePasse });

/** Clique un lien de téléchargement et rend le contenu reçu. */
export async function telecharger(scene: Scene, cible: Locator, ms = 2000): Promise<{ nom: string; contenu: string }> {
  const attendu = scene.page.waitForEvent('download', { timeout: 120_000 });
  await scene.cliquer(cible);
  const fichier = await attendu;
  await scene.tenir(ms);
  return { nom: fichier.suggestedFilename(), contenu: readFileSync(await fichier.path(), 'utf8') };
}

/** Le nombre de lignes du rapport, que sa légende dit : le tableau n'en montre qu'une page. */
export async function nombreDeLignes(scene: Scene): Promise<number> {
  const legende = (await tableauDuRapport(scene).locator('caption').textContent()) ?? '';
  const nombre = /(\d+)\s+ligne/.exec(legende)?.[1];
  if (!nombre) throw new Error(`Légende du rapport sans décompte : « ${legende.trim()} »`);
  return Number(nombre);
}
