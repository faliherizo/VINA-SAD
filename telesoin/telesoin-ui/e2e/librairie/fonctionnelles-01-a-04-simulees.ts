import { Page } from '@playwright/test';

import faitsIclsc from '../donnees/faits-iclsc.json' with { type: 'json' };
import fusionDesDossiers from '../donnees/fusion-des-dossiers.json' with { type: 'json' };
import index from '../donnees/index-patient.json' with { type: 'json' };
import voiesDeSignature from '../donnees/signature-au-choix.json' with { type: 'json' };
import { simulerLApi } from './api-simulee';
import { reglerLArchivage } from './conservation-simulee';
import { simulerVinaSign } from './vinasign-simule';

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
  // Addenda no 1, réponse 14 (ADR-0166) : un établissement sans télésurveillance ni objets connectés.
  sansTelesurveillance: {
    modulesInactifs: ['telesurveillance', 'objets-connectes', 'espace-usager', 'ia-assistance'],
    ecransFermes: ['/tableau-bord', '/cohorte', '/protocoles', '/interpretations', '/horaire-des-rappels'],
  },
  // US-567 (ADR-0167; addenda no 1, réponse 35) : l'exploitation a retiré la messagerie avec l'usager.
  sansMessagerieUsager: { fonctionnalitesRetirees: ['communication.messagerieUsager'] },
  unTypePermis: {
    typesPermis: [{ identifiant: TYPE_APPEL, code: 'APPEL_TELEPHONIQUE', libelle: 'Appel téléphonique',
      motifDeCorrectionExige: false }],
  },
  aucunTypePermis: { typesPermis: [] },
  // Critère 4.1 (US-452) : la règle de consignation n'ouvre au champ d'exercice que les allergies et les consultations.
  voletsRestreints: { voletsPermis: { problemes: false, allergies: true, medication: false, consultations: true } },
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

/**
 * Critère 3.1 (US-467) : faits reçus d'I-CLSC, à décider — une demande et un identifiant (`donnees/faits-iclsc.json`).
 * Écarter consigne le motif, accepter porte l'identifiant à la fiche; la décision retire le fait de la liste à décider.
 */
export async function recevoirDesFaitsDICLSC(page: Page): Promise<void> {
  const faits = faitsIclsc.map((fait) => ({ ...fait }));
  await page.route('**/api/interfaces/iclsc/faits?**', (route) => {
    const aDecider = new URL(route.request().url()).searchParams.get('aDecider') !== 'false';
    return route.fulfill({ json: faits.filter((fait) => !aDecider || fait.aDecider) });
  });
  await page.route('**/api/interfaces/iclsc/faits/*/*', (route) => {
    const fait = faits.find((connu) => route.request().url().includes(connu.identifiant))!;
    const { motif } = route.request().postDataJSON() as { motif: string | null };
    Object.assign(fait, { aDecider: false, issue: route.request().url().endsWith('/ecart') ? 'ECARTE' : 'ACCEPTE',
      motif, decidePar: 'pilote.clinique', decideLe: '2026-11-25T08:00:00Z' });
    return route.fulfill({ json: fait });
  });
}

/**
 * Critère 3.1 (index patient) : l'index ne répond pas à la première interrogation, puis rend deux personnes
 * (`donnees/index-patient.json`); la personne retenue devient une fiche.
 */
export async function interrogerLIndexPatient(page: Page): Promise<void> {
  let interrogations = 0;
  await page.route('**/api/registre-usagers/index-patient/recherche', (route) => {
    interrogations++;
    return route.fulfill(interrogations === 1 ? { status: 503, json: index.muet } : { json: index.deux });
  });
  await page.route('**/api/registre-usagers/index-patient/retenue', (route) => route.fulfill({ json: index.retenue }));
}

/** Critère 3.8 (ADR-0138) : l'établissement n'a déclaré ni la durée ni le lieu d'archivage. */
export async function archivageNonDeclare(page: Page): Promise<void> {
  reglerLArchivage(page, false);
}

/** Critère 4.8 (ADR-0126) : la signature personnelle dans VinaSign, API et écran du signataire simulés. */
export async function signerDansVinaSign(page: Page): Promise<void> {
  await simulerVinaSign(page, { ouvertures: [], conclusions: 0, annulations: 0, preuveFraiche: false });
}

/**
 * US-636 (ADR-0242) : les paramètres de la voie de signature, tels que le serveur les rend — seules les voies que la
 * plateforme offre, VinaSign seulement s'il y est configuré (`donnees/signature-au-choix.json`). Une voie hors de l'offre
 * est refusée comme le ferait le serveur.
 */
async function simulerLesVoiesDeSignature(page: Page, offertes: readonly string[]): Promise<void> {
  const enVigueur: Record<string, string> = Object.fromEntries(
    voiesDeSignature.champs.map((champ) => [champ.cle, voiesDeSignature.defaut]),
  );
  const historique: { cle: string; valeur: string; effectifDu: string; auteur: string; saisieA: string }[] = [];
  const vue = () => [{
    module: voiesDeSignature.module, libelle: voiesDeSignature.libelle,
    champs: voiesDeSignature.champs.map((champ) => ({ cle: champ.cle, type: 'string', obligatoire: true,
      defaut: voiesDeSignature.defaut, minimum: null, maximum: null, choix: offertes, libelle: champ.libelle })),
    enVigueur, aVenir: [], historique,
  }];
  await page.route('**/api/administration/parametres**', async (route) => {
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: vue() });
      return;
    }
    const cle = new URL(route.request().url()).pathname.split('/').pop() ?? '';
    const { valeur } = route.request().postDataJSON() as { valeur: string };
    if (!offertes.includes(valeur)) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier',
        status: 422, detail: `« ${valeur} » n'est pas offert sur cette plateforme pour « ${cle} » : choisissez l'une des valeurs [${offertes.join(', ')}].` } });
      return;
    }
    const fixee = { cle, valeur, effectifDu: voiesDeSignature.aujourdHui, auteur: voiesDeSignature.auteur,
      saisieA: new Date().toISOString() };
    enVigueur[cle] = valeur;
    historique.unshift(fixee);
    await route.fulfill({ json: fixee });
  });
}

/** Critère 4.8, US-636 : VinaSign n'est pas configuré sur la plateforme; seules « plateforme » et « interne » s'offrent. */
export async function voiesDeSignatureSansVinaSign(page: Page): Promise<void> {
  await simulerLesVoiesDeSignature(page, voiesDeSignature.voies.sansVinaSign);
}

/** Critère 4.8, US-636 : VinaSign est configuré sur la plateforme; l'établissement peut le retenir. */
export async function voiesDeSignatureAvecVinaSign(page: Page): Promise<void> {
  await simulerLesVoiesDeSignature(page, voiesDeSignature.voies.avecVinaSign);
}

/**
 * US-637 (ADR-0243) : la fusion d'un dossier telle que le serveur la rend, selon la présentation retenue par
 * l'établissement (`donnees/fusion-des-dossiers.json`) — le dossier versé dans le dossier conservé, et la vue regroupée
 * de leurs éléments, chacun étiqueté de son dossier source.
 */
async function simulerLaFusion(page: Page, presentation: 'redirection' | 'vue-regroupee'): Promise<void> {
  const { conserve, verse } = fusionDesDossiers;
  await page.route('**/api/registre-usagers/*/fusion', async (route) => {
    const demande = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    await route.fulfill({ json: { presentation, demande, conserve, demandeEstVerse: demande === verse.identifiant,
      verses: [verse] } });
  });
  await page.route('**/api/registre-usagers/*/fusion/vue-regroupee**', async (route) => {
    const elements = fusionDesDossiers.elements.map((element) => ({
      dossierSource: element.source === 'verse' ? verse : conserve, enLectureSeule: element.enLectureSeule,
      element: { identifiant: element.identifiant, rubrique: 'NOTE_D_INTERVENTION', rubriqueLibelle: element.rubriqueLibelle,
        titre: element.titre, effetA: element.effetA, consigneA: element.effetA, signalements: [], complements: [] },
    }));
    await route.fulfill({ json: { elements, numeroPage: 0, taillePage: 10, total: elements.length } });
  });
}

/** Critère 19.7, US-637 : l'établissement a retenu la redirection — le défaut. */
export async function fusionParRedirection(page: Page): Promise<void> {
  await simulerLaFusion(page, 'redirection');
}

/** Critère 19.7, US-637 : l'établissement a retenu la vue regroupée. */
export async function fusionEnVueRegroupee(page: Page): Promise<void> {
  await simulerLaFusion(page, 'vue-regroupee');
}
