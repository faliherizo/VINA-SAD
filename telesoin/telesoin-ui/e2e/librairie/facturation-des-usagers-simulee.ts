import { Page } from '@playwright/test';

import DONNEES from '../donnees/facturation-des-usagers.json' with { type: 'json' };

/** Un geste reçu par le double : sa méthode, son adresse et son corps, pour l'examen du scénario. */
export interface GesteRecu {
  readonly methode: string;
  readonly adresse: string;
  readonly corps: unknown;
}

export interface OptionsDeLaFacturation {
  /** Un refus à rendre à la clôture (mois non écoulé, déjà clos…). */
  readonly refusDeCloture?: unknown;
  /** Un refus à rendre à l'émission d'un avoir (avoir excédentaire…). */
  readonly refusDAvoir?: unknown;
}

type Releve = typeof DONNEES.releve & { etat: string; cloture: unknown; avoirs: unknown[] };

/**
 * La facturation des usagers (US-630, ADR-0250) : les relevés de l'établissement, leur détail paginé par le
 * serveur, et, pour l'exploitation, le tableau de bord, la grille, la clôture, les avoirs et les exports. Le double
 * tient l'état du relevé — clos ou non, ses avoirs — et rend au scénario les gestes reçus.
 */
export async function simulerLaFacturationDesUsagers(page: Page, options: OptionsDeLaFacturation = {}): Promise<GesteRecu[]> {
  const gestes: GesteRecu[] = [];
  const releve: Releve = structuredClone(DONNEES.releve) as Releve;
  let grille = structuredClone(DONNEES.grille);
  const leReleve = (mois: string) => ({ ...releve, totaux: { ...releve.totaux, mois } });
  const noter = (methode: string, adresse: string, corps: unknown) => gestes.push({ methode, adresse, corps });

  await page.route(/\/api\/facturation-des-usagers\/releves(\/[^?]*)?(\?.*)?$/, async (route) => {
    const url = new URL(route.request().url());
    const [mois, suite] = url.pathname.replace(/^.*\/api\/facturation-des-usagers\/releves\/?/, '').split('/');
    if (!mois) return route.fulfill({ json: DONNEES.historique });
    if (suite === 'lignes') {
      const numeroPage = Number(url.searchParams.get('page') ?? 0);
      const taille = Number(url.searchParams.get('taille') ?? 10);
      const elements = DONNEES.lignes.slice(numeroPage * taille, (numeroPage + 1) * taille);
      return route.fulfill({ json: { elements, numeroPage, taillePage: taille, total: DONNEES.lignes.length } });
    }
    if (suite === 'export') return exporter(route, url, mois, noter);
    return route.fulfill({ json: leReleve(mois) });
  });

  await page.route(/\/api\/exploitation\/facturation-des-usagers\/.*/, async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = url.pathname.replace(/^.*\/api\/exploitation\/facturation-des-usagers\//, '');
    if (chemin === 'tableau-de-bord') {
      return route.fulfill({ json: { ...DONNEES.tableau, mois: url.searchParams.get('mois') } });
    }
    const [, , objet, mois, geste] = chemin.split('/');
    if (objet === 'grille' && requete.method() === 'PUT') {
      noter('PUT', url.pathname, requete.postDataJSON());
      const version = { ...requete.postDataJSON(), version: grille.versions.length + 1, saisieLe: '2027-04-03T15:00:00Z', saisiePar: 'exploitation' };
      grille = { ...grille, enVigueur: version, versions: [version, ...grille.versions] };
      return route.fulfill({ json: grille });
    }
    if (objet === 'grille') return route.fulfill({ json: grille });
    if (!mois) return route.fulfill({ json: DONNEES.historique });
    if (geste === 'cloture') {
      noter('POST', url.pathname, null);
      if (options.refusDeCloture) {
        return route.fulfill({ status: 422, contentType: 'application/problem+json', json: options.refusDeCloture });
      }
      releve.etat = 'CLOS';
      releve.cloture = DONNEES.cloture;
      return route.fulfill({ json: leReleve(mois) });
    }
    if (geste === 'avoirs') {
      const corps = requete.postDataJSON() as { montant: string; motif: string };
      noter('POST', url.pathname, corps);
      if (options.refusDAvoir) {
        return route.fulfill({ status: 422, contentType: 'application/problem+json', json: options.refusDAvoir });
      }
      releve.avoirs = [...releve.avoirs, { numero: releve.avoirs.length + 1, ...corps, emisLe: '2027-04-03T15:00:00Z', emisPar: 'exploitation' }];
      return route.fulfill({ json: leReleve(mois) });
    }
    if (geste === 'export') return exporter(route, url, mois, noter);
    return route.fulfill({ json: leReleve(mois) });
  });
  let typeDeSuivi = structuredClone(DONNEES.typeDeSuivi) as Record<string, unknown>;
  await page.route(/\/api\/suivis\/[^/]+\/type-de-suivi$/, async (route) => {
    const requete = route.request();
    if (requete.method() === 'PUT') {
      const corps = requete.postDataJSON() as { finPrevue: string | null; type: string | null; motif: string | null };
      noter('PUT', new URL(requete.url()).pathname, corps);
      const declaration = { ...corps, auteur: 'inf.tremblay', decideeLe: '2027-01-06T15:00:00Z' };
      typeDeSuivi = { ...typeDeSuivi, type: corps.type ?? 'LONG_TERME', declare: true, finPrevue: corps.finPrevue,
        historique: [...(typeDeSuivi['historique'] as unknown[]), declaration] };
    }
    await route.fulfill({ json: typeDeSuivi });
  });
  return gestes;
}

async function exporter(
  route: import('@playwright/test').Route,
  url: URL,
  mois: string,
  noter: (methode: string, adresse: string, corps: unknown) => void,
): Promise<void> {
  const format = (url.searchParams.get('format') ?? 'CSV').toLowerCase();
  noter('GET', `${url.pathname}?format=${format.toUpperCase()}`, null);
  await route.fulfill({
    status: 200,
    headers: { 'Content-Disposition': `attachment; filename="releve-SQ-CN-${mois}.${format}"`, 'Content-Type': 'application/octet-stream' },
    body: 'releve',
  });
}
