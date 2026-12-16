import { Locator, expect } from '@playwright/test';

import { ecrireParLApi } from '../../ovh/librairie/api-ovh';
import type { Scene } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';

/** Acte 11 — la logistique des appareils, sans aucune donnée de santé (`profil-parc.md`). */

interface AppareilEcrit {
  readonly numeroDeSerie: string; readonly famille: string; readonly modele: string; readonly usager?: string;
  readonly actes?: readonly string[];
}

/** Une plateforme neuve a un parc vide : les appareils du scénario y entrent hors champ, par le compte du magasinier. */
async function garnirLeParc(scene: Scene): Promise<void> {
  const reponse = await scene.page.request.get('/api/parc?taille=100');
  const { elements } = (await reponse.json()) as { elements: readonly { numeroDeSerie: string }[] };
  const presents = new Set(elements.map((appareil) => appareil.numeroDeSerie));
  const motifs = scene.diapositive.donnees['motifs'] as Readonly<Record<string, string>>;
  const appareils = scene.diapositive.donnees['appareils'] as readonly AppareilEcrit[];
  for (const { numeroDeSerie, famille, modele, usager, actes } of appareils.filter((un) => !presents.has(un.numeroDeSerie))) {
    await ecrireParLApi(scene.page, '/api/parc', { numeroDeSerie, famille, modele });
    for (const acte of actes ?? []) {
      const corps = acte === 'attribution' ? { usager } : { motif: motifs[acte] };
      await ecrireParLApi(scene.page, `/api/parc/${numeroDeSerie}/${acte}`, corps);
    }
  }
}

const inventaire = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Inventaire du parc' });

async function filtrerParEtat(scene: Scene, etat: string): Promise<void> {
  await scene.choisir(scene.page.getByRole('region', { name: 'Filtres du parc' }).getByLabel('État'), etat);
  const lignes = inventaire(scene).locator('tbody tr');
  // Chaque ligne restante porte l'état choisi : le filtre a vraiment agi.
  await expect.poll(async () => (await lignes.count()) > 0 && (await lignes.filter({ hasNotText: etat }).count()) === 0,
    `seuls les appareils « ${etat} » restent`).toBe(true);
  await scene.montrer(lignes, 1500);
}

filmerLeProfil('parc', "Parc d'appareils", {
  'DEMO-PRC-01': {
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      accueil: (scene) => scene.montrer(scene.page.getByRole('navigation', { name: 'Vos espaces' }), 2500),
      navigation: async (scene) => {
        await scene.parcourirLaNavigation();
        await scene.aller('Administration', 'Parc', /^Parc d’appareils$|^Parc d'appareils$/);
      },
    },
  },
  'DEMO-PRC-02': {
    avant: garnirLeParc,
    gestes: {
      etats: async (scene) => {
        for (const etat of scene.diapositive.donnees['etats'] as readonly string[]) await filtrerParEtat(scene, etat);
        await scene.choisir(scene.page.getByRole('region', { name: 'Filtres du parc' }).getByLabel('État'), 'Tous les états');
        const pied = inventaire(scene).locator('nav.pagination');
        for (const [cible, debut] of [['suivante', '11'], ['precedente', '1']] as const) {
          await scene.cliquer(pied.locator(`[data-cible="${cible}"]`));
          await expect(pied.locator('p.etat')).toHaveText(new RegExp(`Lignes ${debut} à`));
          await scene.montrer(pied.locator('p.etat'), 1000);
        }
      },
      aucune: async (scene) => {
        for (const entete of await inventaire(scene).getByRole('columnheader').all()) {
          if ((await entete.innerText()).trim() && (await entete.locator('.ts-lecteur-ecran').count()) === 0) await scene.montrer(entete, 500);
        }
        expect(await scene.page.locator('main').innerText(), 'aucun numéro d’assurance maladie').not.toMatch(/\b[A-Z]{4}[ -]?\d{4}[ -]?\d{4}\b/);
      },
    },
  },
  'DEMO-PRC-03': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/registre-usagers'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/registre-usagers'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/tableau-bord/cohorte', '/api/administration/comptes'),
  },
});
