import { Page, Route } from '@playwright/test';

/**
 * Doublure des partenaires nommés aux plans et des plans lus au portail (addenda 1, Q18; ADR-0178), avec un état propre
 * à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : seul un plan d'un type intersectoriel nomme des
 * partenaires (le plan simulé l'est); un partenaire ne se nomme qu'une fois tant qu'il est actif; le rôle est exigé;
 * la fin d'un accès va d'aujourd'hui à 365 jours; un seul accès en vigueur par nomination; un retrait est motivé et
 * retire aussi les accès de la nomination. Au portail, seul l'accès en vigueur se lit, en lecture seule — aucune
 * adresse n'y écrit — et chaque lecture s'inscrit.
 */

export const PLAN_PARTAGE = 'p5620000-0000-4000-8000-000000000001';
const MAINTENANT = '2026-12-01T15:00:00Z';
const AUJOURDHUI = '2026-12-01';
const REGLES = { ouvreLesPlans: true, montreLePlanComplet: true };
const EESAD = { identifiant: 'p0000001-0000-4000-8000-000000000001', nom: 'EÉSAD de la Côte',
  type: { identifiant: 'a7000000-0000-4000-8000-000000000001', libelle: 'Entreprise d’économie sociale en aide à domicile (EÉSAD)' },
  comptes: ['eesad.julie'], regles: REGLES };
const PHARE = { identifiant: 'p0000001-0000-4000-8000-000000000002', nom: 'Résidence du Phare',
  type: { identifiant: 'a7000000-0000-4000-8000-000000000002', libelle: 'Résidence privée pour aînés (RPA)' },
  comptes: [], regles: { ouvreLesPlans: true, montreLePlanComplet: false } };
const REPERTOIRE = [EESAD, PHARE];

type Retrait = { par: string; le: string; motif: string } | null;

interface AccesSimule {
  identifiant: string;
  portee: 'ELEMENTS_QUI_LE_CONCERNENT' | 'PLAN_COMPLET';
  jusquAu: string;
  accordePar: string;
  accordeLe: string;
  etat: 'EN_VIGUEUR' | 'ECHU' | 'RETIRE';
  retrait: Retrait;
}

interface NominationSimulee {
  identifiant: string;
  plan: string;
  partenaire: (typeof REPERTOIRE)[number];
  role: string;
  personneRessource: string | null;
  retrait: Retrait;
  acces: AccesSimule[];
}

const ELEMENTS = [
  { problematique: 'Perte d’autonomie pour l’hygiène', objectif: 'Hygiène assurée deux fois par semaine',
    moyens: 'Aide au bain par l’EÉSAD', responsables: ['Partenaire : EÉSAD de la Côte'], echeance: '2027-03-01',
    etat: 'Actif', resultatAttendu: 'Bain sans chute', partenaire: 'EÉSAD de la Côte' },
  { problematique: 'Alimentation', objectif: 'Repas livrés cinq jours par semaine', moyens: 'Popote roulante',
    responsables: ['Partenaire : Popote roulante du quartier'], echeance: null, etat: 'Actif', resultatAttendu: null,
    partenaire: 'Popote roulante du quartier' },
];

function probleme(route: Route, statut: number, detail: string): Promise<void> {
  return route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
}

function dansUnAn(): string {
  const limite = new Date(`${AUJOURDHUI}T12:00:00Z`);
  limite.setUTCDate(limite.getUTCDate() + 365);
  return limite.toISOString().slice(0, 10);
}

export async function simulerLesPlansPartages(page: Page): Promise<void> {
  let rang = 0;
  const nominations: NominationSimulee[] = [{
    identifiant: 'n5620000-0000-4000-8000-000000000001', plan: PLAN_PARTAGE, partenaire: EESAD,
    role: 'Aide à l’hygiène', personneRessource: null, retrait: null,
    acces: [{ identifiant: 'a5620000-0000-4000-8000-000000000001', portee: 'ELEMENTS_QUI_LE_CONCERNENT',
      jusquAu: '2027-03-01', accordePar: 'inf.tremblay', accordeLe: MAINTENANT, etat: 'EN_VIGUEUR', retrait: null }],
  }];
  const consultations: { le: string; partenaire: string; compte: string; version: number; plan: string }[] = [];

  const vue = (plan: string) => {
    const siennes = nominations.filter((nomination) => nomination.plan === plan);
    const actifs = siennes.filter((nomination) => !nomination.retrait).map((nomination) => nomination.partenaire.identifiant);
    return {
      plan: { plan, type: 'Plan de services individualisé (PSI)', titre: 'PSI', admetDesPartenaires: true,
        usagerAdmetLePartage: true },
      nominations: siennes.map((nomination) => ({
        identifiant: nomination.identifiant,
        partenaire: { identifiant: nomination.partenaire.identifiant, libelle: nomination.partenaire.nom },
        type: nomination.partenaire.type, role: nomination.role, personneRessource: nomination.personneRessource,
        nommePar: 'inf.tremblay', nommeLe: MAINTENANT, retrait: nomination.retrait, regles: nomination.partenaire.regles,
        acces: nomination.acces,
      })),
      consultations: consultations.filter((lue) => lue.plan === plan),
      possibles: REPERTOIRE.filter((partenaire) => !actifs.includes(partenaire.identifiant)),
      dureeMaximaleEnJours: 365,
    };
  };

  const retrait = (motif: unknown): Retrait | null =>
    typeof motif === 'string' && motif.trim() ? { par: 'inf.tremblay', le: MAINTENANT, motif: motif.trim() } : null;

  await page.route(/\/api\/partenaires-des-plans\/usagers\/[^/]+\/plans\/[^/?]+(\/.*)?(\?.*)?$/, async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    const [, plan, suite = ''] = /\/plans\/([^/]+)(\/.*)?$/.exec(chemin) ?? [];
    if (route.request().method() === 'GET') {
      return route.fulfill({ json: vue(plan) });
    }
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (suite === '') {
      const partenaire = REPERTOIRE.find((candidat) => candidat.identifiant === corps['partenaire']);
      const role = typeof corps['role'] === 'string' ? corps['role'].trim() : '';
      if (!partenaire || !role) return probleme(route, 422, 'Nommez le partenaire et son rôle au plan (300 caractères au plus).');
      if (nominations.some((nomination) => nomination.plan === plan && !nomination.retrait
        && nomination.partenaire === partenaire)) {
        return probleme(route, 422, 'Ce partenaire est déjà nommé au plan : retirez-le d’abord pour changer son rôle.');
      }
      nominations.push({ identifiant: `n-${++rang}`, plan, partenaire, role,
        personneRessource: (corps['personneRessource'] as string | undefined) ?? null, retrait: null, acces: [] });
      return route.fulfill({ status: 201, json: vue(plan) });
    }
    const [, nature, cle, geste] = /^\/(nominations|acces)\/([^/]+)\/(acces|retrait)$/.exec(suite) ?? [];
    if (nature === 'nominations' && geste === 'acces') {
      const nomination = nominations.find((candidate) => candidate.identifiant === cle);
      const jusquAu = String(corps['jusquAu'] ?? '');
      if (!nomination || nomination.retrait) return probleme(route, 404, 'Partenaire introuvable à ce plan.');
      if (jusquAu < AUJOURDHUI || jusquAu > dansUnAn()) {
        return probleme(route, 422, `La fin de l'accès va d'aujourd'hui au ${dansUnAn()} : un accès se renouvelle au plus tard après 365 jours.`);
      }
      nomination.acces.push({ identifiant: `a-${++rang}`, portee: corps['portee'] as AccesSimule['portee'], jusquAu,
        accordePar: 'inf.tremblay', accordeLe: MAINTENANT, etat: 'EN_VIGUEUR', retrait: null });
      return route.fulfill({ status: 201, json: vue(plan) });
    }
    const motif = retrait(corps['motif']);
    if (!motif) return probleme(route, 400, 'Un retrait dit qui, quand et pourquoi (500 caractères au plus pour le motif).');
    if (nature === 'nominations' && geste === 'retrait') {
      const nomination = nominations.find((candidate) => candidate.identifiant === cle)!;
      nomination.retrait = motif;
      nomination.acces.filter((acces) => acces.etat === 'EN_VIGUEUR').forEach((acces) => {
        acces.etat = 'RETIRE';
        acces.retrait = motif;
      });
      return route.fulfill({ json: vue(plan) });
    }
    const acces = nominations.flatMap((nomination) => nomination.acces).find((candidat) => candidat.identifiant === cle);
    if (!acces || acces.etat !== 'EN_VIGUEUR') return probleme(route, 404, 'Accès au plan introuvable.');
    acces.etat = 'RETIRE';
    acces.retrait = motif;
    return route.fulfill({ json: vue(plan) });
  });

  const ouverts = () => nominations.filter((nomination) => !nomination.retrait).flatMap((nomination) =>
    nomination.acces.filter((acces) => acces.etat === 'EN_VIGUEUR').map((acces) => ({ nomination, acces })));
  const auPortail = ({ nomination, acces }: ReturnType<typeof ouverts>[number]) => ({
    acces: acces.identifiant, usager: 'Boucher, Sophie', type: 'Plan de services individualisé (PSI)',
    titre: 'PSI — maintien à domicile', role: nomination.role, jusquAu: acces.jusquAu, portee: acces.portee,
  });

  await page.route(/\/api\/portail-partenaire\/plans(\/[^/?]+)?(\?.*)?$/, async (route) => {
    if (route.request().method() !== 'GET') {
      return probleme(route, 405, 'Lecture seule : le portail n’écrit aucun plan.');
    }
    const [, cle] = /\/plans\/([^/?]+)/.exec(new URL(route.request().url()).pathname) ?? [];
    if (!cle) return route.fulfill({ json: ouverts().map(auPortail) });
    const trouve = ouverts().find(({ acces }) => acces.identifiant === cle);
    if (!trouve) return probleme(route, 404, 'Plan partagé introuvable.');
    consultations.unshift({ le: MAINTENANT, partenaire: trouve.nomination.partenaire.nom, compte: 'eesad.julie',
      version: 2, plan: trouve.nomination.plan });
    const complet = trouve.acces.portee === 'PLAN_COMPLET';
    return route.fulfill({ json: {
      plan: auPortail(trouve), version: 2, enVigueurLe: '2026-11-15', planComplet: complet,
      elements: ELEMENTS.filter((element) => complet || element.partenaire === trouve.nomination.partenaire.nom)
        .map(({ partenaire: _partenaire, ...element }) => element),
    } });
  });
}
