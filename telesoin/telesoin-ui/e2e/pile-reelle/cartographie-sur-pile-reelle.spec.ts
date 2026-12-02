import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';
import { BASE, entetesDEcriture, ouvrirUneSessionApi, seConnecter } from './connexion-reelle';
import donnees from './donnees/cartographie-et-banc-hl7.json' with { type: 'json' };

/**
 * Cas 🐳 EF-6.1-4, EF-6.2-4, EF-6.3-3 et EF-6.6-4 (cas-sections-05-a-06.md, « Cas sur la pile réelle ») : les routes
 * sur la cartographie auto-hébergée (ADR-0164), sans aucune simulation. Nominatim géocode les adresses, OSRM calcule
 * la matrice des déplacements et les tracés, VROOM optimise, et l'interface sert le fond de carte PMTiles.
 *
 * <p>Préalables : `bac-a-sable/preparer-la-cartographie.sh`, profil `cartographie`, `TELESOIN_ROUTES_*` et
 * `TELESOIN_FOND_DE_CARTE` renseignés, jeu de démonstration (Liquibase 203). Sans `TELESOIN_PILE_CARTOGRAPHIE=1`,
 * la suite se déclare sautée plutôt que d'échouer sur une pile qui n'a pas ces moteurs.
 */

const CARTO = donnees.cartographie;

test.describe.configure({ mode: 'serial' });
test.skip(process.env['TELESOIN_PILE_CARTOGRAPHIE'] !== '1',
  'cartographie auto-hébergée absente : TELESOIN_PILE_CARTOGRAPHIE=1 sur la pile du profil « cartographie »');

/**
 * Un jour ouvrable propre à cette exécution, dans les deux ans : les visites planifiées s'ajoutent à la base, et un
 * jour déjà servi fausserait le compte des visites et la version du plan.
 */
function jourDeLExecution(): string {
  const jour = new Date(Date.UTC(2027, 0, 4) + (Math.floor(Date.now() / 60_000) % 700) * 86_400_000);
  while ([0, 6].includes(jour.getUTCDay())) {
    jour.setUTCDate(jour.getUTCDate() + 1);
  }
  return jour.toISOString().slice(0, 10);
}

const JOUR = jourDeLExecution();

interface Choix { readonly id: string; readonly code: string | null }

async function valeur(entetes: Record<string, string>, type: string, code: string): Promise<string> {
  const valeurs = (await (await fetch(`${BASE}/api/referentiels/${type}`, { headers: entetes })).json()) as Choix[];
  const trouvee = valeurs.find((choix) => choix.code === code);
  expect(trouvee, `${type} : la valeur ${code} est semée`).toBeDefined();
  return trouvee!.id;
}

/** Les visites du jour, planifiées par l'API de planification comme le ferait un répartiteur. */
async function planifierLesVisites(): Promise<void> {
  const entetes = entetesDEcriture(await ouvrirUneSessionApi('pilote'));
  const commune = {
    equipe: CARTO.equipeIdentifiant, usager: null,
    service: await valeur(entetes, 'service-offert', CARTO.service),
    mode: await valeur(entetes, 'mode-d-intervention', CARTO.mode),
    priorite: await valeur(entetes, 'priorite-d-intervention', CARTO.priorite),
    dureeMinutes: CARTO.dureeMinutes, fenetreDebut: CARTO.fenetreDebut, fenetreFin: CARTO.fenetreFin,
    premierJour: JOUR, recurrence: null, competences: [], demande: null, plan: null,
  };
  for (const lieu of [...CARTO.adresses, CARTO.introuvable]) {
    const reponse = await fetch(`${BASE}/api/planification/interventions`, {
      method: 'POST', headers: entetes, body: JSON.stringify({ ...commune, lieu }) });
    expect(reponse.status, `visite planifiée au ${lieu}`).toBe(201);
  }
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const [largeur, hauteur] of [[390, 844], [768, 1024], [1280, 800], [1680, 1050]] as const) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${largeur}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${largeur}`);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrirLesRoutesDuJour(page: Page): Promise<void> {
  await seConnecter(page, 'pilote');
  await page.goto(`${BASE}/routes`);
  await expect(page.getByRole('heading', { level: 1, name: 'Routes de l\'équipe' })).toBeVisible();
  await page.getByLabel('Équipe', { exact: true }).selectOption({ label: CARTO.equipe });
  await page.getByLabel('Jour', { exact: true }).fill(JOUR);
}

/** Les distances en km des séquences affichées : chacune vient de la matrice d'OSRM. */
async function distances(page: Page): Promise<number[]> {
  const textes = await page.getByRole('table', { name: /^Séquence de la route de / })
    .getByRole('cell', { name: /^\d+(?:[.,]\d+)? km$/ }).allTextContents();
  return textes.map((texte) => Number(texte.replace(' km', '').replace(',', '.')));
}

test.beforeAll(async () => {
  await planifierLesVisites();
});

test('EF-6.1-4 — les visites sont géocodées par Nominatim et placées par VROOM; l’adresse inexistante est nommée', async ({ page }) => {
  test.slow();
  await ouvrirLesRoutesDuJour(page);
  await page.getByRole('button', { name: 'Optimiser les routes' }).click();
  await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible({ timeout: 60_000 });
  const sequences = page.getByRole('table', { name: /^Séquence de la route de / });
  for (const adresse of CARTO.adresses) {
    await expect(sequences.filter({ hasText: adresse.split(',')[0]! })).toHaveCount(1);
  }
  const nonAffectees = page.getByRole('list', { name: 'Interventions non affectées' });
  await expect(nonAffectees).toContainText(CARTO.introuvable);
  await expect(nonAffectees).toContainText(CARTO.nonLocalisee);
  await verifierLEtat(page, 'EF-6.1-4 — plan optimisé sur les moteurs réels');
});

test('EF-6.2-4 — trajets et distances viennent de la matrice OSRM; une modification les recalcule', async ({ page }) => {
  test.slow();
  await ouvrirLesRoutesDuJour(page);
  await page.getByRole('button', { name: 'Lire le plan' }).click();
  await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();
  const avant = await distances(page);
  expect(avant.length, 'une distance par visite placée').toBe(CARTO.adresses.length);
  expect(avant.every((km) => km > 0), 'chaque déplacement a une distance routière').toBe(true);
  await page.getByRole('button', { name: /^Descendre la visite 1 de / }).first().click();
  await expect(page.getByText(/Version 2 — Modification à la main/)).toBeVisible({ timeout: 60_000 });
  const apres = await distances(page);
  expect(apres.length).toBe(avant.length);
  expect(apres, 'l’ordre changé change les distances').not.toEqual(avant);
  await verifierLEtat(page, 'EF-6.2-4 — plan modifié à la main');
});

test('EF-6.3-3 — la carte des routes est prête sur le fond auto-hébergé, lu par plages', async ({ page }) => {
  test.slow();
  const plages: number[] = [];
  page.on('response', (reponse) => {
    if (reponse.url().endsWith(CARTO.fondDeCarte)) plages.push(reponse.status());
  });
  await ouvrirLesRoutesDuJour(page);
  await page.getByRole('button', { name: 'Lire le plan' }).click();
  await expect(page.locator('figure[data-etat]')).toHaveAttribute('data-etat', 'prete', { timeout: 60_000 });
  await expect.poll(() => plages.filter((statut) => statut === 206).length, 'archive lue par plages').toBeGreaterThan(1);
  await verifierLEtat(page, 'EF-6.3-3 — carte des routes sur le fond auto-hébergé');
});

test('EF-6.6-4 — la route planifiée sur les moteurs réels se compare au réalisé', async ({ page }) => {
  test.slow();
  await ouvrirLesRoutesDuJour(page);
  await page.getByRole('button', { name: 'Lire le plan' }).click();
  // Depuis US-576 (maquette E11), la comparaison au réalisé vit sous la bascule « Route exécutée ».
  await page.getByRole('button', { name: 'Route exécutée', exact: true }).click();
  await page.getByRole('button', { name: 'Comparer au réalisé' }).click();
  const executees = page.getByRole('table', { name: /^Route exécutée de / });
  await expect(executees.first()).toBeVisible({ timeout: 30_000 });
  for (const adresse of CARTO.adresses) {
    await expect(executees.filter({ hasText: adresse.split(',')[0]! })).toHaveCount(1);
  }
  await verifierLEtat(page, 'EF-6.6-4 — route planifiée comparée au réalisé');
});
