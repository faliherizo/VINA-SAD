import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-05.json' with { type: 'json' };
import { ecrireParLApi } from './librairie/api-ovh';
import { DonneesDuCas, EXECUTION, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, section 5 (campagne-ovh.md) : planification et horaires. Tout se joue dans le futur, plusieurs semaines
 * après la semaine en cours, que des personnes réelles utilisent aussi. Le jour exact dépend de l'exécution : deux
 * exécutions ne se partagent pas une journée. Ce que la section planifie est annulé avant la fin du cas, et l'absence
 * déclarée l'est par le cas lui-même.
 */

const texte = (valeur: unknown): string => String(valeur);
const EQUIPE = DONNEES.equipe;
const INTERVENANTE = DONNEES.intervenante;
const REMPLACANTE = DONNEES.remplacante;

// ————— Dates : une semaine propre à l'exécution, au moins trois semaines devant —————

const JOUR_MS = 86_400_000;

/** Un décalage de 0 à 34 semaines tiré du suffixe : chaque exécution a sa semaine. */
const DECALAGE = [...EXECUTION].reduce((somme, lettre) => somme + lettre.charCodeAt(0), 0) % 35;

const iso = (jour: Date): string =>
  `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`;

/** Le lundi de la semaine de l'exécution, `semaines` plus loin. */
function lundi(semaines = 0): Date {
  const aujourdhui = new Date();
  const lundiCourant = new Date(aujourdhui.getFullYear(), aujourdhui.getMonth(), aujourdhui.getDate()
    - ((aujourdhui.getDay() + 6) % 7));
  return new Date(lundiCourant.getTime() + (3 + DECALAGE + semaines) * 7 * JOUR_MS + 3_600_000);
}

/** Jour de la semaine de l'exécution : 0 lundi … 5 samedi. */
const jourDe = (rang: number, semaines = 0): Date => new Date(lundi(semaines).getTime() + rang * JOUR_MS);

/** « Mardi 22 décembre 2026 », tel que l'agenda titre ses colonnes. */
function jourLong(jour: Date): string {
  const libelle = new Intl.DateTimeFormat('fr-CA', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
    .format(jour);
  return libelle.charAt(0).toUpperCase() + libelle.slice(1);
}

// ————— Planification : par l'écran, nettoyage par l'API —————

interface Occurrence { readonly identifiant: string }
interface Planification { readonly occurrences: readonly Occurrence[] }

const formulaire = (page: Page): Locator => page.getByRole('form', { name: 'Planifier une intervention' });

async function ouvrirLaPlanification(page: Page): Promise<Locator> {
  await ouvrir(page, '/agenda', 'Agenda');
  await page.waitForLoadState('networkidle');
  await page.getByRole('button', { name: 'Planifier une intervention' }).click();
  return formulaire(page);
}

/**
 * Ce que toute intervention exige, en trois temps que la narration annonce un à un : quoi (équipe, mode, service,
 * priorité), pour qui, puis où et quand.
 */
async function remplirLaNature(page: Page, cas: DonneesDuCas): Promise<void> {
  const champs = formulaire(page);
  await champs.getByLabel('Équipe responsable').selectOption({ label: EQUIPE });
  await champs.getByLabel('Mode', { exact: true }).selectOption({ label: texte(cas['mode']) });
  await champs.getByLabel('Service', { exact: true }).selectOption({ label: texte(cas['service']) });
  await champs.getByLabel('Priorité', { exact: true }).selectOption({ label: texte(cas['priorite']) });
}

async function choisirLUsager(page: Page): Promise<void> {
  const champs = formulaire(page);
  await champs.getByRole('searchbox', { name: /Usager/ }).fill(DONNEES.usager.recherche);
  const usager = champs.getByRole('combobox', { name: 'Usager', exact: true });
  await expect(usager.locator('option', { hasText: DONNEES.usager.nom })).toHaveCount(1);
  await usager.selectOption({ label: DONNEES.usager.nom });
}

async function remplirLeMoment(page: Page, cas: DonneesDuCas, jour: Date): Promise<void> {
  const champs = formulaire(page);
  await champs.getByLabel('Lieu').fill(suffixe(texte(cas['lieu'])));
  await champs.getByLabel('Premier jour').fill(iso(jour));
  await champs.getByLabel('Fenêtre : de').fill(texte(cas['de']));
  await champs.getByLabel('Fenêtre : à').fill(texte(cas['a']));
  await champs.getByLabel('Durée (minutes)').fill(texte(cas['duree']));
}

async function remplir(page: Page, cas: DonneesDuCas, jour: Date): Promise<void> {
  await remplirLaNature(page, cas);
  await choisirLUsager(page);
  await remplirLeMoment(page, cas, jour);
}

/** Envoie la planification et retient ses occurrences, pour les annuler à la fin du cas. */
async function envoyer(page: Page): Promise<readonly Occurrence[]> {
  const reponse = page.waitForResponse((r) => r.request().method() === 'POST'
    && new URL(r.url()).pathname === '/api/planification/interventions');
  await formulaire(page).getByRole('button', { name: 'Planifier', exact: true }).click();
  const recue = await reponse;
  expect(recue.status(), 'la planification est acceptée').toBe(201);
  return ((await recue.json()) as Planification).occurrences;
}

async function planifier(page: Page, cas: DonneesDuCas, jour: Date): Promise<readonly Occurrence[]> {
  await ouvrirLaPlanification(page);
  await remplir(page, cas, jour);
  return envoyer(page);
}

/** Annule ce que le cas a planifié; une occurrence déjà annulée par le cas reste telle quelle. */
async function annulerLesOccurrences(page: Page, occurrences: readonly Occurrence[]): Promise<void> {
  for (const { identifiant } of occurrences) {
    await ecrireParLApi(page, `/api/planification/occurrences/${identifiant}/annulation`,
      { motif: DONNEES.motifDeNettoyage }).catch(() => undefined);
  }
}

async function assignerParLApi(page: Page, occurrence: Occurrence, motif: string): Promise<void> {
  await ecrireParLApi(page, `/api/planification/occurrences/${occurrence.identifiant}/assignation`,
    { intervenants: [INTERVENANTE], toutesLesOccurrencesAVenir: false, motifDAcceptation: motif, derogation: false });
}

// ————— Agenda —————

const panneau = (page: Page): Locator => page.locator('ts-occurrence-choisie');
const gestes = (page: Page): Locator => panneau(page).getByRole('group', { name: 'Gestes sur l’occurrence' });
const colonne = (page: Page, jour: Date): Locator => page.getByRole('list', { name: `Interventions, ${jourLong(jour)}` });

/** Avance l'agenda, semaine par semaine, jusqu'à celle du jour voulu. */
async function allerALaSemaineDe(page: Page, jour: Date): Promise<void> {
  const lundiVise = iso(new Date(jour.getTime() - ((jour.getDay() + 6) % 7) * JOUR_MS));
  const periode = page.getByText(/Du \d{4}-\d{2}-\d{2} au \d{4}-\d{2}-\d{2}/).first();
  for (let semaine = 0; semaine < 60; semaine++) {
    if ((await periode.innerText()).includes(`Du ${lundiVise}`)) return;
    const avant = await periode.innerText();
    await page.getByRole('button', { name: 'Suivant', exact: true }).click();
    await expect(periode).not.toHaveText(avant);
  }
  throw new Error(`La semaine du ${lundiVise} n'a pas été atteinte.`);
}

async function agendaDeLEquipe(page: Page, jour: Date): Promise<void> {
  await ouvrir(page, '/agenda', 'Agenda');
  await page.getByLabel('Agenda de').selectOption({ label: 'Une équipe' });
  await page.getByRole('combobox', { name: 'Équipe', exact: true }).selectOption({ label: EQUIPE });
  await page.waitForLoadState('networkidle');
  await allerALaSemaineDe(page, jour);
}

/** L'occurrence du cas : la colonne du jour, à son heure, hors des occurrences annulées des exécutions passées. */
const occurrenceA = (page: Page, jour: Date, heure: string): Locator =>
  colonne(page, jour).getByRole('button', { name: new RegExp(`^${heure} à `) }).filter({ hasNotText: 'Annulée' });

async function ouvrirLOccurrence(page: Page, jour: Date, cas: DonneesDuCas): Promise<void> {
  await occurrenceA(page, jour, texte(cas['de'])).first().click();
  await expect(panneau(page)).toContainText(suffixe(texte(cas['lieu'])));
}

// ————— Les cas —————

test.describe('Campagne OVH — section 5 : horaire, tâches et agenda de l’intervenante', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-5.1-1', async ({ page, donnees, dire }) => {
    const jour = iso(jourDe(2, 2));
    const precision = suffixe(texte(donnees['precision']));
    await dire('ouvrir');
    await ouvrir(page, '/mon-horaire', 'Mon horaire');
    await expect(page.getByRole('list', { name: 'Mes jours de la semaine' })).toBeVisible();
    const absences = page.getByRole('list', { name: 'Mes absences' });
    const declarer = async (type: string): Promise<void> => {
      await page.getByRole('button', { name: 'Déclarer une absence' }).click();
      await page.getByLabel('Type d\'absence').selectOption({ label: type });
      await page.getByLabel('Du', { exact: true }).fill(jour);
      await page.getByLabel('Au', { exact: true }).fill(jour);
      await page.getByLabel('Précision (facultative)').fill(precision);
      await page.getByRole('button', { name: 'Déclarer l\'absence' }).click();
    };
    await dire('declarer');
    await declarer(texte(donnees['type']));
    await expect(page.getByText(texte(donnees['declaree'])).first()).toBeVisible();
    const lAbsence = absences.getByRole('listitem').filter({ hasText: precision });
    await dire('declaree');
    await expect(lAbsence).toContainText(texte(donnees['type']));
    await expect(lAbsence).toContainText(jour);

    await dire('chevauchement');
    await declarer(texte(donnees['autreType']));
    await expect(page.getByText(texte(donnees['chevauchement'])).first()).toBeVisible();
    await dire('abandonner');
    await page.getByRole('button', { name: 'Annuler', exact: true }).first().click();

    await dire('annuler');
    await lAbsence.getByRole('button', { name: new RegExp(`^Annuler l’absence ${texte(donnees['type'])}`) }).click();
    await page.getByLabel('Motif de l\'annulation').fill(texte(donnees['motif']));
    await page.getByRole('button', { name: 'Confirmer l\'annulation' }).click();
    await dire('annulee');
    await expect(lAbsence).toContainText(texte(donnees['annulee']));
  });

  casOvh(DONNEES, 'OVH-5.7-1', async ({ page, donnees, dire }) => {
    // Une tâche ne se supprime pas : chaque passage (reprise comprise) ouvre la sienne, sous un libellé qui lui est propre.
    const libelle = `${suffixe(texte(donnees['texte']))}-${Date.now().toString(36)}`;
    await dire('ouvrir');
    await ouvrir(page, '/taches', 'Tâches de suivi');
    await page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }).click();
    const ouverture = page.getByRole('region', { name: 'Ouverture d\'une tâche' });
    await dire('usager');
    await ouverture.getByRole('searchbox', { name: /^Usager/ }).fill(texte(donnees['usager']));
    await ouverture.getByRole('list', { name: 'Usagers trouvés' }).getByRole('button')
      .filter({ hasText: texte(donnees['nomUsager']) }).first().click();
    await dire('texte');
    await ouverture.getByLabel('Ce qu\'il y a à faire').fill(libelle);
    await dire('sansEcheance');
    await ouverture.getByRole('button', { name: 'Ouvrir la tâche' }).click();
    await expect(ouverture.getByRole('alert')).toContainText('échéance');
    await dire('echeance');
    await ouverture.getByLabel('Échéance').fill(iso(jourDe(1)));
    await ouverture.getByRole('button', { name: 'Ouvrir la tâche' }).click();
    const ligne = page.getByRole('row').filter({ hasText: libelle });
    await expect(ligne).toContainText('À faire');

    await dire('reassigner');
    await ligne.getByRole('button', { name: `Réassigner… — ${libelle}` }).click();
    const dialogue = page.getByRole('dialog', { name: 'Réassigner la tâche' });
    await dire('chercher');
    const qui = dialogue.getByRole('combobox', { name: /Confier à/ });
    await qui.pressSequentially(texte(donnees['collegue']), { delay: 120 });
    await dialogue.getByRole('option').filter({ hasText: new RegExp(texte(donnees['nomCollegue']), 'i') }).first().click();
    await dire('motif');
    await dialogue.getByRole('textbox', { name: /^Motif/ }).fill(texte(donnees['motifReassignation']));
    await dialogue.getByRole('button', { name: 'Réassigner', exact: true }).click();
    await expect(ligne).toContainText(new RegExp(texte(donnees['nomCollegue']), 'i'));

    await dire('terminer');
    await ligne.getByRole('button', { name: `Terminer… — ${libelle}` }).click();
    const realisation = page.getByRole('region')
      .filter({ has: page.getByRole('heading', { name: 'Documenter la réalisation' }) });
    await realisation.getByRole('textbox', { name: 'Constat (obligatoire)' }).fill(texte(donnees['constat']));
    await realisation.getByRole('button', { name: 'Terminer et consigner' }).click();

    // La file se trie par échéance croissante, dix lignes par page : la tâche du jour, due demain,
    // ferme la liste des tâches faites — on feuillette jusqu'à elle.
    await page.getByRole('button', { name: 'Faites', exact: true }).click();
    await page.waitForLoadState('networkidle');
    const suivante = page.getByRole('button', { name: 'Suivante' });
    while (await ligne.count() === 0 && await suivante.isEnabled().catch(() => false)) {
      await suivante.click();
      await page.waitForLoadState('networkidle');
    }
    await expect(ligne).toContainText('Faite');
    await dire('historique');
    await ligne.getByRole('button', { name: `Historique — ${libelle}` }).click();
    await expect(page.getByText(texte(donnees['constat'])).first()).toBeVisible();
    await expect(page.getByText(texte(donnees['motifReassignation'])).first()).toBeVisible();
  });
});

test.describe('Campagne OVH — section 5 : horaires, charges et continuité (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-5.1-2', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/disponibilites-de-l-equipe', 'Disponibilités de l\'équipe');
    const semaine = page.getByRole('region', { name: 'Semaine de l\'équipe' });
    await dire('equipe');
    await semaine.getByRole('combobox', { name: 'Équipe' }).selectOption({ label: EQUIPE });
    const jours = page.getByRole('list', { name: `Jours de la semaine de ${EQUIPE}` });
    await expect(jours.getByRole('listitem').filter({ has: page.getByRole('heading', { level: 3 }) })).toHaveCount(7);
    await dire('membres');
    await expect(jours).toContainText(INTERVENANTE);

    await dire('horaires');
    await ouvrir(page, '/horaires', 'Gestion des horaires');
    await dire('intervenante');
    await page.getByRole('combobox', { name: 'Intervenant' }).selectOption({ label: INTERVENANTE });
    await expect(page.getByRole('list', { name: 'Versions de l\'horaire' })).toContainText(texte(donnees['version']));

    // Une exception ponctuelle se prévoit puis s'annule avec motif : elle reste à la liste, marquée annulée.
    const jourDException = iso(jourDe(3, 3));
    const motif = suffixe(texte(donnees['motifException']));
    await dire('exception');
    await page.getByRole('button', { name: 'Prévoir une exception' }).click();
    const exception = page.getByRole('form', { name: 'Prévoir une exception' });
    await exception.getByLabel('Jour', { exact: true }).fill(jourDException);
    await exception.getByRole('checkbox', { name: 'Jour non travaillé' }).check();
    await exception.getByLabel('Motif', { exact: true }).fill(motif);
    await dire('enregistrer');
    await exception.getByRole('button', { name: 'Enregistrer l\'exception' }).click();
    const exceptions = page.getByRole('list', { name: 'Exceptions', exact: true });
    const lException = exceptions.getByRole('listitem').filter({ hasText: motif }).filter({ hasNotText: 'Annulée' });
    await expect(lException).toContainText(`Exception du ${jourDException}`);
    await dire('annulerException');
    await lException.getByRole('button', { name: `Annuler l’exception du ${jourDException}` }).click();
    await lException.getByLabel('Motif de l\'annulation').fill(texte(donnees['motifAnnulation']));
    await lException.getByRole('button', { name: 'Confirmer l\'annulation' }).click();
    await dire('exceptionAnnulee');
    await expect(exceptions.getByRole('listitem').filter({ hasText: motif })
      .filter({ hasText: `Exception du ${jourDException} — Annulée` }).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-5.6-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/suivi-des-interventions', 'Services rendus');
    const filtres = page.getByRole('form', { name: 'Choisir la période et les filtres du suivi' });
    await dire('equipe');
    await filtres.getByRole('combobox', { name: 'Équipe' }).selectOption({ label: EQUIPE });
    // Le premier affichage couvre toutes les équipes : le décompte ne se lit qu'une fois l'équipe rechargée.
    const suiviDeLEquipe = page.waitForResponse((reponse) =>
      reponse.url().includes('/api/services-rendus/suivi-des-interventions') && reponse.url().includes('equipe='));
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    await suiviDeLEquipe;
    const decompte = page.getByRole('list', { name: 'Nombre d\'interventions par état' });
    await dire('decompte');
    await expect(decompte.getByRole('listitem')).toHaveCount(10);
    // Le décompte reste celui de tous les états; le filtre retient, dans la période, ceux de l'état choisi.
    const etat = texte(donnees['etat']);
    const ligne = await decompte.getByRole('listitem').filter({ hasText: new RegExp(`^${etat}\\s*\\d+$`) }).innerText();
    const nombre = /(\d+)\s*$/.exec(ligne)?.[1] ?? '';
    await dire('filtrer');
    await filtres.getByRole('combobox', { name: 'État' }).selectOption({ label: etat });
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    await dire('retenues');
    await expect(page.getByRole('status').filter({ hasText: new RegExp(`affiché : ${nombre} intervention\\(s\\)`) }))
      .toBeVisible();
    // Le total de la période reste dit, et ce que le filtre retient est nommé à part.
    await expect(page.getByText(new RegExp(`intervention\\(s\\), dont ${nombre} à l'état « ${etat} »`))).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-5.9-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/charge-de-travail', 'Charge de travail');
    const filtres = page.getByRole('form', { name: 'Choisir la période et les filtres' });
    await dire('equipe');
    await filtres.getByRole('combobox', { name: 'Équipe' }).selectOption({ label: EQUIPE });
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    const tableau = page.getByRole('table', { name: 'Heures planifiées et réalisées par intervenant' });
    await dire('tableau');
    await expect(tableau.getByRole('rowheader', { name: INTERVENANTE })).toBeVisible();
    await expect(tableau.getByRole('columnheader', { name: 'Planifié', exact: true })).toBeVisible();
    await expect(tableau.getByRole('columnheader', { name: 'Réalisé', exact: true })).toBeVisible();

    await dire('territoire');
    await filtres.getByLabel('Territoire de l\'usager').selectOption({ label: texte(donnees['territoire']) });
    await dire('activite');
    await filtres.getByLabel('Type d\'activité').selectOption({ label: texte(donnees['activite']) });
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    await dire('direct');
    await expect(tableau.getByRole('columnheader', { name: 'Direct planifié', exact: true })).toBeVisible();
    await expect(tableau.getByRole('columnheader', { name: 'Direct réalisé', exact: true })).toBeVisible();

    await dire('inverser');
    await filtres.getByLabel('Du').fill(iso(jourDe(4)));
    await filtres.getByLabel('Au').fill(iso(jourDe(0)));
    await dire('refus');
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByRole('alert').filter({ hasText: /fin|début|période/i }).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-5.10-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/charges-de-cas', 'Charges de cas');
    const tableau = page.getByRole('table', { name: 'Usagers attribués à chaque intervenant et cible' });
    await dire('cible');
    await expect(tableau.getByRole('rowheader', { name: INTERVENANTE })).toBeVisible();
    const filtres = page.getByRole('form', { name: 'Filtrer la charge de cas' });
    await dire('territoire');
    await filtres.getByLabel('Territoire de l\'usager').selectOption({ label: texte(donnees['territoire']) });
    await dire('programme');
    await filtres.getByLabel('Programme').selectOption({ label: texte(donnees['programme']) });
    await dire('afficher');
    await filtres.getByRole('button', { name: 'Afficher' }).click();
    await expect(page.getByRole('status').filter({ hasText: texte(donnees['affichee']) })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Charge de cas par territoire' })).toContainText(texte(donnees['territoire']));
  });

  casOvh(DONNEES, 'OVH-5.11-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/continuite', 'Continuité des suivis');
    await dire('chercher');
    await page.getByLabel('Nom de l\'usager').fill(texte(donnees['recherche']));
    await page.getByRole('button', { name: 'Rechercher' }).click();
    await page.getByRole('button', { name: `Choisir ${DONNEES.usager.nom}` }).click();
    const suspension = page.getByRole('form', { name: `Suspendre les services de ${DONNEES.usager.nom}` });
    await dire('motif');
    await suspension.getByLabel('Motif').selectOption({ label: texte(donnees['motif']) });
    await dire('passe');
    await suspension.getByLabel('À compter du').fill(iso(new Date(Date.now() - 2 * JOUR_MS)));
    await suspension.getByRole('button', { name: 'Suspendre les services' }).click();
    await expect(page.getByRole('alert').filter({ hasText: texte(donnees['passe']) })).toBeVisible();

    const debut = iso(jourDe(1, 6));
    const precision = suffixe(texte(donnees['precision']));
    const historique = page.getByRole('list', { name: `Suspensions des services de ${DONNEES.usager.nom}` });
    const reprise = page.getByRole('form', { name: `Reprendre les services suspendus le ${debut}` });
    const laSuspension = historique.getByRole('listitem').filter({ has: reprise });
    // Un essai interrompu a pu laisser la suspension en cours : on la reprend, sans en ouvrir une seconde.
    await dire('suspendre');
    if ((await reprise.count()) === 0) {
      await suspension.getByLabel('À compter du').fill(debut);
      await suspension.getByLabel('Précision (facultative)').fill(precision);
      await suspension.getByRole('checkbox', { name: texte(donnees['service']) }).check();
      await suspension.getByRole('button', { name: 'Suspendre les services' }).click();
      await expect(laSuspension).toContainText(`${texte(donnees['motif'])} — ${precision} — à compter du ${debut}`);
    }
    await dire('historique');
    await expect(laSuspension).toContainText(texte(donnees['service']));

    await dire('reprendre');
    await reprise.getByLabel('Reprise le').fill(iso(jourDe(3, 6)));
    await reprise.getByLabel('Note (facultative)').fill(texte(donnees['note']));
    await reprise.getByRole('button', { name: 'Reprendre les services' }).click();
    const reprisee = historique.getByRole('listitem').filter({ hasText: `à compter du ${debut}` })
      .filter({ hasText: texte(donnees['note']) });
    await dire('reprise');
    await expect(reprisee).toContainText('(reprise)');
  });

  casOvh(DONNEES, 'OVH-5.12-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/continuite', 'Continuité des suivis');
    const transfert = page.getByRole('form', { name: 'Préparer un transfert de charge' });
    await dire('part');
    await transfert.getByLabel('Intervenant qui part').selectOption({ label: INTERVENANTE });
    await dire('recoit');
    await transfert.getByLabel('Intervenant qui reçoit').selectOption({ label: INTERVENANTE });
    await dire('motif');
    await transfert.getByLabel('À compter du').fill(iso(jourDe(0, 8)));
    await transfert.getByLabel('Motif', { exact: true }).selectOption({ label: texte(donnees['motif']) });
    await dire('refus');
    await transfert.getByRole('button', { name: 'Voir l\'aperçu' }).click();
    await expect(page.getByRole('alert').filter({ hasText: /d.un intervenant à un autre|lui-même/ })).toBeVisible();

    await dire('collegue');
    await transfert.getByLabel('Intervenant qui reçoit').selectOption({ label: REMPLACANTE });
    await dire('apercu');
    await transfert.getByRole('button', { name: 'Voir l\'aperçu' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(`Aperçu : transfert en bloc de ${INTERVENANTE} à ${REMPLACANTE}`) }))
      .toBeVisible();
    await expect(page.getByText(texte(donnees['apercu'])).first()).toBeVisible();
  });
});

test.describe('Campagne OVH — section 5 : planifier, assigner, déplacer (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-5.2-1', async ({ page, donnees, dire }) => {
    const jour = jourDe(1);
    let occurrences: readonly Occurrence[] = [];
    try {
      await dire('planifier');
      await ouvrirLaPlanification(page);
      await dire('nature');
      await remplirLaNature(page, donnees);
      await dire('usager');
      await choisirLUsager(page);
      await dire('moment');
      await remplirLeMoment(page, donnees, jour);
      // La compétence requise : la première que le référentiel de l'établissement définit, lue à l'écran.
      const competence = formulaire(page).getByRole('group', { name: 'Compétences requises' }).getByRole('checkbox').first();
      const libelleDeLaCompetence = await competence
        .evaluate((caseACocher) => caseACocher.closest('label')?.textContent?.trim() ?? '');
      expect(libelleDeLaCompetence, 'le référentiel définit au moins une compétence').not.toBe('');
      await dire('competence');
      await competence.check();
      await dire('tropLongue');
      await formulaire(page).getByLabel('Durée (minutes)').fill(texte(donnees['dureeTropLongue']));
      await formulaire(page).getByRole('button', { name: 'Planifier', exact: true }).click();
      await expect(page.getByText(texte(donnees['tropLongue'])).first()).toBeVisible();
      await dire('corriger');
      await formulaire(page).getByLabel('Durée (minutes)').fill(texte(donnees['duree']));
      occurrences = await envoyer(page);
      expect(occurrences).toHaveLength(1);
      await expect(page.getByText(texte(donnees['planifiee'])).first()).toBeVisible();

      await dire('agenda');
      await agendaDeLEquipe(page, jour);
      await expect(occurrenceA(page, jour, texte(donnees['de'])).first()).toContainText(DONNEES.usager.nom);
      await dire('visite');
      await ouvrirLOccurrence(page, jour, donnees);
      await expect(panneau(page)).toContainText(texte(donnees['nonAssignee']));
      await dire('exigee');
      await expect(panneau(page)).toContainText(libelleDeLaCompetence);
    } finally {
      await annulerLesOccurrences(page, occurrences);
    }
  });

  casOvh(DONNEES, 'OVH-5.2-2', async ({ page, donnees, dire }) => {
    const jour = jourDe(0);
    let occurrences: readonly Occurrence[] = [];
    try {
      await dire('planifier');
      await ouvrirLaPlanification(page);
      await dire('nature');
      await remplirLaNature(page, donnees);
      await dire('usager');
      await choisirLUsager(page);
      await dire('moment');
      await remplirLeMoment(page, donnees, jour);
      await dire('repetition');
      await formulaire(page).getByLabel('Se répète').selectOption({ label: 'Chaque semaine' });
      await formulaire(page).getByLabel('Nombre d\'occurrences').fill(texte(donnees['occurrences']));
      await formulaire(page).getByRole('checkbox', { name: 'Lundi' }).check();
      await dire('envoyer');
      occurrences = await envoyer(page);
      expect(occurrences).toHaveLength(Number(donnees['occurrences']));

      await dire('agenda');
      await agendaDeLEquipe(page, jour);
      await expect(occurrenceA(page, jour, texte(donnees['de'])).first()).toBeVisible();
      const suivant = jourDe(0, 1);
      await dire('suivante');
      await page.getByRole('button', { name: 'Suivant', exact: true }).click();
      await expect(occurrenceA(page, suivant, texte(donnees['de'])).first()).toBeVisible();
    } finally {
      await annulerLesOccurrences(page, occurrences);
    }
  });

  casOvh(DONNEES, 'OVH-5.3-1', async ({ page, donnees, dire }) => {
    const samedi = jourDe(5);
    let occurrences: readonly Occurrence[] = [];
    try {
      await dire('planifier');
      await ouvrirLaPlanification(page);
      await remplirLaNature(page, donnees);
      await dire('usager');
      await choisirLUsager(page);
      await dire('moment');
      await remplirLeMoment(page, donnees, samedi);
      occurrences = await envoyer(page);
      await dire('agenda');
      await agendaDeLEquipe(page, samedi);
      await dire('visite');
      await ouvrirLOccurrence(page, samedi, donnees);
      await dire('assigner');
      await gestes(page).getByRole('button', { name: 'Assigner' }).click();
      const assignation = panneau(page).getByRole('form', { name: 'Assigner des intervenants' });
      await assignation.getByRole('checkbox', { name: INTERVENANTE }).check();
      await dire('avertissement');
      await assignation.getByRole('button', { name: 'Assigner', exact: true }).click();
      await expect(assignation.getByRole('alert')).toContainText(texte(donnees['avertissement']));
      await dire('motif');
      await assignation.getByLabel('Motif d\'acceptation').fill(texte(donnees['motif']));
      await assignation.getByRole('button', { name: 'Accepter et assigner' }).click();
      await dire('consigne');
      await expect(panneau(page)).toContainText(INTERVENANTE);
      await expect(panneau(page)).toContainText(`motif : ${texte(donnees['motif'])}`);
    } finally {
      await annulerLesOccurrences(page, occurrences);
    }
  });

  casOvh(DONNEES, 'OVH-5.5-1', async ({ page, donnees, dire }) => {
    const jour = jourDe(2);
    let occurrences: readonly Occurrence[] = [];
    try {
      await dire('planifier');
      await ouvrirLaPlanification(page);
      await remplirLaNature(page, donnees);
      await choisirLUsager(page);
      await remplirLeMoment(page, donnees, jour);
      occurrences = await envoyer(page);
      await dire('agenda');
      await agendaDeLEquipe(page, jour);
      await ouvrirLOccurrence(page, jour, donnees);

      // L'assignation se fait à l'écran, comme le pilote la fait : un avertissement (charge, disponibilité) attend
      // son motif; sans avertissement, elle passe aussitôt.
      await dire('assigner');
      await gestes(page).getByRole('button', { name: 'Assigner' }).click();
      const assignation = panneau(page).getByRole('form', { name: 'Assigner des intervenants' });
      await assignation.getByRole('checkbox', { name: INTERVENANTE }).check();
      await assignation.getByRole('button', { name: 'Assigner', exact: true }).click();
      const assignee = page.getByText(`${texte(donnees['assignee'])} : ${INTERVENANTE}`).first();
      const motifDAcceptation = assignation.getByLabel('Motif d\'acceptation');
      await expect(assignee.or(motifDAcceptation).first()).toBeVisible();
      if (await motifDAcceptation.isVisible()) {
        await motifDAcceptation.fill(texte(donnees['acceptation']));
        await assignation.getByRole('button', { name: 'Accepter et assigner' }).click();
      }
      await dire('assignee');
      await expect(assignee).toBeVisible();

      await dire('continuite');
      await ouvrir(page, '/continuite', 'Continuité des suivis');
      const recherche = page.getByRole('form', { name: 'Interventions à venir d\'un intervenant' });
      await dire('aVenir');
      await recherche.getByLabel('Intervenant à remplacer').selectOption({ label: INTERVENANTE });
      await recherche.getByLabel('Du', { exact: true }).fill(iso(jour));
      await recherche.getByLabel('Au', { exact: true }).fill(iso(jour));
      await recherche.getByRole('button', { name: 'Afficher ses interventions' }).click();
      const aVenir = page.getByRole('list', { name: `Interventions à venir de ${INTERVENANTE}` });
      await dire('remplacants');
      await aVenir.getByRole('button', { name: `Remplaçants pour le ${iso(jour)} à ${texte(donnees['de'])}` }).first().click();
      await dire('collegue');
      await page.getByLabel('Remplaçant', { exact: true }).selectOption({ label: REMPLACANTE });
      await dire('remplacer');
      await page.getByLabel('Motif', { exact: true }).first().selectOption({ label: texte(donnees['motif']) });
      await page.getByRole('button', { name: 'Remplacer', exact: true }).click();
      const acceptation = page.getByLabel('Motif d\'acceptation des avertissements');
      // Un avertissement (hors disponibilité, charge) attend son motif; sans avertissement, le remplacement passe.
      if (await acceptation.waitFor({ timeout: 5_000 }).then(() => true, () => false)) {
        await acceptation.fill(texte(donnees['acceptation']));
        await page.getByRole('button', { name: 'Remplacer', exact: true }).click();
      }
      await dire('remplacee');
      await expect(aVenir.getByRole('button', { name: `Remplaçants pour le ${iso(jour)} à ${texte(donnees['de'])}` }))
        .toHaveCount(0);

      await dire('verifier');
      await agendaDeLEquipe(page, jour);
      await ouvrirLOccurrence(page, jour, donnees);
      await expect(panneau(page)).toContainText(REMPLACANTE);
    } finally {
      await annulerLesOccurrences(page, occurrences);
    }
  });

  casOvh(DONNEES, 'OVH-5.8-2', async ({ page, donnees, dire }) => {
    const jour = jourDe(4);
    let occurrences: readonly Occurrence[] = [];
    try {
      await dire('planifier');
      await ouvrirLaPlanification(page);
      await remplirLaNature(page, donnees);
      await choisirLUsager(page);
      await remplirLeMoment(page, donnees, jour);
      occurrences = await envoyer(page);
      await dire('agenda');
      await agendaDeLEquipe(page, jour);
      await ouvrirLOccurrence(page, jour, donnees);
      await dire('deplacer');
      await gestes(page).getByRole('button', { name: 'Déplacer' }).click();
      const deplacement = panneau(page).getByRole('form', { name: 'Déplacer l\'occurrence' });
      await dire('passe');
      await deplacement.getByLabel('Nouveau début').fill(`${iso(new Date(Date.now() - 3 * JOUR_MS))}T10:00`);
      await deplacement.getByRole('button', { name: 'Déplacer', exact: true }).click();
      await expect(page.getByText(texte(donnees['passe'])).first()).toBeVisible();
      await dire('nouvelleHeure');
      await deplacement.getByLabel('Nouveau début').fill(`${iso(jour)}T${texte(donnees['nouvelleHeure'])}`);
      await deplacement.getByRole('button', { name: 'Déplacer', exact: true }).click();
      const deplacee = occurrenceA(page, jour, texte(donnees['nouvelleHeure'])).first();
      await dire('deplacee');
      await expect(deplacee).toContainText(texte(donnees['deplacee']));

      await dire('annuler');
      await gestes(page).getByRole('button', { name: 'Annuler' }).click();
      const annulation = panneau(page).getByRole('form', { name: 'Annuler l\'occurrence' });
      await annulation.getByLabel('Motif de l\'annulation').fill(texte(donnees['motif']));
      await annulation.getByRole('button', { name: 'Annuler l\'occurrence' }).click();
      await dire('annulee');
      await expect(colonne(page, jour)).toContainText(`Annulée : ${texte(donnees['motif'])}`);
    } finally {
      await annulerLesOccurrences(page, occurrences);
    }
  });
});

test.describe('Campagne OVH — section 5 : l’agenda de l’intervenante', () => {
  let occurrences: readonly Occurrence[] = [];
  const CAS = DONNEES['OVH-5.8-1'];
  const JOUR = jourDe(3);

  test.beforeAll(async ({ browser }) => {
    const contexte = await browser.newContext();
    const page = await contexte.newPage();
    try {
      await seConnecter(page, 'pilote');
      occurrences = await planifier(page, CAS, JOUR);
      await assignerParLApi(page, occurrences[0], CAS.motif);
    } finally {
      await contexte.close();
    }
  });

  test.afterAll(async ({ browser }) => {
    const contexte = await browser.newContext();
    const page = await contexte.newPage();
    try {
      await seConnecter(page, 'pilote');
      await annulerLesOccurrences(page, occurrences);
    } finally {
      await contexte.close();
    }
  });

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-5.8-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/agenda', 'Agenda');
    await expect(page.getByRole('group', { name: 'Agenda, une colonne par jour' })).toBeVisible();
    await dire('lecture');
    await expect(page.getByRole('button', { name: 'Planifier une intervention' })).toHaveCount(0);
    await dire('semaine');
    await allerALaSemaineDe(page, JOUR);
    const visite = occurrenceA(page, JOUR, texte(donnees['de'])).first();
    await expect(visite).toContainText(texte(donnees['mode']));
    await expect(visite).toContainText(DONNEES.usager.nom);

    await dire('jour');
    await page.getByRole('button', { name: 'Jour', exact: true }).click();
    await expect(page.getByRole('heading', { level: 3 })).toHaveCount(1);
    await dire('retour');
    await page.getByRole('button', { name: 'Semaine', exact: true }).click();
    await dire('visite');
    await visite.click();
    await expect(panneau(page)).toContainText(suffixe(texte(donnees['lieu'])));
    await expect(panneau(page)).toContainText(INTERVENANTE);
  });
});
