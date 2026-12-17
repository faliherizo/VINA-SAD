import { mkdirSync, readFileSync, existsSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { Locator, expect } from '@playwright/test';

import { codeFrais } from '../../../ovh/librairie/totp';
import SCENARIO from '../../donnees/profil-securite-et-ia.json' with { type: 'json' };
import { identifiantDe, MOT_DE_PASSE } from '../moteur/comptes';
import { cleDuSecondFacteur, enCoulisses, enrolerLeSecondFacteur, garderLaCleDuSecondFacteur, oublierLaCleDuSecondFacteur } from '../moteur/coulisses';
import { Scene, motif } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';

/**
 * Diapositives 1 à 5 de l'acte 15 : le second facteur d'un compte du personnel, de son activation à son désarmement par
 * l'administration. La clé naît à l'écran; le tournage la lit comme le ferait le téléphone, et ne la garde que sur ce
 * poste, hors dépôt, avec les codes de secours remis.
 */

const COMPTE = 'inscription' as const;
const SECOURS = join(process.cwd(), 'e2e/resultats/demonstration/prises/.coulisses', `${COMPTE}.secours`);

const facteur = (scene: Scene): Locator => scene.page.getByRole('region', { name: /Second facteur/ });
const questions = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Questions de récupération' });
const champDuCode = (scene: Scene): Locator => scene.page.getByLabel('Code à six chiffres');
const continuer = (scene: Scene): Locator => scene.page.locator('form button[type="submit"]');

/** Les questions qu'écrit DEMO-SEC-04, et que l'administration pose à DEMO-SEC-05. */
const questionsDuTournage = (): readonly (readonly [string, string])[] =>
  SCENARIO.diapositives.find((une) => une.id === 'DEMO-SEC-04')!.donnees['questions'] as unknown as readonly (readonly [string, string])[];

const codesDeSecours = (): readonly string[] => (existsSync(SECOURS) ? readFileSync(SECOURS, 'utf8').split('\n').filter(Boolean) : []);

/** Le code du pas en cours, tiré de la clé comme le fait l'application du téléphone. */
async function codeDuTelephone(scene: Scene): Promise<string> {
  const cle = cleDuSecondFacteur(COMPTE);
  if (!cle) throw new Error('Aucune clé de second facteur pour le compte filmé.');
  return codeFrais(scene.page, COMPTE, cle);
}

/** Hors champ : un code ne sert qu'une fois par pas; celui du film doit avoir devant lui le temps d'être tapé. */
async function attendreUnPasNeuf(scene: Scene): Promise<void> {
  if (Date.now() % 30_000 > 18_000) await scene.page.waitForTimeout(30_000 - (Date.now() % 30_000) + 500);
}

async function motDePasse(scene: Scene): Promise<void> {
  await scene.taper(scene.page.getByLabel('Identifiant'), identifiantDe(COMPTE));
  await scene.taper(scene.page.locator('input[type="password"]'), MOT_DE_PASSE);
  await scene.cliquer(scene.page.getByRole('button', { name: 'Se connecter', exact: true }));
  await scene.montrer(champDuCode(scene), 2000);
}

async function entre(scene: Scene): Promise<void> {
  await expect(scene.page).not.toHaveURL(/\/connexion/);
  await scene.montrer(scene.titre(), 2000);
}

/** Hors champ : le compte part sans second facteur, comme un compte qui n'en a jamais eu. */
async function sansSecondFacteur(): Promise<void> {
  const etat = await enCoulisses(COMPTE, ({ lire }) => lire<{ actif?: boolean }>('/api/second-facteur'));
  if (etat.actif) await enCoulisses('administration', ({ ecrire }) => ecrire(`/api/second-facteur/comptes/${identifiantDe(COMPTE)}`, null, 'delete'));
  oublierLaCleDuSecondFacteur(COMPTE);
}

/** Hors champ, pour une reprise seule : le facteur actif, et des codes de secours connus. */
async function avecSecondFacteur(): Promise<void> {
  if (!cleDuSecondFacteur(COMPTE)) await enrolerLeSecondFacteur(COMPTE);
  if (codesDeSecours().length > 0) return;
  garderLesCodes(await enCoulisses(COMPTE, ({ ecrire }) => ecrire<string[]>('/api/second-facteur/codes-de-secours', {})));
}

function garderLesCodes(codes: readonly string[]): void {
  mkdirSync(join(SECOURS, '..'), { recursive: true });
  writeFileSync(SECOURS, `${codes.join('\n')}\n`, { encoding: 'utf8', mode: 0o600 });
}

async function connexionRefusee(scene: Scene, code: string): Promise<void> {
  await scene.taper(champDuCode(scene), code);
  await scene.cliquer(continuer(scene));
  await scene.montrer(scene.page.getByRole('alert').filter({ hasText: /Ce code ne correspond pas/ }), 2500);
}

export const COMPTE_PROTEGE: MisesEnScene = {
  'DEMO-SEC-01': {
    avant: sansSecondFacteur,
    gestes: {
      ouvrir: async (scene) => {
        await scene.ouvrirMonCompte();
        await scene.montrer(facteur(scene).getByText(/ne demande aucun réseau/), 2500);
      },
      activer: async (scene) => {
        await scene.cliquer(facteur(scene).getByRole('button', { name: 'Activer le second facteur' }));
        await scene.montrer(facteur(scene).locator('img.code-qr'), 2500);
        const cle = (await facteur(scene).getByLabel('Clé à recopier').innerText()).replace(/\s+/g, '');
        garderLaCleDuSecondFacteur(COMPTE, cle);
        await scene.montrer(facteur(scene).getByLabel('Clé à recopier'), 1500);
      },
      refus: async (scene) => {
        await scene.taper(facteur(scene).getByLabel(/Code affiché/), scene.donnee('codeFaux'));
        await scene.cliquer(facteur(scene).getByRole('button', { name: 'Confirmer' }));
        await scene.montrer(facteur(scene).getByRole('alert'), 2500);
      },
      confirmer: async (scene) => {
        await attendreUnPasNeuf(scene);
        await scene.taper(facteur(scene).getByLabel(/Code affiché/), await codeDuTelephone(scene));
        await scene.cliquer(facteur(scene).getByRole('button', { name: 'Confirmer' }));
        const codes = facteur(scene).locator('ul.codes li');
        await expect(codes.first()).toBeVisible();
        garderLesCodes(await codes.allInnerTexts());
        await scene.montrer(facteur(scene).locator('ul.codes'), 3000);
      },
      noter: async (scene) => {
        await scene.cliquer(facteur(scene).getByRole('button', { name: 'Je les ai notés' }));
        await scene.montrer(facteur(scene).getByRole('status').filter({ hasText: /est actif/ }), 2500);
      },
    },
  },
  'DEMO-SEC-02': {
    avant: async (scene) => {
      await avecSecondFacteur();
      await attendreUnPasNeuf(scene);
    },
    gestes: {
      connexion: motDePasse,
      refus: (scene) => connexionRefusee(scene, scene.donnee('codeFaux')),
      entrer: async (scene) => {
        await scene.taper(champDuCode(scene), await codeDuTelephone(scene));
        await scene.cliquer(continuer(scene));
        await entre(scene);
      },
    },
  },
  'DEMO-SEC-03': {
    avant: avecSecondFacteur,
    gestes: {
      connexion: motDePasse,
      secours: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: /code de secours/ }));
        await scene.montrer(scene.page.getByLabel('Code de secours'), 2000);
      },
      entrer: async (scene) => {
        const [premier, ...reste] = codesDeSecours();
        if (!premier) throw new Error('Aucun code de secours gardé.');
        await scene.taper(scene.page.getByLabel('Code de secours'), premier);
        await scene.cliquer(continuer(scene));
        garderLesCodes(reste);
        await entre(scene);
      },
      restants: async (scene) => {
        await scene.ouvrirMonCompte();
        await scene.montrer(facteur(scene).getByRole('status').filter({ hasText: /code\(s\) de secours restant/ }), 3000);
      },
    },
  },
  'DEMO-SEC-04': {
    gestes: {
      expliquer: (scene) => scene.montrer(questions(scene).getByText(/n'ouvrent aucune session/), 3000),
      ecrire: async (scene) => {
        const lignes = scene.diapositive.donnees['questions'] as readonly (readonly [string, string])[];
        for (const [rang, [enonce, reponse]] of lignes.entries()) {
          await scene.taper(questions(scene).locator(`#enonce-${rang}`), enonce);
          await scene.taper(questions(scene).locator(`#reponse-${rang}`), reponse);
        }
      },
      enregistrer: async (scene) => {
        await scene.cliquer(questions(scene).getByRole('button', { name: 'Enregistrer mes questions' }));
        await scene.montrer(questions(scene).getByRole('status').filter({ hasText: 'Vos questions sont enregistrées.' }), 3000);
      },
    },
  },
  'DEMO-SEC-05': {
    avant: async () => {
      await avecSecondFacteur();
      const { definies } = await enCoulisses(COMPTE, ({ lire }) => lire<{ definies?: boolean }>('/api/questions-de-recuperation'));
      if (definies) return;
      const lignes = questionsDuTournage();
      await enCoulisses(COMPTE, ({ ecrire }) => ecrire('/api/questions-de-recuperation',
        { questions: lignes.map(([enonce, reponse]) => ({ enonce, reponse })) }, 'put'));
    },
    gestes: {
      trouver: async (scene) => {
        const ligne = scene.page.getByRole('row').filter({ hasText: identifiantDe(COMPTE) });
        await scene.montrer(ligne, 2000);
      },
      mauvaises: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: new RegExp(`^Vérifier l'identité… — ${motif(identifiantDe(COMPTE))}`) }));
        const dialogue = scene.page.getByRole('dialog', { name: "Vérifier l'identité" });
        const fausses = scene.diapositive.donnees['mauvaises'] as readonly string[];
        for (const [rang, reponse] of fausses.entries()) await scene.taper(dialogue.locator(`#reponse-${rang}`), reponse);
        await scene.cliquer(dialogue.getByRole('button', { name: 'Vérifier les réponses' }));
        await scene.montrer(dialogue.getByRole('status').filter({ hasText: /ne concordent pas/ }), 3000);
      },
      bonnes: async (scene) => {
        const dialogue = scene.page.getByRole('dialog', { name: "Vérifier l'identité" });
        for (const [rang, [, reponse]] of questionsDuTournage().entries()) await scene.taper(dialogue.locator(`#reponse-${rang}`), reponse);
        await scene.cliquer(dialogue.getByRole('button', { name: 'Vérifier les réponses' }));
        await scene.montrer(dialogue.getByRole('status').filter({ hasText: /concordent/ }), 3000);
      },
      desarmer: async (scene) => {
        await scene.page.keyboard.press('Escape');
        await scene.cliquer(scene.page.getByRole('button', { name: new RegExp(`^Désarmer le second facteur — ${motif(identifiantDe(COMPTE))}`) }));
        await expect.poll(async () => (await enCoulisses(COMPTE, ({ lire }) => lire<{ actif?: boolean }>('/api/second-facteur')))
          .actif ?? false, { message: 'le second facteur est désarmé' }).toBe(false);
        await scene.montrer(scene.page.getByRole('row').filter({ hasText: identifiantDe(COMPTE) }), 2500);
      },
    },
    apres: async () => oublierLaCleDuSecondFacteur(COMPTE),
  },
};
