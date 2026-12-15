import { expect } from '@playwright/test';

import { filmerLeProfil } from './moteur/tournage';

const RESIDENTE = 'Boucher, Sophie';

/** Acte 10 — le personnel d'une résidence, pour les seuls résidents qui l'autorisent (`profil-milieu-de-vie.md`). */
filmerLeProfil('milieu-de-vie', 'Personnel de milieu de vie', {
  'DEMO-MDV-01': {
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.cliquer(scene.page.getByRole('main').getByRole('link', { name: /Les personnes que j['’]accompagne/ }));
        await expect(scene.titre("Les personnes que j'accompagne")).toBeVisible();
      },
      accueil: (scene) => scene.montrer(scene.page.locator('main .usager').filter({ hasText: RESIDENTE }), 2000),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-MDV-02': {
    gestes: {
      portees: async (scene) => {
        const portees = scene.page.locator('main .usager').filter({ hasText: RESIDENTE }).locator('.droits li');
        await expect(portees.filter({ hasText: 'non autorisé' })).not.toHaveCount(0);
        for (const portee of await portees.all()) await scene.montrer(portee);
      },
      ouvrir: async (scene) => {
        await scene.cliquer(scene.page.getByRole('link', { name: 'Ouvrir son suivi' }));
        await expect(scene.page).toHaveURL(/\/mon-espace\/33333333-/);
        await scene.montrer(scene.titre());
      },
    },
  },
  'DEMO-MDV-03': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/cohorte'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/cohorte'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/tableau-bord/cohorte', '/api/communication/usagers/11111111-1111-4111-8111-111111111111/messages'),
  },
});
