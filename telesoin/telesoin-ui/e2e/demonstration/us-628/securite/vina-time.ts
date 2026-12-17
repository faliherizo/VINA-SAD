import { spawnSync } from 'node:child_process';

import { Locator, expect } from '@playwright/test';

import { dansJours, partage } from '../intervenante/communs';
import { signature, signer } from '../intervenante/plans';
import { typeDePlan } from '../intervenante/preparation';
import { enCoulisses } from '../moteur/coulisses';
import { fixerLeParametre } from '../moteur/parametres';
import { Scene, motif } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { liaison, partirDe } from '../systemes/communs';
import { Echange, Liaison, aLHeure, montrerLeJournal } from '../systemes/console';
import { LOUISE } from '../systemes/situations';

/**
 * Diapositives 6 et 7 de l'acte 15 : VINA Time, l'autorité d'horodatage livrée avec VinaSign (US-653, ADR-0273). La
 * signature reste celle de Télésoin; l'heure, elle, est attestée par un tiers selon la norme RFC 3161.
 */

const VOIE = 'signatureFournisseur';
const HORODATAGE_DES_PLANS = 'horodatageVersionDePlan';
const PLAN = partage('plan');
const AUTORITE = 'telesoin-tournage-vinasign-icp-1';

export const VINA_TIME: Liaison = {
  cle: 'vina-time', nom: 'VINA Time', remplace: "l'autorité d'horodatage de l'organisme; VINA Time est un produit de VINA, ici sur un bac à sable",
  sens: 'echange', protocole: 'Requête d’horodatage RFC 3161 par HTTP',
  faits: {
    'Ce que VINA Time reçoit': "l'empreinte SHA-256 du document signé, jamais son texte",
    'Ce qu’il rend': "un jeton daté, signé par l'autorité, que Télésoin vérifie avec le certificat de l'autorité",
    'Selon le document': "l'établissement décide : signature seule, horodatage si l'autorité répond, ou horodatage obligatoire",
    'En production': "l'autorité retenue par l'organisme, en HTTPS",
  },
};

const champ = (scene: Scene, cle: string): Locator =>
  scene.page.getByRole('combobox', { name: new RegExp(`^${motif((scene.diapositive.donnees['parametres'] as Record<string, string>)[cle]!)}`) });

async function fixer(scene: Scene, cle: string, choix: string): Promise<void> {
  const libelle = (scene.diapositive.donnees['parametres'] as Record<string, string>)[cle]!;
  await scene.choisir(champ(scene, cle), choix);
  await scene.cliquer(scene.page.getByRole('button', { name: `Fixer ${libelle}` }));
  await expect(scene.page.getByText(new RegExp(`${motif(libelle)} — en vigueur :\\s*${motif(choix)}`)).first()).toBeVisible();
  await scene.montrer(champ(scene, cle), 2000);
}

let titreDuPlan = '';
let signeDepuis = '';

const MOIS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/** Ce que l'autorité a consigné depuis la signature, ligne à ligne : « [16/Dec/2026 20:30:26] "POST /tsa HTTP/1.1" 200 ». */
function demandesDeJeton(depuis: string): readonly Echange[] {
  // Le serveur de l'autorité consigne ses requêtes sur la sortie d'erreur : les deux flux sont lus.
  const sortie = spawnSync('docker', ['logs', '--since', depuis, AUTORITE], { encoding: 'utf8' });
  const journal = `${sortie.stdout}\n${sortie.stderr}`;
  return journal.split('\n').flatMap((ligne) => {
    const trouve = /\[(\d{2})\/(\w{3})\/(\d{4}) (\d{2}:\d{2}:\d{2})\] "POST \/tsa[^"]*" (\d{3})/.exec(ligne);
    if (!trouve) return [];
    const [, jour, mois, annee, heure, statut] = trouve;
    const instant = `${annee}-${String(MOIS.indexOf(mois!) + 1).padStart(2, '0')}-${jour}T${heure}Z`;
    return [{ heure: aLHeure(instant), quoi: 'Demande de jeton d’horodatage (RFC 3161), pour une empreinte',
      resultat: statut === '200' ? 'Jeton daté et signé, rendu' : `Refusée (${statut})` }];
  });
}

export const HORODATAGE: MisesEnScene = {
  'DEMO-SEC-06': {
    ...partirDe('/parametres', async () => {
      await fixerLeParametre(VOIE, 'vinasign');
      await fixerLeParametre(HORODATAGE_DES_PLANS, 'si-offert');
    }),
    gestes: {
      liaison: liaison(VINA_TIME),
      signature: async (scene) => {
        await scene.page.goto('/parametres', { waitUntil: 'networkidle' });
        await expect(scene.titre('Paramètres')).toBeVisible();
        await fixer(scene, 'signature', 'Signature interne de Télésoin');
      },
      horodatage: (scene) => fixer(scene, 'horodatage', 'Horodatage obligatoire'),
    },
  },
  'DEMO-SEC-07': {
    ...partirDe(`/usagers/${LOUISE.identifiant}/plans`, async () => {
      await fixerLeParametre(VOIE, 'interne');
      await fixerLeParametre(HORODATAGE_DES_PLANS, 'requis');
      titreDuPlan = `${PLAN['titre']} (horodaté ${aLHeure(new Date().toISOString())})`;
      await enCoulisses('intervenante', async (coulisses) => {
        await coulisses.ecrire(`/api/plans-d-intervention/usagers/${LOUISE.identifiant}`, {
          type: await typeDePlan(coulisses, PLAN['type']!), titre: titreDuPlan,
          contenu: { enVigueurLe: dansJours(0), elements: [{
            problematique: PLAN['problematique'], objectif: PLAN['objectif'], moyens: PLAN['moyens'], etat: 'ACTIF', responsables: [],
          }] },
        });
      });
    }),
    gestes: {
      lire: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: `Lire le plan ${titreDuPlan}` }));
        await scene.montrer(signature(scene.page), 1500);
      },
      signer: async (scene) => {
        signeDepuis = new Date(Date.now() - 2000).toISOString();
        await signer(scene);
        await scene.montrer(signature(scene.page).getByText(/Empreinte SHA-256 du contenu signé/).first(), 2000);
      },
      verifier: async (scene) => {
        await scene.cliquer(signature(scene.page).getByRole('button', { name: 'Vérifier la signature' }));
        await scene.montrer(signature(scene.page).getByText(/Contenu intact/).first(), 1500);
        await scene.montrer(signature(scene.page).getByText(/horodatée par VinaSign Time.*horodaté par une autorité tierce/).first(), 3500);
      },
      journal: (scene) => montrerLeJournal(scene, VINA_TIME, demandesDeJeton(signeDepuis)),
    },
    apres: async () => {
      await fixerLeParametre(VOIE, 'vinasign');
      await fixerLeParametre(HORODATAGE_DES_PLANS, 'si-offert');
    },
  },
};
