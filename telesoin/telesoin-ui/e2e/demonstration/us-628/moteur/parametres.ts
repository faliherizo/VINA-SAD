import { enCoulisses } from './coulisses';

interface Module { readonly module: string; readonly champs: readonly { readonly cle: string }[]; readonly enVigueur: Readonly<Record<string, string>> }

/** Hors champ : un paramètre de l'établissement, dans le module qui le déclare. */
export const fixerLeParametre = (cle: string, valeur: string): Promise<void> => enCoulisses('administration', async ({ lire, ecrire }) => {
  const module = (await lire<readonly Module[]>('/api/administration/parametres')).find(({ champs }) => champs.some((un) => un.cle === cle));
  if (!module) throw new Error(`Paramètre « ${cle} » absent.`);
  if (module.enVigueur[cle] === valeur) return;
  await ecrire(`/api/administration/parametres/${module.module}/${cle}`, { valeur, effectifDu: null }, 'put');
});

/** Le mécanisme de preuve « Signature de l'usager » (Devis 7.6), offert ou non par l'établissement. */
export const offrirLaSignatureDeLUsager = (offerte: boolean): Promise<void> => fixerLeParametre('signatureDeLUsager', String(offerte));
