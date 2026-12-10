import { Page, expect } from '@playwright/test';

/**
 * Écriture directe à l'API OVH, réservée à ce qu'aucun écran de bureau ne produit (une note datée de la visite, que
 * la tournée mobile consigne) : même session que le navigateur, même jeton d'anti-rejeu.
 */
export async function ecrireParLApi(page: Page, chemin: string, corps: unknown): Promise<unknown> {
  await page.request.get('/api/session');
  const jeton = (await page.context().cookies()).find((temoin) => temoin.name === 'XSRF-TOKEN')?.value;
  expect(jeton, "le serveur dépose un jeton d'anti-rejeu").toBeDefined();
  const reponse = await page.request.post(chemin, { data: corps, headers: { 'X-XSRF-TOKEN': jeton ?? '' } });
  expect(reponse.status(), `POST ${chemin}`).toBeLessThan(300);
  return reponse.json().catch(() => undefined);
}

/** Statut d'une écriture que le cas attend refusée : le refus est la preuve, pas une erreur du cas. */
export async function statutDUneEcriture(page: Page, chemin: string, corps: unknown): Promise<number> {
  await page.request.get('/api/session');
  const jeton = (await page.context().cookies()).find((temoin) => temoin.name === 'XSRF-TOKEN')?.value;
  return (await page.request.post(chemin, { data: corps, headers: { 'X-XSRF-TOKEN': jeton ?? '' } })).status();
}

/** Statut d'un effacement (abandon d'un brouillon jamais publié) : le serveur seul juge s'il est permis. */
export async function statutDUnEffacement(page: Page, chemin: string): Promise<number> {
  await page.request.get('/api/session');
  const jeton = (await page.context().cookies()).find((temoin) => temoin.name === 'XSRF-TOKEN')?.value;
  return (await page.request.delete(chemin, { headers: { 'X-XSRF-TOKEN': jeton ?? '' } })).status();
}
