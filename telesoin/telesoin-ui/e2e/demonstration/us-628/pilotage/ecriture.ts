import { Page, expect } from '@playwright/test';

/** Le jeton d'anti-rejeu de la session filmée : sans lui, le serveur refuse toute écriture. */
export async function jetonDAntiRejeu(page: Page): Promise<string> {
  await page.request.get('/api/session');
  const jeton = (await page.context().cookies()).find((temoin) => temoin.name === 'XSRF-TOKEN')?.value;
  if (!jeton) throw new Error("Le serveur n'a pas déposé de jeton d'anti-rejeu.");
  return jeton;
}

/** Écriture hors champ sous le compte filmé, avec la raison du serveur quand il refuse. */
export async function ecrireParLApi(page: Page, chemin: string, corps: unknown, methode: 'post' | 'put' = 'post'): Promise<unknown> {
  const reponse = await page.request[methode](chemin, { data: corps, headers: { 'X-XSRF-TOKEN': await jetonDAntiRejeu(page) } });
  expect(reponse.status(), `${methode.toUpperCase()} ${chemin} : ${await reponse.text()}`).toBeLessThan(300);
  return reponse.json().catch(() => undefined);
}
