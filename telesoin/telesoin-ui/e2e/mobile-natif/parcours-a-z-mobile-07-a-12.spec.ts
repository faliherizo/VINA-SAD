import { Locator, Page, expect, test } from '@playwright/test';

import donnees from '../exigences/donnees/parcours-a-z-sections-07-a-12.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
} from '../librairie/mise-en-page';
import {
  DonneesDeLaMessagerieMobile,
  ServeurDeMessagerie,
  simulerLaMessagerieMobile,
} from '../librairie/parcours-a-z-mobile-07-a-12-simule';
import {
  DonneesDeLApplicationMobile,
  IssueDeSaisie,
  ServeurDeTournee,
  simulerLaTourneeMobile,
} from '../librairie/tournee-mobile-simulee';

/**
 * Cas 📱 du parcours de A à Z, sections 7 à 12 (`e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md`) :
 * la confirmation d'un service depuis « Ma tournée » (critères 7.1 et 7.2) et le fil de l'usagère avec son équipe
 * (critère 10.1), que les campagnes précédentes n'éprouvaient pas.
 *
 * <p>Même interprète que `parcours-a-z-mobile.spec.ts` (sections 1 à 6), sur le rendu web d'Expo : le réseau y est
 * vraiment coupé (`context.setOffline`), et chaque état atteint passe axe-core (WCAG 2.2 AA, SGQRI 008 3.0) et les
 * contrôles de mise en page aux quatre largeurs de référence, cibles d'au moins 44 px.
 */

interface Cible {
  readonly role?: string;
  readonly nom?: string;
  readonly nomMotif?: string;
  readonly libelle?: string;
  readonly filtre?: string;
}

interface Etape {
  readonly action: string;
  readonly cible?: Cible;
  readonly compte?: string;
  readonly texte?: string;
  readonly motif?: string;
  readonly valeur?: string;
  readonly nom?: string;
  readonly nombre?: number;
  readonly natures?: readonly string[];
}

interface CasMobile {
  readonly id: string;
  readonly critere: string;
  readonly titre: string;
  readonly application?: string;
  readonly serveur?: 'tournee' | 'messagerie';
  readonly issues?: Readonly<Record<string, IssueDeSaisie>>;
  readonly etapes: readonly Etape[];
}

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

/** Population de terrain et grand public : 44 px, non les 24 px de l'AA. */
const CIBLE_MINIMALE = 44;

const MOT_DE_PASSE = donnees.motDePasseMobile;
const TOURNEE = donnees.applicationMobile as unknown as DonneesDeLApplicationMobile;
const MESSAGERIE = donnees.messagerieMobile as unknown as DonneesDeLaMessagerieMobile;
const CAS = (donnees.cas as readonly CasMobile[]).filter((cas) => cas.application === 'mobile');

interface Contexte {
  readonly page: Page;
  readonly tournee: ServeurDeTournee | null;
  readonly messagerie: ServeurDeMessagerie | null;
  readonly cas: CasMobile;
}

function localiser(page: Page, cible: Cible): Locator {
  const trouve = cible.role
    ? page.getByRole(cible.role as Parameters<Page['getByRole']>[0], { name: cible.nomMotif ? new RegExp(cible.nomMotif) : cible.nom })
    : page.getByLabel(cible.libelle ?? '', { exact: true });
  return cible.filtre ? trouve.filter({ hasText: cible.filtre }) : trouve;
}

async function seConnecter(page: Page, identifiant: string): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill(identifiant);
  await page.getByLabel('Votre mot de passe').fill(MOT_DE_PASSE);
  await page.getByRole('button', { name: 'Me connecter' }).click();
}

async function constater(page: Page, etape: Etape): Promise<void> {
  if (etape.cible) {
    const cible = localiser(page, etape.cible).first();
    return etape.texte ? expect(cible).toContainText(etape.texte) : expect(cible).toBeVisible({ timeout: 20_000 });
  }
  const texte = etape.motif ? page.getByText(new RegExp(etape.motif)) : page.getByText(etape.texte ?? '');
  await expect(texte.first()).toBeVisible({ timeout: 20_000 });
}

async function nePasConstater(page: Page, etape: Etape): Promise<void> {
  if (etape.cible) return expect(localiser(page, etape.cible)).toHaveCount(0);
  await expect(page.getByText(etape.motif ? new RegExp(etape.motif) : etape.texte ?? '')).toHaveCount(0);
}

/** La file est partie : `nombre` saisies au moins, de ces natures, sans geste de l'intervenant. */
async function constaterLEnvoi({ tournee }: Contexte, etape: Etape): Promise<void> {
  const recues = () => tournee!.lots.flat();
  await expect.poll(() => recues().length, { timeout: 20_000 }).toBeGreaterThanOrEqual(etape.nombre ?? 1);
  expect(recues().map((saisie) => saisie.nature).sort()).toEqual([...(etape.natures ?? [])].sort());
}

/** Rendu web de React Native : les cibles sont des `div` à rôle, non des `button` natifs. */
async function verifierLesCiblesMobiles(page: Page, ecran: string): Promise<void> {
  const petites = await page.locator('[role="button"], [role="radio"], [role="tab"], [role="link"], input, textarea')
    .evaluateAll((elements, seuil) => elements
      .map((element) => ({ element, boite: element.getBoundingClientRect() }))
      .filter(({ boite }) => boite.height > 0 && boite.height < seuil)
      .map(({ element, boite }) => `${element.getAttribute('aria-label') ?? element.tagName} (${Math.round(boite.height)} px)`),
    CIBLE_MINIMALE);
  expect(petites, `${ecran} : cibles sous ${CIBLE_MINIMALE} px`).toEqual([]);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  const taille = page.viewportSize() ?? { width: 390, height: 844 };
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCiblesMobiles(page, `${ecran} — ${nom}`);
  }
  await page.setViewportSize(taille);
}

async function executer(contexte: Contexte, etape: Etape): Promise<void> {
  const { page, tournee, messagerie, cas } = contexte;
  switch (etape.action) {
    case 'seConnecter': return seConnecter(page, etape.compte ?? '');
    case 'voir': return constater(page, etape);
    case 'nePasVoir': return nePasConstater(page, etape);
    case 'cliquer': return localiser(page, etape.cible!).first().click();
    case 'saisir': return localiser(page, etape.cible!).first().fill(etape.valeur ?? '');
    case 'horsLigne': return tournee!.basculerLeReseau(false);
    case 'enLigne': return tournee!.basculerLeReseau(true);
    case 'envoi': return constaterLEnvoi(contexte, etape);
    case 'aucunEnvoi': return void expect(tournee!.lots, `${cas.id} : rien ne part sans réseau`).toEqual([]);
    case 'messageEnvoye':
      return expect.poll(() => messagerie!.envois, { timeout: 20_000 }).toEqual([etape.texte]);
    case 'inactif': return expect(localiser(page, etape.cible!).first()).toBeDisabled();
    case 'aucunMessage': return void expect(messagerie!.envois, `${cas.id} : aucun message envoyé`).toEqual([]);
    case 'etat': return verifierLEtat(page, `${cas.id} — ${etape.nom}`);
    default: throw new Error(`${cas.id} : action inconnue « ${etape.action} »`);
  }
}

test('les cas 📱 du parcours A à Z, sections 7 à 12, sont présents : c’est ce fichier qui les exécute', () => {
  expect(CAS.map((cas) => cas.id).sort()).toEqual(['AZ-10.1-4', 'AZ-7.1-2', 'AZ-7.2-1']);
});

for (const cas of CAS) {
  test(`Devis ${cas.critere} — ${cas.id} — ${cas.titre}`, async ({ page }) => {
    test.slow();
    await page.setViewportSize({ width: 390, height: 844 });
    const surLaMessagerie = cas.serveur === 'messagerie';
    const messagerie = surLaMessagerie ? await simulerLaMessagerieMobile(page, MESSAGERIE) : null;
    const tournee = surLaMessagerie ? null : await simulerLaTourneeMobile(page, TOURNEE, cas.issues);
    for (const etape of cas.etapes) {
      await executer({ page, tournee, messagerie, cas }, etape);
    }
  });
}
