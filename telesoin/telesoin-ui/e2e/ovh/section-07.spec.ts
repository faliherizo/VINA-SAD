import { Browser, Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-07.json' with { type: 'json' };
import { ecrireParLApi } from './librairie/api-ovh';
import { EXECUTION, Role, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, section 7 (campagne-ovh.md) : services rendus. Un service se confirme une fois rendu, et l'API ne
 * planifie qu'à compter d'aujourd'hui : chaque cas reçoit sa visite d'aujourd'hui, de 00:00 à 00:45 (heure de
 * l'établissement), planifiée par l'API et assignée à l'intervenante, comme le ferait le répartiteur. Une tâche
 * réalisée suffixée est ajoutée au référentiel — la démonstration n'en sème aucune, ce sont celles de l'organisme —,
 * puis désactivée. Un service confirmé reste à l'historique; les occurrences sans service sont annulées.
 */

test.describe.configure({ mode: 'serial' });

const texte = (valeur: unknown): string => String(valeur);
const FUSEAU = 'America/Montreal';

/** Aujourd'hui, au calendrier de l'établissement. */
const AUJOURDHUI = new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU }).format(new Date());
const aHeure = (heure: string): string => `${AUJOURDHUI}T${heure}`;

/** Les visites de 00:00 à 00:45 ne sont rendues qu'une fois passées : avant 00:50, la section attend le lendemain. */
const TROP_TOT = Number(new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU, hour: '2-digit', minute: '2-digit',
  hourCycle: 'h23' }).format(new Date()).replace(':', '')) < 50;

const LIEU = `${DONNEES.lieu} (${EXECUTION})`;
const TACHE = suffixe(DONNEES.tache.libelle);
const CAS = ['OVH-7.1-1', 'OVH-7.2-1', 'OVH-7.3-1', 'OVH-7.6-1'] as const;
const occurrences = new Map<string, string>();
let tache = '';

interface Choix { readonly id: string; readonly code: string | null }

async function enCompte<T>(browser: Browser, compte: Role, geste: (page: Page) => Promise<T>): Promise<T> {
  const contexte = await browser.newContext();
  try {
    const page = await contexte.newPage();
    await seConnecter(page, compte);
    return await geste(page);
  } finally {
    await contexte.close();
  }
}

async function valeur(page: Page, type: string, code: string): Promise<string> {
  const valeurs = (await (await page.request.get(`/api/referentiels/${type}`)).json()) as Choix[];
  const trouvee = valeurs.find((choix) => choix.code === code);
  expect(trouvee, `${type} : la valeur ${code} est semée`).toBeDefined();
  return trouvee?.id ?? '';
}

/** La visite d'aujourd'hui d'un cas, planifiée pour Sophie Boucher et assignée à l'intervenante. */
async function planifierLaVisite(page: Page, cas: string, usager: string): Promise<string> {
  const planification = (await ecrireParLApi(page, '/api/planification/interventions', {
    equipe: DONNEES.equipe, usager,
    service: await valeur(page, 'service-offert', DONNEES.service),
    mode: await valeur(page, 'mode-d-intervention', DONNEES.mode),
    priorite: await valeur(page, 'priorite-d-intervention', DONNEES.priorite),
    dureeMinutes: DONNEES.dureeMinutes, fenetreDebut: DONNEES.fenetreDebut, fenetreFin: DONNEES.fenetreFin,
    premierJour: AUJOURDHUI, recurrence: null, competences: [], demande: null, plan: null, lieu: `${LIEU} — ${cas}`,
  })) as { occurrences: readonly { identifiant: string }[] };
  const occurrence = planification.occurrences[0]?.identifiant ?? '';
  await ecrireParLApi(page, `/api/planification/occurrences/${occurrence}/assignation`, {
    intervenants: [DONNEES.intervenante], toutesLesOccurrencesAVenir: false,
    motifDAcceptation: DONNEES.motifDeNettoyage, derogation: false,
  });
  return occurrence;
}

test.beforeAll(async ({ browser }) => {
  test.skip(TROP_TOT, 'les visites de 00:00 à 00:45 ne sont pas encore passées');
  tache = await enCompte(browser, 'administration', async (page) => {
    const ajoutee = (await ecrireParLApi(page, '/api/administration/referentiels/tache-realisee/valeurs', {
      code: `${DONNEES.tache.code}_${EXECUTION}`.toUpperCase().replace(/[^A-Z0-9_]/g, '_'),
      libelleFrancais: TACHE, libelleAnglais: null, codeExterne: null, parent: null, attributs: {},
    })) as { id?: string } | undefined;
    return ajoutee?.id ?? '';
  });
  await enCompte(browser, 'pilote', async (page) => {
    const trouves = (await (await page.request.get(
      `/api/registre-usagers/recherche?nom=${encodeURIComponent(DONNEES.usager)}&page=0&taille=10`)).json()) as
      { elements: readonly { identifiant: string }[] };
    const usager = trouves.elements[0]?.identifiant ?? '';
    for (const cas of CAS) occurrences.set(cas, await planifierLaVisite(page, cas, usager));
  });
});

test.afterAll(async ({ browser }) => {
  if (TROP_TOT) return;
  await enCompte(browser, 'pilote', async (page) => {
    for (const occurrence of occurrences.values()) {
      await ecrireParLApi(page, `/api/planification/occurrences/${occurrence}/annulation`,
        { motif: DONNEES.motifDeNettoyage }).catch(() => undefined);
    }
  });
  if (!tache) return;
  await enCompte(browser, 'administration', async (page) => {
    await ecrireParLApi(page, `/api/administration/referentiels/tache-realisee/valeurs/${tache}/desactivation`, {})
      .catch(() => undefined);
  });
});

async function ouvrirLeService(page: Page, cas: string): Promise<void> {
  await ouvrir(page, `/agenda/occurrences/${occurrences.get(cas) ?? ''}/service-rendu`, 'Service rendu');
  await expect(page.getByText(`${LIEU} — ${cas}`).first()).toBeVisible();
}

const versions = (page: Page): Locator => page.getByRole('list', { name: 'Versions du service rendu' });
const refus = (page: Page, message: string): Locator => page.getByRole('alert').filter({ hasText: message });

test.describe('Campagne OVH — section 7 : services rendus (intervenante)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-7.1-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeService(page, 'OVH-7.1-1');
    await dire('mecanisme');
    await expect(page.getByLabel('Mécanisme de confirmation').locator('option'))
      .toHaveText(['Confirmation par l’intervenant']);
    await dire('statut');
    await page.getByLabel('Statut de réalisation').selectOption({ label: texte(donnees['statut']) });
    await dire('heures');
    await page.getByLabel('Début', { exact: true }).fill(aHeure(texte(donnees['debut'])));
    await page.getByLabel('Fin', { exact: true }).fill(aHeure(texte(donnees['fin'])));
    await page.getByLabel('Durée effective (minutes, facultative)').fill(texte(donnees['duree']));
    await dire('lieu');
    await expect(page.getByLabel('Lieu')).toHaveValue(`${LIEU} — OVH-7.1-1`);
    await dire('tache');
    await page.getByRole('checkbox', { name: TACHE }).check();
    await dire('confirmer');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();

    await dire('version');
    await expect(versions(page)).toContainText(texte(donnees['version']));
    await expect(versions(page)).toContainText('En vigueur');
    await expect(versions(page))
      .toContainText(`De ${aHeure(texte(donnees['debut'])).replace('T', ' ')} à ${aHeure(texte(donnees['fin'])).replace('T', ' ')}`);
    await expect(versions(page)).toContainText(`Tâches : ${TACHE}`);
  });

  casOvh(DONNEES, 'OVH-7.2-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeService(page, 'OVH-7.2-1');
    const statut = page.getByLabel('Statut de réalisation');
    await dire('etats');
    await expect(statut.locator('option')).toHaveText(['— Choisissez —', ...(donnees['statuts'] as string[])]);
    await dire('statut');
    await statut.selectOption({ label: texte(donnees['statut']) });
    await dire('motif');
    await page.getByLabel('Motif (exigé)').selectOption({ label: texte(donnees['motif']) });
    await dire('confirmer');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();

    await expect(versions(page)).toContainText(texte(donnees['version']));
    await expect(versions(page)).toContainText(texte(donnees['motif']));
    await dire('ecart');
    await expect(page.getByRole('list', { name: 'Écarts de l\'occurrence' })).toContainText(texte(donnees['ecart']));
  });

  casOvh(DONNEES, 'OVH-7.3-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeService(page, 'OVH-7.3-1');
    await dire('statut');
    await page.getByLabel('Statut de réalisation').selectOption({ label: texte(donnees['statut']) });
    await expect(page.getByLabel('Début')).toHaveCount(0);
    await dire('sansMotif');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(refus(page, texte(donnees['refus']))).toBeVisible();

    await dire('motif');
    await page.getByLabel('Motif (exigé)').selectOption({ label: texte(donnees['motif']) });
    const precision = suffixe(texte(donnees['precision']));
    await dire('precision');
    await page.getByLabel('Précision du motif').fill(precision);
    await dire('confirmer');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(versions(page)).toContainText(texte(donnees['version']));
    await expect(versions(page)).toContainText(`${texte(donnees['motif'])} — ${precision}`);
  });

  casOvh(DONNEES, 'OVH-7.5-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeService(page, 'OVH-7.1-1');
    await dire('proposer');
    await page.getByRole('button', { name: 'Proposer une correction' }).click();
    await dire('fin');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await page.getByLabel('Fin', { exact: true }).fill(aHeure(texte(donnees['fin'])));
    await dire('sansMotif');
    await page.getByRole('button', { name: 'Soumettre la correction' }).click();
    await expect(refus(page, texte(donnees['refus']))).toBeVisible();

    await dire('motif');
    await page.getByLabel('Motif de la correction').fill(suffixe(texte(donnees['motif'])));
    await page.getByRole('button', { name: 'Soumettre la correction' }).click();
    await dire('attente');
    await expect(versions(page)).toContainText(texte(donnees['version']));
    await expect(versions(page)).toContainText(texte(donnees['enAttente']));
    await expect(page.getByText('La version 2 attend son approbation par une autre personne.')).toBeVisible();
    await dire('elleMeme');
    await expect(page.getByRole('button', { name: 'Approuver la correction' })).toHaveCount(0);
  });
});

/** Parcourt les pages du tableau jusqu'au texte cherché; échoue s'il n'est sur aucune. */
async function trouverDansLesPages(page: Page, tableau: Locator, cherche: string): Promise<void> {
  const pages = page.getByRole('navigation', { name: /^Pages : Occurrences en écart du / });
  // « Afficher » relit la période depuis sa première page.
  const relue = page.waitForResponse((reponse) => reponse.url().includes('/api/services-rendus/ecarts'));
  await page.getByRole('button', { name: 'Afficher' }).click();
  await relue;
  await expect(tableau).toBeVisible();
  for (let tour = 0; tour < 30; tour++) {
    if ((await tableau.textContent())?.includes(cherche)) {
      return;
    }
    const suivante = pages.getByRole('button', { name: 'Suivante', exact: true });
    if ((await suivante.count()) === 0 || (await suivante.getAttribute('aria-disabled')) === 'true') {
      break;
    }
    const avant = await tableau.textContent();
    await suivante.click();
    await expect(tableau).not.toHaveText(avant ?? '');
  }
  await expect(tableau, `« ${cherche} » sur aucune page du tableau`).toContainText(cherche);
}

test.describe('Campagne OVH — section 7 : services rendus (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-7.4-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/services-rendus', 'Services rendus');
    // Le premier chargement pose la période par défaut : la saisir avant l'écraserait.
    await expect(page.getByRole('table', { name: /^Occurrences en écart du / })).toBeVisible();
    await dire('periode');
    await page.getByLabel('Du', { exact: true }).fill(AUJOURDHUI);
    await page.getByLabel('Au', { exact: true }).fill(AUJOURDHUI);
    await page.getByRole('button', { name: 'Afficher' }).click();
    const ecarts = page.getByRole('table', { name: `Occurrences en écart du ${AUJOURDHUI} au ${AUJOURDHUI}` });
    await expect(ecarts).toBeVisible();
    // Le tableau est paginé (ADR-0198) : les campagnes précédentes du même jour peuvent repousser les lignes
    // de celle-ci au-delà de la première page.
    await dire('ecarts');
    await trouverDansLesPages(page, ecarts, texte(donnees['ecart']));
    await dire('sansAutorisation');
    await trouverDansLesPages(page, ecarts, texte(donnees['sansAutorisation']));

    const veille = new Date(`${AUJOURDHUI}T12:00:00`);
    veille.setDate(veille.getDate() - 1);
    await dire('inverse');
    await page.getByLabel('Du', { exact: true }).fill(AUJOURDHUI);
    await page.getByLabel('Au', { exact: true }).fill(veille.toISOString().slice(0, 10));
    await page.getByRole('button', { name: 'Afficher' }).click();
    await expect(refus(page, texte(donnees['periodeRefusee']))).toBeVisible();

    await dire('corrections');
    await page.getByRole('navigation', { name: 'Vues de la page Services rendus' })
      .getByRole('link', { name: /^Corrections à approuver/ }).click();
    const corrections = page.getByRole('region', { name: 'Corrections à approuver' });
    const correction = corrections.getByRole('listitem')
      .filter({ hasText: suffixe(texte(DONNEES['OVH-7.5-1'].motif)) });
    await expect(correction).toHaveCount(1);
    await dire('approuver');
    await correction.getByRole('button', { name: 'Approuver' }).click();
    await expect(page.getByText(texte(donnees['approuvee'])).first()).toBeVisible();
    await expect(correction).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-7.6-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLeService(page, 'OVH-7.6-1');
    const mecanisme = page.getByLabel('Mécanisme de confirmation');
    await dire('mecanisme');
    await expect(mecanisme).toHaveValue(texte(donnees['mecanisme']));
    await expect(mecanisme.locator('option')).toHaveCount(1);
    await dire('statut');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await dire('sansProvenance');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(refus(page, texte(donnees['refus']))).toBeVisible();

    const provenance = suffixe(texte(donnees['provenance']));
    await dire('provenance');
    await page.getByLabel('Provenance (feuille de route, appel…)').fill(provenance);
    await dire('confirmer');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(versions(page)).toContainText(texte(donnees['consignee']));
    await expect(versions(page)).toContainText(`provenance : ${provenance}`);
  });
});
