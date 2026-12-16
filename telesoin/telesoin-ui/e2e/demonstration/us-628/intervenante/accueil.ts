import { Locator, Page, expect } from '@playwright/test';

import type { MisesEnScene } from '../moteur/tournage';
import { depuis } from './communs';

/** Diapositives 1 à 3 : l'arrivée, le tableau de bord et l'aide de l'écran, en français. */

const alertes = (page: Page): Locator => page.getByRole('region', { name: 'File des alertes' });
const niveau = (page: Page, nom: string): Locator =>
  page.getByRole('group', { name: 'Filtrer par niveau' }).getByRole('button', { name: nom, exact: true });

export const ACCUEIL: MisesEnScene = {
  'DEMO-INT-01': {
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await expect(scene.titre('Ma journée')).toBeVisible();
      },
      accueil: async (scene) => {
        await scene.montrer(scene.titre('Ma journée'), 2500);
        await scene.montrer(scene.page.getByRole('navigation', { name: 'Résumé de la journée' }), 1500);
      },
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },

  'DEMO-INT-02': {
    depart: depuis('/accueil'),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Ma journée', 'Tableau de bord', 'Tableau de bord populationnel');
        for (const compteur of [/^Alertes ouvertes$/, /^Urgentes ou critiques$/, /^Délai dépassé$/, /^Alerte la plus ancienne$/]) {
          await scene.montrer(scene.page.locator('main').getByText(compteur), 700);
        }
      },
      filtrer: async (scene) => {
        for (const nom of ['Critiques', 'Toutes']) {
          await scene.cliquer(niveau(scene.page, nom));
          await expect(niveau(scene.page, nom)).toHaveAttribute('aria-pressed', 'true');
          await scene.montrer(alertes(scene.page));
        }
      },
      actualiser: async (scene) => {
        const relue = scene.page.waitForResponse((reponse) => reponse.url().includes('/api/tableau-bord/'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Actualiser' }));
        expect((await relue).status(), 'la file est relue').toBe(200);
        await scene.montrer(alertes(scene.page));
      },
    },
  },

  'DEMO-INT-03': {
    depart: depuis('/tableau-bord'),
    gestes: {
      agenda: async (scene) => {
        await scene.aller('Agenda et tournées', 'Agenda', 'Agenda');
        await scene.montrer(scene.page.getByRole('group', { name: 'Agenda, une colonne par jour' }));
      },
      aide: async (scene) => {
        const barre = scene.page.getByRole('banner');
        await scene.cliquer(barre.locator('[aria-expanded]').last());
        await scene.cliquer(barre.getByRole('link', { name: "Mode d'emploi de cet écran" }));
        await expect(scene.titre("Mode d'emploi")).toBeVisible();
        await scene.montrer(scene.page.getByRole('heading', { level: 2, name: scene.donnee('section') }), 2500);
      },
      fermer: async (scene) => {
        await scene.aller('Agenda et tournées', 'Agenda', 'Agenda');
        await scene.montrer(scene.titre('Agenda'));
      },
    },
  },
};
