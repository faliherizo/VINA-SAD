import { Locator, expect } from '@playwright/test';

import { codeFrais } from '../../ovh/librairie/totp';
import { assurerLePartenaire } from './intervenante/preparation';
import { cleDuSecondFacteur, enCoulisses, enrolerLeSecondFacteur } from './moteur/coulisses';
import { Scene } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';

/** Acte 7 — le prestataire partenaire : un seul écran, son portail (`profil-partenaire.md`). */
const USAGERE = 'Boucher, Sophie';
const SOPHIE = '33333333-3333-4333-8333-333333333333';
const EQUIPE_NORD = 'ea000000-0000-4000-8000-000000000001';
const AUJOURDHUI = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montreal' }).format(new Date());

const avis = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Avis du portail' });
const demandes = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Demandes orientées' });
const mandats = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Mes mandats' });
const bouton = (scene: Scene, nom: string): Locator => scene.page.getByRole('button', { name: nom });

/** La demande orientée par l'intervenante à l'acte 5; tournée sans lui, l'acte la refait par l'API. */
async function assurerUneDemandeOrientee(scene: Scene): Promise<void> {
  const nom = await assurerLePartenaire(scene);
  await enrolerLeSecondFacteur('partenaire');
  const portail = await enCoulisses('partenaire', ({ lire }) => lire<{ orientations?: readonly { statut?: string }[] }>('/api/portail-partenaire'));
  if (JSON.stringify(portail).includes('"PROPOSEE"')) return;
  const partenaire = await enCoulisses('pilote', async ({ lire }) =>
    (await lire<readonly { identifiant: string; fiche: { nom: string } }[]>('/api/partenaires')).find(({ fiche }) => fiche.nom === nom)?.identifiant);
  await enCoulisses('intervenante', async ({ ecrire, valeur }) => {
    const { identifiant } = await ecrire<{ identifiant: string }>('/api/demandes', {
      usager: SOPHIE, service: await valeur('service-offert', 'Soins infirmiers'), programme: null, territoire: null,
      provenance: await valeur('provenance-de-demande', 'Médecin'), priorite: await valeur('priorite-de-demande', 'Régulière'), echeance: null,
      objet: scene.suffixe('Soins de plaie confiés au partenaire'), elementsManquants: null, equipe: EQUIPE_NORD, recueA: null,
    });
    await ecrire(`/api/demandes/${identifiant}/orientations`, { equipe: null, partenaire, motif: 'Soins de plaie par l’EÉSAD du secteur' });
  });
}

/** Hors champ : un code de l'application ne sert qu'une fois, et celui du film doit avoir devant lui le temps d'être tapé. */
async function attendreUnCodeNeuf(scene: Scene): Promise<void> {
  await scene.page.waitForTimeout(30_000 - (Date.now() % 30_000) + 500);
}

filmerLeProfil('partenaire', 'Prestataire partenaire', {
  'DEMO-PAR-01': {
    avant: async (scene) => {
      await assurerUneDemandeOrientee(scene);
      await attendreUnCodeNeuf(scene);
    },
    gestes: {
      connexion: async (scene) => {
        const cle = cleDuSecondFacteur('partenaire');
        if (!cle) throw new Error('Second facteur du partenaire non activé.');
        await scene.seConnecter(() => codeFrais(scene.page, 'partenaire', cle));
        await scene.cliquer(scene.page.getByRole('main').getByRole('link', { name: /^Portail partenaire/ }));
        await expect(scene.titre(/^Portail partenaire/)).toBeVisible();
      },
      accueil: (scene) => scene.montrer(scene.titre(), 2000),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-PAR-02': {
    avant: assurerUneDemandeOrientee,
    gestes: {
      avis: async (scene) => {
        await expect(avis(scene)).toContainText('Action requise');
        await scene.montrer(avis(scene).getByRole('listitem').filter({ hasText: 'Action requise' }), 2000);
      },
      suivre: async (scene) => {
        const nom = `Voir la demande de ${USAGERE}`;
        await scene.cliquer(avis(scene).getByRole('link', { name: nom }).or(avis(scene).getByRole('button', { name: nom })));
        await scene.montrer(demandes(scene).getByRole('listitem').filter({ hasText: USAGERE }));
      },
    },
  },
  'DEMO-PAR-03': {
    avant: assurerUneDemandeOrientee,
    gestes: {
      demande: (scene) => scene.montrer(demandes(scene).getByRole('listitem').filter({ hasText: USAGERE }), 2500),
      commenter: async (scene) => {
        await scene.cliquer(bouton(scene, `Commenter la demande de ${USAGERE}`));
        const commentaire = scene.suffixe(scene.donnee('commentaire'));
        await scene.taper(scene.page.getByRole('textbox', { name: 'Commentaire' }), commentaire);
        await scene.cliquer(bouton(scene, 'Envoyer'));
        await scene.montrer(scene.page.getByRole('list', { name: 'Commentaires sur la demande' }).getByText(commentaire).last());
      },
      refuser: async (scene) => {
        await scene.cliquer(bouton(scene, `Refuser la demande de ${USAGERE}`));
        await scene.cliquer(bouton(scene, 'Envoyer'));
        await scene.montrer(scene.page.getByRole('alert').filter({ hasText: scene.donnee('refus') }), 1800);
        await scene.cliquer(bouton(scene, 'Annuler'));
      },
      accepter: async (scene) => {
        await scene.cliquer(bouton(scene, `Accepter la demande de ${USAGERE}`));
        await expect(scene.page.getByText(scene.donnee('acceptee')).first()).toBeVisible();
        await scene.montrer(mandats(scene).getByText(USAGERE).first(), 2000);
      },
    },
  },
  'DEMO-PAR-04': {
    gestes: {
      service: async (scene) => {
        await scene.fixer(scene.page.getByLabel('Jour du service').first(), AUJOURDHUI);
        await scene.taper(scene.page.getByLabel('Durée (minutes)').first(), scene.donnee('duree'));
        const fait = scene.suffixe(scene.donnee('fait'));
        await scene.taper(scene.page.getByLabel('Ce qui a été fait').first(), fait);
        await scene.cliquer(bouton(scene, 'Déclarer le service'));
        await scene.montrer(scene.page.getByText(`${fait} (en attente de l`).last(), 2000);
      },
      signaler: async (scene) => {
        await scene.cliquer(bouton(scene, `Signaler un écart ou un événement au sujet de ${USAGERE}`));
        await scene.choisir(scene.page.getByLabel('Nature', { exact: true }), scene.donnee('nature'));
        const description = scene.suffixe(scene.donnee('description'));
        await scene.taper(scene.page.getByLabel('Description'), description);
        await scene.cliquer(bouton(scene, 'Envoyer'));
        await expect(mandats(scene)).toContainText('en attente de prise en charge');
        await scene.montrer(mandats(scene).getByText(description).last(), 2000);
      },
    },
  },
  'DEMO-PAR-05': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/taches'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/taches'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/taches', '/api/demandes', '/api/partenaires'),
  },
});
