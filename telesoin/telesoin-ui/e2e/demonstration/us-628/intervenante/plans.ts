import { Locator, Page, expect } from '@playwright/test';

import COMPTES from '../../../ovh/donnees/comptes-ovh.json' with { type: 'json' };
import { enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { USAGER, dansJours, depuisLeDossier, ouvrirLOnglet, partage } from './communs';
import { assurerLaCosignature, assurerLeCiblage, typeDePlan } from './preparation';

/** Diapositives 29 à 32 : un plan thérapeutique infirmier par tournage, révisé, signé puis comparé. */

const PLAN = partage('plan');
const PLANS = `/api/plans-d-intervention/usagers/${USAGER.identifiant}`;

const titreDuPlan = (scene: Scene): string => scene.suffixe(PLAN['titre']!);
const planAffiche = (scene: Scene): Locator => scene.page.getByRole('region', { name: titreDuPlan(scene) });
const chronologie = (scene: Scene): Locator => planAffiche(scene).getByRole('list', { name: 'Chronologie' });
const revision = (page: Page): Locator => page.getByRole('form', { name: /^Version \d+ du plan$/ });
export const signature = (page: Page): Locator => page.getByRole('region', { name: 'Signature' });
const nouveauPlan = (page: Page): Locator => page.getByRole('form', { name: 'Nouveau plan' });

/** Hors champ : le plan du tournage, ouvert par l'intervenante lors d'une visite précédente. */
async function assurerLePlan(scene: Scene): Promise<void> {
  await enCoulisses('intervenante', async (coulisses) => {
    const plans = await coulisses.lire<readonly { titre: string }[]>(PLANS);
    if (plans.some(({ titre }) => titre === titreDuPlan(scene))) return;
    await coulisses.ecrire(PLANS, {
      type: await typeDePlan(coulisses, PLAN['type']!), titre: titreDuPlan(scene),
      contenu: { enVigueurLe: dansJours(0), elements: [{
        problematique: PLAN['problematique'], objectif: PLAN['objectif'], moyens: PLAN['moyens'], etat: 'ACTIF', responsables: [],
      }] },
    });
  });
}

/** Le plan du tournage, par son bouton de lecture; l'onglet se rouvre si la liste affichée date d'avant lui. */
async function lireLePlan(scene: Scene): Promise<void> {
  if (await planAffiche(scene).isVisible()) return;
  await ouvrirLOnglet(scene, 'Plans');
  await scene.cliquer(scene.page.getByRole('button', { name: `Lire le plan ${titreDuPlan(scene)}` }));
  await expect(planAffiche(scene)).toBeVisible();
}

async function ouvrirLaRevision(scene: Scene): Promise<Locator> {
  await scene.cliquer(planAffiche(scene).getByRole('button', { name: 'Réviser le plan' }));
  await scene.taper(revision(scene.page).getByLabel('Motif de la révision'), scene.donnee('motif'));
  return revision(scene.page);
}

async function enregistrerLaRevision(scene: Scene): Promise<void> {
  await scene.cliquer(revision(scene.page).getByRole('button', { name: 'Enregistrer' }));
  await expect(revision(scene.page)).toBeHidden();
}

/**
 * Signe la version affichée. La confirmation d'identité ne s'ouvre qu'au-delà de la fenêtre de réauthentification de
 * l'établissement : on attend soit elle, soit la signature.
 */
export async function signer(scene: Scene): Promise<void> {
  const { page } = scene;
  await scene.cliquer(signature(page).getByRole('button', { name: 'Signer le document' }));
  const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  const signee = signature(page).getByText(/^Signature faite par Julie Tremblay/).first();
  await expect(boite.or(signee).first()).toBeVisible();
  if (await boite.isVisible()) {
    await scene.taper(boite.getByLabel('Mot de passe'), COMPTES.motDePasse);
    await scene.cliquer(boite.getByRole('button', { name: 'Confirmer' }));
    await expect(boite).toBeHidden();
  }
  await scene.montrer(signee);
}

let versionsAvant = 0;

export const PLANS_DE_L_USAGERE: MisesEnScene = {
  'DEMO-INT-29': {
    avant: assurerLePlan,
    depart: depuisLeDossier('notes-et-formulaires'),
    gestes: {
      plan: async (scene) => {
        await lireLePlan(scene);
        for (const texte of [PLAN['problematique']!, PLAN['objectif']!, PLAN['moyens']!]) {
          await scene.montrer(planAffiche(scene).getByText(texte).first(), 700);
        }
      },
      reviser: async (scene) => {
        versionsAvant = await chronologie(scene).getByRole('listitem').count();
        const formulaire = await ouvrirLaRevision(scene);
        await scene.taper(formulaire.getByLabel('Objectif').first(), scene.donnee('objectifRevise'));
        await scene.fixer(formulaire.getByLabel(/^Échéance/).first(), dansJours(Number(scene.donnee('echeanceEnJours'))));
        await scene.taper(formulaire.getByLabel(/^Résultat attendu/).first(), scene.donnee('resultatAttendu'));
      },
      enregistrer: async (scene) => {
        await enregistrerLaRevision(scene);
        await expect(chronologie(scene).getByRole('listitem')).toHaveCount(versionsAvant + 1);
        await scene.montrer(chronologie(scene).getByText(scene.donnee('motif')).first(), 2000);
      },
      version1: async (scene) => {
        await scene.cliquer(chronologie(scene).getByRole('button', { name: 'Lire la version 1', exact: true }));
        await scene.montrer(planAffiche(scene).getByText(PLAN['objectif']!).first());
      },
    },
  },
  'DEMO-INT-30': {
    avant: assurerLeCiblage,
    depart: depuisLeDossier('plans'),
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLOnglet(scene, 'Aperçu');
        await ouvrirLOnglet(scene, 'Plans');
        await scene.cliquer(scene.page.getByRole('button', { name: 'Ouvrir un plan' }));
        await scene.montrer(nouveauPlan(scene.page).getByText('Certains types de plan ne sont proposés que dans un contexte.'));
      },
      teleconsultation: (scene) => choisirLeContexte(scene, scene.donnee('autreContexte'), false),
      domicile: (scene) => choisirLeContexte(scene, scene.donnee('contexteCible'), true),
      annuler: async (scene) => {
        await scene.cliquer(nouveauPlan(scene.page).getByRole('button', { name: 'Annuler' }));
        await expect(nouveauPlan(scene.page)).toBeHidden();
      },
    },
  },
  'DEMO-INT-31': {
    avant: async (scene) => {
      await assurerLePlan(scene);
      await assurerLaCosignature(scene);
    },
    depart: depuisLeDossier('plans'),
    gestes: {
      signer: async (scene) => {
        await ouvrirLOnglet(scene, 'Aperçu');
        await lireLePlan(scene);
        await scene.montrer(signature(scene.page));
        await signer(scene);
        await scene.montrer(signature(scene.page).getByText(/Empreinte SHA-256 du contenu signé/).first());
      },
      verifier: async (scene) => {
        await scene.cliquer(signature(scene.page).getByRole('button', { name: 'Vérifier la signature' }));
        await scene.montrer(signature(scene.page).getByText(/Contenu intact/).first());
        await scene.montrer(signature(scene.page).getByText(/sceau valide/).first());
      },
      cosignature: async (scene) => {
        const formulaire = await ouvrirLaRevision(scene);
        await scene.taper(formulaire.getByLabel('Moyens et interventions').first(), scene.donnee('moyensRevus'));
        await enregistrerLaRevision(scene);
        await signer(scene);
        await scene.montrer(signature(scene.page).getByText(/cosignature attendue/).first(), 2000);
      },
    },
  },
  'DEMO-INT-32': {
    avant: assurerLePlan,
    depart: depuisLeDossier('plans'),
    gestes: {
      reviser: async (scene) => {
        await lireLePlan(scene);
        const formulaire = await ouvrirLaRevision(scene);
        await scene.choisir(formulaire.getByLabel('État').first(), 'Cessé');
        await scene.taper(formulaire.getByLabel('Motif de cessation').first(), scene.donnee('motifDeCessation'));
        await scene.cliquer(formulaire.getByRole('button', { name: 'Ajouter un élément' }));
        const nouveau = formulaire.getByRole('group', { name: /\(nouveau\)/ }).last();
        await scene.taper(nouveau.getByLabel('Problématique'), scene.donnee('nouvelleProblematique'));
        await scene.taper(nouveau.getByLabel('Objectif'), scene.donnee('nouvelObjectif'));
        await scene.taper(nouveau.getByLabel('Moyens et interventions'), scene.donnee('nouveauxMoyens'));
      },
      enregistrer: async (scene) => {
        versionsAvant = await chronologie(scene).getByRole('listitem').count();
        await enregistrerLaRevision(scene);
        await expect(chronologie(scene).getByRole('listitem')).toHaveCount(versionsAvant + 1);
        await scene.montrer(chronologie(scene));
      },
      comparer: async (scene) => {
        const { page } = scene;
        const recente = page.getByLabel('Version la plus récente').locator('option', { hasText: new RegExp(`^\\s*Version ${versionsAvant + 1}\\b`) });
        await expect(recente).toHaveCount(1);
        await scene.choisir(page.getByLabel('Version la plus ancienne'), 'Version 1');
        await scene.choisir(page.getByLabel('Version la plus récente'), ((await recente.textContent()) ?? '').trim());
        await scene.cliquer(page.getByRole('button', { name: 'Comparer' }));
        const changements = page.locator('.changements');
        await expect(changements).toContainText(/cess/i);
        await expect(changements).toContainText(/ajout/i);
        await scene.montrer(changements);
        await scene.montrer(changements.getByText(scene.donnee('nouvelObjectif')).first());
      },
    },
  },
};

async function choisirLeContexte(scene: Scene, contexte: string, propose: boolean): Promise<void> {
  const formulaire = nouveauPlan(scene.page);
  await scene.choisir(formulaire.getByLabel("Contexte d'intervention (facultatif)"), contexte);
  const types = formulaire.getByLabel('Type de plan');
  await expect(types.locator('option').filter({ hasText: scene.donnee('type') })).toHaveCount(propose ? 1 : 0);
  if (propose) await scene.choisir(types, scene.donnee('type'));
  else await scene.montrer(formulaire.getByRole('heading', { name: 'Types non proposés pour cet usager' }));
}
