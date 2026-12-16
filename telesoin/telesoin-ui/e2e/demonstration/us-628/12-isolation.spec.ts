import { Locator, expect } from '@playwright/test';

import { BAS_SAINT_LAURENT, EtablissementDuFilm, GASPESIE, ficheDe, namDe, preparerLesDeuxEtablissements } from './isolation/preparation';
import { identifiantDe } from './moteur/comptes';
import { Scene } from './moteur/scene';
import { MiseEnScene, filmerLeProfil } from './moteur/tournage';

/** Acte 12 — les établissements des lots 1 et 2, étanches l'un à l'autre (`profil-isolation.md`). */

const ligne = (scene: Scene, texte: string): Locator => scene.page.locator('main').getByRole('row').filter({ hasText: texte });
const nomAffiche = ({ nom, prenom }: EtablissementDuFilm['usagers'][number]): string => `${nom}, ${prenom}`;

async function ouvrirLeRegistre(scene: Scene): Promise<void> {
  await scene.aller('Suivi', 'Usagers', 'Registre des usagers');
}

async function montrerLesSiens(scene: Scene, chez: EtablissementDuFilm, ailleurs: EtablissementDuFilm): Promise<void> {
  for (const personne of chez.usagers) await scene.montrer(ligne(scene, nomAffiche(personne)), 1500);
  for (const personne of ailleurs.usagers) await expect(ligne(scene, nomAffiche(personne))).toHaveCount(0);
}

const recherche = (scene: Scene): Locator => scene.page.getByRole('searchbox').first();

/** Cherche une personne de l'autre établissement : la recherche n'en trouve aucune. */
async function chercherEnVain(scene: Scene, terme: string): Promise<void> {
  await scene.taper(recherche(scene), terme);
  await scene.montrer(scene.page.getByText('Aucune fiche ne correspond à cette recherche'), 2500);
}

async function montrerLesComptes(scene: Scene, chez: EtablissementDuFilm, ailleurs: EtablissementDuFilm): Promise<void> {
  for (const role of [chez.administration, chez.intervenante]) await scene.montrer(ligne(scene, identifiantDe(role)), 1500);
  for (const role of [ailleurs.administration, ailleurs.intervenante]) await expect(ligne(scene, identifiantDe(role))).toHaveCount(0);
}

/** Hors champ : le serveur refuse de lui-même la fiche de l'autre établissement, sans dire qu'elle existe. */
async function verifierLeRefusDeLaFiche(scene: Scene, ailleurs: EtablissementDuFilm): Promise<void> {
  const refus = await scene.page.request.get(`/api/registre-usagers/${ficheDe(ailleurs)}`);
  expect([403, 404], `fiche de ${ailleurs.code} : ${refus.status()}`).toContain(refus.status());
  const trouvees = await scene.page.request.get(`/api/registre-usagers?terme=${namDe(ailleurs, 0)}`);
  expect((await trouvees.json() as { content?: readonly unknown[]; elements?: readonly unknown[] }), 'recherche par numéro')
    .toMatchObject({ totalElements: 0 });
}

/** L'intervenante d'un établissement : son registre, puis ce qu'elle ne trouve pas chez l'autre. */
const registreDe = (chez: EtablissementDuFilm, ailleurs: EtablissementDuFilm): MiseEnScene => ({
  avant: preparerLesDeuxEtablissements,
  gestes: {
    connexion: (scene) => scene.seConnecter(),
    registre: ouvrirLeRegistre,
    siens: (scene) => montrerLesSiens(scene, chez, ailleurs),
    nom: (scene) => chercherEnVain(scene, ailleurs.usagers[0]!.nom),
    nam: (scene) => chercherEnVain(scene, namDe(ailleurs, 0)),
  },
  apres: (scene) => verifierLeRefusDeLaFiche(scene, ailleurs),
});

const comptesDe = (chez: EtablissementDuFilm, ailleurs: EtablissementDuFilm): MiseEnScene => ({
  avant: preparerLesDeuxEtablissements,
  gestes: {
    connexion: async (scene) => {
      await scene.seConnecter();
      await scene.aller('Administration', "Comptes de l'établissement", "Comptes de l'établissement");
    },
    siens: (scene) => montrerLesComptes(scene, chez, ailleurs),
  },
});

filmerLeProfil('isolation', 'Deux établissements, deux dossiers étanches', {
  'DEMO-ISO-01': {
    avant: preparerLesDeuxEtablissements,
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.aller('Administration', 'Registre des établissements', 'Registre des établissements');
      },
      lots: async (scene) => {
        for (const { code } of [GASPESIE, BAS_SAINT_LAURENT]) await scene.montrer(ligne(scene, code), 1800);
      },
      administrateurs: async (scene) => {
        for (const { code, administration } of [GASPESIE, BAS_SAINT_LAURENT]) {
          await scene.cliquer(ligne(scene, code).getByRole('button', { name: /^Administrateurs/ }));
          await scene.montrer(scene.page.locator('#panneau-administrateurs').getByText(identifiantDe(administration)), 1800);
        }
      },
    },
  },
  'DEMO-ISO-02': registreDe(GASPESIE, BAS_SAINT_LAURENT),
  'DEMO-ISO-03': {
    avant: preparerLesDeuxEtablissements,
    gestes: {
      adresse: async (scene) => {
        await scene.page.goto(`/usagers/${ficheDe(BAS_SAINT_LAURENT)}/fiche`, { waitUntil: 'networkidle' });
        await expect(scene.page.locator('main')).not.toContainText(BAS_SAINT_LAURENT.usagers[0]!.nom);
        await scene.montrer(scene.page.locator('main'), 2500);
      },
    },
    apres: (scene) => verifierLeRefusDeLaFiche(scene, BAS_SAINT_LAURENT),
  },
  'DEMO-ISO-04': comptesDe(GASPESIE, BAS_SAINT_LAURENT),
  'DEMO-ISO-05': registreDe(BAS_SAINT_LAURENT, GASPESIE),
  'DEMO-ISO-06': comptesDe(BAS_SAINT_LAURENT, GASPESIE),
});
