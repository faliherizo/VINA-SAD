import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Locator, Page, Request, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../librairie/accessibilite';
import { simulerLApi } from '../../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../../librairie/connexion';
import { simulerLesCasFonctionnels } from '../../librairie/fonctionnelles-07-a-12-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../../librairie/mise-en-page';
import { SIMULATIONS_DU_PARCOURS } from '../../librairie/parcours-a-z-07-a-12-simules';
import { ACTIONS_MOBILES_07_A_12 } from '../../librairie/parcours-a-z-mobile-07-a-12-simule';
import donnees from '../donnees/parcours-a-z-sections-07-a-12.json' with { type: 'json' };

/**
 * Parcours de A à Z des critères 7.1 à 12.2 du Devis : les actions que l'inventaire
 * `parcours-a-z-sections-07-a-12.md` a trouvées sans essai, une à une, pilotées par
 * `../donnees/parcours-a-z-sections-07-a-12.json`.
 *
 * <p>Même vocabulaire d'étapes que `sections-07-a-12.spec.ts` (`faire` : cliquer, remplir, choisir, voir, refus…),
 * pour que les deux campagnes des mêmes critères se lisent de la même façon; s'y ajoute le constat d'un envoi par son
 * corps (`requete` avec `corps`) — une saisie se prouve par ce qu'elle envoie, non par la seule réponse de la
 * doublure — et son contraire (`aucuneRequete`). Chaque état nommé passe axe-core (WCAG 2.2 AA, SGQRI 008 3.0) et les
 * contrôles de mise en page aux quatre largeurs de référence, cibles comprises, comme le parcours des sections 1 à 6.
 *
 * <p>Un cas `"application": "mobile"` (📱) se joue sur l'application mobile :
 * `e2e/mobile-natif/parcours-a-z-mobile-07-a-12.spec.ts`. Ici, son essai vérifie seulement que ses étapes sont des
 * actions de cet interprète-là.
 */

interface Cible {
  readonly role?: string;
  readonly nom?: string;
  readonly motif?: string;
  readonly exact?: boolean;
}

interface Etape extends Cible {
  readonly faire?: string;
  readonly action?: string;
  readonly dans?: Cible;
  readonly champ?: string;
  readonly valeur?: string;
  readonly option?: string;
  readonly texte?: string;
  readonly attendu?: string | readonly string[];
  readonly attribut?: string;
  readonly nombre?: number;
  readonly premier?: boolean;
  readonly dernier?: boolean;
  readonly compte?: string;
  readonly chemin?: string;
  readonly methode?: string;
  readonly corps?: Record<string, unknown>;
  readonly fichier?: { readonly nom: string; readonly type: string; readonly contenu: string };
}

interface Cas {
  readonly id: string;
  readonly critere: string;
  readonly titre: string;
  readonly application?: string;
  readonly compte?: string;
  readonly chemin?: string;
  readonly simulations?: readonly string[];
  readonly etapes: readonly Etape[];
  /** 24 px (AA) par défaut : ces écrans servent le personnel et les partenaires, non le grand public. */
  readonly cibleMinimale?: number;
}

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const CAS = donnees.cas as readonly Cas[];
const PLAN = resolve(__dirname, 'parcours-a-z-sections-07-a-12.md');
const CRITERES_DU_DEVIS = [
  ...[1, 2, 3, 4, 5, 6].map((n) => `7.${n}`),
  ...[1, 2, 3, 4, 5, 6].map((n) => `8.${n}`),
  '9.1', '10.1',
  ...[1, 2, 3, 4].map((n) => `11.${n}`),
  '12.1', '12.2',
];

function nomAccessible(cible: Cible): string | RegExp | undefined {
  return cible.motif ? new RegExp(cible.motif) : cible.nom;
}

function parRole(racine: Page | Locator, cible: Cible): Locator {
  return racine.getByRole((cible.role ?? 'button') as Parameters<Page['getByRole']>[0],
    { name: nomAccessible(cible), exact: cible.exact });
}

function racineDe(page: Page, etape: Etape): Page | Locator {
  return etape.dans ? parRole(page, etape.dans).first() : page;
}

function restreindre(trouve: Locator, etape: Etape): Locator {
  if (etape.premier) return trouve.first();
  if (etape.dernier) return trouve.last();
  return trouve;
}

function champ(page: Page, etape: Etape): Locator {
  const libelle = etape.motif ? new RegExp(etape.motif) : (etape.champ ?? '');
  return restreindre(racineDe(page, etape).getByLabel(libelle, { exact: etape.exact }), etape);
}

function element(page: Page, etape: Etape): Locator {
  return restreindre(parRole(racineDe(page, etape), etape), etape);
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de mesurer. */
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

/** Un refus du serveur paraît aux « Messages » de la coquille, un refus de l'écran dans son propre `alert`. */
function refus(page: Page, texte: string): Locator {
  return page.getByRole('alert').filter({ hasText: texte })
    .or(page.getByRole('region', { name: 'Messages' }).filter({ hasText: texte })).first();
}

function correspond(requete: Request, etape: Etape): boolean {
  const adresse = new URL(requete.url());
  return requete.method() === (etape.methode ?? 'GET')
    && new RegExp(etape.motif ?? '').test(`${adresse.pathname}${adresse.search}`);
}

async function constaterLaRequete(requetes: readonly Request[], etape: Etape, cas: Cas): Promise<void> {
  const parties = () => requetes.filter((requete) => correspond(requete, etape));
  await expect.poll(() => parties().length, { message: `${cas.id} : ${etape.methode ?? 'GET'} ${etape.motif}` })
    .toBeGreaterThan(0);
  if (etape.corps) {
    expect(parties().at(-1)!.postDataJSON(), `${cas.id} : corps de ${etape.motif}`).toMatchObject(etape.corps);
  }
}

async function voir(page: Page, etape: Etape): Promise<void> {
  const texte = etape.texte ?? '';
  if (etape.dans) {
    await expect(parRole(page, etape.dans).first()).toContainText(texte);
  } else {
    await expect(page.getByText(texte, { exact: false }).first()).toBeVisible();
  }
}

async function nePasVoir(page: Page, etape: Etape): Promise<void> {
  const texte = etape.texte ?? '';
  if (etape.role || etape.nom || etape.motif) {
    await expect(element(page, etape)).toHaveCount(0);
  } else if (etape.dans) {
    await expect(parRole(page, etape.dans).first()).not.toContainText(texte);
  } else {
    await expect(page.getByText(texte, { exact: false })).toHaveCount(0);
  }
}

async function cocher(page: Page, etape: Etape, coche: boolean): Promise<void> {
  const cible = etape.champ || etape.motif ? champ(page, etape) : element(page, { ...etape, role: etape.role ?? 'checkbox' });
  await (coche ? cible.check() : cible.uncheck());
}

/**
 * Quelques gestes passent encore par les boîtes du navigateur (`prompt`, `confirm`) : la prochaine est acceptée, avec
 * la valeur saisie s'il en faut une, et son texte est gardé pour qu'une étape `boiteLue` le constate.
 */
function accepterLaProchaineBoite(page: Page, etape: Etape, boites: string[]): void {
  page.once('dialog', async (boite) => {
    boites.push(boite.message());
    await boite.accept(etape.valeur);
  });
}

async function jouer(page: Page, cas: Cas, etape: Etape, requetes: readonly Request[], boites: string[]): Promise<void> {
  const texte = etape.texte ?? '';
  switch (etape.faire) {
    case 'cliquer': return element(page, etape).click();
    case 'remplir': return champ(page, etape).fill(etape.valeur ?? '');
    case 'choisir':
      return void (await champ(page, etape)
        .selectOption(etape.option !== undefined ? { label: etape.option } : (etape.valeur ?? '')));
    case 'deposer': {
      const fichier = etape.fichier!;
      return champ(page, etape).setInputFiles({ name: fichier.nom, mimeType: fichier.type, buffer: Buffer.from(fichier.contenu) });
    }
    case 'cocher': return cocher(page, etape, true);
    case 'decocher': return cocher(page, etape, false);
    case 'voir': return voir(page, etape);
    case 'nePasVoir': return nePasVoir(page, etape);
    case 'element': return expect(element(page, etape).first()).toBeVisible();
    case 'compter': return expect(element(page, etape)).toHaveCount(etape.nombre ?? 0);
    case 'champVisible': return expect(champ(page, etape)).toBeVisible();
    case 'champAbsent': return expect(champ(page, etape)).toHaveCount(0);
    case 'titre': return expect(page.getByRole('heading', { name: texte })).toBeVisible();
    case 'refus': return expect(refus(page, texte)).toBeVisible();
    case 'ecranRefuse':
      await expect(page).toHaveURL(/\/accueil$/);
      return expect(refus(page, 'Écran non accessible')).toBeVisible();
    case 'valeur': return expect(champ(page, etape)).toHaveValue(String(etape.attendu ?? ''));
    case 'attribut':
      return expect(element(page, etape).first()).toHaveAttribute(etape.attribut ?? '', new RegExp(String(etape.attendu)));
    case 'desactive': return expect(element(page, etape).first()).toBeDisabled();
    case 'active': return expect(element(page, etape).first()).toBeEnabled();
    case 'lignes': return expect(racineDe(page, etape).locator('tbody tr')).toHaveCount(etape.nombre ?? 0);
    case 'requete': return constaterLaRequete(requetes, etape, cas);
    case 'aucuneRequete':
      return void expect(requetes.filter((requete) => correspond(requete, etape)), `${cas.id} : rien n'est parti`)
        .toHaveLength(0);
    case 'seConnecter':
      await seConnecter(page, etape.compte as NomDeCompte);
      return void (await page.goto(etape.chemin ?? '/'));
    case 'aller': return void (await page.goto(etape.chemin ?? '/'));
    case 'fermerLesMessages': return fermerLesMessages(page);
    case 'accepterLaBoite': return accepterLaProchaineBoite(page, etape, boites);
    case 'boiteLue':
      return expect.poll(() => boites.at(-1), { message: `${cas.id} : boîte du navigateur` }).toContain(texte);
    case 'etat': return verifierLEtat(page, `${cas.id} — ${texte}`, cas.cibleMinimale ?? 24);
    default: throw new Error(`${cas.id} : étape inconnue « ${etape.faire} ».`);
  }
}

async function installerLesSimulations(page: Page, noms: readonly string[]): Promise<void> {
  const propres = noms.filter((nom) => nom in SIMULATIONS_DU_PARCOURS);
  await simulerLesCasFonctionnels(page, noms.filter((nom) => !propres.includes(nom)));
  for (const nom of propres) {
    await SIMULATIONS_DU_PARCOURS[nom]!(page);
  }
}

test('parcours A à Z : le plan nomme chaque critère 7.1 à 12.2, et chaque cas nouveau écrit au plan a ses données', () => {
  const plan = readFileSync(PLAN, 'utf-8');
  for (const critere of CRITERES_DU_DEVIS) {
    expect(plan, `${critere} : inventorié au plan`).toMatch(new RegExp(`### ${critere.replace('.', '\\.')} —`));
  }
  const ecrits = [...plan.matchAll(/^\| (AZ-\d+\.\d+-\d+) \| \d+\.\d+ \|/gm)].map((m) => m[1]);
  expect(CAS.map((cas) => cas.id).sort()).toEqual([...ecrits].sort());
  for (const [rang, cas] of CAS.entries()) {
    expect(cas.id, 'identifiant AZ-<critère>-<n>').toMatch(new RegExp(`^AZ-${cas.critere.replace('.', '\\.')}-\\d+$`));
    expect(CAS.findIndex((autre) => autre.id === cas.id), `${cas.id} : unique`).toBe(rang);
    const etats = cas.etapes.filter((etape) => (etape.faire ?? etape.action) === 'etat');
    expect(etats.length, `${cas.id} : un état contrôlé`).toBeGreaterThan(0);
  }
});

for (const cas of CAS) {
  const libelle = `Devis ${cas.critere} — ${cas.id} — ${cas.titre}`;
  if (cas.application === 'mobile') {
    test(`${libelle} [📱 joué sur l’application mobile : e2e/mobile-natif/parcours-a-z-mobile-07-a-12.spec.ts]`, () => {
      const inconnues = cas.etapes.map((etape) => etape.action ?? '').filter((action) => !ACTIONS_MOBILES_07_A_12.includes(action));
      expect(inconnues, `${cas.id} : actions inconnues de l'interprète mobile`).toEqual([]);
    });
    continue;
  }
  test(libelle, async ({ page }) => {
    test.slow();
    const requetes: Request[] = [];
    const boites: string[] = [];
    page.on('request', (requete) => {
      if (new URL(requete.url()).pathname.startsWith('/api/')) requetes.push(requete);
    });
    await seConnecter(page, cas.compte as NomDeCompte);
    await simulerLApi(page);
    await installerLesSimulations(page, cas.simulations ?? []);
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(cas.chemin ?? '/');
    for (const etape of cas.etapes) {
      await test.step(`${etape.faire} ${etape.texte ?? etape.nom ?? etape.champ ?? etape.motif ?? etape.chemin ?? ''}`,
        () => jouer(page, cas, etape, requetes, boites));
    }
  });
}
