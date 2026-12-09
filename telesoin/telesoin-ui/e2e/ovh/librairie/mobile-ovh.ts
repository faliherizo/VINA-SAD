import { ChildProcess, execSync, spawn } from 'node:child_process';
import { join } from 'node:path';

import { Page } from '@playwright/test';

/**
 * L'application mobile, servie par son export web d'Expo, contre la vraie API de la démonstration.
 *
 * <p>Sur un téléphone, l'application appelle l'API directement : aucune politique d'origine ne s'en mêle. Rendue dans
 * un navigateur, elle s'en verrait refuser l'accès — la démonstration n'ouvre pas son API à d'autres origines, et n'a
 * pas à le faire pour un essai. Chaque appel est donc relayé par l'exécuteur des essais (`route.fetch`), qui le porte
 * à la démonstration avec le témoin de session du contexte : la requête, son corps et ses en-têtes sont ceux de
 * l'application, la réponse est celle du serveur. Rien n'est simulé.
 */

const OVH = (process.env['OVH_BASE'] ?? 'https://telesoin.vinaitsolution.com').replace(/\/+$/, '');
export const PORT_MOBILE = process.env['OVH_MOBILE_PORT'] ?? '4321';
export const ADRESSE_MOBILE = `http://localhost:${PORT_MOBILE}`;
const MOBILE = join(__dirname, '..', '..', '..', '..', 'telesoin-mobile');

/** Coupe le réseau de l'application : toute requête échoue comme sans réseau. */
export interface Reseau {
  horsLigne: boolean;
}

async function repond(adresse: string): Promise<boolean> {
  try {
    return (await fetch(adresse)).ok;
  } catch {
    return false;
  }
}

/**
 * Exporte l'application (sauf `OVH_MOBILE_SANS_EXPORT=1`, l'export étant alors réputé à jour) et la sert, si rien ne
 * la sert déjà. Rend de quoi arrêter le serveur lancé ici.
 */
export async function servirLApplicationMobile(): Promise<() => void> {
  if (await repond(ADRESSE_MOBILE)) return () => undefined;
  if (process.env['OVH_MOBILE_SANS_EXPORT'] !== '1') {
    execSync('npm run -s export:web', { cwd: MOBILE, stdio: 'ignore', timeout: 300_000 });
  }
  const serveur: ChildProcess = spawn('python3', ['-m', 'http.server', PORT_MOBILE, '--directory', join(MOBILE, 'dist-web')],
    { stdio: 'ignore' });
  for (let essai = 0; essai < 50 && !(await repond(ADRESSE_MOBILE)); essai += 1) {
    await new Promise((resolution) => setTimeout(resolution, 200));
  }
  return () => serveur.kill();
}

/** Relaie chaque appel de l'application vers la démonstration; hors ligne, l'appel échoue comme sans réseau. */
export async function relayerVersLaDemonstration(page: Page, reseau: Reseau): Promise<void> {
  await page.route('**/api/**', async (route) => {
    if (reseau.horsLigne) return route.abort('internetdisconnected');
    const source = new URL(route.request().url());
    const reponse = await route.fetch({ url: `${OVH}${source.pathname}${source.search}`, maxRedirects: 0 });
    // Le témoin reste au contexte, sous le domaine de la démonstration : l'application n'a pas à le voir.
    const { 'set-cookie': _temoin, ...entetes } = reponse.headers();
    await route.fulfill({ response: reponse, headers: entetes });
  });
}
