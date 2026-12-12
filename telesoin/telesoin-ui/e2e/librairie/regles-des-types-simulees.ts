import { Page, Route } from '@playwright/test';

import donnees from '../donnees/regles-des-types-de-partenaires.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';

/**
 * Doublure de l'administration des règles par type de prestataire (critère 8.3, ADR-0141), avec un état propre à la
 * page que la publication modifie — comme le serveur : version suivante, signée et motivée; refus d'un motif absent,
 * de règles inchangées, d'une heure mal formée et d'un second facteur absent ou inconnu (aucun type ne l'écarte,
 * US-624, ADR-0234). Un type sans version a les règles fermées.
 */

interface Choix {
  identifiant: string;
  libelle: string;
}

interface Regles {
  fonctions: string[];
  renseignements: string[];
  piecesVisibles: Choix[];
  piecesDeposables: Choix[];
  dureeMaximaleDuMandat: number | null;
  secondFacteur: string;
  plages: { jours: string[]; debut: string; fin: string }[];
  comptesMaximum: number | null;
  approbationDesServicesDeclares: boolean;
}

interface Version {
  numero: number;
  par: string;
  le: string;
  motif: string;
  regles: Regles;
}

function probleme(route: Route, status: number, detail: string) {
  return route.fulfill({ status, contentType: 'application/problem+json', json: { status, detail } });
}

const choix = (ids: string[]): Choix[] =>
  donnees.categoriesDePieces.filter((categorie) => ids.includes(categorie.identifiant));

function regles(corps: Record<string, unknown>): Regles {
  return {
    fonctions: donnees.fonctions.filter((code) => (corps['fonctions'] as string[]).includes(code)),
    renseignements: donnees.renseignements.filter((code) => (corps['renseignements'] as string[]).includes(code)),
    piecesVisibles: choix(corps['piecesVisibles'] as string[]),
    piecesDeposables: choix(corps['piecesDeposables'] as string[]),
    dureeMaximaleDuMandat: corps['dureeMaximaleDuMandat'] as number | null,
    secondFacteur: String(corps['secondFacteur'] ?? ''),
    plages: corps['plages'] as Regles['plages'],
    comptesMaximum: corps['comptesMaximum'] as number | null,
    approbationDesServicesDeclares: corps['approbationDesServicesDeclares'] === true,
  };
}

export async function simulerLesReglesDesTypes(page: Page): Promise<void> {
  const moi = () => identiteDuScenario()?.identifiant ?? 'admin.etablissement';
  const versions = new Map<string, Version[]>(
    donnees.types.map((un) => [un.type.identifiant, un.version ? [un.version as Version] : []]),
  );
  const vue = () => ({
    fonctions: donnees.fonctions,
    renseignements: donnees.renseignements,
    categoriesDePieces: donnees.categoriesDePieces,
    types: donnees.types.map((un) => {
      const enVigueur = versions.get(un.type.identifiant)![0] ?? null;
      return { type: un.type, actif: un.actif, regle: enVigueur !== null, version: enVigueur,
        regles: enVigueur?.regles ?? donnees.fermees };
    }),
  });

  await page.route('**/api/administration/regles-des-types-de-partenaires**', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/').slice(4).map(decodeURIComponent);
    const methode = route.request().method();
    if (morceaux.length === 0) {
      await route.fulfill({ json: vue() });
      return;
    }
    const historique = versions.get(morceaux[0]!);
    if (!historique || morceaux[1] !== 'versions') {
      await probleme(route, 404, `Type de partenaire introuvable : ${morceaux[0]}`);
      return;
    }
    if (methode === 'GET') {
      await route.fulfill({ json: historique });
      return;
    }
    const corps = (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
    const motif = String(corps['motif'] ?? '').trim();
    if (!motif) {
      await probleme(route, 400, 'Le motif du changement est obligatoire.');
      return;
    }
    const plages = (corps['plages'] as { debut: string; fin: string }[]) ?? [];
    if (plages.some((plage) => !/^\d{2}:\d{2}$/.test(plage.debut) || !/^\d{2}:\d{2}$/.test(plage.fin))) {
      await probleme(route, 422, 'Une plage d’accès donne ses heures au format HH:MM.');
      return;
    }
    if (!donnees.secondsFacteurs.includes(String(corps['secondFacteur'] ?? ''))) {
      await probleme(route, 422, 'Nommez le second facteur exigé du type (APPLICATION_D_AUTHENTIFICATION).');
      return;
    }
    const nouvelles = regles(corps);
    if (historique[0] && JSON.stringify(historique[0].regles) === JSON.stringify(nouvelles)) {
      await probleme(route, 422, 'Ces règles sont déjà celles du type : aucune version n’est publiée.');
      return;
    }
    historique.unshift({ numero: historique.length + 1, par: moi(), le: '2026-11-27T14:00:00Z', motif, regles: nouvelles });
    await route.fulfill({ json: vue() });
  });
}
