import { Locator, Page, Route, expect } from '@playwright/test';

import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { USAGER, partage } from './communs';
import { Visite, assurerLaVisiteDAujourdhui, plusTard } from './visites';

/**
 * Diapositives 44 à 48, sur le téléphone : la journée, la fiche, une note reprise, puis une confirmation en ligne et
 * une autre hors ligne. Deux visites d'aujourd'hui, déjà passées, préparées par l'API : un service se confirme rendu.
 */

type Rang = 'enLigne' | 'horsLigne';
const visites = new Map<Rang, Visite>();

async function assurerLesVisites(scene: Scene): Promise<void> {
  // Les deux lieux sont au scénario partagé : chaque diapositive du téléphone peut se tourner seule.
  for (const rang of ['enLigne', 'horsLigne'] as const) {
    visites.set(rang, await assurerLaVisiteDAujourdhui(scene, partage('visitesMobiles')[`${rang}Heure`]!, partage('visitesMobiles')[`${rang}Lieu`]!));
  }
}

/** La nature de la dernière version du service rendu, telle que le serveur la tient; nulle s'il n'y en a pas. */
const serviceRendu = (rang: Rang): Promise<string | null> => enCoulisses('intervenante', async ({ lire }) =>
  (await lire<{ serviceRendu: { versions: readonly { nature: string }[] } | null }>(
    `/api/services-rendus/occurrences/${visites.get(rang)!.identifiant}`)).serviceRendu?.versions.at(-1)?.nature ?? null);

const recueParLeServeur = (rang: Rang): Promise<void> =>
  expect.poll(() => serviceRendu(rang), { message: 'le serveur a reçu la confirmation', timeout: 60_000 }).toBe('REALISE');

// ————— Le réseau —————

const couper = (route: Route): Promise<void> => route.abort('internetdisconnected');

/** Coupe le réseau de l'appareil : l'application le voit, et aucune requête ne passe plus le relais du tournage. */
async function couperLeReseau(page: Page): Promise<void> {
  await page.route('**/api/**', couper);
  await page.context().setOffline(true);
  await expect(temoinDesEnvois(page, /^État des envois : hors ligne/)).toBeVisible();
}

async function retablirLeReseau(page: Page): Promise<void> {
  await page.unroute('**/api/**', couper);
  await page.context().setOffline(false);
}

// ————— À l'écran —————

const temoinDesEnvois = (page: Page, nom = /^État des envois/): Locator => page.getByRole('button', { name: nom });
const retourALaTournee = (page: Page): Locator => page.getByRole('button', { name: 'Retour à ma tournée' });
const note = (page: Page): Locator => page.getByLabel('Texte de la note');

/** La visite dans « Ma tournée ». Celle d'un essai antérieur, annulée, garde la même heure : elle n'est pas retenue. */
function ligne(page: Page, rang: Rang): Locator {
  const { debut } = visites.get(rang)!;
  const entete = motif(`${debut}–${plusTard(debut, 30)} · ${USAGER.nom}.`);
  return page.getByRole('button', { name: new RegExp(`^${entete} (?!Visite annulée)`) });
}

async function allerALaTournee(scene: Scene): Promise<void> {
  const { page } = scene;
  if (await retourALaTournee(page).isVisible()) await scene.cliquer(retourALaTournee(page));
  else await scene.cliquer(page.getByRole('tab', { name: /Ma tournée/ }));
  await expect(page.getByRole('heading', { name: 'Ma tournée' }).first()).toBeVisible();
}

async function ouvrirLaFiche(scene: Scene, rang: Rang): Promise<void> {
  await allerALaTournee(scene);
  await expect(ligne(scene.page, rang).first()).toBeVisible({ timeout: 30_000 });
  await ouvrirLaFicheAffichee(scene, rang);
}

/** La fiche, depuis la tournée déjà à l'écran. */
async function ouvrirLaFicheAffichee(scene: Scene, rang: Rang): Promise<void> {
  await scene.cliquer(ligne(scene.page, rang));
  await expect(scene.page.getByText('Adresse', { exact: true })).toBeVisible();
}

async function confirmer(scene: Scene): Promise<void> {
  const { page } = scene;
  await scene.montrer(page.getByText('Confirmer le service rendu', { exact: true }), 700);
  await scene.cliquer(page.getByRole('radio', { name: 'Réalisé', exact: true }));
  await scene.cliquer(page.getByRole('button', { name: 'Mettre la confirmation en file' }));
}

// ————— Hors champ : les écrans de départ —————

/** Sans identité gardée par l'appareil, l'application ne reprend pas la session du serveur : elle redemande la connexion. */
async function depuisLaJournee(scene: Scene): Promise<void> {
  const { page } = scene;
  await retablirLeReseau(page);
  await page.goto('/', { waitUntil: 'networkidle' });
  const identifiant = page.getByLabel('Votre identifiant');
  await expect(page.getByRole('tab').or(identifiant).first()).toBeVisible({ timeout: 30_000 });
  if (await identifiant.isVisible()) await scene.seConnecterAuTelephone();
}

const depuisLaFiche = (rang: Rang) => async (scene: Scene): Promise<void> => {
  await depuisLaJournee(scene);
  await ouvrirLaFiche(scene, rang);
};

async function depuisUneSaisieEnAttente(scene: Scene): Promise<void> {
  await depuisLaFiche('horsLigne')(scene);
  await couperLeReseau(scene.page);
  await confirmer(scene);
  await scene.cliquer(temoinDesEnvois(scene.page));
}

export const MOBILE: MisesEnScene = {
  'DEMO-INT-44': {
    avant: assurerLesVisites,
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecterAuTelephone();
        await scene.montrer(scene.page.getByRole('heading', { name: 'Ma journée' }), 2000);
      },
      tournee: async (scene) => {
        await allerALaTournee(scene);
        await expect(ligne(scene.page, 'enLigne').first()).toBeVisible({ timeout: 30_000 });
        await scene.montrer(ligne(scene.page, 'enLigne'));
        await scene.montrer(ligne(scene.page, 'horsLigne'));
      },
      fiche: async (scene) => {
        await ouvrirLaFicheAffichee(scene, 'enLigne');
        for (const rubrique of ['Consignes de sécurité', 'Adresse', "Plan d'intervention en vigueur"]) {
          await scene.montrer(scene.page.getByText(rubrique, { exact: true }));
        }
      },
    },
  },

  'DEMO-INT-45': {
    avant: assurerLesVisites,
    depart: depuisLaFiche('enLigne'),
    gestes: {
      note: async (scene) => {
        await scene.taper(note(scene.page), scene.donnee('texte'));
        // Le brouillon se garde après un court délai de saisie : la fiche se referme ensuite.
        await scene.page.waitForTimeout(1500);
      },
      retour: async (scene) => {
        await allerALaTournee(scene);
        await expect(note(scene.page)).toHaveCount(0);
        await ouvrirLaFicheAffichee(scene, 'enLigne');
        await expect(note(scene.page)).toHaveValue(scene.donnee('texte'));
        await scene.montrer(note(scene.page), 2000);
      },
    },
  },

  'DEMO-INT-46': {
    avant: assurerLesVisites,
    depart: depuisLaFiche('enLigne'),
    gestes: {
      confirmer: async (scene) => {
        await confirmer(scene);
        await recueParLeServeur('enLigne');
      },
      saisies: async (scene) => {
        await scene.montrer(scene.page.getByText('Mes saisies', { exact: true }), 700);
        await scene.montrer(scene.page.getByText(new RegExp(motif(scene.donnee('envoyee')))).last(), 1800);
      },
    },
  },

  'DEMO-INT-47': {
    avant: assurerLesVisites,
    depart: depuisLaFiche('enLigne'),
    gestes: {
      reseau: async (scene) => {
        await allerALaTournee(scene);
        await expect(ligne(scene.page, 'horsLigne').first()).toBeVisible({ timeout: 30_000 });
        await couperLeReseau(scene.page);
        await scene.montrer(temoinDesEnvois(scene.page), 2000);
      },
      fiche: async (scene) => {
        await ouvrirLaFicheAffichee(scene, 'horsLigne');
        await confirmer(scene);
        await scene.montrer(scene.page.getByText(/^Hors ligne : 1 saisie attend sur l’appareil/), 2000);
      },
      envois: async (scene) => {
        await scene.cliquer(temoinDesEnvois(scene.page));
        await scene.montrer(scene.page.getByRole('heading', { name: "En attente sur l'appareil (1)" }), 2000);
      },
    },
    apres: async () => {
      expect(await serviceRendu('horsLigne'), 'rien n’est parti').toBeNull();
    },
  },

  'DEMO-INT-48': {
    avant: assurerLesVisites,
    depart: depuisUneSaisieEnAttente,
    gestes: {
      retour: async (scene) => {
        // L'envoi repart de « Ma tournée » : l'écran des envois, lui, n'écoute pas le retour du réseau.
        await scene.cliquer(scene.page.getByRole('button', { name: 'Retour', exact: true }));
        await scene.montrer(temoinDesEnvois(scene.page, /^État des envois : hors ligne/));
        await retablirLeReseau(scene.page);
        await recueParLeServeur('horsLigne');
      },
      envois: async (scene) => {
        await scene.cliquer(temoinDesEnvois(scene.page));
        await scene.montrer(scene.page.getByText('Rien n’attend sur l’appareil.'), 2500);
      },
    },
  },
};
