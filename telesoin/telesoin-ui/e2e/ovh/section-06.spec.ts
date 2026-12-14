import { Browser, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-06.json' with { type: 'json' };
import { ecrireParLApi } from './librairie/api-ovh';
import { EXECUTION, casOvh, ouvrir, seConnecter } from './librairie/ovh';

/**
 * Campagne OVH, section 6 (campagne-ovh.md) : routes et mobilité. Les visites d'une journée propre à l'exécution sont
 * planifiées par l'API, comme le ferait un répartiteur (l'écran de planification est éprouvé à la section 5); les cas
 * s'enchaînent sur ce plan, puis tout ce qui a été planifié est annulé.
 *
 * <p>La cartographie de démonstration (Nominatim, OSRM, VROOM, fond de carte; OpenStreetMap, ADR-0212) est déployée
 * sur l'hôte : les cas qui en dépendent s'exécutent par défaut. Sur un palier où elle est éteinte,
 * {@code OVH_CARTOGRAPHIE=0} les écarte (⛔), et le cas 6.1-2 éprouve alors ce que l'écran dit — la planification des
 * routes est indisponible, la main reste ouverte.
 */

test.describe.configure({ mode: 'serial' });

const texte = (valeur: unknown): string => String(valeur);
const JOUR_MS = 86_400_000;

const iso = (jour: Date): string =>
  `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`;

/**
 * Un jour ouvrable propre à l'exécution, de 40 à 440 semaines devant : un jour déjà servi fausserait les versions. L'empreinte
 * du suffixe choisit un rang parmi 2 000 jours OUVRABLES : décaler d'un jour calendaire puis sauter la fin de semaine
 * faisait tomber deux suffixes voisins (C612F, C612G) sur le même lundi.
 */
function jourDeLExecution(): string {
  const empreinte = [...EXECUTION].reduce((somme, lettre) => (somme * 31 + lettre.charCodeAt(0)) % 1_000_003, 7);
  const lundi = new Date(Date.now() + 280 * JOUR_MS);
  lundi.setDate(lundi.getDate() - ((lundi.getDay() + 6) % 7));
  const rang = empreinte % 2000;
  lundi.setDate(lundi.getDate() + 7 * Math.floor(rang / 5) + (rang % 5));
  return iso(lundi);
}

/** Le prochain jour ouvrable après demain : dans la fenêtre de sept jours des anomalies. */
function jourProche(): string {
  const jour = new Date(Date.now() + 2 * JOUR_MS);
  while ([0, 6].includes(jour.getDay())) jour.setDate(jour.getDate() + 1);
  return iso(jour);
}

const JOUR = jourDeLExecution();
const CARTOGRAPHIE = process.env['OVH_CARTOGRAPHIE'] !== '0';
const SANS_CARTOGRAPHIE = '⛔ cartographie éteinte sur ce palier (OVH_CARTOGRAPHIE=0)';
const planifiees: string[] = [];

interface Choix { readonly id: string; readonly code: string | null }
interface Planification { readonly occurrences: readonly { readonly identifiant: string }[] }

async function valeur(page: Page, type: string, code: string): Promise<string> {
  const valeurs = (await (await page.request.get(`/api/referentiels/${type}`)).json()) as Choix[];
  const trouvee = valeurs.find((choix) => choix.code === code);
  expect(trouvee, `${type} : la valeur ${code} est semée`).toBeDefined();
  return trouvee?.id ?? '';
}

async function planifierUneVisite(page: Page, lieu: string, jour: string): Promise<void> {
  const commande = {
    equipe: DONNEES.equipeIdentifiant, usager: null,
    service: await valeur(page, 'service-offert', DONNEES.service),
    mode: await valeur(page, 'mode-d-intervention', DONNEES.mode),
    priorite: await valeur(page, 'priorite-d-intervention', DONNEES.priorite),
    dureeMinutes: DONNEES.dureeMinutes, fenetreDebut: DONNEES.fenetreDebut, fenetreFin: DONNEES.fenetreFin,
    premierJour: jour, recurrence: null, competences: [], demande: null, plan: null, lieu,
  };
  const planification = (await ecrireParLApi(page, '/api/planification/interventions', commande)) as Planification;
  planifiees.push(...planification.occurrences.map((occurrence) => occurrence.identifiant));
}

async function enPilote<T>(browser: Browser, geste: (page: Page) => Promise<T>): Promise<T> {
  const contexte = await browser.newContext();
  try {
    const page = await contexte.newPage();
    await seConnecter(page, 'pilote');
    return await geste(page);
  } finally {
    await contexte.close();
  }
}

async function ouvrirLesRoutesDuJour(page: Page): Promise<void> {
  await ouvrir(page, '/routes', 'Routes de l\'équipe');
  await page.getByLabel('Équipe', { exact: true }).selectOption({ label: DONNEES.equipe });
  await page.getByLabel('Jour', { exact: true }).fill(JOUR);
}

async function lireLePlan(page: Page): Promise<void> {
  await ouvrirLesRoutesDuJour(page);
  await page.getByRole('button', { name: 'Lire le plan' }).click();
}

/**
 * Le numéro de la version du plan affichée. Les versions se suivent d'une exécution à l'autre pour le même jour, et
 * une reprise rejoue tout le bloc en série : les cas comparent donc à la version lue, jamais à un numéro fixe.
 */
async function versionAffichee(page: Page): Promise<number> {
  const etat = page.getByRole('status').filter({ hasText: /Version \d+ — / }).first();
  await expect(etat).toBeVisible({ timeout: 90_000 });
  return Number(/Version (\d+) — /.exec((await etat.textContent()) ?? '')?.[1]);
}

const sequences = (page: Page) => page.getByRole('table', { name: /^Séquence de la route de / });

/**
 * Les distances en km des visites affichées : chacune vient de la matrice d'OSRM. La ligne du retour au point de
 * départ, qui clôt chaque route, n'est pas une visite : elle est écartée ici et vérifiée à part (6.3-1).
 */
async function distances(page: Page): Promise<number[]> {
  const textes = await sequences(page).locator('tr:not(.retour)').getByRole('cell', { name: /^\d+(?:[.,]\d+)? km$/ }).allTextContents();
  return textes.map((valeurLue) => Number(valeurLue.replace(' km', '').replace(',', '.')));
}

test.beforeAll(async ({ browser }) => {
  await enPilote(browser, async (page) => {
    for (const lieu of [...DONNEES.adresses, DONNEES.introuvable]) await planifierUneVisite(page, lieu, JOUR);
  });
});

test.afterAll(async ({ browser }) => {
  await enPilote(browser, async (page) => {
    for (const occurrence of planifiees) {
      await ecrireParLApi(page, `/api/planification/occurrences/${occurrence}/annulation`,
        { motif: DONNEES.motifDeNettoyage }).catch(() => undefined);
    }
  });
});

test.describe('Campagne OVH — section 6 : routes de l’équipe (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-6.7-1', async ({ page, donnees, dire }) => {
    const lieu = `${texte(donnees['lieu'])} (${EXECUTION})`;
    await planifierUneVisite(page, lieu, jourProche());
    await dire('ouvrir');
    await ouvrir(page, '/routes', 'Routes de l\'équipe');
    await dire('equipe');
    await page.getByLabel('Équipe', { exact: true }).selectOption({ label: DONNEES.equipe });
    await dire('relever');
    await page.getByRole('button', { name: 'Relever les anomalies' }).click();
    const anomalies = page.getByRole('list', { name: 'Anomalies de planification' });
    await dire('anomalie');
    await expect(anomalies).toContainText(lieu);
    await dire('decompte');
    await expect(page.getByRole('status').filter({ hasText: /anomalie\(s\)/ })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-6.1-2', async ({ page, donnees, dire }) => {
    test.skip(CARTOGRAPHIE, 'la cartographie est déployée : 6.1-1 éprouve l’optimisation elle-même');
    await dire('ouvrir');
    await ouvrirLesRoutesDuJour(page);
    await dire('optimiser');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    const refus = page.getByText(texte(donnees['indisponible'])).first();
    await expect(refus).toBeVisible({ timeout: 30_000 });
    await dire('indisponible');
    await expect(refus).toContainText(texte(donnees['main']));
    await dire('aucun');
    await expect(page.getByRole('table', { name: /^Séquence de la route de / })).toHaveCount(0);
  }, { reponsesAdmises: [/^503 POST \/api\/planification\/equipes\/[^/]+\/routes\/optimisation$/] });

  test.describe('avec la cartographie', () => {
    test.skip(!CARTOGRAPHIE, SANS_CARTOGRAPHIE);

    casOvh(DONNEES, 'OVH-6.1-1', async ({ page, donnees, dire }) => {
      test.slow();
      await dire('ouvrir');
      await ouvrirLesRoutesDuJour(page);
      await dire('optimiser');
      await page.getByRole('button', { name: 'Optimiser les routes' }).click();
      await expect(page.getByRole('status').filter({ hasText: new RegExp(`Version \\d+ — ${texte(donnees['origine'])}`) }))
        .toBeVisible({ timeout: 90_000 });
      await dire('version');
      await dire('placees');
      for (const adresse of DONNEES.adresses) {
        await expect(sequences(page).filter({ hasText: adresse.split(',')[0] })).toHaveCount(1);
      }
      const nonAffectees = page.getByRole('list', { name: 'Interventions non affectées' });
      await dire('nonAffectee');
      await expect(nonAffectees).toContainText(DONNEES.introuvable);
      await expect(nonAffectees).toContainText(texte(donnees['nonLocalisee']));
    });

    casOvh(DONNEES, 'OVH-6.3-1', async ({ page, dire }) => {
      test.slow();
      await dire('lire');
      await lireLePlan(page);
      await dire('carte');
      await expect(page.locator('figure[data-etat]')).toHaveAttribute('data-etat', 'prete', { timeout: 60_000 });
      // Avec le fond de carte, la carte est celle de MapLibre (région manipulable au clavier), et non le schéma.
      await expect(page.getByRole('region', { name: texte(DONNEES['OVH-6.3-1'].carte) })).toBeVisible();
      await dire('distances');
      const km = await distances(page);
      expect(km.length, 'une distance par visite placée').toBe(DONNEES.adresses.length);
      expect(km.every((distance) => distance > 0), 'chaque déplacement a une distance routière').toBe(true);
      await dire('retour');
      await expect(sequences(page).first().getByRole('cell', { name: texte(DONNEES['OVH-6.3-1'].retour) })).toBeVisible();
    });

    casOvh(DONNEES, 'OVH-6.2-1', async ({ page, donnees, dire }) => {
      test.slow();
      await dire('lire');
      await lireLePlan(page);
      await expect(sequences(page).first()).toBeVisible({ timeout: 60_000 });
      const version = await versionAffichee(page);
      const avant = await distances(page);
      await dire('descendre');
      await page.getByRole('button', { name: /^Descendre la visite 1 de / }).first().click();
      await dire('version');
      await expect(page.getByRole('status').filter({ hasText: `Version ${version + 1} — ${texte(donnees['versionManuelle'])}` }))
        .toBeVisible({ timeout: 60_000 });
      expect(await distances(page), 'l’ordre changé change les distances').not.toEqual(avant);

      const verrou = page.getByLabel(/^Verrouiller la visite 1 chez/).first();
      // Verrouillée chez l'intervenante de la campagne : le plan appliqué (6.5-1) lui confie au moins cette visite, et son
      // avis d'affectation (6.4-1) en dépend — l'optimiseur peut sinon tout confier à une seule route.
      await dire('verrouiller');
      await verrou.selectOption({ label: texte(donnees['verrouChez']) });
      await dire('motif');
      await page.getByLabel('Motif de réaffectation (facultatif)').fill(texte(donnees['motif']));
      await dire('relancer');
      await page.getByRole('button', { name: 'Relancer l’optimisation' }).click();
      await expect(page.getByRole('status').filter({ hasText: `Version ${version + 2} — ` })).toBeVisible({ timeout: 90_000 });
    });

    casOvh(DONNEES, 'OVH-6.5-1', async ({ page, donnees, dire }) => {
      test.slow();
      await dire('lire');
      await lireLePlan(page);
      await expect(sequences(page).first()).toBeVisible({ timeout: 60_000 });
      const appliquer = page.getByRole('button', { name: 'Appliquer aux assignations' });
      await dire('inactif');
      await expect(appliquer).toBeDisabled();
      await dire('motif');
      await page.getByLabel('Motif de la réaffectation').selectOption({ label: texte(donnees['motif']) });
      await page.getByLabel('Précision (facultative)').fill(texte(donnees['precision']));
      // Les contrôles d'assignation (règles de travail, chevauchements) lèvent des avertissements selon ce que l'équipe
      // de démonstration porte déjà ce jour-là : le pilote les accepte d'avance, motif à l'appui. Sans avertissement,
      // le motif est ignoré.
      await dire('acceptation');
      await page.getByLabel('Motif d\'acceptation des avertissements').fill(texte(donnees['acceptation']));
      await dire('appliquer');
      await appliquer.click();
      await expect(page.getByRole('status').filter({ hasText: texte(donnees['appliquee']) })).toBeVisible({ timeout: 60_000 });
    });

    casOvh(DONNEES, 'OVH-6.6-1', async ({ page, donnees, dire }) => {
      test.slow();
      await dire('lire');
      await lireLePlan(page);
      await dire('executee');
      await page.getByRole('button', { name: 'Route exécutée', exact: true }).click();
      await dire('comparer');
      await page.getByRole('button', { name: 'Comparer au réalisé' }).click();
      const executees = page.getByRole('table', { name: new RegExp(`^${texte(donnees['execute'])} `) });
      await expect(executees.first()).toBeVisible({ timeout: 30_000 });
      await dire('visites');
      for (const adresse of DONNEES.adresses) {
        await expect(executees.filter({ hasText: adresse.split(',')[0] })).toHaveCount(1);
      }
    });
  });
});

test.describe('Campagne OVH — section 6 : la journée de l’intervenante', () => {
  // L'avis d'affectation naît de l'application d'un plan de routes (6.5-1) : sans cartographie, il n'y en a pas.
  test.skip(!CARTOGRAPHIE, SANS_CARTOGRAPHIE);

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-6.4-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/agenda', 'Agenda');
    const avis = page.getByRole('list', { name: texte(donnees['avis']) });
    await dire('avis');
    await expect(avis).toContainText(JOUR);
    await expect(avis).toContainText(DONNEES['OVH-6.5-1'].precision);
    const aLire = page.getByRole('button', { name: new RegExp(`^J’en prends connaissance : .*${JOUR}`) });
    const avant = await aLire.count();
    expect(avant, 'au moins une visite du plan est confiée à l’intervenante').toBeGreaterThan(0);
    await dire('prendre');
    await aLire.first().click();
    await dire('lu');
    await expect(aLire).toHaveCount(avant - 1);
  });

  // Critère 6.5 par la cloche de la coquille (ADR-0268) : l'application du plan (6.5-1) a avisé l'intervenante.
  casOvh(DONNEES, 'OVH-6.5-2', async ({ page, donnees, dire }) => {
    await ouvrir(page, '/agenda', 'Agenda');
    const cloche = page.locator('#bouton-notifications');
    const pastille = page.locator('.cloche__pastille');
    const panneau = page.getByRole('region', { name: 'Notifications', exact: true });
    const sujet = texte(donnees['sujet']);
    await dire('cloche');
    await expect(pastille).toBeVisible({ timeout: 30_000 });
    await expect(cloche).toHaveAccessibleName(/^Notifications, (1 nouvelle|\d+ nouvelles)$/);
    await dire('ouvrir');
    await cloche.click();
    await expect(panneau).toBeVisible();
    const avis = panneau.getByRole('listitem').filter({ hasText: sujet });
    await dire('lire');
    await expect(avis.first()).toBeVisible();
    const avant = await avis.count();
    await dire('aller');
    await avis.first().getByRole('link', { name: `Ouvrir : ${sujet}` }).click();
    await expect(page).toHaveURL(/\/agenda/);
    await expect(panneau).toBeHidden();
    await dire('masquer');
    await cloche.click();
    await avis.first().getByRole('button', { name: `Masquer : ${sujet}` }).click();
    await expect(avis).toHaveCount(avant - 1);
    await dire('fermer');
    await page.keyboard.press('Escape');
    await expect(panneau).toBeHidden();
    await expect(cloche).toBeFocused();
  });
});
