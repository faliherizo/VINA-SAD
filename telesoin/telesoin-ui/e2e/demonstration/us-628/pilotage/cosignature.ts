import { Locator, Page, expect } from '@playwright/test';

import COMPTES from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import { enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import { aujourdhui } from './dates';
import { SOPHIE } from './usagere';

/** Le plan signé par l'intervenante, que le pilote cosigne : sa file à l'écran, et ce qui la remplit hors champ. */

interface DocumentATraiter { readonly usager: string; readonly titre: string }
interface PlanLu { readonly identifiant: string }

/** Par les coulisses : la diapositive s'ouvre sur l'écran de connexion, donc sans session dans le navigateur. */
const documentsDeSophie = (): Promise<readonly DocumentATraiter[]> => enCoulisses('pilote', async ({ lire }) =>
  (await lire<readonly DocumentATraiter[]>('/api/signatures/a-traiter')).filter(({ usager }) => usager === SOPHIE));

/** L'intervenante signe un plan à l'acte 5. Sans elle, il est ouvert et signé sous son compte, par l'API. */
export async function exigerUnPlanACosigner(scene: Scene): Promise<void> {
  await exigerLaRegleDeCosignature(scene);
  if ((await documentsDeSophie()).length > 0) return;
  await enCoulisses('intervenante', async ({ ecrire, valeur }) => {
    const { identifiant } = await ecrire<PlanLu>(`/api/plans-d-intervention/usagers/${SOPHIE}`, {
      type: await valeur('type-de-plan', scene.donnee('type')), titre: scene.suffixe(scene.donnee('titre')),
      contenu: {
        enVigueurLe: aujourdhui(),
        elements: [{
          problematique: scene.donnee('problematique'), objectif: scene.donnee('objectif'), moyens: scene.donnee('moyens'),
          responsables: [], etat: 'ACTIF',
        }],
      },
    });
    // Une preuve d'identité ne sert qu'à un acte de signature (ADR-0041) : la session reprise en a besoin d'une neuve.
    await ecrire('/api/session/reauthentification', { motDePasse: COMPTES.motDePasse });
    await ecrire(`/api/signatures/usagers/${SOPHIE}/documents/version-de-plan/${identifiant}-v1/signature`, {});
  });
  expect((await documentsDeSophie()).length, 'le plan signé attend le pilote').toBeGreaterThan(0);
}

interface Declinaison { readonly code: string; readonly libelle: string; readonly enVigueur?: { readonly etapes: readonly unknown[] } }
interface TypeDeDocument { readonly code: string; readonly declinaisons: readonly Declinaison[] }

/** L'administration exige la cosignature du pilotage à l'acte 2; sans cette règle, un plan signé n'attend personne. */
async function exigerLaRegleDeCosignature(scene: Scene): Promise<void> {
  await enCoulisses('administration', async ({ lire, ecrire }) => {
    const { types } = await lire<{ types: readonly TypeDeDocument[] }>('/api/signatures/regles');
    const type = types.find(({ code }) => code === 'version-de-plan')?.declinaisons.find(({ libelle }) => libelle === scene.donnee('type'));
    if (!type) throw new Error(`Règles de signature : « ${scene.donnee('type')} » absent.`);
    if (type.enVigueur?.etapes.length) return;
    await ecrire('/api/session/reauthentification', { motDePasse: COMPTES.motDePasse });
    await ecrire('/api/signatures/regles', {
      type: 'version-de-plan', declinaison: type.code, enVigueurLe: aujourdhui(), signatureRequise: true,
      etapes: [{ nature: 'COSIGNATURE', groupe: 'ROLE', code: 'PILOTAGE', signaturesRequises: 1 }],
      motif: 'Préparation du film de démonstration',
    });
  });
}

const file = (page: Page): Locator => page.getByRole('region', { name: 'À décider' });

export const documentACosigner = (scene: Scene): Locator => file(scene.page).getByRole('listitem')
  .filter({ hasText: scene.donnee('usager') }).filter({ has: scene.page.getByRole('button', { name: /^(Ouvrir|Fermer)/ }) }).first();

/** Cosigne depuis le panneau ouvert; la boîte d'identité ne paraît que si la connexion n'est plus assez fraîche. */
export async function cosigner(scene: Scene): Promise<void> {
  const signature = scene.page.getByRole('region', { name: 'Signature' });
  const faite = signature.getByText(scene.donnee('faite')).first();
  const boite = scene.page.getByRole('dialog', { name: 'Confirmez votre identité' });
  await scene.cliquer(signature.getByRole('button', { name: 'Cosigner' }));
  await expect(faite.or(boite).first()).toBeVisible();
  if (await boite.isVisible()) {
    await scene.taper(boite.getByLabel('Mot de passe'), COMPTES.motDePasse);
    await scene.cliquer(boite.getByRole('button', { name: 'Confirmer' }));
  }
  await scene.montrer(faite, 2000);
}

/** La file relue : le document cosigné n'y est plus. */
export async function montrerLaFileSansLui(scene: Scene, titre: string): Promise<void> {
  await scene.cliquer(file(scene.page).getByRole('button', { name: 'Actualiser' }));
  await expect(file(scene.page).getByRole('heading', { level: 3, name: titre })).toHaveCount(0);
  await scene.montrer(file(scene.page), 1800);
}
