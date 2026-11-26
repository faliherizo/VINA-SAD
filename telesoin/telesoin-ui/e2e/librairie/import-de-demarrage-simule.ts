import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, Route } from '@playwright/test';

/**
 * Doublure de l'import des dossiers de démarrage (critère 19.13, ADR-0128), avec un état propre à la page : la
 * simulation n'écrit rien, l'exécution ajoute son rapport à la liste des imports, comme le serveur. Un fichier qui
 * porte une colonne « adresse » est refusé en entier (422), comme le serveur.
 */
export const DONNEES_DU_DEMARRAGE = JSON.parse(
  readFileSync(join(process.cwd(), 'e2e', 'donnees', 'import-de-demarrage.json'), 'utf8'),
) as {
  fichier: { nom: string; contenu: string };
  colonnes: { nom: string; requise: boolean }[];
  comptes: Record<string, number>;
  lignes: Record<string, unknown>[];
  importExecute: { identifiant: string; auteur: string; le: string; nomFichier: string; empreinte: string; comptes: Record<string, number> };
  refusColonneInconnue: string;
};

const RACINE = '**/api/administration/import-de-demarrage';

export async function simulerLImportDeDemarrage(page: Page): Promise<void> {
  const donnees = DONNEES_DU_DEMARRAGE;
  const rapports: Record<string, unknown>[] = [{ ...donnees.importExecute }];
  const complets = new Map<string, Record<string, unknown>>([
    [donnees.importExecute.identifiant, { ...donnees.importExecute, simulation: false, lignes: donnees.lignes.slice(2, 3) }],
  ]);
  let sequence = 1;

  const csv = (route: Route, nom: string, contenu: string) =>
    route.fulfill({
      status: 200,
      contentType: 'text/csv; charset=UTF-8',
      headers: { 'Content-Disposition': `attachment; filename="${nom}"` },
      body: `﻿${contenu}`,
    });

  const deposer = (simulation: boolean) => async (route: Route) => {
    const corps = route.request().postDataBuffer()?.toString('utf8') ?? '';
    if (corps.includes('adresse')) {
      return route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail: donnees.refusColonneInconnue } });
    }
    const nom = /filename="([^"]+)"/.exec(corps)?.[1] ?? donnees.fichier.nom;
    const rapport = {
      identifiant: `a1b2c3d4-0000-4000-8000-00000000010${sequence++}`,
      auteur: 'admin.demarrage',
      le: '2026-11-26T15:00:00Z',
      nomFichier: nom,
      empreinte: 'ab'.repeat(32),
      simulation,
      comptes: donnees.comptes,
      lignes: donnees.lignes,
    };
    if (!simulation) {
      const { lignes: _lignes, simulation: _simulation, ...resume } = rapport;
      rapports.unshift(resume);
      complets.set(rapport.identifiant, rapport);
    }
    return route.fulfill({ json: rapport });
  };

  await page.route(`${RACINE}/format`, (route) =>
    route.fulfill({ json: { colonnes: donnees.colonnes, entete: donnees.colonnes.map((c) => c.nom), exemple: [] } }));
  await page.route(`${RACINE}/gabarit`, (route) =>
    csv(route, 'gabarit-import-de-demarrage.csv', donnees.colonnes.map((c) => c.nom).join(',') + '\r\n'));
  await page.route(`${RACINE}/simulation`, deposer(true));
  await page.route(`${RACINE}/execution`, deposer(false));
  await page.route(`${RACINE}/rapports`, (route) => route.fulfill({ json: rapports }));
  await page.route(`${RACINE}/rapports/*`, (route) => {
    const identifiant = route.request().url().split('/').at(-1)!;
    const rapport = complets.get(identifiant);
    return rapport ? route.fulfill({ json: rapport })
      : route.fulfill({ status: 404, json: { detail: 'Aucun rapport d\'import de démarrage ne porte cet identifiant.' } });
  });
  await page.route(`${RACINE}/rapports/*/csv`, (route) => {
    const identifiant = route.request().url().split('/').at(-2)!;
    return csv(route, `rapport-import-de-demarrage-${identifiant}.csv`, 'ligne,issue,suivi,usager,raison,ecarts\r\n');
  });
}
