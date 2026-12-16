import { Locator, expect } from '@playwright/test';

import { personneFictive } from '../../../ovh/librairie/nam-ovh';
import { Scene } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { EntreeDuBanc, emettreVersTelesoin, enEchange, inscrireALIndex, reglerLeRecepteur } from './bancs';
import { lireLeDernierMessage, liaison, montrerLeFlux, ouvrir, partirDe } from './communs';
import { montrerLeJournal } from './console';
import { DOSSIER_CLINIQUE, HOPITAL, INDEX_PATIENT } from './liaisons';
import { LOUISE, attendre, consignerUneNote, nouvellesEntrees } from './situations';

/** L'hôpital, le dossier clinique et l'index patient, simulés. */

let versees: readonly EntreeDuBanc[] = [];
let emise = '';

const EXECUTION = process.env['OVH_EXECUTION'] ?? Date.now().toString(36);
const YVETTE = { nom: 'Morin', prenom: 'Yvette', ...personneFictive(EXECUTION, 1, 'MORY') };

const situationDeLouise = ({ page }: Scene): Locator =>
  page.getByRole('region', { name: /^Hospitalisation — .*Tremblay/ }).first();

export const RESEAU_DE_SANTE: MisesEnScene = {
  'DEMO-EXT-04': {
    ...partirDe('/changements-de-situation', async () => {
      emise = new Date().toISOString();
      const bilan = await emettreVersTelesoin('hospitalisation', LOUISE.iclsc);
      expect(bilan.verdict, JSON.stringify(bilan.etapes)).toMatch(/conforme|reussi/i);
    }),
    gestes: {
      liaison: liaison(HOPITAL),
      admission: async (scene) => {
        const entrees = await nouvellesEntrees('sens=emis', emise);
        await montrerLeJournal(scene, HOPITAL, entrees.map(enEchange));
      },
      changement: ouvrir((scene) => scene.montrer(situationDeLouise(scene), 2500)),
      suspendre: async (scene) => {
        const carte = situationDeLouise(scene);
        await scene.choisir(carte.getByLabel('Motif de suspension'), scene.donnee('motif'));
        await scene.taper(carte.getByLabel('Précision'), scene.donnee('precision'));
        await scene.cliquer(carte.getByRole('button', { name: 'Suspendre les services' }));
        await scene.cliquer(scene.page.getByLabel('Afficher aussi les changements déjà décidés'));
        await scene.montrer(scene.page.getByText(/^\s*Services suspendus par /).first(), 2500);
      },
    },
  },
  'DEMO-EXT-05': {
    ...partirDe('/interfaces', async (scene) => {
      await reglerLeRecepteur('accepter');
      const depuis = new Date().toISOString();
      await consignerUneNote(scene.donnee('note'));
      versees = await attendre('la note reçue par le dossier clinique simulé', async () => {
        const recues = (await nouvellesEntrees('sens=recu', depuis)).filter(({ type }) => type.startsWith('MDM'));
        return recues.length > 0 ? recues : undefined;
      });
    }),
    gestes: {
      liaison: liaison(DOSSIER_CLINIQUE),
      flux: ouvrir((scene) => montrerLeFlux(scene, 'dci')),
      message: (scene) => lireLeDernierMessage(scene, 'dci'),
      recu: (scene) => montrerLeJournal(scene, DOSSIER_CLINIQUE, versees.slice(0, 1).map(enEchange)),
    },
  },
  'DEMO-EXT-06': {
    ...partirDe('/registre-usagers', () => inscrireALIndex({
      nam: YVETTE.nam, nom: YVETTE.nom, prenom: YVETTE.prenom, naissance: YVETTE.dateDeNaissance, sexe: 'F',
    })),
    gestes: {
      liaison: liaison(INDEX_PATIENT),
      interroger: ouvrir(async (scene) => {
        const { page } = scene;
        await scene.cliquer(page.getByRole('tab', { name: 'Index patient' }));
        await scene.taper(page.getByLabel('Nom de famille'), YVETTE.nom);
        await scene.taper(page.getByLabel('Prénom', { exact: true }), YVETTE.prenom);
        await scene.fixer(page.getByLabel('Date de naissance'), YVETTE.dateDeNaissance);
        await scene.cliquer(page.getByRole('button', { name: 'Interroger l’index' }));
        await scene.montrer(proposition(scene), 2500);
      }),
      inscrire: async (scene) => {
        await scene.cliquer(proposition(scene).getByRole('button', { name: /^Inscrire/ }));
        await scene.montrer(scene.page.getByText('Fiche créée depuis l’index patient.').first(), 2000);
      },
      relire: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Interroger l’index' }));
        await scene.montrer(proposition(scene).getByText('Déjà au registre, sans écart.'), 2500);
      },
    },
  },
};

const proposition = ({ page }: Scene): Locator =>
  page.getByRole('listitem').filter({ hasText: `${YVETTE.nom}, ${YVETTE.prenom}` }).first();

