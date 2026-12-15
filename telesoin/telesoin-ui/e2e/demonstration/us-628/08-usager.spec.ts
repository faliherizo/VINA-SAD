import { expect } from '@playwright/test';

import { ouvrirLeFil } from './moteur/coulisses';
import { REPETITION, nomExact } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';

const LOUISE = '11111111-1111-4111-8111-111111111111';

/** Acte 8 — Louise Tremblay, la personne suivie : son portail, puis son téléphone (`profil-usager.md`). */
filmerLeProfil('usager', 'Usagère', {
  'DEMO-USA-01': {
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      accueil: (scene) => scene.montrer(scene.titre(), 1800),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-USA-02': {
    gestes: {
      saisir: async (scene) => {
        await scene.aller('Accueil', undefined, 'Bonjour');
        await scene.cliquer(scene.page.getByRole('button', { name: 'Saisir ma mesure' }));
        await scene.taper(scene.page.getByRole('spinbutton'), scene.donnee('valeurRefusee'));
        const envoyer = scene.page.getByRole('button', { name: nomExact('Envoyer') });
        await expect(envoyer).toBeDisabled();
        await scene.montrer(envoyer);
      },
      envoyer: async (scene) => {
        await scene.taper(scene.page.getByRole('spinbutton'), scene.donnee('valeurDuJour'));
        const envoyer = scene.page.getByRole('button', { name: nomExact('Envoyer') });
        await expect(envoyer).toBeEnabled();
        // La mesure du jour n'est attendue qu'une fois : la répétition ne la dépense pas.
        if (REPETITION) return;
        await scene.cliquer(envoyer);
        await scene.montrer(scene.page.locator('.historique li').filter({ hasText: scene.donnee('valeurDuJour') }), 2000);
      },
    },
  },
  'DEMO-USA-03': {
    avant: () => ouvrirLeFil(LOUISE),
    gestes: {
      ouvrir: (scene) => scene.ouvrirLeFilDeMessages('Louise'),
      ecrire: (scene) => scene.ecrireAuFil(scene.suffixe(scene.donnee('message'))),
      urgence: async (scene) => {
        await scene.aller('Accueil', undefined, 'Bonjour');
        await scene.montrer(scene.page.getByRole('note').filter({ hasText: '911' }), 2000);
      },
    },
  },
  'DEMO-USA-04': {
    gestes: {
      compte: async (scene) => {
        await scene.ouvrirMonCompte();
        await scene.montrer(scene.page.getByRole('region', { name: 'Qui a accès à mon suivi' }).locator('.acces__ligne'), 2200);
      },
      retrait: (scene) => scene.montrer(scene.page.getByRole('button', { name: /Retirer l['’]accès de/ }), 2200),
    },
  },
  'DEMO-USA-05': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/demandes'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/demandes'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/demandes', '/api/taches'),
  },
  'DEMO-USA-06': {
    gestes: {
      connexion: (scene) => scene.seConnecterAuTelephone(),
      onglets: async (scene) => {
        for (const onglet of await scene.page.getByRole('tab').all()) {
          await scene.cliquer(onglet);
          await scene.tenir();
        }
      },
    },
  },
  'DEMO-USA-07': {
    gestes: {
      ecrire: async (scene) => {
        await scene.cliquer(scene.page.getByRole('tab', { name: /Messages|Messagerie/ }));
        const message = scene.suffixe(scene.donnee('message'));
        await scene.taper(scene.page.getByRole('textbox').last(), message);
        await scene.cliquer(scene.page.getByRole('button', { name: /^Envoyer/ }));
        await expect(scene.page.getByText(message).last()).toBeVisible();
      },
      recu: (scene) => scene.montrer(scene.page.getByText(scene.suffixe(scene.donnee('message'))).last(), 2000),
    },
  },
  'DEMO-USA-08': {
    gestes: {
      sante: async (scene) => {
        await scene.cliquer(scene.page.getByRole('tab', { name: /santé/i }));
        for (const titre of (await scene.page.getByRole('heading').all()).slice(0, 4)) await scene.montrer(titre);
      },
    },
  },
  'DEMO-USA-09': {
    gestes: {
      compte: async (scene) => {
        await scene.cliquer(scene.page.getByRole('tab', { name: /compte/i }));
        await scene.montrer(scene.page.getByRole('heading', { name: 'Qui a accès à mes données' }), 1200);
        await scene.montrer(scene.page.getByText('proche.demonstration', { exact: true }), 2000);
      },
    },
  },
});
