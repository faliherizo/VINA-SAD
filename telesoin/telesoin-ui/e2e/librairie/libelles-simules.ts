import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Doublure des libellés de l'interface (critère 1.2, ADR-0087), avec un état propre à la page que les
 * surcharges modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : clé existante seulement, texte non vide d'au plus
 * 1000 caractères, aucun HTML, paramètres {@code {{nom}}} du libellé livré conservés; revenir au livré sans
 * surcharge est refusé; la surcharge s'applique aux libellés que la coquille relit.
 */

/** La rubrique « Administration » du rail (US-568) : le menu que la coquille affiche, et que l'établissement renomme. */
export const MENU_ADMINISTRATION = 'coquille.rubrique.administration';
export const BANDEAU = 'coquille.environnement.bandeau';

/** Un extrait des libellés livrés : ceux que les scénarios renomment, et l'entrée de l'écran. */
const LIVRES: Readonly<Record<string, Readonly<Record<string, string>>>> = {
  [BANDEAU]: {
    en: '{{environnement}} environment — the data shown is not real.',
    fr: 'Environnement de {{environnement}} — les données affichées ne sont pas réelles.',
  },
  [MENU_ADMINISTRATION]: { en: 'Administration', fr: 'Administration' },
  'navigation.administration.libelles-de-l-interface.libelle': { en: 'Interface labels', fr: 'Libellés de l’interface' },
  'navigation.administration.libelles-de-l-interface.precision': {
    en: 'Rename screens and menus, by language',
    fr: 'Renommer les écrans et les menus, par langue',
  },
};

/**
 * Les fichiers de référence livrés par le serveur, lus tels quels (ADR-0108) : la lecture des libellés
 * effectifs rend chaque clé dans la langue demandée — le français pour une clé que l'anglais ne traduit pas —,
 * comme le serveur. Les scénarios voient ainsi les vraies traductions, sans copie à maintenir.
 */
const I18N = join(process.cwd(), '..', 'telesoin-api', 'telesoin-infrastructure', 'src', 'main', 'resources', 'i18n');

function reference(langue: string): Readonly<Record<string, string>> {
  const lignes = readFileSync(join(I18N, `interface_${langue}.properties`), 'utf8').split(/\r?\n/);
  return Object.fromEntries(
    lignes
      .filter((ligne) => ligne.trim() && !ligne.trimStart().startsWith('#') && ligne.includes('='))
      .map((ligne) => [ligne.slice(0, ligne.indexOf('=')).trim(), ligne.slice(ligne.indexOf('=') + 1).trimStart()]),
  );
}

const REFERENCE: Readonly<Record<string, Readonly<Record<string, string>>>> = { fr: reference('fr'), en: reference('en') };

/** La langue d'une requête : les deux premières lettres d'« Accept-Language », le français à défaut. */
function langueDeLaRequete(route: Route): 'fr' | 'en' {
  return (route.request().headers()['accept-language'] ?? '').slice(0, 2).toLowerCase() === 'en' ? 'en' : 'fr';
}

interface Surcharge {
  readonly cle: string;
  readonly langue: string;
  readonly valeur: string | null;
  readonly auteur: string;
  readonly saisieA: string;
}

function parametres(texte: string): string[] {
  return [...new Set([...texte.matchAll(/\{\{\s*([A-Za-z]\w*)\s*\}\}/g)].map((trouve) => trouve[1]!))].sort();
}

function probleme(route: Route, detail: string) {
  return route.fulfill({ status: 422, contentType: 'application/problem+json', json: { status: 422, detail } });
}

/** Le refus que le serveur opposerait à ce texte, ou {@code null}. */
function refus(livre: string, texte: string): string | null {
  const retenu = texte.trim();
  if (!retenu) return 'Le libellé ne peut pas être vide : « Revenir au libellé livré » rend celui d’origine.';
  if (retenu.length > 1000) return `Le libellé compte ${retenu.length} caractères : 1000 au plus.`;
  if (/[<>]|&#?\w+;/.test(retenu)) return 'Le libellé est du texte seul : ni chevron « < > », ni balise, ni entité HTML.';
  const attendus = parametres(livre).join(',');
  if (attendus !== parametres(retenu).join(',')) {
    return `Le libellé doit garder exactement les paramètres du libellé livré : ${parametres(livre).map((p) => `{{${p}}}`).join(', ') || 'aucun'}.`;
  }
  return null;
}

export async function simulerLesLibelles(page: Page): Promise<void> {
  const historique: Surcharge[] = [];
  const moi = () => identiteDuScenario()?.identifiant ?? 'admin.etablissement';
  const enVigueur = (cle: string, langue: string) =>
    historique.filter((s) => s.cle === cle && s.langue === langue).at(-1)?.valeur ?? null;
  const derniere = (cle: string, langue: string) => historique.filter((s) => s.cle === cle && s.langue === langue).at(-1);
  const vue = (cle: string) => ({
    cle,
    traductions: Object.entries(LIVRES[cle]!).map(([langue, livre]) => ({
      langue, livre, surcharge: enVigueur(cle, langue),
      auteur: enVigueur(cle, langue) === null ? null : derniere(cle, langue)!.auteur,
      saisieA: enVigueur(cle, langue) === null ? null : derniere(cle, langue)!.saisieA,
      parametres: parametres(livre),
    })),
  });
  const normaliser = (texte: string) => texte.normalize('NFD').replace(/\p{M}/gu, '').replace(/’/g, '\'').toLowerCase();

  /* La langue retenue au profil (ADR-0120) : propre à la page, comme une session; « de » est refusée comme au serveur. */
  let langueDuProfil: string | null = null;
  await page.route('**/api/mon-compte/langue', async (route) => {
    if (route.request().method() === 'PUT') {
      const langue = (route.request().postDataJSON() as { langue?: string } | null)?.langue ?? '';
      if (!['fr', 'en'].includes(langue)) return probleme(route, `La langue « ${langue} » n'est pas offerte par l'interface.`);
      langueDuProfil = langue;
    }
    await route.fulfill({ json: { langue: langueDuProfil, offertes: ['en', 'fr'] } });
  });

  /* Avant la connexion (ADR-0120) : les libellés livrés des seules clés de l'écran de connexion, sans surcharge. */
  await page.route('**/api/interface/libelles/connexion', async (route) => {
    const langue = langueDeLaRequete(route);
    const livres = { ...REFERENCE['fr'], ...REFERENCE[langue] };
    await route.fulfill({ json: Object.fromEntries(Object.entries(livres).filter(([cle]) => cle.startsWith('ecran.connexion.'))) });
  });

  await page.route('**/api/interface/libelles', async (route) => {
    const langue = langueDeLaRequete(route);
    const livres = { ...REFERENCE['fr'], ...REFERENCE[langue] };
    const effectifs = Object.fromEntries(Object.entries(livres).map(([cle, livre]) => [cle, enVigueur(cle, langue) ?? livre]));
    await route.fulfill({ json: effectifs });
  });

  await page.route('**/api/administration/libelles**', async (route) => {
    const adresse = new URL(route.request().url());
    const morceaux = adresse.pathname.split('/').slice(4).map(decodeURIComponent);
    const methode = route.request().method();
    if (morceaux.length === 0) {
      const cherche = normaliser(adresse.searchParams.get('recherche') ?? '');
      await route.fulfill({ json: Object.keys(LIVRES).sort().map(vue)
        .filter((libelle) => !cherche || normaliser(JSON.stringify(libelle)).includes(cherche)) });
      return;
    }
    const [cle, suite] = morceaux as [string, string];
    if (!LIVRES[cle]) {
      await probleme(route, `Aucun libellé de l’interface ne porte la clé « ${cle} ».`);
      return;
    }
    if (suite === 'historique') {
      await route.fulfill({ json: historique.filter((s) => s.cle === cle).reverse() });
      return;
    }
    const saisieA = new Date(Date.UTC(2026, 10, 24, 17, historique.length)).toISOString();
    if (methode === 'DELETE') {
      if (enVigueur(cle, suite) === null) {
        await probleme(route, `« ${cle} » (${suite}) affiche déjà le libellé livré.`);
        return;
      }
      historique.push({ cle, langue: suite, valeur: null, auteur: moi(), saisieA });
      await route.fulfill({ json: historique.at(-1) });
      return;
    }
    const texte = String((route.request().postDataJSON() ?? {})['valeur'] ?? '');
    const refuse = refus(LIVRES[cle]![suite]!, texte);
    if (refuse) {
      await probleme(route, refuse);
      return;
    }
    historique.push({ cle, langue: suite, valeur: texte.trim(), auteur: moi(), saisieA });
    await route.fulfill({ json: historique.at(-1) });
  });
}
