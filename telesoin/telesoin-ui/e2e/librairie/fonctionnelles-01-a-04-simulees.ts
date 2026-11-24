import { Page } from '@playwright/test';

import { simulerLApi } from './api-simulee';

/**
 * Compléments de simulation des essais fonctionnels des sections 1 à 4 du Devis
 * (`e2e/exigences/fonctionnelles/sections-01-a-04.spec.ts`).
 *
 * <p>Rien n'y invente un comportement absent du serveur : chaque complément rejoue une réponse que le serveur réel
 * rend (un refus métier, une version publiée, une note tardive) et que la doublure générale ne sert pas d'elle-même.
 * Ils vivent ici, et non dans `api-simulee.ts`, pour que les suites des autres sections évoluent sans conflit.
 */
export type OptionsDeSimulation = NonNullable<Parameters<typeof simulerLApi>[1]>;

const TYPE_APPEL = '0000000a-0000-4000-8000-000000000001';

/** Une note consignée deux jours après l'intervention, avec un addenda (critère 4.6). */
export const NOTE_TARDIVE = {
  identifiant: 'no000000-0000-4000-8000-000000000002',
  type: 'APPEL_TELEPHONIQUE',
  libelleType: 'Appel téléphonique',
  resume: 'Appel de suivi : glycémie stable',
  dureeMinutes: 10,
  alerteLiee: null,
  noteRectifiee: null,
  motifRectification: null,
  auteur: 'inf.tremblay',
  realiseeA: '2026-11-15T14:00:00Z',
  consigneeA: '2026-11-17T14:00:00Z',
  tardive: true,
  delaiDeConsignationMinutes: 2880,
  motifDeCorrectionExige: false,
  addenda: [{ identifiant: 'ad-1', texte: 'Résultat de laboratoire reçu : normal.', auteur: 'inf.lavoie',
    consigneA: '2026-11-17T16:00:00Z' }],
};

/** Une note originale et ses deux rectifications, l'une motivée, l'autre antérieure à l'exigence (4.6, 4.7). */
const NOTE_ORIGINALE = {
  identifiant: 'no000000-0000-4000-8000-000000000001',
  type: 'APPEL_TELEPHONIQUE',
  libelleType: 'Appel téléphonique',
  resume: 'Appel de suivi hebdomadaire',
  dureeMinutes: 12,
  alerteLiee: null,
  noteRectifiee: null,
  motifRectification: null,
  auteur: 'inf.tremblay',
  realiseeA: '2026-08-17T14:00:00Z',
  consigneeA: '2026-08-17T14:00:00Z',
  tardive: false,
  delaiDeConsignationMinutes: 0,
  motifDeCorrectionExige: true,
  addenda: [],
};

function pageDe(elements: readonly object[]): object {
  return { elements, numeroPage: 0, taillePage: 25, total: elements.length };
}

/** Options de la doublure générale pour chaque situation de notes que les cas éprouvent. */
export const SITUATIONS_DE_NOTES: Readonly<Record<string, OptionsDeSimulation>> = {
  unTypePermis: {
    typesPermis: [{ identifiant: TYPE_APPEL, code: 'APPEL_TELEPHONIQUE', libelle: 'Appel téléphonique',
      motifDeCorrectionExige: false }],
  },
  aucunTypePermis: { typesPermis: [] },
  noteTardive: {
    notes: pageDe([NOTE_TARDIVE]),
    typesPermis: [{ identifiant: TYPE_APPEL, code: 'APPEL_TELEPHONIQUE', libelle: 'Appel téléphonique',
      motifDeCorrectionExige: false }],
  },
  rectifications: {
    notes: pageDe([
      { ...NOTE_ORIGINALE, identifiant: 'no-2', resume: 'Correction motivée', noteRectifiee: NOTE_ORIGINALE.identifiant,
        motifRectification: 'Symptôme omis à la saisie' },
      { ...NOTE_ORIGINALE, identifiant: 'no-3', resume: 'Correction ancienne', noteRectifiee: NOTE_ORIGINALE.identifiant },
      NOTE_ORIGINALE,
    ]),
  },
};

/**
 * Capte le corps d'une écriture (addenda, rectification) et rend la réponse du serveur : l'essai vérifie ainsi ce
 * que l'écran envoie, l'original n'étant jamais réécrit.
 */
export async function capterLesEcritures(page: Page, motif: string, reponse: object): Promise<unknown[]> {
  const corps: unknown[] = [];
  await page.route(motif, async (route) => {
    corps.push(route.request().postDataJSON());
    await route.fulfill({ status: 201, json: reponse });
  });
  return corps;
}

/** Le questionnaire « Essoufflement quotidien » a une version publiée, que le retrait daté peut viser (4.10). */
export async function publierUneVersionDuQuestionnaire(page: Page): Promise<void> {
  await page.route('**/api/questionnaires/DYSPNEE/versions', async (route) => {
    await route.fulfill({
      json: [{ numeroVersion: 1, titre: 'Essoufflement quotidien', entreeEnVigueur: '2026-11-01T00:00:00Z',
        nombreDeQuestions: 1, destination: 'INTERVENANT' }],
    });
  });
}

/** Le serveur refuse un ciblage qui nomme une valeur inconnue de l'établissement (4.9). */
export async function refuserLeCiblageInconnu(page: Page, valeur: string): Promise<void> {
  await page.route('**/api/plans-d-intervention/ciblages/*', async (route) => {
    await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier',
      status: 422, detail: `Valeur(s) inconnue(s) de l'établissement pour « professions » : ${valeur}.` } });
  });
}

/** Une fiche « Grille de risque de chute » remplie au dossier, par la saisie directe de la doublure (4.7). */
export async function remplirUneGrilleDeChute(page: Page, usager: string): Promise<void> {
  await page.evaluate(async (dossier) => {
    await fetch(`/api/formulaires/GRILLE-CHUTE/usagers/${dossier}`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reponses: { CHUTE: 'NON' } }),
    });
  }, usager);
}
