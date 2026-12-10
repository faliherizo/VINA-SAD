import { test } from '@playwright/test';
import { ecrireLeReleve } from './sortie';
import COMPTES from '../donnees/comptes-ovh.json' with { type: 'json' };
import { Role, seConnecter } from '../librairie/ovh';

// Sonde (hors campagne, OVH_SONDES=1) : les écrans que la navigation ouvre à chaque profil.
test('sonde des accès par profil', async ({ page }) => {
  test.setTimeout(20 * 60_000);
  const parRole: Record<string, string[]> = {};
  for (const role of Object.keys(COMPTES.comptes) as Role[]) {
    try {
      await seConnecter(page, role);
      const reponse = await page.request.get('/api/navigation?surface=WEB');
      parRole[role] = reponse.ok() ? ((await reponse.json()) as { chemin: string }[]).map((e) => e.chemin).sort() : [`HTTP ${reponse.status()}`];
    } catch (erreur) {
      parRole[role] = [`ERREUR ${String(erreur).slice(0, 200)}`];
    }
  }
  ecrireLeReleve('acces-par-role.json', parRole);
});
