import { Locator, expect } from '@playwright/test';

import { assurerLePartenaire } from '../intervenante/preparation';
import { Scene } from '../moteur/scene';
import { aujourdhui } from './dates';
import { lire } from './planification';

/** La facture d'un prestataire : le partenaire de l'acte 4, son entente, et le fichier qu'il aurait envoyé. */

export interface PartenaireFacturier { readonly nom: string; readonly entente: string }

interface Partenaire { readonly identifiant: string; readonly fiche: { readonly nom: string } }
interface Entente { readonly reference: string }

/** Le partenaire inscrit à l'acte 4, ou un semblable fait hors champ, et la référence de sa dernière entente. */
export async function exigerLePartenaire(scene: Scene): Promise<PartenaireFacturier> {
  const nom = await assurerLePartenaire(scene);
  const inscrit = (await lire<readonly Partenaire[]>(scene.page, '/api/partenaires')).find(({ fiche }) => fiche.nom === nom);
  const { ententes } = await lire<{ ententes: readonly Entente[] }>(scene.page, `/api/partenaires/${inscrit!.identifiant}`);
  return { nom, entente: ententes.at(-1)!.reference };
}

export const numeroDeLaFacture = (scene: Scene): string => scene.suffixe('F').replace(/\s+/g, '-');

/** Joint le fichier du prestataire : une heure de soins infirmiers rendue aujourd'hui, facturée au-delà du tarif. */
export async function joindreLaFacture(scene: Scene): Promise<void> {
  const { page } = scene;
  await scene.taper(page.getByLabel('Numéro de la facture'), numeroDeLaFacture(scene));
  await scene.fixer(page.getByLabel('Période du'), aujourdhui());
  await scene.fixer(page.getByLabel('au', { exact: true }), aujourdhui());
  const ligne = [scene.donnee('nam'), aujourdhui(), scene.donnee('codeService'), scene.donnee('quantite'), scene.donnee('montant')].join(';');
  const fichier = page.getByLabel('Fichier de la facture');
  await scene.pointer(fichier);
  await fichier.setInputFiles({
    name: `${numeroDeLaFacture(scene)}.csv`, mimeType: 'text/csv', buffer: Buffer.from(`nam;date;service;quantite;montant\n${ligne}\n`),
  });
  await scene.montrer(fichier, 1800);
}

export const rapprochement = (scene: Scene): Locator =>
  scene.page.getByRole('region', { name: `Facture ${numeroDeLaFacture(scene)} : rapprochement` });

/** Le tarif paraît à l'entente, en dollars avec une espace insécable avant le symbole. */
export async function montrerLeTarif(scene: Scene): Promise<void> {
  const tarif = scene.page.getByText(new RegExp(`${scene.donnee('service')} : ${scene.donnee('prix')},00\\s\\$ par heure`)).first();
  await expect(tarif).toBeVisible();
  await scene.montrer(tarif, 2000);
}
