import { Locator, Page, expect } from '@playwright/test';

import { enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { AUJOURDHUI, USAGER, depuis, laisserPartirLesMessages } from './communs';
import { Visite, assurerLaVisiteDAujourdhui, plusTard } from './visites';

/** Diapositives 37 à 40 : les services rendus de la journée — réalisé, écourté, non réalisé, puis corrigé. */

const SERVICES = '/api/services-rendus';

let visite: Visite;

const assurer = async (scene: Scene): Promise<void> => {
  visite = await assurerLaVisiteDAujourdhui(scene, scene.donnee('heure'));
};

const aHeure = (heure: string): string => `${AUJOURDHUI}T${heure}`;

// ————— Hors champ : la tâche réalisée et le service déjà confirmé —————

const TACHES = '/api/administration/referentiels/tache-realisee/valeurs';
let tacheAjoutee: string | null = null;

/** La liste des tâches réalisées est celle de l'organisme, vide à la livraison : celle du film s'ajoute, puis se retire. */
async function assurerLaTacheRealisee(scene: Scene): Promise<void> {
  const libelle = scene.donnee('tache');
  const offertes = await enCoulisses('intervenante', ({ lire }) =>
    lire<readonly { libelle: string }[]>('/api/referentiels/tache-realisee'));
  if (offertes.some((une) => une.libelle === libelle)) return;
  tacheAjoutee = await enCoulisses('administration', async ({ ecrire }) => (await ecrire<{ id: string }>(TACHES, {
    code: scene.suffixe('SIGNES_VITAUX').toUpperCase().replace(/[^A-Z0-9_]+/g, '_'),
    libelleFrancais: libelle, libelleAnglais: null, codeExterne: null, parent: null, attributs: {},
  })).id);
}

async function retirerLaTacheRealisee(): Promise<void> {
  if (!tacheAjoutee) return;
  const tache = tacheAjoutee;
  tacheAjoutee = null;
  await enCoulisses('administration', ({ ecrire }) => ecrire(`${TACHES}/${tache}/desactivation`, {}));
}

interface OccurrenceARendre {
  readonly serviceRendu: object | null;
  readonly service: { readonly id: string };
  readonly choix: { readonly statuts: readonly { readonly id: string; readonly nature: string }[] };
}

/** Le service réalisé de la première visite, que la diapositive 37 confirme à l'écran. */
async function assurerLeServiceConfirme(scene: Scene): Promise<void> {
  await assurer(scene);
  const adresse = `${SERVICES}/occurrences/${visite.identifiant}`;
  await enCoulisses('intervenante', async ({ lire, ecrire }) => {
    const { serviceRendu, service, choix } = await lire<OccurrenceARendre>(adresse);
    if (serviceRendu) return;
    await ecrire(adresse, {
      mode: 'PAR_L_INTERVENANT', provenance: null, statut: choix.statuts.find(({ nature }) => nature === 'REALISE')!.id,
      service: service.id, debut: aHeure(plusTard(visite.debut, 5)), fin: aHeure(plusTard(visite.debut, 35)), dureeMinutes: 30,
      lieu: visite.lieu, taches: [], motif: null, precision: null,
    });
  });
}

// ————— À l'écran —————

const statut = (page: Page): Locator => page.getByLabel('Statut de réalisation');
const versions = (page: Page): Locator => page.getByRole('list', { name: 'Versions du service rendu' });
const refus = (page: Page, message: string): Locator => page.getByRole('alert').filter({ hasText: message });

/** Par l'agenda d'aujourd'hui : la visite à son heure, puis son service rendu. */
async function ouvrirLeService(scene: Scene): Promise<void> {
  const { page } = scene;
  const retour = page.getByRole('link', { name: "Retour à l'agenda" });
  if (await retour.isVisible()) await scene.cliquer(retour);
  await expect(scene.titre('Agenda')).toBeVisible();
  await scene.cliquer(page.getByRole('button', { name: "Aujourd'hui", exact: true }));
  await scene.cliquer(page.getByRole('button', { name: 'Jour', exact: true }));
  const plage = page.locator(`[data-occurrence="${visite.identifiant}"]`);
  await expect(plage).toContainText(USAGER.nom);
  // Par son heure : le bas d'une visite courte passe sous la suivante quand la journée est chargée (défaut signalé).
  await scene.cliquer(plage.locator('.calendrier__heure'));
  await scene.cliquer(page.locator('ts-occurrence-choisie').getByRole('link', { name: 'Service rendu' }));
  await expect(scene.titre('Service rendu')).toBeVisible();
  await expect(statut(page).or(versions(page)).first()).toBeVisible();
}

async function confirmer(scene: Scene): Promise<void> {
  await scene.cliquer(scene.page.getByRole('button', { name: 'Confirmer le service' }));
}

async function montrerLaVersion(scene: Scene, ...textes: readonly string[]): Promise<void> {
  for (const texte of textes) await expect(versions(scene.page)).toContainText(texte);
  await laisserPartirLesMessages(scene);
  await scene.montrer(versions(scene.page).getByRole('listitem').filter({ hasText: textes[0]! }), 1800);
}

export const SERVICES_RENDUS: MisesEnScene = {
  'DEMO-INT-37': {
    avant: async (scene) => {
      await assurer(scene);
      await assurerLaTacheRealisee(scene);
    },
    depart: depuis('/agenda'),
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLeService(scene);
        const mecanisme = scene.page.getByLabel('Mécanisme de confirmation');
        await expect(mecanisme.locator('option')).toHaveText([scene.donnee('mecanisme')]);
        await scene.montrer(mecanisme);
      },
      statut: async (scene) => {
        const { page } = scene;
        await scene.choisir(statut(page), scene.donnee('statut'));
        await scene.fixer(page.getByLabel('Début', { exact: true }), aHeure(plusTard(visite.debut, 5)));
        await scene.fixer(page.getByLabel('Fin', { exact: true }), aHeure(plusTard(visite.debut, 35)));
        await scene.taper(page.getByLabel('Durée effective (minutes, facultative)'), scene.donnee('duree'));
        await expect(page.getByLabel('Lieu')).toHaveValue(visite.lieu);
        await scene.montrer(page.getByLabel('Lieu'));
        await scene.cliquer(page.getByRole('checkbox', { name: scene.donnee('tache') }));
        await expect(page.getByRole('checkbox', { name: scene.donnee('tache') })).toBeChecked();
      },
      confirmer: async (scene) => {
        await confirmer(scene);
        await montrerLaVersion(scene, scene.donnee('version'), 'En vigueur', scene.donnee('tache'));
      },
    },
    apres: retirerLaTacheRealisee,
  },

  'DEMO-INT-38': {
    avant: async (scene) => {
      // Si la diapositive 37 a échoué, sa remise en état n'a pas eu lieu.
      await retirerLaTacheRealisee();
      await assurer(scene);
    },
    depart: depuis('/agenda'),
    gestes: {
      etats: async (scene) => {
        await ouvrirLeService(scene);
        const etats = scene.donnee('etats').split(', ');
        await expect(statut(scene.page).locator('option')).toHaveText(['— Choisissez —', ...etats]);
        // Une liste native ne se déplie pas à l'enregistrement : chaque état passe au champ, l'un après l'autre.
        for (const etat of etats) await scene.choisir(statut(scene.page), etat);
      },
      statut: async (scene) => {
        const { page } = scene;
        await scene.choisir(statut(page), scene.donnee('statut'));
        await scene.choisir(page.getByLabel('Motif (exigé)'), scene.donnee('motif'));
        await confirmer(scene);
        await montrerLaVersion(scene, scene.donnee('version'), scene.donnee('motif'));
        await scene.montrer(page.getByRole('list', { name: "Écarts de l'occurrence" }).getByText(scene.donnee('ecart')), 1800);
      },
    },
  },

  'DEMO-INT-39': {
    avant: assurer,
    depart: depuis('/agenda'),
    gestes: {
      statut: async (scene) => {
        await ouvrirLeService(scene);
        // Les heures n'apparaissent qu'avec un état qui les demande : on passe par lui pour les voir disparaître.
        await scene.choisir(statut(scene.page), scene.donnee('etatAvecHeures'));
        await scene.montrer(scene.page.getByLabel('Début', { exact: true }));
        await scene.choisir(statut(scene.page), scene.donnee('statut'));
        await expect(scene.page.getByLabel('Début', { exact: true })).toHaveCount(0);
      },
      sansMotif: async (scene) => {
        await confirmer(scene);
        await scene.montrer(refus(scene.page, scene.donnee('refus')), 2000);
      },
      motif: async (scene) => {
        await scene.choisir(scene.page.getByLabel('Motif (exigé)'), scene.donnee('motif'));
        await scene.taper(scene.page.getByLabel('Précision du motif'), scene.donnee('precision'));
        await confirmer(scene);
        await montrerLaVersion(scene, scene.donnee('version'), `${scene.donnee('motif')} — ${scene.donnee('precision')}`);
      },
    },
  },

  'DEMO-INT-40': {
    avant: assurerLeServiceConfirme,
    depart: depuis('/agenda'),
    gestes: {
      proposer: async (scene) => {
        const { page } = scene;
        await ouvrirLeService(scene);
        await scene.montrer(versions(page).getByRole('listitem').first(), 900);
        await scene.cliquer(page.getByRole('button', { name: 'Proposer une correction' }));
        await scene.choisir(statut(page), scene.donnee('statut'));
        await scene.fixer(page.getByLabel('Fin', { exact: true }), aHeure(plusTard(visite.debut, 40)));
      },
      sansMotif: async (scene) => {
        const soumettre = scene.page.getByRole('button', { name: 'Soumettre la correction' });
        await scene.cliquer(soumettre);
        await scene.montrer(refus(scene.page, scene.donnee('refus')), 1800);
        await scene.taper(scene.page.getByLabel('Motif de la correction'), scene.donnee('motif'));
        await scene.cliquer(soumettre);
        await montrerLaVersion(scene, scene.donnee('version'), scene.donnee('enAttente'));
      },
      elleMeme: async (scene) => {
        await scene.montrer(scene.page.getByText('La version 2 attend son approbation par une autre personne.'), 2000);
        await expect(scene.page.getByRole('button', { name: 'Approuver la correction' })).toHaveCount(0);
      },
    },
  },
};
