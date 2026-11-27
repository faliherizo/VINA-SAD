import { Page, Route } from '@playwright/test';

import archivage from '../donnees/conservation-archivage.json' with { type: 'json' };

/**
 * Doublure de la conservation, des gels, des épurations et des archives (lot TI 9, critère 16.19, ADR-0036, ADR-0091,
 * ADR-0092) : les
 * deux catégories semées par le serveur et une catégorie des pièces jointes « Photos cliniques » administrée par
 * l'établissement, sans durée fixée (« à fixer », rien n'est détruit), un
 * historique propre à la page que les gestes allongent, et une épuration en attente proposée par
 * l'ordonnanceur — comme le serveur.
 *
 * <p>Les règles sont celles du domaine : le journal se conserve au moins 12 mois; un gel se lève une
 * fois; celui qui propose une épuration ne l'approuve pas; une épuration ne se décide qu'une fois;
 * un refus exige son motif; seul le dossier de l'usager s'archive à l'échéance. Un dossier déjà archivé se liste
 * et son paquet se télécharge, tel qu'il a été scellé.
 */

interface Regle {
  identifiant: string;
  version: number;
  dureeMois: number | null;
  permanente: boolean;
  dureeEnClair: string;
  pointDeDepart: string;
  pointDeDepartEnClair: string;
  enVigueurLe: string;
  referenceDApprobation: string;
  consigneePar: string;
  consigneeA: string;
  aLEcheance: 'DETRUIRE' | 'ARCHIVER';
  aLEcheanceEnClair: string;
}

interface Categorie {
  identifiant: string;
  libelle: string;
  active: boolean;
  objet: 'DOSSIER_DE_L_USAGER' | 'JOURNAL_D_UTILISATION' | 'PIECES_JOINTES';
  objetEnClair: string;
  pointsDeDepartAdmis: string[];
  versions: Regle[];
  categorieDePiece: string | null;
}

interface Gel {
  identifiant: string;
  portee: 'USAGER' | 'CATEGORIE';
  usager: string | null;
  categorie: string | null;
  categorieLibelle: string | null;
  actif: boolean;
  motif: string;
  autorite: string;
  posePar: string;
  poseA: string;
  levee: { motif: string; autorite: string; par: string; a: string } | null;
}

const POINTS_DE_DEPART = [
  { code: 'INSCRIPTION', libelle: 'L’inscription de l’usager' },
  { code: 'DERNIERE_ACTIVITE', libelle: 'La dernière activité au dossier' },
  { code: 'FIN_DU_DERNIER_EPISODE', libelle: 'La fin du dernier épisode de suivi' },
  { code: 'DATE_DE_L_ENTREE', libelle: 'La date de l’entrée au journal' },
  { code: 'DATE_DU_DEPOT', libelle: 'Dépôt de la pièce jointe' },
];

/** Les deux photos cliniques échues que l'épuration des pièces efface, et elles seules (ADR-0091). */
export const PIECES_ECHUES = ['00000131-0000-4000-8000-000000000001', '00000131-0000-4000-8000-000000000002'];

const ACTIONS = [
  { code: 'DETRUIRE', libelle: 'Détruire' },
  { code: 'ARCHIVER', libelle: 'Archiver (conservation semi-active)' },
] as const;

/** Le dossier déjà archivé, et le nom de son paquet (ADR-0092). */
export const DOSSIER_ARCHIVE = { usager: '00000132-0000-4000-8000-000000000001', paquet: 'dossier-00000132.zip' };

const USAGER = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';

/**
 * Les réglages d'archivage de la page (critère 3.8, ADR-0138) : déclarés par défaut — 120 mois, remise à BAnQ —,
 * ou non déclarés, et alors une règle « archiver » est refusée comme par le serveur.
 */
const REGLAGES = new WeakMap<Page, typeof archivage.reglagesDeclares | typeof archivage.reglagesNonDeclares>();

export function reglerLArchivage(page: Page, declares: boolean): void {
  REGLAGES.set(page, declares ? archivage.reglagesDeclares : archivage.reglagesNonDeclares);
}

/** Une catégorie de pièces dont la règle en vigueur est fixée l'emporte sur le dossier (critère 3.7, ADR-0138). */
function lEmporte(categorie: Categorie): boolean {
  const regle = categorie.versions[0];
  return categorie.objet === 'PIECES_JOINTES' && !!categorie.categorieDePiece && !!regle
    && (regle.dureeMois !== null || regle.permanente);
}
const AUJOURDHUI = '2026-11-19';
const PERSONNE = 'admin.capitale';

function probleme(route: Route, status: number, detail: string): Promise<void> {
  return route.fulfill({ status, contentType: 'application/problem+json', json: { title: 'Refus', status, detail } });
}

function dureeEnClair(regle: { dureeMois: number | null; permanente: boolean }): string {
  if (regle.permanente) {
    return 'Conservation permanente';
  }
  return regle.dureeMois === null ? 'À fixer par l’établissement' : `${regle.dureeMois} mois`;
}

export async function simulerLaConservation(page: Page): Promise<void> {
  const categories: Categorie[] = [
    { identifiant: '00000082-0000-4000-8000-000000000001', libelle: 'Dossier de l’usager', active: true, objet: 'DOSSIER_DE_L_USAGER', objetEnClair: 'Dossier de l’usager', pointsDeDepartAdmis: ['INSCRIPTION', 'DERNIERE_ACTIVITE', 'FIN_DU_DERNIER_EPISODE'], versions: [], categorieDePiece: null },
    { identifiant: '00000082-0000-4000-8000-000000000002', libelle: 'Journal d’utilisation', active: true, objet: 'JOURNAL_D_UTILISATION', objetEnClair: 'Journal d’utilisation', pointsDeDepartAdmis: ['DATE_DE_L_ENTREE'], versions: [], categorieDePiece: null },
    { identifiant: '00000131-0000-4000-8000-000000000003', libelle: 'Photos cliniques', active: true, objet: 'PIECES_JOINTES', objetEnClair: 'Pièces jointes d’une catégorie documentaire', pointsDeDepartAdmis: ['DATE_DU_DEPOT'], versions: [], categorieDePiece: 'PHOTO_CLINIQUE' },
  ];
  const gels: Gel[] = [];
  const epuration = {
    identifiant: '00000082-0000-4000-8000-0000000000e1',
    proposeePar: 'ordonnanceur',
    proposeeA: '2026-11-19T07:00:00Z',
    elements: [
      { rang: 1, objet: 'DOSSIER_DE_L_USAGER', objetEnClair: 'Dossier de l’usager', usager: USAGER, echeance: '2026-10-31', volume: 1, fondement: 'Dossier de l’usager, version 1 : 120 mois après la fin du dernier épisode de suivi (Calendrier 2026, règle 4.2).' },
      { rang: 2, objet: 'JOURNAL_D_UTILISATION', objetEnClair: 'Journal d’utilisation', usager: null, echeance: '2025-11-19', volume: 340, fondement: 'Journal d’utilisation, version 1 : 12 mois après la date de l’entrée (Contrat 10.12.01).' },
      { rang: 3, objet: 'PIECES_JOINTES', objetEnClair: 'Pièces jointes d’une catégorie documentaire', usager: USAGER, echeance: '2024-11-19', volume: 2, fondement: 'Catégorie de pièce jointe « PHOTO_CLINIQUE » — version 1 : 24 mois après « Dépôt de la pièce jointe » (Calendrier 2026, règle 300-04).', categorieDePiece: '00000061-0000-4000-8000-000000000002' },
    ],
    decision: null as null | { approuvee: boolean; par: string; a: string; motif: string | null },
    rapport: null as null | object,
  };
  let compteur = 0;

  const situation = () => {
    if (!epuration.decision) {
      return { situation: 'EN_ATTENTE', situationEnClair: 'En attente d’approbation' };
    }
    return epuration.decision.approuvee
      ? { situation: 'APPROUVEE', situationEnClair: 'Approuvée et exécutée' }
      : { situation: 'REFUSEE', situationEnClair: 'Refusée' };
  };
  const vue = () => ({ ...epuration, ...situation() });

  await page.route('**/api/conservation/calendrier', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: {
        categories: categories.map((categorie) => ({ ...categorie, enVigueur: categorie.versions[0] ?? null,
          lEmporteSurLeDossier: lEmporte(categorie) })),
        pointsDeDepart: POINTS_DE_DEPART, fuseau: 'America/Toronto', aujourdhui: AUJOURDHUI, actionsALEcheance: ACTIONS,
        archivage: REGLAGES.get(page) ?? archivage.reglagesDeclares,
      } });
      return;
    }
    const corps = route.request().postDataJSON() as { categorie: string; dureeMois: number | null; permanente: boolean; pointDeDepart: string; enVigueurLe: string; referenceDApprobation: string; aLEcheance?: 'DETRUIRE' | 'ARCHIVER' };
    const categorie = categories.find((candidate) => candidate.identifiant === corps.categorie);
    if (!categorie) {
      await probleme(route, 404, 'Aucune catégorie de conservation sous cet identifiant.');
      return;
    }
    if (!corps.referenceDApprobation?.trim() || !corps.enVigueurLe || !corps.pointDeDepart) {
      await probleme(route, 400, 'Indiquez le point de départ, la date d’entrée en vigueur et la référence de l’approbation.');
      return;
    }
    if (!categorie.pointsDeDepartAdmis.includes(corps.pointDeDepart)) {
      await probleme(route, 422, 'Ce point de départ ne s’applique pas à cette catégorie.');
      return;
    }
    if (categorie.objet === 'JOURNAL_D_UTILISATION' && corps.dureeMois !== null && corps.dureeMois < 12) {
      await probleme(route, 422, 'Le journal d’utilisation se conserve au moins 12 mois (Contrat 10.12.01, Devis 16.14).');
      return;
    }
    const aLEcheance = corps.aLEcheance ?? 'DETRUIRE';
    if (aLEcheance === 'ARCHIVER' && categorie.objet !== 'DOSSIER_DE_L_USAGER') {
      await probleme(route, 422, 'Seul le dossier d’un usager s’archive à l’échéance (ADR-0092).');
      return;
    }
    if (aLEcheance === 'ARCHIVER' && !(REGLAGES.get(page) ?? archivage.reglagesDeclares).completes) {
      await probleme(route, 422, archivage.refusArchivageIncomplet);
      return;
    }
    compteur++;
    categorie.versions.unshift({
      identifiant: `00000082-0000-4000-8000-${String(compteur).padStart(12, '0')}`, version: categorie.versions.length + 1,
      dureeMois: corps.dureeMois, permanente: corps.permanente, dureeEnClair: dureeEnClair(corps),
      pointDeDepart: corps.pointDeDepart,
      pointDeDepartEnClair: POINTS_DE_DEPART.find((point) => point.code === corps.pointDeDepart)!.libelle,
      enVigueurLe: corps.enVigueurLe, referenceDApprobation: corps.referenceDApprobation.trim(),
      consigneePar: PERSONNE, consigneeA: '2026-11-19T15:00:00Z', aLEcheance,
      aLEcheanceEnClair: ACTIONS.find((action) => action.code === aLEcheance)!.libelle,
    });
    await route.fulfill({ status: 201, json: { identifiant: String(compteur), message: 'Version consignée.' } });
  });

  await page.route('**/api/conservation/gels', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: [...gels].reverse() });
      return;
    }
    const corps = route.request().postDataJSON() as { usager: string | null; categorie: string | null; motif: string; autorite: string };
    if (!corps.motif?.trim() || !corps.autorite?.trim()) {
      await probleme(route, 400, 'Le motif et l’autorité sont obligatoires.');
      return;
    }
    if (!corps.usager === !corps.categorie) {
      await probleme(route, 400, 'Un gel vise soit un usager, soit une catégorie de conservation.');
      return;
    }
    compteur++;
    gels.push({
      identifiant: `00000082-0000-4000-8000-${String(compteur).padStart(12, '0')}`,
      portee: corps.usager ? 'USAGER' : 'CATEGORIE', usager: corps.usager, categorie: corps.categorie,
      categorieLibelle: categories.find((categorie) => categorie.identifiant === corps.categorie)?.libelle ?? null,
      actif: true, motif: corps.motif.trim(), autorite: corps.autorite.trim(), posePar: PERSONNE,
      poseA: '2026-11-19T15:00:00Z', levee: null,
    });
    await route.fulfill({ status: 201, json: { identifiant: String(compteur), message: 'Gel posé.' } });
  });

  await page.route('**/api/conservation/gels/*/levee', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const gel = gels.find((candidat) => candidat.identifiant === identifiant);
    const corps = route.request().postDataJSON() as { motif: string; autorite: string };
    if (!gel) {
      await probleme(route, 404, 'Aucun gel sous cet identifiant.');
      return;
    }
    if (!gel.actif) {
      await probleme(route, 422, 'Ce gel est déjà levé.');
      return;
    }
    gel.actif = false;
    gel.levee = { motif: corps.motif, autorite: corps.autorite, par: PERSONNE, a: '2026-11-19T16:00:00Z' };
    await route.fulfill({ json: { identifiant: gel.identifiant, message: 'Gel levé.' } });
  });

  await page.route('**/api/conservation/epurations', async (route) => {
    if (route.request().method() === 'POST') {
      await probleme(route, 422, 'Une proposition d’épuration attend déjà une décision : décidez-la d’abord.');
      return;
    }
    const decision = epuration.decision;
    const rapport = epuration.rapport as null | { detruits: number; epargnes: number; echecs: number };
    await route.fulfill({ json: [{
      identifiant: epuration.identifiant, proposeePar: epuration.proposeePar, proposeeA: epuration.proposeeA,
      elements: epuration.elements.length, ...situation(), decideePar: decision?.par ?? null, decideeA: decision?.a ?? null,
      detruits: rapport?.detruits ?? 0, epargnes: rapport?.epargnes ?? 0, echecs: rapport?.echecs ?? 0,
    }] });
  });

  await page.route('**/api/conservation/epurations/*', async (route) => {
    await route.fulfill({ json: vue() });
  });

  await page.route('**/api/conservation/epurations/*/approbation', async (route) => {
    if (epuration.decision) {
      await probleme(route, 422, 'Cette épuration est déjà décidée.');
      return;
    }
    const corps = route.request().postDataJSON() as { motif: string | null };
    const gelee = gels.some((gel) => gel.actif);
    epuration.decision = { approuvee: true, par: PERSONNE, a: '2026-11-19T16:30:00Z', motif: corps.motif };
    epuration.rapport = {
      executeePar: PERSONNE, debut: '2026-11-19T16:30:00Z', fin: '2026-11-19T16:30:02Z',
      detruits: gelee ? 0 : 3, epargnes: gelee ? 3 : 0, echecs: 0,
      resultats: [
        gelee
          ? { rang: 1, issue: 'EPARGNE', issueEnClair: 'Épargné', detail: 'Un gel actif suspend l’épuration de cet usager.', instruction: null, volume: null }
          : { rang: 1, issue: 'DETRUIT', issueEnClair: 'Détruit', detail: 'Dossier de l’usager détruit par la destruction sur instruction.', instruction: '00000082-0000-4000-8000-0000000000a1', volume: 42 },
        gelee
          ? { rang: 2, issue: 'EPARGNE', issueEnClair: 'Épargné', detail: 'Un gel actif suspend l’épuration du journal.', instruction: null, volume: null }
          : { rang: 2, issue: 'DETRUIT', issueEnClair: 'Détruit', detail: 'Entrées du journal épurées; tête d’ancrage conservée au rang 340.', instruction: null, volume: 340 },
        gelee
          ? { rang: 3, issue: 'EPARGNE', issueEnClair: 'Épargné', detail: 'Un gel a été posé sur cet usager depuis la proposition : ses pièces jointes sont conservées.', instruction: null, volume: null, effaces: [] }
          : { rang: 3, issue: 'DETRUIT', issueEnClair: 'Détruit', detail: '2 pièce(s) jointe(s) déposée(s) avant le 2024-11-19 effacée(s), et elles seules.', instruction: '00000131-0000-4000-8000-0000000000a2', volume: 4, effaces: PIECES_ECHUES },
      ],
    };
    await route.fulfill({ json: vue() });
  });

  await page.route('**/api/conservation/archives', async (route) => {
    await route.fulfill({ json: [{
      usager: DOSSIER_ARCHIVE.usager, nomAffichage: 'Gagnon, Robert', archiveLe: '2026-11-18T16:30:00Z',
      archivePar: PERSONNE, epuration: '00000132-0000-4000-8000-0000000000e2', nomDuFichier: DOSSIER_ARCHIVE.paquet,
      format: 'ARCHIVE', formatEnClair: 'Archive ZIP : document PDF lisible, JSON par rubrique, manifeste',
      taille: 18432, empreinte: 'ab'.repeat(32), chiffrePour: null, conservation: archivage.conservationDeLArchive,
    }] });
  });

  await page.route('**/api/conservation/archives/*/paquet', async (route) => {
    await route.fulfill({
      status: 200, contentType: 'application/zip', body: Buffer.from('PK\u0003\u0004'),
      headers: { 'Content-Disposition': `attachment; filename="${DOSSIER_ARCHIVE.paquet}"` },
    });
  });

  await page.route('**/api/conservation/epurations/*/refus', async (route) => {
    const corps = route.request().postDataJSON() as { motif: string };
    if (!corps.motif?.trim()) {
      await probleme(route, 400, 'Le motif du refus est obligatoire.');
      return;
    }
    if (epuration.decision) {
      await probleme(route, 422, 'Cette épuration est déjà décidée.');
      return;
    }
    epuration.decision = { approuvee: false, par: PERSONNE, a: '2026-11-19T16:30:00Z', motif: corps.motif.trim() };
    await route.fulfill({ json: vue() });
  });
}
