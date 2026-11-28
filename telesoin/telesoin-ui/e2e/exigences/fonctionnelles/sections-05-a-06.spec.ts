import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Locator, Page, Request, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../librairie/accessibilite';
import { simulerLApi } from '../../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../../librairie/connexion';
import { OPTIONS_NOMMEES, SIMULATIONS_NOMMEES } from '../../librairie/fonctionnelles-05-a-06-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../../librairie/mise-en-page';
import { ACTIONS_MOBILES } from '../../librairie/tournee-mobile-simulee';
import donnees from '../donnees/fonctionnelles-sections-05-a-06.json' with { type: 'json' };

/**
 * Exigences fonctionnelles des sections 5 et 6 du Devis, une à une, pilotées par
 * `donnees/fonctionnelles-sections-05-a-06.json`; les cas sont décrits dans `cas-sections-05-a-06.md`.
 *
 * <p>Chaque cas est une suite d'étapes déclarées dans les données — aller, saisir, choisir, cliquer, constater,
 * se voir refuser —, interprétées ici. Chaque état atteint (étape « etat ») passe axe-core (WCAG 2.2 AA) et les
 * contrôles de mise en page aux quatre largeurs de référence. Un cas non applicable ne simule rien : son essai vérifie
 * que la matrice nomme toujours le reste qui le motive.
 *
 * <p>Un cas `"application": "pile-reelle"` (🐳) est joué par sa spécification du projet `pile-reelle`; ici, son essai vérifie
 * que cette spécification le nomme.
 *
 * <p>Un cas `"application": "mobile"` (📱) se joue sur l'application de l'intervenant, non sur l'interface web : il est
 * exécuté par `e2e/mobile-natif/exigences-fonctionnelles-mobiles.spec.ts` (`npm run e2e:mobile-natif`), dont le serveur
 * est l'export web d'Expo. Ici, son essai vérifie seulement que chacune de ses étapes est une action de cet interprète.
 */

interface Cible {
  readonly role?: string;
  readonly nom?: string;
  readonly nomMotif?: string;
  readonly exact?: boolean;
  readonly libelle?: string;
  readonly texte?: string;
  readonly css?: string;
  readonly dans?: Cible;
  readonly filtre?: string;
  readonly enfants?: boolean;
  readonly rang?: number;
  readonly premier?: boolean;
  readonly dernier?: boolean;
}

interface Etape {
  readonly action: string;
  readonly cible?: Cible;
  readonly chemin?: string;
  readonly compte?: string;
  readonly titre?: string;
  readonly texte?: string;
  readonly motif?: string;
  readonly valeur?: string;
  readonly libelle?: string;
  readonly index?: number;
  readonly nombre?: number;
  readonly methode?: string;
  readonly url?: string;
  readonly corps?: Record<string, unknown>;
  readonly nom?: string;
}

interface Cas {
  readonly id: string;
  readonly critere: string;
  readonly titre: string;
  readonly refus: boolean;
  readonly applicable: boolean;
  /**
   * « mobile » : joué sur l'application de l'intervenant par la configuration Playwright mobile; « pile-reelle » : joué
   * sans simulation, sur la pile en conteneurs, par la spécification nommée dans `specification` (projet pile-reelle).
   */
  readonly application?: string;
  readonly specification?: string;
  readonly compte?: string;
  readonly chemin?: string;
  readonly options?: string;
  readonly simulations?: readonly string[];
  readonly etapes?: readonly Etape[];
  readonly motifNonApplicable?: string;
  readonly resteDansLaMatrice?: readonly string[];
  /**
   * Taille minimale des cibles, 44 px par défaut. Les écrans de travail du personnel que leurs propres scénarios
   * tiennent au seuil de WCAG 2.2 AA (2.5.8) la fixent à 24 px : routes, tâches, changements de situation.
   */
  readonly cibleMinimale?: number;
}

interface Critere {
  readonly id: string;
  readonly titre: string;
  readonly statut: 'implementee' | 'partielle';
  readonly sansRefus?: string;
}

/** Les quatre largeurs de référence des standards : téléphone, tablette, portable, grand écran. */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const CRITERES = donnees.criteres as readonly Critere[];
const CAS = donnees.cas as readonly Cas[];

const MATRICE = resolve(__dirname, '../../../../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');
const SYMBOLES: Record<string, Critere['statut']> = { '✅': 'implementee', '🟡': 'partielle' };

/** Première ligne de chaque critère des sections 5 et 6 : la matrice en reprend certains plus bas, en récapitulatif. */
function lignesDeLaMatrice(): Map<string, { statut: string; reste: string }> {
  const lignes = new Map<string, { statut: string; reste: string }>();
  for (const ligne of readFileSync(MATRICE, 'utf-8').split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const id = colonnes[1] ?? '';
    if (/^[56]\.\d+$/.test(id) && !lignes.has(id)) {
      lignes.set(id, { statut: colonnes[4] ?? '', reste: colonnes[6] ?? '' });
    }
  }
  return lignes;
}

function localiser(page: Page, cible: Cible): Locator {
  const racine: Page | Locator = cible.dans ? localiser(page, cible.dans) : page;
  let trouve: Locator;
  if (cible.role) {
    const nom = cible.nomMotif ? new RegExp(cible.nomMotif) : cible.nom;
    trouve = racine.getByRole(cible.role as Parameters<Page['getByRole']>[0], { name: nom, exact: cible.exact });
  } else if (cible.libelle) {
    trouve = racine.getByLabel(cible.libelle, { exact: cible.exact });
  } else if (cible.texte) {
    trouve = racine.getByText(cible.texte, { exact: cible.exact });
  } else {
    trouve = racine.locator(cible.css ?? ':scope');
  }
  if (cible.filtre) trouve = trouve.filter({ hasText: cible.filtre });
  if (cible.enfants) trouve = trouve.locator(':scope > li');
  if (cible.rang !== undefined) trouve = trouve.nth(cible.rang);
  if (cible.premier) trouve = trouve.first();
  if (cible.dernier) trouve = trouve.last();
  return trouve;
}

/** Les messages de la coquille sont éprouvés par leurs propres scénarios; ouverts, ils peuvent recouvrir un bouton. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale: number): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  const taille = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize(taille);
}

function correspond(requete: Request, etape: Etape): boolean {
  return requete.method() === etape.methode && new URL(requete.url()).pathname.endsWith(etape.url ?? '');
}

function libelleDuCas(cas: Cas): string {
  return `${cas.id} — ${cas.titre}`;
}

async function constater(page: Page, etape: Etape): Promise<void> {
  if (etape.cible && etape.texte) {
    await expect(localiser(page, etape.cible)).toContainText(etape.texte);
  } else if (etape.cible && etape.motif) {
    await expect(localiser(page, etape.cible)).toContainText(new RegExp(etape.motif));
  } else if (etape.cible) {
    await expect(localiser(page, etape.cible)).toBeVisible();
  } else if (etape.motif) {
    await expect(page.getByText(new RegExp(etape.motif)).first()).toBeVisible();
  } else {
    await expect(page.getByText(etape.texte ?? '', { exact: false }).first()).toBeVisible();
  }
}

async function nePasConstater(page: Page, etape: Etape): Promise<void> {
  if (etape.cible && etape.texte) {
    await expect(localiser(page, etape.cible)).not.toContainText(etape.texte);
  } else if (etape.cible) {
    await expect(localiser(page, etape.cible)).toHaveCount(0);
  } else {
    await expect(page.getByText(etape.texte ?? '', { exact: false })).toHaveCount(0);
  }
}

async function choisir(page: Page, etape: Etape): Promise<void> {
  const liste = localiser(page, etape.cible!);
  if (etape.libelle !== undefined) await liste.selectOption({ label: etape.libelle });
  else if (etape.index !== undefined) await liste.selectOption({ index: etape.index });
  else await liste.selectOption(etape.valeur ?? '');
}

async function seVoirRefuser(page: Page, etape: Etape): Promise<void> {
  await page.goto(etape.chemin!);
  await expect(page.locator('main, body').first()).toBeVisible();
  await expect(page).not.toHaveURL(new RegExp(`${etape.chemin!.replace(/[/.]/g, '\\$&')}$`));
  await expect(page.getByRole('heading', { level: 1, name: etape.titre, exact: true })).toHaveCount(0);
}

async function executer(page: Page, etape: Etape, cas: Cas, envois: readonly Request[]): Promise<void> {
  switch (etape.action) {
    case 'aller': return void (await page.goto(etape.chemin!));
    case 'seConnecter': return void (await seConnecter(page, etape.compte as NomDeCompte));
    case 'titre':
      return expect(page.getByRole('heading', { level: 1, name: etape.texte, exact: true })).toBeVisible();
    case 'cliquer': return localiser(page, etape.cible!).click();
    case 'saisir': return localiser(page, etape.cible!).fill(etape.valeur ?? '');
    case 'cocher': return localiser(page, etape.cible!).check();
    case 'choisir': return choisir(page, etape);
    case 'voir': return constater(page, etape);
    case 'nePasVoir': return nePasConstater(page, etape);
    case 'compter': return expect(localiser(page, etape.cible!)).toHaveCount(etape.nombre ?? 0);
    case 'inactif': return expect(localiser(page, etape.cible!)).toBeDisabled();
    case 'actif': return expect(localiser(page, etape.cible!)).toBeEnabled();
    case 'message':
      return expect(page.getByRole('region', { name: 'Messages' })).toContainText(etape.texte ?? '');
    case 'envoi':
      await expect.poll(() => envois.filter((requete) => correspond(requete, etape)).length).toBeGreaterThan(0);
      if (etape.corps) {
        expect(envois.filter((requete) => correspond(requete, etape)).at(-1)!.postDataJSON()).toMatchObject(etape.corps);
      }
      return;
    case 'aucunEnvoi':
      return expect(envois.filter((requete) => correspond(requete, etape))).toHaveLength(0);
    case 'refuse': return seVoirRefuser(page, etape);
    case 'etat': return verifierLEtat(page, `${cas.id} — ${etape.nom}`, cas.cibleMinimale ?? 44);
    default: throw new Error(`${cas.id} : action inconnue « ${etape.action} »`);
  }
}

test('chaque critère des sections 5 et 6 a ses cas, au statut de la matrice, avec un refus quand il s’y prête', () => {
  const matrice = lignesDeLaMatrice();
  expect(CRITERES.map((critere) => critere.id).sort()).toEqual([...matrice.keys()].sort());
  for (const critere of CRITERES) {
    const symbole = Object.keys(SYMBOLES).find((cle) => matrice.get(critere.id)!.statut.startsWith(cle));
    expect(symbole && SYMBOLES[symbole], `${critere.id} : statut de la matrice`).toBe(critere.statut);
    const siens = CAS.filter((cas) => cas.critere === critere.id);
    expect(siens.length, `${critere.id} : au moins deux cas`).toBeGreaterThanOrEqual(2);
    const exerces = siens.filter((cas) => cas.applicable);
    if (exerces.length > 0 && !critere.sansRefus) {
      expect(exerces.some((cas) => cas.refus), `${critere.id} : au moins un cas de refus ou d'erreur`).toBe(true);
    }
  }
  for (const [rang, cas] of CAS.entries()) {
    expect(cas.id, 'identifiant EF-<critère>-<n>').toMatch(new RegExp(`^EF-${cas.critere.replace('.', '\\.')}-\\d+$`));
    expect(CAS.findIndex((autre) => autre.id === cas.id), `${cas.id} : unique`).toBe(rang);
    if (cas.applicable && cas.application === 'pile-reelle') {
      expect(cas.specification, `${cas.id} : la spécification sur pile réelle qui le joue`).toBeTruthy();
    } else if (cas.applicable) {
      expect(cas.etapes?.some((etape) => etape.action === 'etat'), `${cas.id} : un état contrôlé`).toBe(true);
    } else {
      expect(cas.motifNonApplicable, `${cas.id} : motif de non-applicabilité`).toBeTruthy();
    }
  }
});

for (const critere of CRITERES) {
  const etat = critere.statut === 'partielle' ? 'partiel — seul le livré est validé' : 'conforme';
  test.describe(`Devis ${critere.id} — ${critere.titre} [${etat}]`, () => {
    for (const cas of CAS.filter((un) => un.critere === critere.id)) {
      if (!cas.applicable) {
        test(`${libelleDuCas(cas)} [non applicable : ${cas.motifNonApplicable}]`, () => {
          const reste = lignesDeLaMatrice().get(cas.critere)!.reste;
          for (const motif of cas.resteDansLaMatrice ?? []) {
            expect(reste, `${cas.id} : la matrice nomme encore ce reste`).toContain(motif);
          }
        });
        continue;
      }
      if (cas.application === 'pile-reelle') {
        test(`${libelleDuCas(cas)} [🐳 joué sur la pile réelle : e2e/pile-reelle/${cas.specification}]`, () => {
          const specification = readFileSync(resolve(__dirname, '../../pile-reelle', cas.specification!), 'utf-8');
          expect(specification, `${cas.id} : la spécification le joue`).toContain(`'${cas.id} — `);
        });
        continue;
      }
      if (cas.application === 'mobile') {
        test(`${libelleDuCas(cas)} [📱 joué sur l’application mobile : e2e/mobile-natif/exigences-fonctionnelles-mobiles.spec.ts]`, () => {
          const inconnues = (cas.etapes ?? []).map((etape) => etape.action).filter((action) => !ACTIONS_MOBILES.includes(action));
          expect(inconnues, `${cas.id} : actions inconnues de l'interprète mobile`).toEqual([]);
        });
        continue;
      }

      test(libelleDuCas(cas), async ({ page }) => {
        test.slow();
        const envois: Request[] = [];
        page.on('request', (requete) => {
          if (requete.method() !== 'GET') envois.push(requete);
        });
        await seConnecter(page, cas.compte as NomDeCompte);
        await simulerLApi(page, cas.options ? OPTIONS_NOMMEES[cas.options] : {});
        for (const simulation of cas.simulations ?? []) {
          await SIMULATIONS_NOMMEES[simulation](page);
        }
        await page.setViewportSize({ width: 1280, height: 800 });
        await page.goto(cas.chemin!);
        for (const etape of cas.etapes ?? []) {
          await executer(page, etape, cas, envois);
        }
      });
    }
  });
}
