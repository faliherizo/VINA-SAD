import { expect } from '@playwright/test';

import type { MisesEnScene } from '../moteur/tournage';
import { EntreeDuBanc, FichierRecu, deposerUnLot, enEchange, fichiersRecusParICLSC, reglerLeRecepteur } from './bancs';
import { lireLeDernierMessage, liaison, montrerLeFlux, ouvrir, partirDe } from './communs';
import { aLHeure, montrerLeJournal } from './console';
import { ENGIN_ICLSC, FICHIERS_ICLSC, LOTS_ICLSC } from './liaisons';
import { LOUISE, attendre, nouvellesEntrees, rendreUnService } from './situations';

/** I-CLSC simulé, dans les deux sens : par messages, par fichier quand le canal est coupé, et en réception. */

const EN_PREMIER = 3;
const SUIVI = '/interfaces';
const ETABLISSEMENT = 'SQ-CN';
let recus: readonly EntreeDuBanc[] = [];
let fichiers: readonly FichierRecu[] = [];
let lot: { readonly nom: string; readonly contenu: string } | null = null;

const maintenant = (): string => new Date().toISOString();

export const ICLSC: MisesEnScene = {
  'DEMO-EXT-01': {
    avant: async () => {
      await reglerLeRecepteur('accepter');
      const depuis = maintenant();
      await rendreUnService('06:00', 'Domicile de l’usagère, visite du matin');
      recus = await attendre('une statistique reçue par I-CLSC simulé', async () => {
        // Le journal du banc masque l'identité de la personne : la statistique s'y reconnaît à son type, non à son nom.
        const entrees = (await nouvellesEntrees('sens=recu', depuis)).filter(({ type, code }) => type.startsWith('DFT') && code === 'AA');
        return entrees.length > 0 ? entrees : undefined;
      });
    },
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await liaison(ENGIN_ICLSC)(scene);
      },
      flux: ouvrir((scene) => montrerLeFlux(scene, 'iclsc')),
      message: (scene) => lireLeDernierMessage(scene, 'iclsc'),
      recu: (scene) => montrerLeJournal(scene, ENGIN_ICLSC, recus.slice(0, EN_PREMIER).map(enEchange)),
    },
  },
  'DEMO-EXT-02': {
    ...partirDe(SUIVI, async () => {
      await reglerLeRecepteur('coupure');
      const depuis = maintenant();
      await rendreUnService('07:00', 'Domicile de l’usagère, seconde visite');
      fichiers = await attendre('un fichier déposé chez I-CLSC simulé', async () => {
        const recusParFichier = fichiersRecusParICLSC(depuis);
        return recusParFichier.length > 0 ? recusParFichier : undefined;
      });
    }),
    gestes: {
      liaison: liaison(FICHIERS_ICLSC),
      flux: ouvrir((scene) => montrerLeFlux(scene, 'iclsc')),
      recu: (scene) => montrerLeJournal(scene, FICHIERS_ICLSC, fichiers.map((un) => ({
        heure: aLHeure(maintenant()), quoi: `Fichier ${un.nom}`, resultat: 'Déposé par SFTP', contenu: un.contenu,
      }))),
    },
    apres: () => reglerLeRecepteur('accepter'),
  },
  'DEMO-EXT-03': {
    ...partirDe('/faits-iclsc', async ({ page }) => {
      lot = deposerUnLot(ETABLISSEMENT, [
        { nature: 'DEMANDE', identifiant: LOUISE.iclsc, objet: 'D-2026-0418', service: 'SOINS_INFIRMIERS', detail: 'Suivi de plaie à domicile' },
        { nature: 'STATUT', identifiant: LOUISE.iclsc, objet: 'D-2026-0418', service: 'SOINS_INFIRMIERS', detail: 'Demande acceptée' },
      ]);
      await attendre('les faits du lot relevés par Télésoin', async () => {
        const lus = await page.request.get('/api/interfaces/iclsc/faits?aDecider=true');
        return lus.ok() && (await lus.text()).includes('D-2026-0418') ? true : undefined;
      });
    }),
    gestes: {
      liaison: liaison(LOTS_ICLSC),
      depose: (scene) => montrerLeJournal(scene, LOTS_ICLSC, [
        { heure: aLHeure(maintenant()), quoi: `Lot ${lot!.nom} déposé par I-CLSC`, resultat: 'Relevé par Télésoin', contenu: lot!.contenu },
      ]),
      faits: ouvrir((scene) => scene.montrer(scene.page.getByRole('region', { name: new RegExp(LOUISE.nom) }).first(), 2500)),
      accepter: async (scene) => {
        const faits = scene.page.getByRole('region', { name: new RegExp(LOUISE.nom) });
        const avant = await faits.count();
        await scene.cliquer(faits.first().getByRole('button', { name: 'Accepter', exact: true }));
        await expect(faits).toHaveCount(avant - 1);
        await scene.tenir(1500);
        await scene.cliquer(scene.page.getByLabel('Afficher aussi les faits déjà décidés'));
        await scene.montrer(scene.page.getByText(/^\s*Accepté par /).first(), 2500);
      },
    },
  },
};
