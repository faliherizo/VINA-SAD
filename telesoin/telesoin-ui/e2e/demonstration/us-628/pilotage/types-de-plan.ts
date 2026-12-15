import { Locator, expect } from '@playwright/test';

import { Scene } from '../moteur/scene';
import { ecrireParLApi } from './ecriture';
import { lire } from './planification';
import { valeur } from './routes';

/** Le ciblage du plan de soins : réservé aux visites à domicile à l'acte 4, rétabli à l'acte 6. */

export const ciblageDuType = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Ciblage de chaque type de plan' })
  .getByRole('listitem').filter({ hasText: scene.donnee('type') });

/** Cible le type sur un seul contexte d'intervention, ou sur aucun : il est alors proposé à tous. */
export async function ciblerLePlanDeSoins(scene: Scene, contexte: string | null): Promise<void> {
  const formulaire = scene.page.getByRole('form', { name: 'Cibler un type' });
  await scene.choisir(formulaire.getByLabel('Type de plan'), scene.donnee('type'));
  for (const caseACocher of await formulaire.getByRole('group', { name: /^Contextes d.intervention/ }).getByRole('checkbox').all()) {
    const voulue = contexte !== null && (await caseACocher.evaluate((une) => une.closest('label')?.textContent?.trim())) === contexte;
    if ((await caseACocher.isChecked()) !== voulue) await scene.cliquer(caseACocher);
  }
  const enregistre = scene.page.waitForResponse((une) => une.request().method() !== 'GET' && une.url().includes('/api/plans-d-intervention/ciblages/'));
  await scene.cliquer(formulaire.getByRole('button', { name: 'Enregistrer le ciblage' }));
  expect((await enregistre).ok(), 'le ciblage est enregistré').toBe(true);
}

interface Ciblages {
  readonly dimensions: { readonly contextes: readonly { readonly code: string; readonly libelle: string }[] };
  readonly types: readonly { readonly type: string; readonly dimensions: { readonly contextes?: readonly string[] } }[];
}

/** Hors champ : le ciblage de l'acte 4, remis quand il a déjà été levé, sans quoi il n'y aurait rien à rétablir. */
export async function exigerLeCiblage(scene: Scene): Promise<void> {
  const adresse = '/api/plans-d-intervention/ciblages';
  const type = await valeur(scene.page, 'type-de-plan', scene.donnee('codeDuType'));
  const { dimensions, types } = await lire<Ciblages>(scene.page, adresse);
  if (types.find((un) => un.type === type)?.dimensions.contextes?.length) return;
  const contexte = dimensions.contextes.find(({ libelle }) => libelle === scene.donnee('contexteCible'));
  if (!contexte) throw new Error(`Contexte « ${scene.donnee('contexteCible')} » absent.`);
  await ecrireParLApi(scene.page, `${adresse}/${type}`, { contextes: [contexte.code] }, 'put');
}
