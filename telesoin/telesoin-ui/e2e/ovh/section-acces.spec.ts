import { expect, test } from '@playwright/test';

import DONNEES from './donnees/acces-par-profil.json' with { type: 'json' };
import { Role, casOvh, seConnecter } from './librairie/ovh';

/**
 * Accès par profil (campagne-ovh.md, section A) : chaque compte de démonstration ne voit que ses écrans, et le
 * serveur refuse le reste — l'écran comme l'API. Lecture seule : rien n'est écrit.
 */
interface AccesDuProfil {
  readonly profil: Role;
  readonly ecrans: readonly string[];
  readonly ecranTemoin: string;
  readonly ecranRefuse: string;
  readonly apiRefusees: readonly string[];
}

const REFUS = [401, 403, 404];

test.describe('Campagne OVH — section A : accès par profil', () => {
  for (const id of Object.keys(DONNEES).filter((cle) => cle.startsWith('OVH-A-'))) {
    casOvh(DONNEES, id, async ({ page, donnees }) => {
      const acces = donnees as unknown as AccesDuProfil;
      await seConnecter(page, acces.profil);

      // Refus par défaut : le serveur ouvre exactement ces écrans, ni un de plus ni un de moins.
      const navigation = await page.request.get('/api/navigation?surface=WEB');
      expect(navigation.ok()).toBeTruthy();
      const ouverts = ((await navigation.json()) as { chemin: string }[]).map((ecran) => ecran.chemin).sort();
      expect(ouverts, `écrans ouverts au profil ${acces.profil}`).toEqual([...acces.ecrans].sort());

      await page.goto(acces.ecranTemoin);
      await expect(page).toHaveURL(new RegExp(`${acces.ecranTemoin.replace(/[/-]/g, '\\$&')}(?:[/?#]|$)`));
      await expect(page.getByText('Écran non accessible')).toHaveCount(0);
      await expect(page.locator('main')).toBeVisible();

      for (const adresse of acces.apiRefusees) {
        const reponse = await page.request.get(adresse);
        expect(REFUS, `${acces.profil} : GET ${adresse} refusé par le serveur (reçu ${reponse.status()})`)
          .toContain(reponse.status());
      }

      await page.goto(acces.ecranRefuse);
      await expect(page.getByText('Écran non accessible').first()).toBeVisible();
      await expect(page).not.toHaveURL(new RegExp(`${acces.ecranRefuse.replace(/[/-]/g, '\\$&')}$`));
    });
  }
});
