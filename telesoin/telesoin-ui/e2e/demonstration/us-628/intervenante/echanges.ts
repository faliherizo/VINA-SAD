import { Locator, Page, expect } from '@playwright/test';

import { statutDUneEcriture } from '../../../ovh/librairie/api-ovh';
import { enCoulisses, ouvrirLeFil } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { depuis, partage } from './communs';

/** Diapositives 41 à 43 : écrire à un collègue, lire la messagerie des usagers, et ce que le profil ne peut pas ouvrir. */

const COLLEGUE = 'Docteur Gagnon';
/** Un identifiant de dossier (UUID) ou de connexion (« inf.tremblay ») : ce qui ne doit jamais tenir lieu de nom. */
const IDENTIFIANT_BRUT = /[0-9a-f]{8}-[0-9a-f]{4}-|(^|[\s·])[a-z]+\.[a-z.]+($|\s)/;

const vues = (page: Page): Locator => page.getByRole('navigation', { name: 'Vues de la page Messages' });
const collegues = (page: Page): Locator => page.getByLabel('Collègue', { exact: true });

/** « Messages », dans la barre du haut, puis l'une de ses vues. */
async function ouvrirLesMessages(scene: Scene, vue: RegExp, titre: string): Promise<void> {
  if (!(await vues(scene.page).isVisible())) {
    await scene.cliquer(scene.page.getByRole('banner').getByRole('link', { name: /^Messages/ }));
  }
  await scene.cliquer(vues(scene.page).getByRole('link', { name: vue }));
  await expect(scene.titre(titre)).toBeVisible();
}

async function verifierLesAuteurs(auteurs: Locator): Promise<void> {
  for (const auteur of await auteurs.allTextContents()) {
    expect(auteur.trim(), 'chaque auteur se lit par son nom').not.toMatch(IDENTIFIANT_BRUT);
  }
}

/** La messagerie de l'intervenante n'est jamais vide : l'usagère du portail y a son fil. */
async function assurerUnFil(): Promise<void> {
  const fils = await enCoulisses('intervenante', ({ lire }) => lire<readonly unknown[]>('/api/communication/mes-conversations'));
  if (fils.length === 0) await ouvrirLeFil('11111111-1111-4111-8111-111111111111');
}

export const ECHANGES: MisesEnScene = {
  'DEMO-INT-41': {
    depart: depuis('/agenda'),
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLesMessages(scene, /^Échanges entre intervenants/, 'Échanges entre intervenants');
        await scene.cliquer(scene.page.getByRole('button', { name: 'Écrire à un collègue' }));
        await scene.montrer(collegues(scene.page));
      },
      horsEquipe: async (scene) => {
        await expect(collegues(scene.page).locator('option').filter({ hasText: COLLEGUE })).toHaveCount(1);
        await expect(collegues(scene.page).locator('option').filter({ hasText: /Louise/ })).toHaveCount(0);
        // Une liste native ne se déplie pas à l'enregistrement : les collègues y passent l'un après l'autre.
        const nombre = Math.min(await collegues(scene.page).locator('option').count(), 5);
        for (let index = 1; index < nombre; index += 1) await scene.choisir(collegues(scene.page), { index });
      },
      message: async (scene) => {
        const { page } = scene;
        const libelle = await collegues(page).locator('option').filter({ hasText: COLLEGUE }).innerText();
        await scene.choisir(collegues(page), libelle.trim());
        await scene.cliquer(page.getByRole('button', { name: 'Ouvrir le fil' }));
        await scene.taper(page.getByLabel('Message', { exact: true }), scene.suffixe(scene.donnee('message')));
        await scene.cliquer(page.getByRole('button', { name: 'Envoyer', exact: true }));
        await scene.montrer(page.getByRole('log').getByText(scene.suffixe(scene.donnee('message'))), 2000);
      },
    },
    apres: async ({ page }) => {
      expect(await statutDUneEcriture(page, '/api/echanges/a-deux', { compte: String(partage('horsEquipe')['compte']) }),
        'un fil avec l’usagère est refusé par le serveur').toBeGreaterThanOrEqual(400);
    },
  },

  'DEMO-INT-42': {
    avant: assurerUnFil,
    depart: depuis('/echanges'),
    gestes: {
      liste: async (scene) => {
        await ouvrirLesMessages(scene, /^Messagerie avec les usagers/, 'Messagerie et appels');
        const derniers = scene.page.locator('ts-messagerie .fil__date');
        await scene.montrer(derniers, 1800);
        await verifierLesAuteurs(derniers);
      },
      fil: async (scene) => {
        await scene.cliquer(scene.page.locator('ts-messagerie button.fil'));
        const auteurs = scene.page.locator('ts-echanges .message__auteur');
        await expect(auteurs.first()).toBeVisible();
        await verifierLesAuteurs(auteurs);
        await scene.montrer(auteurs.last(), 2000);
      },
    },
  },

  'DEMO-INT-43': {
    depart: depuis('/messagerie'),
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/referentiels'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/referentiels'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur(
      '/api/administration/comptes', '/api/exploitation/etablissements', '/api/etablissement/modules'),
  },
};
