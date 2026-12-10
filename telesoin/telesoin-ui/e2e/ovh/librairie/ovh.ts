import { existsSync, mkdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

import { BrowserContext, Locator, Page, expect, test } from '@playwright/test';

import COMPTES from '../donnees/comptes-ovh.json' with { type: 'json' };
import { verifierLAccessibilite } from '../../librairie/accessibilite';

/**
 * Bibliothèque de la campagne OVH (ADR-0201, `campagne-ovh.md`) : connexion réelle, suffixe d'exécution, déclaration
 * d'un cas filmé et narré, et surveillance des erreurs du serveur pendant le cas.
 */

export type Role = keyof typeof COMPTES.comptes;

/** Ce que la campagne crée porte ce suffixe : une exécution ne heurte jamais les données d'une autre. */
export const EXECUTION = (process.env['OVH_EXECUTION'] ?? Date.now().toString(36)).toUpperCase();

/** Témoins de session par rôle, propres à l'exécution; jamais versionnés (sous `e2e/resultats/`). */
const SESSIONS = join(process.cwd(), 'e2e/resultats/ovh/sessions');

export const suffixe = (texte: string): string => `${texte} ${EXECUTION}`;

/** Un cas tel que le décrit son fichier de données : titre, narration, puis les saisies propres au cas. */
export interface DonneesDuCas {
  readonly titre: string;
  readonly narration: string;
  readonly [cle: string]: unknown;
}

/** Le fichier d'une section : ses cas, et les données qu'ils partagent (usager de démonstration, plan…). */
export type DonneesDeSection = Readonly<Record<string, unknown>>;

const estUnCas = (entree: unknown): entree is DonneesDuCas =>
  typeof entree === 'object' && entree !== null && typeof (entree as { titre?: unknown }).titre === 'string'
  && typeof (entree as { narration?: unknown }).narration === 'string';

/**
 * Une action sensible (export, administration, publication d'une règle) exige une preuve d'identité de moins de
 * 15 minutes (fenêtre par défaut de l'établissement) : au-delà, le serveur répond 403 « reauthentification-exigee ».
 * Une session plus vieille que 12 minutes est donc refaite plutôt que reprise; à ce rythme, une connexion par
 * compte toutes les 12 minutes reste loin du frein des tentatives.
 */
const AGE_MAXIMUM_DE_LA_SESSION_MS = 12 * 60_000;

/**
 * Connexion par l'écran réel (identifiant, mot de passe, « Se connecter »), une fois par rôle et par exécution :
 * l'API freine l'authentification (Devis 18.14 : 10 tentatives par identifiant en 15 minutes, réussies comprises).
 * Les cas suivants du même rôle reprennent la session par son témoin; l'application la retrouve par
 * `GET /api/session`. Une session expirée est refaite par l'écran.
 */
export async function seConnecter(page: Page, role: Role): Promise<void> {
  const fichier = join(SESSIONS, `${EXECUTION}-${role}.json`);
  if (existsSync(fichier) && Date.now() - statSync(fichier).mtimeMs < AGE_MAXIMUM_DE_LA_SESSION_MS) {
    const { cookies } = JSON.parse(readFileSync(fichier, 'utf8')) as { cookies: Parameters<BrowserContext['addCookies']>[0] };
    await page.context().addCookies(cookies);
    await page.goto('/', { waitUntil: 'domcontentloaded' });
    await page.waitForURL((adresse) => adresse.pathname !== '/', { timeout: 15_000 }).catch(() => undefined);
    if (!/\/connexion/.test(page.url())) return;
    await page.context().clearCookies();
  }
  await page.goto('/connexion', { waitUntil: 'domcontentloaded' });
  await page.getByLabel('Identifiant').fill(COMPTES.comptes[role].identifiant);
  await page.locator('input[type="password"]').fill(COMPTES.motDePasse);
  await page.getByRole('button', { name: 'Se connecter' }).click();
  await expect(page).not.toHaveURL(/\/connexion/);
  mkdirSync(SESSIONS, { recursive: true });
  await page.context().storageState({ path: fichier });
}

/**
 * Déclare un cas : son titre et sa narration viennent du fichier de données (même identifiant), sont portés par les
 * annotations que le rapporteur relève, et le corps reçoit ses données. Aucune réponse 5xx de l'API n'est tolérée
 * pendant le cas, hors celles qu'il admet nommément (« 503 POST /api/… », un service absent dont le cas éprouve
 * justement le message); l'état final passe axe-core, sauf si le cas le fait lui-même.
 */
export function casOvh(
  donnees: DonneesDeSection,
  id: string,
  corps: (contexte: { page: Page; donnees: DonneesDuCas }) => Promise<void>,
  options: { readonly accessibiliteFinale?: boolean; readonly reponsesAdmises?: readonly RegExp[] } = {},
): void {
  const entree = donnees[id];
  if (!estUnCas(entree)) {
    throw new Error(`Le cas ${id} n'a pas de données (titre et narration).`);
  }
  test(`${id} — ${entree.titre}`, async ({ page }, info) => {
    info.annotations.push({ type: 'narration', description: entree.narration });
    info.annotations.push({ type: 'titre', description: entree.titre });
    const erreurs: string[] = [];
    page.on('response', (reponse) => {
      if (reponse.url().includes('/api/') && reponse.status() >= 500) {
        erreurs.push(`${reponse.status()} ${reponse.request().method()} ${new URL(reponse.url()).pathname}`);
      }
    });
    await corps({ page, donnees: entree });
    await verifierAucuneValeurBrute(page, id);
    if (options.accessibiliteFinale !== false) {
      await verifierLAccessibilite(page, id);
    }
    const admises = options.reponsesAdmises ?? [];
    expect(erreurs.filter((erreur) => !admises.some((admise) => admise.test(erreur))), `${id} : aucune erreur du serveur`)
      .toEqual([]);
  });
}

/** Ce qu'un calcul raté laisse à l'écran (« NaN j NaN h », « undefined ») : jamais montré à la personne. */
const VALEUR_BRUTE = /\b(?:NaN|undefined|\[object Object\])\b/;

export async function verifierAucuneValeurBrute(page: Page, id: string): Promise<void> {
  const texte = await page.locator('main').innerText().catch(() => '');
  const trouve = VALEUR_BRUTE.exec(texte);
  const contexte = trouve ? texte.slice(Math.max(0, trouve.index - 60), trouve.index + 40).replace(/\s+/g, ' ') : '';
  expect(trouve, `${id} : valeur brute affichée — « ${contexte} »`).toBeNull();
}

/** Ouvre un écran par son adresse et attend son titre de niveau 1. */
export async function ouvrir(page: Page, chemin: string, titre: string | RegExp): Promise<void> {
  await page.goto(chemin, { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 1, name: titre })).toBeVisible();
}

/**
 * Avance dans un tableau ou une liste paginés (`ts-pagination`) jusqu'à rendre `cible` visible : la démonstration
 * accumule les données des campagnes, et ce qu'un cas vient de créer peut se ranger sur une page lointaine.
 * Après chaque clic, attend que le décompte « Lignes x à y sur n » change : la page suivante vient du serveur.
 */
export async function trouverDansLesPages(conteneur: Locator, cible: Locator, pagesAuPlus = 60): Promise<void> {
  const suivante = conteneur.locator('nav.pagination [data-cible="suivante"]');
  const decompte = conteneur.locator('nav.pagination p.etat[role="status"]');
  for (let rang = 0; rang < pagesAuPlus; rang++) {
    // La liste et son pied arrivent après le titre : décider avant leur arrivée conclurait à tort à une page unique.
    await conteneur.page().waitForLoadState('networkidle');
    if (await cible.first().isVisible()) break;
    if ((await suivante.count()) === 0 || (await suivante.isDisabled())) break;
    const avant = await decompte.textContent();
    await suivante.click();
    await expect(decompte).not.toHaveText(avant ?? '');
  }
  await expect(cible.first()).toBeVisible();
}
