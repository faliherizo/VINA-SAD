import { expect } from '@playwright/test';

import { ouvrirLeFil } from './moteur/coulisses';
import { filmerLeProfil } from './moteur/tournage';

const LOUISE = '11111111-1111-4111-8111-111111111111';

/** Acte 9 — le proche aidant, dans la limite de ce que Louise Tremblay lui ouvre (`profil-proche-aidant.md`). */
filmerLeProfil('proche-aidant', 'Proche aidant', {
  'DEMO-PRO-01': {
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.cliquer(scene.page.getByRole('main').getByRole('link', { name: /Les personnes que j['’]accompagne/ }));
        await expect(scene.titre("Les personnes que j'accompagne")).toBeVisible();
      },
      accueil: (scene) => scene.montrer(scene.page.locator('main .usager').filter({ hasText: 'Tremblay, Louise' }), 2000),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-PRO-02': {
    gestes: {
      portees: async (scene) => {
        const portees = scene.page.locator('main .usager').filter({ hasText: 'Tremblay, Louise' }).locator('.droits li');
        await expect(portees).toHaveCount(3);
        for (const portee of await portees.all()) await scene.montrer(portee);
      },
      qui: (scene) => scene.montrer(scene.page.locator('main .usager .meta').filter({ hasText: 'Proche aidant' }), 1800),
      ouvrir: async (scene) => {
        await scene.cliquer(scene.page.getByRole('link', { name: 'Ouvrir son suivi' }));
        await expect(scene.page).toHaveURL(new RegExp(`/mon-espace/${LOUISE}$`));
        await scene.montrer(scene.titre());
      },
    },
  },
  'DEMO-PRO-03': {
    avant: () => ouvrirLeFil(LOUISE),
    gestes: {
      ouvrir: (scene) => scene.ouvrirLeFilDeMessages('Louise'),
      ecrire: (scene) => scene.ecrireAuFil(scene.suffixe(scene.donnee('message'))),
    },
  },
  'DEMO-PRO-04': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/registre-usagers'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/registre-usagers'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/registre-usagers/recherche?nom=Boucher&page=0&taille=10', '/api/communication/usagers/33333333-3333-4333-8333-333333333333/messages'),
  },
});
