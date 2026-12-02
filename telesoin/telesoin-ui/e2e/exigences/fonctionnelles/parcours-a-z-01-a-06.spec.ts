import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Locator, Page, Request, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../librairie/accessibilite';
import { simulerLApi } from '../../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../../librairie/connexion';
import { simulerLesEquipesDesDemandes } from '../../librairie/demandes-simulees';
import { SITUATIONS_DE_NOTES } from '../../librairie/fonctionnelles-01-a-04-simulees';
import { OPTIONS_NOMMEES, SIMULATIONS_NOMMEES } from '../../librairie/fonctionnelles-05-a-06-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../../librairie/mise-en-page';
import { simulerLaProvenanceDesQuestionnaires } from '../../librairie/parcours-a-z-simules';
import { ACTIONS_MOBILES } from '../../librairie/tournee-mobile-simulee';
import donnees from '../donnees/parcours-a-z-sections-01-a-06.json' with { type: 'json' };

/**
 * Parcours de A à Z des critères 1.1 à 6.9 du Devis : les actions que l'inventaire
 * `parcours-a-z-sections-01-a-06.md` a trouvées sans essai, une à une, pilotées par
 * `../donnees/parcours-a-z-sections-01-a-06.json`.
 *
 * <p>Même interprète d'étapes que `sections-05-a-06.spec.ts` — aller, saisir, choisir, cliquer, constater, se voir
 * refuser —, augmenté d'un constat sur les lectures (`requete`) : une recherche ou un filtre se prouve par les critères
 * qu'il envoie au serveur, non par la seule réponse que la doublure rend. Chaque état atteint (étape « etat ») passe
 * axe-core (WCAG 2.2 AA) et les contrôles de mise en page aux quatre largeurs de référence.
 *
 * <p>Un cas `"application": "mobile"` (📱) se joue sur l'application de l'intervenant :
 * `e2e/mobile-natif/parcours-a-z-mobile.spec.ts`. Ici, son essai vérifie seulement que ses étapes sont des actions de
 * cet interprète.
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
  readonly parametres?: Record<string, string>;
  readonly nom?: string;
}

interface Cas {
  readonly id: string;
  readonly critere: string;
  readonly titre: string;
  readonly refus: boolean;
  readonly application?: string;
  readonly compte?: string;
  readonly chemin?: string;
  readonly options?: string;
  readonly simulations?: readonly string[];
  readonly etapes: readonly Etape[];
  /** 44 px par défaut; les écrans de travail du personnel à boutons compacts de ligne sont tenus au seuil AA, 24 px. */
  readonly cibleMinimale?: number;
}

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const CAS = donnees.cas as readonly Cas[];
const PLAN = resolve(__dirname, 'parcours-a-z-sections-01-a-06.md');
const CRITERES_DU_DEVIS = [
  ...[1, 2, 3].map((n) => `1.${n}`),
  ...[1, 2, 3, 4, 5, 6, 7].map((n) => `2.${n}`),
  ...[1, 2, 3, 4, 5, 6, 7, 8].map((n) => `3.${n}`),
  ...Array.from({ length: 11 }, (_, n) => `4.${n + 1}`),
  ...Array.from({ length: 12 }, (_, n) => `5.${n + 1}`),
  ...Array.from({ length: 9 }, (_, n) => `6.${n + 1}`),
];

/** Les simulations qu'un cas nomme, ajoutées après la doublure générale (Playwright retient la plus récente). */
const SIMULATIONS: Readonly<Record<string, (page: Page) => Promise<void>>> = {
  ...SIMULATIONS_NOMMEES,
  'equipes-des-demandes': simulerLesEquipesDesDemandes,
  'provenance-des-questionnaires': simulerLaProvenanceDesQuestionnaires,
};

const OPTIONS = { ...OPTIONS_NOMMEES, ...SITUATIONS_DE_NOTES };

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
  if (requete.method() !== (etape.methode ?? 'GET')) return false;
  const adresse = new URL(requete.url());
  if (!adresse.pathname.endsWith(etape.url ?? '')) return false;
  return Object.entries(etape.parametres ?? {}).every(([cle, attendu]) => adresse.searchParams.get(cle) === attendu);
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

async function constaterLEnvoi(requetes: readonly Request[], etape: Etape): Promise<void> {
  const parties = () => requetes.filter((requete) => correspond(requete, etape));
  await expect.poll(() => parties().length, { message: `${etape.methode ?? 'GET'} ${etape.url}` }).toBeGreaterThan(0);
  if (etape.corps) {
    expect(parties().at(-1)!.postDataJSON()).toMatchObject(etape.corps);
  }
}

/**
 * Un geste sur une demande (maquette E03) : les gestes rares sont rangés sous « Autres gestes », qu'on déplie s'il le
 * faut — après chaque geste confirmé, la page se relit et la liste peut s'être refermée.
 */
async function ouvrirLeGeste(page: Page, nom: string): Promise<void> {
  await fermerLesMessages(page);
  const geste = page.getByRole('main').getByRole('button', { name: nom, exact: true });
  if ((await geste.count()) === 0) {
    await page.getByRole('button', { name: 'Autres gestes', exact: true }).click();
  }
  await geste.click();
}

async function executer(page: Page, etape: Etape, cas: Cas, requetes: readonly Request[]): Promise<void> {
  switch (etape.action) {
    case 'aller': return void (await page.goto(etape.chemin!));
    case 'geste': return ouvrirLeGeste(page, etape.nom!);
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
    case 'presse': return expect(localiser(page, etape.cible!)).toHaveAttribute('aria-pressed', 'true');
    case 'message':
      return expect(page.getByRole('region', { name: 'Messages' })).toContainText(etape.texte ?? '');
    case 'fermerLesMessages': return fermerLesMessages(page);
    case 'requete':
    case 'envoi':
      return constaterLEnvoi(requetes, etape);
    case 'aucunEnvoi':
      return expect(requetes.filter((requete) => correspond(requete, etape))).toHaveLength(0);
    case 'refuse': return seVoirRefuser(page, etape);
    case 'etat': return verifierLEtat(page, `${cas.id} — ${etape.nom}`, cas.cibleMinimale ?? 44);
    default: throw new Error(`${cas.id} : action inconnue « ${etape.action} »`);
  }
}

test('parcours A à Z : le plan nomme chaque critère 1.1 à 6.9, et chaque cas nouveau écrit au plan a ses données', () => {
  const plan = readFileSync(PLAN, 'utf-8');
  for (const critere of CRITERES_DU_DEVIS) {
    expect(plan, `${critere} : inventorié au plan`).toMatch(new RegExp(`(### ${critere.replace('.', '\\.')} —|\\| ${critere.replace('.', '\\.')} —)`));
  }
  const ecrits = [...plan.matchAll(/^\| (AZ-\d+\.\d+-\d+) \| \d+\.\d+ \|/gm)].map((m) => m[1]);
  expect(CAS.map((cas) => cas.id).sort()).toEqual([...ecrits].sort());
  for (const [rang, cas] of CAS.entries()) {
    expect(cas.id, 'identifiant AZ-<critère>-<n>').toMatch(new RegExp(`^AZ-${cas.critere.replace('.', '\\.')}-\\d+$`));
    expect(CAS.findIndex((autre) => autre.id === cas.id), `${cas.id} : unique`).toBe(rang);
    expect(cas.etapes.some((etape) => etape.action === 'etat'), `${cas.id} : un état contrôlé`).toBe(true);
  }
});

for (const cas of CAS) {
  const libelle = `Devis ${cas.critere} — ${cas.id} — ${cas.titre}`;
  if (cas.application === 'mobile') {
    test(`${libelle} [📱 joué sur l’application mobile : e2e/mobile-natif/parcours-a-z-mobile.spec.ts]`, () => {
      const inconnues = cas.etapes.map((etape) => etape.action).filter((action) => !ACTIONS_MOBILES.includes(action));
      expect(inconnues, `${cas.id} : actions inconnues de l'interprète mobile`).toEqual([]);
    });
    continue;
  }
  test(libelle, async ({ page }) => {
    test.slow();
    const requetes: Request[] = [];
    page.on('request', (requete) => {
      if (requete.url().includes('/api/')) requetes.push(requete);
    });
    await seConnecter(page, cas.compte as NomDeCompte);
    await simulerLApi(page, cas.options ? OPTIONS[cas.options] : {});
    for (const simulation of cas.simulations ?? []) {
      await SIMULATIONS[simulation](page);
    }
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(cas.chemin!);
    for (const etape of cas.etapes) {
      await executer(page, etape, cas, requetes);
    }
  });
}
