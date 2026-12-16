import { Locator, Page, expect } from '@playwright/test';

import { Scene } from '../moteur/scene';
import { ecrireParLApi } from './ecriture';
import { lire } from './planification';
import { SOPHIE } from './usagere';

/** Continuité des suivis : remplacer, suspendre et transférer. */

export const CONTINUITE = 'Continuité des suivis';

/** Le champ propose les membres des équipes pendant la frappe : on choisit la personne dans la liste, comme à la main. */
export async function choisirLaPersonne(scene: Scene, champ: Locator, identifiant: string): Promise<void> {
  await scene.taper(champ, identifiant);
  const suggestion = scene.page.getByRole('option').filter({ hasText: identifiant }).filter({ visible: true }).first();
  await scene.cliquer(suggestion);
  await expect(champ).toHaveValue(identifiant);
}

export const interventionsAVenir = (page: Page, intervenant: string): Locator =>
  page.getByRole('list', { name: `Interventions à venir de ${intervenant}` });

/** Remplace l'intervenante; un avertissement (disponibilité, charge) attend son motif, sans quoi c'est fait aussitôt. */
export async function remplacer(scene: Scene, ligne: Locator): Promise<void> {
  const remplacement = scene.page.getByRole('form', { name: /^Remplacer / });
  await scene.choisir(remplacement.getByLabel('Motif', { exact: true }), scene.donnee('motif'));
  const envoyer = remplacement.getByRole('button', { name: 'Remplacer', exact: true });
  const reponse = scene.page.waitForResponse((une) => une.request().method() === 'POST' && une.url().includes('/api/planification/'));
  await scene.cliquer(envoyer);
  if (!(await reponse).ok()) {
    await scene.taper(remplacement.getByLabel("Motif d'acceptation des avertissements"), scene.donnee('acceptation'));
    await scene.cliquer(envoyer);
  }
  await expect(ligne).toHaveCount(0);
}

interface Suspension { readonly identifiant: string; readonly du: string; readonly enCours: boolean; readonly precision: string | null }

/** Reprend les suspensions qu'un tournage interrompu a laissées : les services de l'usagère ne restent pas arrêtés. */
export async function reprendreLesSuspensionsLaissees({ page, diapositive }: Scene): Promise<void> {
  const precision = String(diapositive.donnees['precision']);
  const suspensions = await lire<readonly Suspension[]>(page, `/api/planification/usagers/${SOPHIE}/suspensions`);
  for (const { identifiant, du } of suspensions.filter((une) => une.enCours && une.precision?.startsWith(precision))) {
    await ecrireParLApi(page, `/api/planification/suspensions/${identifiant}/reprise`, { le: du, note: 'Nouveau tournage' });
  }
}
