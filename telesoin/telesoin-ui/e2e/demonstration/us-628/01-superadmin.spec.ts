import { expect } from '@playwright/test';

import { filmerLeProfil } from './moteur/tournage';

/** Acte 1 — la plateforme unique, ses établissements et ses modules (`profil-superadmin.md`). */
filmerLeProfil('superadmin', 'Super-administration de la plateforme', {
  'DEMO-SUP-01': {
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.aller('Administration', 'Registre des établissements', 'Registre des établissements');
      },
      accueil: (scene) => scene.montrer(scene.page.locator('main table').first(), 2500),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-SUP-02': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', "Vue d'ensemble des établissements", "Vue d'ensemble des établissements");
        await scene.montrer(scene.page.locator('main table').first());
      },
      filtrer: async (scene) => {
        const licences = scene.page.getByLabel('Licences', { exact: true });
        await scene.choisir(licences, 'En alerte seulement');
        await scene.cliquer(scene.page.getByRole('button', { name: 'Afficher', exact: true }));
        await scene.tenir();
        await scene.choisir(licences, 'Toutes');
        await scene.cliquer(scene.page.getByRole('button', { name: 'Afficher', exact: true }));
        await expect(scene.page.locator('main')).toContainText(/Établissements retenus/);
      },
      ligne: async (scene) => {
        for (const code of ['SQ-CN', 'SQ-AT']) await scene.montrer(scene.page.getByRole('row').filter({ hasText: code }));
      },
      aucune: async (scene) => {
        await scene.montrer(scene.page.locator('main table thead').first(), 1500);
        expect(await scene.page.locator('main').innerText()).not.toMatch(/\b[A-Z]{4} ?\d{4} ?\d{4}\b/);
      },
    },
  },
  'DEMO-SUP-03': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Catalogue des modules', 'Catalogue des modules');
        await scene.montrer(scene.page.locator('main table').first());
      },
      nature: async (scene) => {
        for (const nature of ['Socle, toujours actif', 'Activable par établissement']) {
          await scene.montrer(scene.page.getByRole('row').filter({ hasText: nature }));
        }
      },
      offre: async (scene) => {
        const ligne = scene.page.getByRole('row').filter({ hasText: 'Activable par établissement' }).filter({ has: scene.page.locator('summary') });
        await scene.cliquer(ligne.first().locator('summary').last());
      },
    },
  },
  'DEMO-SUP-04': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/taches'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/taches'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/taches', '/api/tableau-bord/cohorte'),
  },
});
