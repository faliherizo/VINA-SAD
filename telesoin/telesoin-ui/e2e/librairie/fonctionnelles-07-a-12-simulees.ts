import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';
import grille from '../donnees/grille-tarifaire.json' with { type: 'json' };
import regles from '../donnees/regles-des-types-de-partenaires.json' with { type: 'json' };
import { EESAD, MANDAT_EN_COURS, ORIENTATION_RECUE, TOUTES_LES_FONCTIONS, restreindreLePortail } from './partenaires-simules';
import { VISITE, activerLesMecanismesAPreuve } from './services-rendus-simules';

/**
 * Simulations propres aux cas fonctionnels des sections 7 à 12 du Devis (`exigences/fonctionnelles`).
 *
 * <p>Elles se déclarent après `simulerLApi` et ne précisent que ce que les doublures communes ne rendent pas : la
 * confirmation par le partenaire (mécanisme `PAR_LE_PARTENAIRE`, critères 7.6 et 8.5), une règle de justification
 * paramétrée autrement (7.3), un portail fermé ou dont l'usager a retiré le partage (8.2, 8.3), les refus du domaine
 * de la facturation (9.1) et le téléchargement d'une extraction (11.1). Chaque refus reprend le texte du serveur.
 * Tout ce qu'elles ne traitent pas retombe sur la doublure commune (`route.fallback`).
 */

type Nature = 'REALISE' | 'PARTIELLEMENT_REALISE' | 'NON_REALISE' | 'REFUSE' | 'ANNULE' | 'REPORTE' | 'REMPLACE';

/** Occurrence dont l'établissement n'exige la justification que des natures « non réalisé », « refusé », « annulé ». */
export const OCCURRENCE_PARAMETREE = 'e3100000-0000-4000-8000-000000000071';

const STATUTS: { id: string; libelle: string; nature: Nature }[] = [
  { id: 'e4000000-0000-4000-8000-000000000001', libelle: 'Réalisé', nature: 'REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000002', libelle: 'Partiellement réalisé', nature: 'PARTIELLEMENT_REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000003', libelle: 'Non réalisé', nature: 'NON_REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000004', libelle: 'Refusé', nature: 'REFUSE' },
  { id: 'e4000000-0000-4000-8000-000000000005', libelle: 'Annulé', nature: 'ANNULE' },
  { id: 'e4000000-0000-4000-8000-000000000006', libelle: 'Reporté', nature: 'REPORTE' },
  { id: 'e4000000-0000-4000-8000-000000000007', libelle: 'Remplacé', nature: 'REMPLACE' },
];
const MOTIFS = [
  { id: 'e4100000-0000-4000-8000-000000000001', libelle: 'Usager absent', precisionExigee: false },
  { id: 'e4100000-0000-4000-8000-000000000003', libelle: 'Autre motif', precisionExigee: true },
];
const SOINS_INFIRMIERS = { id: 'e4300000-0000-4000-8000-000000000001', libelle: 'Soins infirmiers' };
const TOUTES_LES_NATURES_A_JUSTIFIER: Nature[] =
  ['PARTIELLEMENT_REALISE', 'NON_REALISE', 'REFUSE', 'ANNULE', 'REPORTE', 'REMPLACE'];

/** Texte que le serveur substitue au nom quand l'usager n'admet plus le partage (`RedactionDesPartenaires`). */
const NOM_RETENU = 'Renseignements retenus : l\'usager n\'admet pas le partage avec les partenaires';

const refus = (route: Route, statut: number, detail: string) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
const estPartenaire = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PARTENAIRE');
/** La déclaration décidée : l'avant-dernier segment de « …/services-declares/{declaration}/decision ». */
const declarationDe = (route: Route) => decodeURIComponent(new URL(route.request().url()).pathname.split('/').at(-2) ?? '');
const identifiantDe = (route: Route) => decodeURIComponent(new URL(route.request().url()).pathname.split('/').pop() ?? '');

interface Prevue {
  readonly occurrence: string;
  readonly jour: string;
  readonly usager: string;
  readonly lieu: string;
  readonly mecanismes: readonly string[];
  readonly naturesAJustifier: readonly Nature[];
}

function vueDeLOccurrence(prevue: Prevue, versions: readonly Record<string, unknown>[]) {
  return {
    occurrence: prevue.occurrence, jour: prevue.jour, debut: `${prevue.jour}T09:00:00`, fin: `${prevue.jour}T10:00:00`,
    usager: prevue.usager, equipe: 'Soutien à domicile Nord', service: SOINS_INFIRMIERS, lieu: prevue.lieu,
    dureeMinutes: 60, annulee: false, intervenants: [], mecanismes: versions.length ? [] : prevue.mecanismes,
    peutProposer: false, peutApprouver: false,
    serviceRendu: versions.length
      ? { identifiant: 'e4900000-0000-4000-8000-000000000071', occurrence: prevue.occurrence, versions,
        correctionEnAttente: null }
      : null,
    ecarts: [],
    choix: { statuts: STATUTS, motifs: MOTIFS, taches: [], services: [SOINS_INFIRMIERS],
      naturesAJustifier: prevue.naturesAJustifier },
  };
}

/**
 * Critères 7.6 et 8.5 : la visite d'un mandat, confirmée par le partenaire. Toute autre occurrence lui est
 * introuvable — l'occurrence d'un autre partenaire, ou sans mandat, ne se révèle pas (critère 8.3).
 */
async function confirmationParLePartenaire(page: Page): Promise<void> {
  const prevue: Prevue = { occurrence: VISITE, jour: '2026-11-19', usager: 'Tremblay, Louise',
    lieu: '12, rue de la Mer, Gaspé', mecanismes: ['PAR_LE_PARTENAIRE'], naturesAJustifier: TOUTES_LES_NATURES_A_JUSTIFIER };
  const versions: Record<string, unknown>[] = [];
  await page.route('**/api/services-rendus/occurrences/*', async (route) => {
    if (!estPartenaire()) return route.fallback();
    const occurrence = identifiantDe(route);
    if (occurrence !== VISITE) return refus(route, 404, `Occurrence introuvable : ${occurrence}`);
    if (route.request().method() === 'GET') return route.fulfill({ json: vueDeLOccurrence(prevue, versions) });
    const saisie = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (saisie['mode'] !== 'PAR_LE_PARTENAIRE') {
      return refus(route, 403, 'Ce mécanisme de confirmation ne vous est pas permis sur cette occurrence.');
    }
    const statut = STATUTS.find((un) => un.id === saisie['statut']);
    if (!statut) return refus(route, 422, 'Dites ce qu\'il est advenu du service : choisissez son statut.');
    if (statut.nature !== 'REALISE' && !saisie['motif']) {
      return refus(route, 422, 'Ce service n\'a pas été entièrement réalisé : choisissez le motif qui le justifie.');
    }
    const rendu = statut.nature === 'REALISE' || statut.nature === 'PARTIELLEMENT_REALISE';
    if (rendu && (!saisie['debut'] || !saisie['fin'])) {
      return refus(route, 422, 'Un service rendu dit quand il a commencé et quand il a fini.');
    }
    versions.push({ numero: 1, statut: { id: statut.id, libelle: statut.libelle }, nature: statut.nature,
      service: SOINS_INFIRMIERS, debut: rendu ? saisie['debut'] : null, fin: rendu ? saisie['fin'] : null,
      dureeMinutes: rendu ? 60 : null, lieu: rendu ? saisie['lieu'] ?? prevue.lieu : null, taches: [],
      motif: MOTIFS.find((un) => un.id === saisie['motif']) ?? null, precision: null,
      auteur: identiteDuScenario()?.identifiant ?? 'eesad.julie', le: '2026-11-24T15:00:00',
      mecanisme: 'PAR_LE_PARTENAIRE', provenance: null, motifDeCorrection: null, decision: null,
      situation: 'EN_VIGUEUR' });
    return route.fulfill({ status: 201, json: vueDeLOccurrence(prevue, versions) });
  });
}

/** Critère 7.3 : l'établissement a paramétré la justification — reporté, remplacé et partiel ne l'exigent plus. */
async function justificationParametree(page: Page): Promise<void> {
  const prevue: Prevue = { occurrence: OCCURRENCE_PARAMETREE, jour: '2026-11-24', usager: 'Boucher, Sophie',
    lieu: '1200, rue des Érables, Québec', mecanismes: ['PAR_L_INTERVENANT'],
    naturesAJustifier: ['NON_REALISE', 'REFUSE', 'ANNULE'] };
  await page.route(`**/api/services-rendus/occurrences/${OCCURRENCE_PARAMETREE}`, (route) =>
    route.fulfill({ json: vueDeLOccurrence(prevue, []) }));
}

/** Critère 8.2 : le compte n'est rattaché à aucun partenaire actif dont le type ouvre le portail. */
async function compteDePortailNonRattache(page: Page): Promise<void> {
  await page.route('**/api/portail-partenaire', (route) => refus(route, 403,
    'Votre compte n\'est rattaché à aucun partenaire actif dont le type ouvre le portail : adressez-vous à l\'établissement.'));
}

/**
 * Critère 8.3 : l'usager n'admet plus le partage avec les partenaires. Le serveur retient alors le nom, l'objet, le
 * motif, les messages et les signalements : seul le fait de la demande et du mandat reste lisible.
 */
async function partageRetireParLUsager(page: Page): Promise<void> {
  const service = { identifiant: SOINS_INFIRMIERS.id, libelle: SOINS_INFIRMIERS.libelle };
  await page.route('**/api/portail-partenaire', (route) => route.fulfill({ json: {
    partenaire: { identifiant: EESAD, libelle: 'EÉSAD de la Côte' }, fonctions: TOUTES_LES_FONCTIONS.filter((fonction) => fonction !== 'CONFIRMATION_DES_SERVICES'), avis: [],
    orientations: [{ identifiant: ORIENTATION_RECUE, nomUsager: NOM_RETENU, service, objet: null, motif: null,
      proposeeLe: '2026-11-20T15:00:00Z', echeance: null, statut: 'PROPOSEE', libelleStatut: 'Proposée',
      motifDeReponse: null, partageAdmis: false, commentaires: [] }],
    mandats: [{ identifiant: MANDAT_EN_COURS, partenaire: { identifiant: EESAD, libelle: 'EÉSAD de la Côte' },
      nomUsager: NOM_RETENU, demande: 'd0000001-0000-4000-8000-000000000002', objet: null, service,
      equipe: { identifiant: 'e1', libelle: 'Soutien à domicile Nord' }, acceptePar: 'eesad.julie',
      confieLe: '2026-11-20T15:00:00Z', echeance: null, enCours: true, terminePar: null, termineLe: null,
      motifDeFin: null, partageAdmis: false, messages: [], signalements: [] }],
    naturesDeSignalement: [],
  } }));
}

/**
 * Critère 9.1 : les refus du domaine de la facturation (`LectureDeFacture`, `FactureDePrestataire.decider`), que la
 * doublure commune ne rend pas. La facture simulée porte toujours une ligne en écart.
 */
async function reglesDeLaFacturation(page: Page): Promise<void> {
  await page.route('**/api/facturation/factures**', async (route) => {
    if (route.request().method() !== 'POST') return route.fallback();
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (new URL(route.request().url()).pathname.endsWith('/decision')) {
      if (!corps['motif']) {
        return refus(route, 422, 'Contester une facture, ou l\'approuver malgré ses écarts, exige un motif.');
      }
      return route.fallback();
    }
    const entete = Buffer.from(String(corps['fichier'] ?? ''), 'base64').toString('utf8').split(/\r?\n/)[0].replace(/ /g, '').toLowerCase();
    if (entete !== 'nam;date;service;quantite;montant') {
      return refus(route, 422,
        'La facture ne se lit pas — La ligne d\'en-tête doit nommer, une fois chacune, les colonnes « nam ».');
    }
    return route.fallback();
  });
}

/** Critère 11.1 : le fichier extrait, quel qu'en soit le format; seule l'adresse appelée importe à l'essai. */
async function telechargementDesExtractions(page: Page): Promise<void> {
  await page.route((url) => /\/api\/extraction\/[^/]+\.(csv|json|xlsx|pdf)$/.test(url.pathname), (route) =>
    route.fulfill({ status: 200, contentType: 'application/octet-stream', body: 'contenu' }));
}

/** Critère 7.6 : l'établissement a activé la signature de l'usager, la géolocalisation et l'appel (ADR-0103). */
async function mecanismesAPreuve(page: Page): Promise<void> {
  activerLesMecanismesAPreuve(page);
}

/** Occurrence du 2026-11-23 chez Tremblay, Louise, issue de la demande du mandat, sans service rendu (critère 8.5). */
export const OCCURRENCE_DU_SERVICE_DECLARE = 'e3100000-0000-4000-8000-000000000085';

/** Provenance que le domaine inscrit au service rendu né d'une déclaration reconnue (`ServiceDeclareReconnu`). */
const PROVENANCE_DU_SERVICE_DECLARE = 'Service déclaré par le partenaire et reconnu par l\'équipe : ';

/**
 * Critère 8.5 (ADR-0135, US-519) : l'établissement a allumé `facturerLesServicesDeclares`. Le service déclaré que
 * l'équipe reconnaît devient le service rendu de l'occurrence du même jour : réalisé, du début prévu pendant la durée
 * déclarée, saisi a posteriori par la personne qui l'a reconnu, la déclaration citée en provenance. La décision
 * elle-même reste celle de la doublure commune (`route.fallback`).
 */
async function servicesDeclaresRattaches(page: Page): Promise<void> {
  const prevue: Prevue = { occurrence: OCCURRENCE_DU_SERVICE_DECLARE, jour: '2026-11-23', usager: 'Tremblay, Louise',
    lieu: '12, rue de la Mer, Gaspé', mecanismes: ['PAR_L_INTERVENANT'], naturesAJustifier: TOUTES_LES_NATURES_A_JUSTIFIER };
  const versions: Record<string, unknown>[] = [];
  await page.route('**/api/mandats-partenaires/*/services-declares/*/decision', async (route) => {
    const saisie = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    if (route.request().method() === 'POST' && saisie['reconnu'] === true && versions.length === 0) {
      const realise = STATUTS[0];
      versions.push({ numero: 1, statut: { id: realise.id, libelle: realise.libelle }, nature: realise.nature,
        service: SOINS_INFIRMIERS, debut: `${prevue.jour}T09:00:00`, fin: `${prevue.jour}T09:45:00`, dureeMinutes: 45,
        lieu: prevue.lieu, taches: [], motif: null, precision: null,
        auteur: identiteDuScenario()?.identifiant ?? 'inf.tremblay', le: '2026-11-24T11:00:00',
        mecanisme: 'SAISIE_ADMINISTRATIVE', provenance: PROVENANCE_DU_SERVICE_DECLARE + declarationDe(route),
        motifDeCorrection: null, decision: null, situation: 'EN_VIGUEUR' });
    }
    return route.fallback();
  });
  await page.route(`**/api/services-rendus/occurrences/${OCCURRENCE_DU_SERVICE_DECLARE}`, (route) =>
    route.fulfill({ json: vueDeLOccurrence(prevue, versions) }));
}

/** Critère 8.3 (ADR-0141, CE-E6) : le type du partenaire n'ouvre au portail que les orientations. */
async function portailRestreintAuxOrientations(page: Page): Promise<void> {
  restreindreLePortail(page, regles.portailRestreint);
}

/**
 * Critère 9.1 (US-469) : l'essai à blanc d'une grille tarifaire refuse d'abord une ligne (entente inconnue), puis passe;
 * la mise en vigueur crée la version 1 (`donnees/grille-tarifaire.json`, mêmes réponses que le domaine).
 */
async function grilleTarifaire(page: Page): Promise<void> {
  const versions: object[] = [];
  let premierEssai = true;
  await page.route('**/api/facturation/partenaires/*/grilles/essai', (route) => {
    const reponse = premierEssai ? grille.essaiRefuse : grille.essaiAccepte;
    premierEssai = false;
    return route.fulfill({ json: reponse });
  });
  await page.route('**/api/facturation/partenaires/*/grilles', (route) => {
    if (route.request().method() === 'POST') {
      versions.push(grille.version);
      return route.fulfill({ status: 201, json: grille.version });
    }
    return route.fulfill({ json: versions });
  });
}

const SIMULATIONS = {
  servicesDeclaresRattaches,
  portailRestreintAuxOrientations,
  grilleTarifaire,
  mecanismesAPreuve,
  confirmationParLePartenaire,
  justificationParametree,
  compteDePortailNonRattache,
  partageRetireParLUsager,
  reglesDeLaFacturation,
  telechargementDesExtractions,
} as const satisfies Record<string, (page: Page) => Promise<void>>;

export type SimulationFonctionnelle = keyof typeof SIMULATIONS;

/** Installe, après `simulerLApi`, les simulations nommées par un cas. Un nom inconnu fait échouer l'essai. */
export async function simulerLesCasFonctionnels(page: Page, noms: readonly string[]): Promise<void> {
  for (const nom of noms) {
    const simulation = SIMULATIONS[nom as SimulationFonctionnelle];
    if (!simulation) {
      throw new Error(`Simulation inconnue : « ${nom} ».`);
    }
    await simulation(page);
  }
}
