import { Locator, Page, expect } from '@playwright/test';

import { dansJours, depuis, partage } from '../intervenante/communs';
import { signature, signer } from '../intervenante/plans';
import { typeDePlan } from '../intervenante/preparation';
import { Visite, assurerLaVisiteDAujourdhui } from '../intervenante/visites';
import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { signaturesChezVinaSign } from './bancs';
import { dejaEnPlace, liaison, ouvrir, partirDe } from './communs';
import { aLHeure, montrerLeJournal } from './console';
import { VINASIGN } from './liaisons';
import { LOUISE } from './situations';

/** La signature électronique par VinaSign, son horodatage, et la signature manuscrite de l'usagère. */

const PLAN = partage('plan');
const VOIE = 'signatureFournisseur';
const SIGNATURE_DE_L_USAGER = 'signatureDeLUsager';

interface Module { readonly module: string; readonly champs: readonly { readonly cle: string }[]; readonly enVigueur: Readonly<Record<string, string>> }

/** Hors champ : un paramètre de l'établissement, dans le module qui le déclare. */
const fixerLeParametre = (cle: string, valeur: string): Promise<void> => enCoulisses('administration', async ({ lire, ecrire }) => {
  const module = (await lire<readonly Module[]>('/api/administration/parametres')).find(({ champs }) => champs.some((un) => un.cle === cle));
  if (!module) throw new Error(`Paramètre « ${cle} » absent.`);
  if (module.enVigueur[cle] === valeur) return;
  await ecrire(`/api/administration/parametres/${module.module}/${cle}`, { valeur, effectifDu: null }, 'put');
});

const champDeLaVoie = (scene: Scene): Locator =>
  scene.page.getByRole('combobox', { name: new RegExp(`^${motif(scene.donnee('parametre'))}`) });

let titreDuPlan = '';
let signeDepuis = '';
let adresseDuService = '';

/** Un service confirmé ne se signe plus : une reprise de la diapositive prend le passage suivant, au même domicile. */
async function visiteASigner(scene: Scene, passage = 1): Promise<Visite> {
  const lieu = passage === 1 ? scene.donnee('lieu') : `${scene.donnee('lieu')}, passage ${passage}`;
  const visite = await assurerLaVisiteDAujourdhui(scene, scene.donnee('heure'), lieu);
  const { serviceRendu } = await enCoulisses('intervenante', ({ lire }) =>
    lire<{ serviceRendu: unknown }>(`/api/services-rendus/occurrences/${visite.identifiant}`));
  return serviceRendu ? visiteASigner(scene, passage + 1) : visite;
}

async function creerLePlan(): Promise<void> {
  titreDuPlan = `${PLAN['titre']} (${aLHeure(new Date().toISOString())})`;
  await enCoulisses('intervenante', async (coulisses) => {
    await coulisses.ecrire(`/api/plans-d-intervention/usagers/${LOUISE.identifiant}`, {
      type: await typeDePlan(coulisses, PLAN['type']!), titre: titreDuPlan,
      contenu: { enVigueurLe: dansJours(0), elements: [{
        problematique: PLAN['problematique'], objectif: PLAN['objectif'], moyens: PLAN['moyens'], etat: 'ACTIF', responsables: [],
      }] },
    });
  });
}

async function tracerLaSignature(scene: Scene): Promise<void> {
  const zone = scene.page.locator('canvas.zone');
  await scene.pointer(zone);
  const boite = (await zone.boundingBox())!;
  const point = (part: number): readonly [number, number] => [
    boite.x + boite.width * (0.15 + 0.7 * part),
    boite.y + boite.height * (0.55 + 0.22 * Math.sin(part * 22) * (1 - part * 0.5)),
  ];
  await scene.page.mouse.move(...point(0));
  await scene.page.mouse.down();
  for (let pas = 1; pas <= 60; pas += 1) {
    await scene.page.mouse.move(...point(pas / 60));
    await scene.tenir(25);
  }
  await scene.page.mouse.up();
  await scene.montrer(scene.page.getByText('Signature tracée.'));
}

const versions = (page: Page): Locator => page.getByRole('list', { name: 'Versions du service rendu' });

export const SIGNATURE: MisesEnScene = {
  'DEMO-EXT-08': {
    ...partirDe('/parametres', () => fixerLeParametre(VOIE, 'interne')),
    gestes: {
      liaison: liaison(VINASIGN),
      interne: ouvrir((scene) => scene.montrer(champDeLaVoie(scene), 2500)),
      vinasign: async (scene) => {
        await scene.choisir(champDeLaVoie(scene), 'VinaSign');
        await scene.cliquer(scene.page.getByRole('button', { name: `Fixer ${scene.donnee('parametre')}` }));
        await expect(scene.page.getByText(new RegExp(`${motif(scene.donnee('parametre'))} — en vigueur :\\s*VinaSign`)).first()).toBeVisible();
        await scene.montrer(champDeLaVoie(scene), 2500);
      },
    },
  },
  'DEMO-EXT-09': {
    ...partirDe(`/usagers/${LOUISE.identifiant}/plans`, async () => {
      await fixerLeParametre(VOIE, 'vinasign');
      await creerLePlan();
      signeDepuis = new Date().toISOString();
    }),
    gestes: {
      lire: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: `Lire le plan ${titreDuPlan}` }));
        await scene.montrer(signature(scene.page), 1500);
      },
      signer: async (scene) => {
        await signer(scene);
        await scene.montrer(signature(scene.page).getByText(/Empreinte SHA-256 du contenu signé/).first(), 2000);
      },
      verifier: async (scene) => {
        await scene.cliquer(signature(scene.page).getByRole('button', { name: 'Vérifier la signature' }));
        await scene.montrer(signature(scene.page).getByText(/Contenu intact/).first(), 1500);
        await scene.montrer(signature(scene.page).getByText(/sceau valide \(VinaSign\).*horodaté par une autorité tierce/).first(), 3000);
      },
      journal: (scene) => montrerLeJournal(scene, VINASIGN, signaturesChezVinaSign(signeDepuis)),
    },
  },
  'DEMO-EXT-10': {
    avant: async (scene) => {
      await fixerLeParametre(VOIE, 'vinasign');
      await fixerLeParametre(SIGNATURE_DE_L_USAGER, 'true');
      const visite = await visiteASigner(scene);
      adresseDuService = `/agenda/occurrences/${visite.identifiant}/service-rendu`;
      await depuis(adresseDuService)(scene);
    },
    depart: dejaEnPlace,
    gestes: {
      mecanisme: async (scene) => {
        await scene.choisir(scene.page.getByLabel('Mécanisme de confirmation'), scene.donnee('mecanisme'));
        await scene.choisir(scene.page.getByLabel('Statut de réalisation'), 'Réalisé');
      },
      relire: async (scene) => {
        await scene.montrer(scene.page.getByLabel('Récapitulatif à signer'), 2500);
        await scene.taper(scene.page.getByLabel('Nom de qui signe'), scene.donnee('signataire'));
      },
      tracer: tracerLaSignature,
      confirmer: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Confirmer le service' }));
        await scene.montrer(versions(scene.page), 1500);
        await scene.montrer(scene.page.getByRole('img', { name: /^Tracé de la signature de / }).first(), 2500);
        await scene.montrer(scene.page.getByText(/^\s*Sceau(?: :)? VinaSign/).first(), 2500);
      },
    },
    apres: async () => {
      await fixerLeParametre(SIGNATURE_DE_L_USAGER, 'false');
      await fixerLeParametre(VOIE, 'plateforme');
    },
  },
};
