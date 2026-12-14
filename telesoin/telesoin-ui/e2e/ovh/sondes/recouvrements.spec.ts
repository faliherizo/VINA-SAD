import { test } from '@playwright/test';
import { ecrireLeReleve } from './sortie';
import COMPTES from '../donnees/comptes-ovh.json' with { type: 'json' };
import { Role, seConnecter } from '../librairie/ovh';
import {
  verifierAucunAvisColle,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierAucuneCarteSansMarge,
  verifierLesChampsAlignes,
} from '../../librairie/mise-en-page';

// Sonde (hors campagne, OVH_SONDES=1) : balaye chaque écran ouvert sur OVH et note les recouvrements.
const SORTIE = 'recouvrements-' + (process.env['SONDE_LARGEURS'] ?? '360,1280').replace(',', '-') + '.json';
const LARGEURS = (process.env['SONDE_LARGEURS'] ?? '360,1280').split(',').map(Number);
const ROLES = (process.env['SONDE_ROLES']?.split(',') ?? Object.keys(COMPTES.comptes)) as Role[];

test('sonde des recouvrements sur OVH', async ({ page }) => {
  test.setTimeout(4 * 60 * 60_000);
  const vus = new Set<string>();
  const constats: { role: string; chemin: string; largeur: number; defaut: string }[] = [];
  for (const role of ROLES) {
    try {
      // La session du rôle précédent ferait sauter l'écran de connexion : chaque rôle repart sans témoin.
      await page.context().clearCookies();
      await seConnecter(page, role);
    } catch (erreur) {
      constats.push({ role, chemin: '(connexion)', largeur: 0, defaut: String(erreur).slice(0, 300) });
      continue;
    }
    const reponse = await page.request.get('/api/navigation?surface=WEB');
    if (!reponse.ok()) continue;
    const ecrans = (await reponse.json()) as { chemin: string }[];
    for (const { chemin } of ecrans) {
      if (chemin.includes(':') || vus.has(chemin)) continue;
      vus.add(chemin);
      for (const largeur of LARGEURS) {
        await page.setViewportSize({ width: largeur, height: largeur < 600 ? 800 : 1000 });
        await page.goto(chemin);
        await page.waitForLoadState('networkidle').catch(() => undefined);
        await page.waitForTimeout(800);
        for (const verifier of [verifierAucunRecouvrementGeneral, verifierAucunTexteRecouvert, verifierAucunDebordement,
          verifierAucunAvisColle, verifierAucuneCarteSansMarge, verifierLesChampsAlignes]) {
          try {
            await verifier(page, chemin);
          } catch (erreur) {
            constats.push({ role, chemin, largeur, defaut: String((erreur as Error).message).split('\n').slice(0, 14).join(' | ') });
          }
        }
        ecrireLeReleve(SORTIE, constats);
      }
    }
  }
  ecrireLeReleve(SORTIE, constats);
});
