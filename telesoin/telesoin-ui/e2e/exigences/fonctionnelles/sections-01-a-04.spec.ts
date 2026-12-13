import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Locator, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../librairie/accessibilite';
import { simulerLApi } from '../../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../../librairie/connexion';
import { ouvrirLeModeDEmploiDeLEcran } from '../../librairie/coquille';
import { simulerLesEquipesDesDemandes } from '../../librairie/demandes-simulees';
import {
  SITUATIONS_DE_NOTES,
  archivageNonDeclare,
  capterLesEcritures,
  interrogerLIndexPatient,
  publierUneVersionDuQuestionnaire,
  recevoirDesFaitsDICLSC,
  refuserLeCiblageInconnu,
  remplirUneGrilleDeChute,
  signerDansVinaSign,
  fusionEnVueRegroupee,
  fusionParRedirection,
  voiesDeSignatureAvecVinaSign,
  voiesDeSignatureSansVinaSign,
} from '../../librairie/fonctionnelles-01-a-04-simulees';
import { MARQUE_DE_MENACE, PREFIXE_NON_ANALYSE } from '../../librairie/pieces-jointes-simulees';
import { verifierAucunRecouvrementGeneral, verifierAucunTexteRecouvert } from '../../librairie/mise-en-page';
import donnees from '../donnees/fonctionnelles-sections-01-a-04.json' with { type: 'json' };

/**
 * Essais fonctionnels des critères 1.x à 4.x du Devis, pilotés par `../donnees/fonctionnelles-sections-01-a-04.json`;
 * les cas sont décrits dans `cas-sections-01-a-04.md`, sous les mêmes identifiants.
 *
 * <p>Chaque cas exerce le comportement exigé — geste, résultat, refus —, et chaque état atteint passe par axe-core
 * (WCAG 2.2 AA) et par le contrôle de recouvrement. Un cas d'accès refusé (`acces: refuse`) vérifie que le compte
 * n'atteint pas l'écran; un cas non applicable est déclaré et sauté avec son motif, sans rien simuler.
 */
type Statut = 'implementee' | 'partielle';

interface Cas {
  readonly id: string;
  readonly titre: string;
  readonly compte: string;
  readonly chemin: string;
  readonly situation?: string;
  readonly valeurs?: Readonly<Record<string, string>>;
  readonly attendus?: Readonly<Record<string, string | readonly string[]>>;
  readonly refus?: string;
  readonly acces?: 'refuse';
  readonly nonApplicable?: string;
}

interface Critere {
  readonly id: string;
  readonly titre: string;
  readonly statut: Statut;
  readonly reste?: string;
  readonly cas: readonly Cas[];
}

type Scenario = (page: Page, cas: Cas) => Promise<void>;

const CRITERES = donnees.criteres as readonly Critere[];
const MATRICE = resolve(__dirname, '../../../../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');
const CAS_ECRITS = resolve(__dirname, 'cas-sections-01-a-04.md');
const SYMBOLES: Record<string, Statut> = { '✅': 'implementee', '🟡': 'partielle' };
const PDF = Buffer.from('%PDF-1.7\nRésumé de sortie', 'utf8');
const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 16, 0x4a, 0x46, 0x49, 0x46]);

// ——— Accès aux données d'un cas : une clé absente est une erreur de données, dite comme telle. ———

function valeur(cas: Cas, cle: string): string {
  const trouvee = cas.valeurs?.[cle];
  if (trouvee === undefined) {
    throw new Error(`${cas.id} : valeur « ${cle} » absente des données`);
  }
  return trouvee;
}

function attendu(cas: Cas, cle: string): string {
  const trouve = cas.attendus?.[cle];
  if (typeof trouve !== 'string') {
    throw new Error(`${cas.id} : texte attendu « ${cle} » absent des données`);
  }
  return trouve;
}

function attendus(cas: Cas, cle: string): string[] {
  const trouves = cas.attendus?.[cle];
  if (!Array.isArray(trouves)) {
    throw new Error(`${cas.id} : liste attendue « ${cle} » absente des données`);
  }
  return [...trouves];
}

function refus(cas: Cas): string {
  if (cas.refus === undefined) {
    throw new Error(`${cas.id} : refus attendu absent des données`);
  }
  return cas.refus;
}

// ——— Outils communs ———

async function ouvrir(page: Page, cas: Cas): Promise<void> {
  await seConnecter(page, cas.compte as NomDeCompte);
  await simulerLApi(page, cas.situation ? SITUATIONS_DE_NOTES[cas.situation] : {});
  if (cas.chemin.startsWith('/demandes')) {
    await simulerLesEquipesDesDemandes(page);
  }
  await page.goto(cas.chemin);
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de cliquer ou de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3_000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

/** Un état atteint : messages fermés, axe-core sans violation, aucun élément n'en recouvre un autre. */
async function verifierLEtat(page: Page, cas: Cas, etat: string): Promise<void> {
  const ecran = `${cas.id} — ${etat}`;
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  await verifierAucunRecouvrementGeneral(page, ecran);
  await verifierAucunTexteRecouvert(page, ecran);
}

/** Les demandes de la file, une rangée chacune (US-574, maquette E02 : la file est un tableau). */
function lignesDeLaFile(page: Page): Locator {
  return page.getByRole('table', { name: /^Demandes — / }).locator('tbody').getByRole('row');
}

/**
 * La vue d'impression de la lettre (US-644) : le média « print » et la classe que pose « Imprimer la lettre » le temps
 * de l'impression; seule la lettre est visible, lisible et conforme. Le vrai dialogue d'impression n'est pas ouvert.
 */
async function verifierLaLettreImprimee(page: Page, cas: Cas): Promise<void> {
  await page.emulateMedia({ media: 'print' });
  await page.evaluate(() => document.body.classList.add('ts-impression-du-code'));
  const lettre = page.locator('[data-lettre]');
  await expect(lettre).toBeVisible();
  await expect(lettre.getByRole('heading', { level: 1 })).toHaveText(attendu(cas, 'lettre'));
  await expect(lettre).toContainText(attendu(cas, 'etapeLien'));
  await expect(lettre).toContainText(attendu(cas, 'code'));
  await verifierLEtat(page, cas, 'lettre à l’impression');
  await page.evaluate(() => document.body.classList.remove('ts-impression-du-code'));
  await page.emulateMedia({ media: 'screen' });
}

function messages(page: Page): Locator {
  return page.getByRole('region', { name: 'Messages' });
}

function bouton(page: Page | Locator, nom: string | RegExp): Locator {
  return page.getByRole('button', typeof nom === 'string' ? { name: nom, exact: true } : { name: nom });
}

function echapper(texte: string): string {
  return texte.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

// ——— Cibles de Santé Québec (addenda no 1, réponse 33; ADR-0175) ———

/** La vue « Cibles de Santé Québec » de la page Indicateurs et rapports (US-579, maquette E14). */
function cartesDesCibles(page: Page): Locator {
  return page.getByRole('main');
}

/** La carte du suivi à la date qui porte cet indicateur. */
function ligneDuSuivi(page: Page, indicateur: string | RegExp): Locator {
  return cartesDesCibles(page).getByRole('list', { name: /Suivi des cibles de l'établissement au/ })
    .getByRole('listitem').filter({ hasText: indicateur });
}

async function declarerUneCible(page: Page, champs: Readonly<Record<string, string>>): Promise<void> {
  const carte = cartesDesCibles(page);
  if (champs['indicateur']) await carte.getByLabel('Indicateur', { exact: true }).selectOption({ label: champs['indicateur'] });
  if (champs['statistique']) await carte.getByLabel('Statistique', { exact: true }).selectOption({ label: champs['statistique'] });
  await carte.getByLabel('Valeur de la cible').fill(champs['cible'] ?? '');
  await carte.getByLabel('Valide du').fill(champs['du'] ?? '');
  if (champs['source']) await carte.getByLabel('Source', { exact: true }).fill(champs['source']);
  await bouton(carte, 'Déclarer la cible').click();
}

/** Un compte non habilité n'atteint pas l'écran : il est renvoyé ailleurs, sur un écran lui-même accessible. */
async function verifierLAccesRefuse(page: Page, cas: Cas): Promise<void> {
  await ouvrir(page, cas);
  await expect(page).not.toHaveURL(new RegExp(`${echapper(cas.chemin)}$`));
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await verifierLEtat(page, cas, 'écran de repli');
}

// ——— Gestes réutilisés ———

/**
 * Le motif d'un geste : son étiquette dit, depuis la refonte de la demande (US-574, maquette E03), s'il est obligatoire
 * ou facultatif; ailleurs, elle reste « Motif ».
 */
function champDuMotif(page: Page): Locator {
  return page.getByLabel(/^Motif( \((obligatoire|facultatif)\))?$/);
}

/** Un geste sur la demande : les gestes rares sont rangés sous « Autres gestes » (maquette E03), qu'on déplie. */
async function boutonDuGeste(page: Page, nom: string): Promise<Locator> {
  const cible = bouton(page.getByRole('main'), nom);
  if ((await cible.count()) === 0) {
    await bouton(page, 'Autres gestes').click();
  }
  return cible;
}

async function geste(page: Page, nom: string, motif?: string): Promise<void> {
  await fermerLesMessages(page);
  await (await boutonDuGeste(page, nom)).click();
  if (motif !== undefined) {
    await champDuMotif(page).fill(motif);
  }
  await bouton(page, 'Confirmer').click();
}

async function orienter(page: Page, cas: Cas): Promise<void> {
  await bouton(page, 'Orienter').click();
  await page.getByLabel('Équipe destinataire').selectOption({ label: valeur(cas, 'equipe') });
  await champDuMotif(page).fill(valeur(cas, 'motif'));
  await bouton(page, 'Confirmer').click();
  await expect(page.getByText(`Proposée — vers ${valeur(cas, 'equipe')}`)).toBeVisible();
  await fermerLesMessages(page);
}

async function choisirLeService(page: Page, cas: Cas): Promise<Locator> {
  await page.getByLabel('Service', { exact: true }).selectOption({ label: valeur(cas, 'service') });
  const liste = page.getByRole('list', { name: 'Inscriptions en attente' });
  await expect(liste).toContainText(valeur(cas, 'usager'));
  return liste;
}

async function modifierLaMunicipalite(page: Page, cas: Cas): Promise<void> {
  await bouton(page, 'Modifier la fiche').click();
  await page.getByLabel('Municipalité').first().fill(valeur(cas, 'municipalite'));
  await bouton(page, 'Enregistrer la fiche').click();
  await expect(page.getByText('Fiche enregistrée.').first()).toBeVisible();
}

async function ouvrirLaRechercheDetaillee(page: Page, cas: Cas): Promise<void> {
  await bouton(page, 'Recherche détaillée').click();
  await expect(page.getByLabel('Identifiant source')).toBeVisible();
  await verifierLEtat(page, cas, 'recherche détaillée ouverte');
}

/** Les éléments de la chronologie : titrés au niveau 3, sous le titre de l'onglet qui l'héberge (US-569). */
function elementsDeLaChronologie(page: Page): Locator {
  return page.getByRole('list', { name: 'Éléments de la chronologie' }).getByRole('heading', { level: 3 });
}

/**
 * Les filtres de la chronologie, tous dépliés. Sur un écran large, le volet des filtres est ouvert d'emblée et ne
 * montre que les plus courants; « Plus de filtres » montre les autres (rubriques).
 */
async function ouvrirLesFiltres(page: Page, cas: Cas): Promise<void> {
  const filtres = page.getByRole('button', { name: /^Filtres/ });
  if ((await filtres.getAttribute('aria-expanded')) !== 'true') {
    await filtres.click();
  }
  await expect(filtres).toHaveAttribute('aria-expanded', 'true');
  const plus = page.getByRole('button', { name: 'Plus de filtres' });
  if ((await plus.count()) > 0 && (await plus.getAttribute('aria-expanded')) !== 'true') {
    await plus.click();
  }
  await verifierLEtat(page, cas, 'filtres ouverts');
}

/** Un volet du dossier de santé : la section la plus intérieure que son titre de niveau 2 désigne. */
function voletDuDossier(page: Page, titre: string): Locator {
  return page.locator('section').filter({ has: page.getByRole('heading', { level: 2, name: titre, exact: true }) }).last();
}

function sectionDesPieces(page: Page): Locator {
  return page.locator('section').filter({ has: page.getByRole('heading', { name: 'Pièces jointes' }) });
}

async function joindre(page: Page, cas: Cas, fichier: { name: string; mimeType: string; buffer: Buffer }): Promise<void> {
  const section = sectionDesPieces(page);
  await section.getByLabel('Type de pièce').selectOption({ label: valeur(cas, 'type') });
  await section.getByLabel('Titre de la pièce').fill(valeur(cas, 'titre'));
  await section.getByLabel('Fichier à joindre').setInputFiles(fichier);
  await bouton(section, 'Joindre au dossier').click();
}

function pdf(cas: Cas) {
  return { name: valeur(cas, 'fichier'), mimeType: 'application/pdf', buffer: PDF };
}

async function exporter(page: Page, cas: Cas): Promise<void> {
  const format = page.getByLabel("Format de l'export");
  await format.selectOption(valeur(cas, 'format'));
  await verifierLEtat(page, cas, `format ${valeur(cas, 'format')} choisi`);
  const telechargement = page.waitForEvent('download');
  await bouton(page, 'Exporter le dossier').click();
  expect((await telechargement).suggestedFilename()).toBe(attendu(cas, 'fichier'));
  await expect(page.getByRole('status').filter({ hasText: 'Dossier exporté' })).toContainText(attendu(cas, 'empreinte'));
  await verifierLEtat(page, cas, 'dossier exporté');
}

function blocDesNotes(page: Page): Locator {
  return page.getByRole('region', { name: 'Interventions réalisées' });
}

async function lireLePti(page: Page): Promise<void> {
  await bouton(page, 'Voir les plans de Boucher, Sophie').click();
  await bouton(page, 'Lire le plan PTI — soins de plaie').click();
  await expect(page.getByRole('heading', { name: 'PTI — soins de plaie' })).toBeVisible();
}

async function comparer(page: Page, ancienne: string, recente: string): Promise<Locator> {
  await fermerLesMessages(page);
  await page.getByLabel('Version la plus ancienne').selectOption({ label: ancienne });
  await page.getByLabel('Version la plus récente').selectOption({ label: recente });
  await bouton(page, 'Comparer').click();
  return page.locator('.changements');
}

async function reviserLePti(page: Page, cas: Cas): Promise<void> {
  await lireLePti(page);
  await bouton(page, 'Réviser le plan').click();
  await expect(page.getByRole('heading', { name: 'Version 3 du plan' })).toBeVisible();
  await page.getByLabel('Motif de la révision').fill(valeur(cas, 'motif'));
  await page.locator('#etat-0').selectOption({ label: 'Atteint' });
  await page.locator('#atteint-0').fill(valeur(cas, 'atteint'));
  await page.locator('#etat-1').selectOption({ label: 'Cessé' });
  await page.locator('#motif-cessation-1').fill(valeur(cas, 'cessation'));
  await verifierLEtat(page, cas, 'révision en saisie');
  await bouton(page, 'Enregistrer').click();
  await expect(page.getByText('Version 3 enregistrée.').first()).toBeVisible();
}

function formulairesCliniques(page: Page): Locator {
  return page.getByRole('region', { name: 'Formulaires cliniques' });
}

async function ouvrirLeSuiviDesPlaies(page: Page): Promise<Locator> {
  const section = formulairesCliniques(page);
  await section.getByLabel("Contexte d'intervention").selectOption('DOMICILE');
  await section.getByLabel('Formulaire à remplir').selectOption('SUIVI-PLAIES');
  await bouton(section, 'Ouvrir la saisie').click();
  await expect(section.getByRole('heading', { name: /Suivi des plaies à domicile/ })).toBeVisible();
  return section;
}

async function saisirLesPlaies(section: Locator, cas: Cas): Promise<void> {
  await section.getByLabel('Siège de la plaie (obligatoire)').fill(valeur(cas, 'siege1'));
  await section.getByLabel('Surface (cm²)').fill(valeur(cas, 'surface1'));
  await section.getByRole('button', { name: /Ajouter une ligne/ }).click();
  await section.getByLabel('Siège de la plaie (obligatoire)').nth(1).fill(valeur(cas, 'siege2'));
  await section.getByLabel('Surface (cm²)').nth(1).fill(valeur(cas, 'surface2'));
}

async function ouvrirLeQuestionnaire(page: Page, cas: Cas): Promise<void> {
  await page.getByRole('button', { name: new RegExp(echapper(valeur(cas, 'questionnaire'))) }).first().click();
  await expect(page.getByRole('heading', { name: 'Sections et validations croisées' })).toBeVisible();
}

function panneauDeSignature(page: Page): Locator {
  return page.getByRole('region', { name: 'Signature' });
}

async function confirmerSonIdentite(page: Page, cas: Cas): Promise<void> {
  const boite = page.getByRole('dialog', { name: 'Confirmez votre identité' });
  await expect(boite).toBeVisible();
  await verifierLAccessibilite(page, `${cas.id} — confirmation d’identité ouverte`);
  await boite.getByLabel('Mot de passe').fill(valeur(cas, 'motDePasse'));
  await boite.getByRole('button', { name: 'Confirmer' }).click();
  await expect(boite).toBeHidden();
}

// ——— Scénarios, un par cas ———

const SCENARIOS: Readonly<Record<string, Scenario>> = {
  // 1.1 — Français
  'EF-1.1-1': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titre') })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', new RegExp(`^${attendu(cas, 'langue')}`));
    await expect(page.getByRole('navigation', { name: 'Navigation principale' }))
      .toContainText(attendu(cas, 'navigation'));
    await verifierLEtat(page, cas, 'écran en français');
  },
  'EF-1.1-2': async (page, cas) => {
    await ouvrirLeModeDEmploiDeLEcran(page, attendu(cas, 'lien'));
    const titre = page.getByRole('heading', { level: 2, name: attendu(cas, 'section') });
    await expect(titre).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', /^fr/);
    await verifierLEtat(page, cas, 'mode d’emploi de l’écran');
  },
  'EF-1.1-3': async (page, cas) => {
    await bouton(page, `Modifier — ${valeur(cas, 'cle')} (Français)`).click();
    await page.getByLabel('Nouveau libellé (Français)').fill(valeur(cas, 'libelle'));
    await verifierLEtat(page, cas, 'libellé en saisie');
    await bouton(page, 'Enregistrer').click();
    await expect(messages(page)).toContainText(refus(cas));
    await verifierLAccessibilite(page, `${cas.id} — refus affiché`);
    await verifierLEtat(page, cas, 'refus fermé');
  },

  // 1.2 — Configuration sans développement
  'EF-1.2-1': async (page, cas) => {
    await expect(page.getByRole('heading', { name: valeur(cas, 'type') })).toBeVisible();
    await bouton(page, 'Ajouter une valeur').click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter une valeur' });
    await dialogue.getByLabel('Libellé français (obligatoire)').fill(valeur(cas, 'libelleFrancais'));
    await dialogue.getByLabel('Libellé anglais (facultatif)').fill(valeur(cas, 'libelleAnglais'));
    await dialogue.getByLabel('Code', { exact: true }).fill(valeur(cas, 'code'));
    await expect(dialogue.getByLabel('Code', { exact: true })).toHaveValue(attendu(cas, 'code'));
    await verifierLEtat(page, cas, 'ajout d’une valeur');
    await bouton(dialogue, 'Enregistrer').click();
    await expect(page.getByRole('row', { name: new RegExp(valeur(cas, 'libelleFrancais')) })).toBeVisible();
    await verifierLEtat(page, cas, 'valeur ajoutée');

    await bouton(page, 'Ajouter une valeur').click();
    await dialogue.getByLabel('Libellé français (obligatoire)').fill('Doublon');
    await dialogue.getByLabel('Code', { exact: true }).fill(attendu(cas, 'code'));
    await bouton(dialogue, 'Enregistrer').click();
    await expect(page.getByText(new RegExp(refus(cas))).first()).toBeVisible();
    await verifierLAccessibilite(page, `${cas.id} — doublon refusé`);
  },
  'EF-1.2-2': async (page, cas) => {
    const cle = valeur(cas, 'cle');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    // L'entrée du rail que le libellé nomme (US-568) : un lien vers la page de la rubrique.
    await expect(navigation.getByRole('link', { name: attendu(cas, 'livre'), exact: true })).toBeVisible();
    await bouton(page, `Modifier — ${cle} (Français)`).click();
    await page.getByLabel('Nouveau libellé (Français)').fill(valeur(cas, 'libelle'));
    await verifierLEtat(page, cas, 'libellé en saisie');
    await bouton(page, 'Enregistrer').click();
    await expect(navigation.getByRole('link', { name: valeur(cas, 'libelle'), exact: true })).toBeVisible();
    await fermerLesMessages(page);
    await bouton(page, `Historique — ${cle}`).click();
    await expect(page.getByRole('listitem').filter({ hasText: attendu(cas, 'historique') })).toBeVisible();
    await verifierLEtat(page, cas, 'historique déplié');
    await bouton(page, `Revenir au libellé livré — ${cle} (Français)`).click();
    await expect(page.getByRole('listitem').filter({ hasText: attendu(cas, 'retour') })).toBeVisible();
    await expect(navigation.getByRole('link', { name: attendu(cas, 'livre'), exact: true })).toBeVisible();
    await verifierLEtat(page, cas, 'libellé livré rétabli');
  },
  'EF-1.2-3': async (page, cas) => {
    const parametre = valeur(cas, 'parametre');
    const champ = page.getByRole('spinbutton', { name: new RegExp(`^${parametre}`) });
    await verifierLEtat(page, cas, 'paramètres');
    await champ.fill(valeur(cas, 'valeur'));
    await bouton(page, `Fixer ${parametre}`).click();
    await expect(page.getByText(attendu(cas, 'fixe')).first()).toBeVisible();
    await expect(page.getByRole('spinbutton', { name: `${parametre} — en vigueur : ${valeur(cas, 'valeur')}` }))
      .toBeVisible();
    await fermerLesMessages(page);
    await champ.fill(valeur(cas, 'valeurFuture'));
    await page.getByLabel('À partir du').first().fill(valeur(cas, 'dateFuture'));
    await bouton(page, `Fixer ${parametre}`).click();
    await expect(page.getByText(new RegExp(`À venir.*${parametre} = ${valeur(cas, 'valeurFuture')}`))).toBeVisible();
    await expect(page.getByText(attendu(cas, 'historique'))).toBeVisible();
    await verifierLEtat(page, cas, 'valeur future programmée');
  },

  'EF-1.2-5': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titreFrancais') })).toBeVisible();
    const versLAnglais = page.getByRole('button', { name: 'English', exact: true });
    await expect(versLAnglais).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, cas, 'écran en français');
    await versLAnglais.click();
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titreAnglais') })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('navigation', { name: attendu(cas, 'navigationAnglaise') })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Français', exact: true })).toHaveAttribute('lang', 'fr');
    await verifierLEtat(page, cas, 'écran en anglais');
    await page.goto(valeur(cas, 'autreEcran'));
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'autreTitreAnglais') })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, cas, 'choix de la langue retenu d’un écran à l’autre');
  },
  'EF-1.2-6': async (page, cas) => {
    // US-567 (ADR-0167) : une fonctionnalité se retire dans les réglages du module, signés et versionnés.
    await bouton(page, `Modules — ${valeur(cas, 'etablissement')}`).click();
    await bouton(page, `Régler — ${valeur(cas, 'module')}`).click();
    const dialogue = page.getByRole('dialog', { name: 'Régler un module' });
    const fonctionnalite = dialogue.getByRole('checkbox', { name: valeur(cas, 'fonctionnalite') });
    await expect(fonctionnalite).toBeChecked();
    await verifierLEtat(page, cas, 'fonctionnalité offerte par défaut');
    await fonctionnalite.uncheck();
    await bouton(dialogue, 'Enregistrer').click();
    await expect(page.getByText(attendu(cas, 'enregistre')).first()).toBeVisible();
    await expect(dialogue).toBeHidden();
    await bouton(page, `Régler — ${valeur(cas, 'module')}`).click();
    const rouvert = page.getByRole('dialog', { name: 'Régler un module' });
    await expect(rouvert.getByRole('checkbox', { name: valeur(cas, 'fonctionnalite') })).not.toBeChecked();
    await expect(rouvert.getByText(/Historique des réglages/)).toBeVisible();
    await verifierLEtat(page, cas, 'fonctionnalité retirée');
  },
  'EF-1.2-7': async (page, cas) => {
    // Addenda no 1, réponse 35 : la messagerie avec l'usager n'est pas exigée; l'établissement l'a retirée.
    const fils: string[] = [];
    page.on('request', (requete) => {
      if (/\/api\/communication\/usagers\/[^/]+\/messages/.test(requete.url())) fils.push(requete.url());
    });
    await page.reload();
    await expect(page.getByRole('region', { name: attendu(cas, 'consentements') })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Messagerie' })).toHaveCount(0);
    await expect(page.getByRole('link', { name: /^Messages/ })).toHaveCount(0);
    expect(fils).toEqual([]);
    await verifierLEtat(page, cas, 'espace sans messagerie');
  },

  // 1.3 — Paramètres par territoire
  'EF-1.3-1': async (page, cas) => {
    await expect(page.getByRole('heading', { name: new RegExp(attendu(cas, 'parametre')) })).toBeVisible();
    await expect(page.getByText(attendu(cas, 'territoire')).first()).toBeVisible();
    await expect(page.getByText(attendu(cas, 'etablissement')).first()).toBeVisible();
    await verifierLEtat(page, cas, 'provenance de chaque valeur');
  },
  'EF-1.3-2': async (page, cas) => {
    const unite = valeur(cas, 'unite');
    await page.getByRole('button', { name: new RegExp(`Modifier la valeur pour ${unite}`) }).click();
    await page.getByLabel(new RegExp(`Valeur pour ${unite}`)).fill(valeur(cas, 'valeur'));
    await verifierLEtat(page, cas, 'valeur en saisie');
    await bouton(page, 'Enregistrer la valeur').click();
    await expect(page.getByText(attendu(cas, 'provenance')).first()).toBeVisible();
    await fermerLesMessages(page);
    await page.getByRole('button', { name: new RegExp(`Modifier la valeur pour ${unite}`) }).click();
    await bouton(page, 'Revenir à la valeur héritée').click();
    await expect(page.getByText(attendu(cas, 'historique'))).toBeVisible();
    await verifierLEtat(page, cas, 'valeur héritée rétablie');
  },

  // 2.1 — File de travail
  'EF-2.1-1': async (page, cas) => {
    await expect(bouton(page, attendu(cas, 'toutes'))).toHaveAttribute('aria-pressed', 'true');
    for (const cle of ['urgentes', 'echues', 'incompletes']) {
      await expect(bouton(page, attendu(cas, cle))).toBeVisible();
    }
    const premiere = lignesDeLaFile(page).first();
    await expect(premiere).toContainText(attendu(cas, 'premiere'));
    await expect(premiere).toContainText(attendu(cas, 'marque'));
    await verifierLEtat(page, cas, 'file comptée');
  },
  'EF-2.1-2': async (page, cas) => {
    await bouton(page, valeur(cas, 'filtre')).click();
    await expect(lignesDeLaFile(page)).toHaveCount(1);
    await expect(lignesDeLaFile(page)).toContainText(attendu(cas, 'usager'));
    await verifierLEtat(page, cas, 'file filtrée');
    await bouton(page, valeur(cas, 'filtreVide')).click();
    await expect(page.getByText(attendu(cas, 'vide'))).toBeVisible();
    await verifierLEtat(page, cas, 'catégorie vide');
  },

  // 2.2 — Gestes sur une demande
  'EF-2.2-1': async (page, cas) => {
    await bouton(page, 'Prendre en charge').click();
    await expect(page.getByLabel(attendu(cas, 'facultatif'), { exact: true })).toBeVisible();
    await verifierLEtat(page, cas, 'geste ouvert');
    await bouton(page, 'Confirmer').click();
    await expect(page.getByText(attendu(cas, 'enregistre')).first()).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Prendre en charge' })).toBeVisible();

    await geste(page, 'Suspendre');
    await expect(page.getByText(new RegExp(refus(cas))).first()).toBeVisible();
    await verifierLAccessibilite(page, `${cas.id} — suspension refusée sans motif`);
    await fermerLesMessages(page);
    await champDuMotif(page).fill(valeur(cas, 'motif'));
    await bouton(page, 'Confirmer').click();
    await expect(page.getByRole('cell', { name: valeur(cas, 'motif') })).toBeVisible();
    await verifierLEtat(page, cas, 'suspension inscrite');
  },
  'EF-2.2-2': async (page, cas) => {
    await geste(page, 'Refuser', valeur(cas, 'motifRefus'));
    await expect(page.getByRole('cell', { name: valeur(cas, 'motifRefus') })).toBeVisible();
    await verifierLEtat(page, cas, 'demande refusée');
    await geste(page, 'Rouvrir', valeur(cas, 'motifReouverture'));
    await expect(page.getByRole('cell', { name: valeur(cas, 'motifReouverture') })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Refuser', exact: true })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Rouvrir', exact: true })).toBeVisible();
    await verifierLEtat(page, cas, 'demande rouverte');
  },
  'EF-2.2-3': async (page, cas) => {
    await bouton(page, 'Changer la priorité').click();
    await page.getByLabel('Nouvelle priorité').selectOption({ label: valeur(cas, 'priorite') });
    await verifierLEtat(page, cas, 'priorité en saisie');
    await bouton(page, 'Confirmer').click();
    await expect(messages(page)).toContainText(refus(cas));
    await verifierLAccessibilite(page, `${cas.id} — priorité refusée sans motif`);
    await fermerLesMessages(page);
    await champDuMotif(page).fill(valeur(cas, 'motif'));
    await bouton(page, 'Confirmer').click();
    await expect(page.getByRole('cell', { name: valeur(cas, 'motif') })).toBeVisible();

    await fermerLesMessages(page);
    await bouton(page, 'Assigner').click();
    await page.getByLabel("Intervenant de l'équipe").selectOption(valeur(cas, 'intervenant'));
    await bouton(page, 'Confirmer').click();
    await expect(page.getByText(attendu(cas, 'assignation')).first()).toBeVisible();
    await expect(page.locator('.proprietes').first()).toContainText(valeur(cas, 'intervenant'));
    await verifierLEtat(page, cas, 'demande assignée');
  },
  'EF-2.2-4': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titre') })).toBeVisible();
    await expect(page.getByRole('heading', { name: attendu(cas, 'gestes') })).toHaveCount(0);
    await verifierLEtat(page, cas, 'demande en lecture');
  },

  // 2.3 — Délais
  'EF-2.3-1': async (page, cas) => {
    await expect(page.getByRole('heading', { name: attendu(cas, 'section') })).toBeVisible();
    // Les jalons forment un tableau (US-574, maquette E03) : le délai se lit à la rangée de la première intervention.
    const jalons = page.getByRole('table', { name: attendu(cas, 'section') });
    await expect(jalons.getByRole('row', { name: /^Première intervention/ })).toContainText(attendu(cas, 'delai'));
    // Le geste qui l'inscrit, rangé sous « Autres gestes », n'y est plus offert : elle l'est déjà.
    await bouton(page, 'Autres gestes').click();
    await expect(page.getByRole('list', { name: 'Autres gestes' })).toBeVisible();
    await expect(bouton(page, 'Première intervention')).toHaveCount(0);
    await verifierLEtat(page, cas, 'jalons et délais');
  },
  'EF-2.3-2': async (page, cas) => {
    await page.getByRole('button', { name: new RegExp(valeur(cas, 'rapport')) }).click();
    await expect(page.getByRole('region', { name: 'Résultat du rapport' })).toBeVisible();
    await verifierLEtat(page, cas, 'rapport produit');
    await page.getByLabel('Colonne', { exact: true }).selectOption(valeur(cas, 'colonne'));
    await page.getByLabel('Comparaison').selectOption({ label: 'égal à' });
    await page.getByLabel('Valeur', { exact: true }).fill(valeur(cas, 'territoire'));
    await bouton(page, 'Ajouter le filtre').click();
    const lignes = page.getByRole('region', { name: `Tableau : ${valeur(cas, 'rapport')}` }).locator('tbody tr');
    await expect(lignes).toHaveCount(Number(attendu(cas, 'lignes')));
    for (const ligne of await lignes.all()) {
      await expect(ligne).toContainText(valeur(cas, 'territoire'));
    }
    await expect(bouton(page, attendu(cas, 'retrait'))).toBeVisible();
    await verifierLEtat(page, cas, 'délais d’un territoire');
  },

  'EF-2.3-4': async (page, cas) => {
    // Addenda no 1, réponse 33 (ADR-0175) : la durée de l'attente d'un premier service, comparée à la cible fixée.
    const ecoulee = ligneDuSuivi(page, /Attente écoulée/);
    await expect(ecoulee).toContainText(attendu(cas, 'mesure'));
    await expect(ecoulee).toContainText(attendu(cas, 'aFixer'));
    await verifierLEtat(page, cas, 'durée à fixer');
    await declarerUneCible(page, { indicateur: valeur(cas, 'indicateur'), statistique: valeur(cas, 'statistique'),
      cible: valeur(cas, 'cible'), du: valeur(cas, 'du') });
    await expect(messages(page)).toContainText(attendu(cas, 'declaree'));
    await expect(ecoulee).toContainText(attendu(cas, 'cible'));
    await expect(ecoulee).toContainText(attendu(cas, 'ecart'));
    await expect(ecoulee).toContainText(attendu(cas, 'statut'));
    await verifierLEtat(page, cas, 'durée comparée à la cible');
    // Le rapport qui ventile la durée est à la vue voisine, « Rapports ».
    await page.getByRole('navigation', { name: 'Indicateurs et rapports' }).getByRole('link', { name: 'Rapports', exact: true }).click();
    await page.getByRole('button', { name: new RegExp(`^${echapper(valeur(cas, 'rapport'))}`) }).click();
    await expect(page.getByRole('columnheader', { name: attendu(cas, 'tranche') })).toBeVisible();
    await verifierLEtat(page, cas, 'rapport de la durée produit');
  },

  // 2.4 — Orientation
  'EF-2.4-1': async (page, cas) => {
    await bouton(page, 'Orienter').click();
    await page.getByLabel('Équipe destinataire').selectOption({ label: valeur(cas, 'equipe') });
    await champDuMotif(page).fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'orientation en saisie');
    await bouton(page, 'Confirmer').click();
    await expect(page.getByText(attendu(cas, 'statut'))).toBeVisible();
    await page.getByLabel('Commentaire', { exact: true }).fill(valeur(cas, 'commentaire'));
    await bouton(page, 'Commenter').click();
    await expect(page.getByRole('list', { name: /Commentaires sur l’orientation/ })).toContainText(valeur(cas, 'commentaire'));
    await verifierLEtat(page, cas, 'orientation commentée');
  },
  'EF-2.4-2': async (page, cas) => {
    await orienter(page, cas);
    await bouton(page, `Accepter l’orientation vers ${valeur(cas, 'equipe')}`).click();
    await verifierLEtat(page, cas, 'réponse ouverte');
    await bouton(page, 'Confirmer la réponse').click();
    await expect(page.getByText(attendu(cas, 'statut'))).toBeVisible();
    await expect(page.locator('.proprietes').first()).toContainText(valeur(cas, 'equipe'));
    await expect(page.getByRole('cell', { name: attendu(cas, 'historique') })).toBeVisible();
    await verifierLEtat(page, cas, 'orientation acceptée');
  },
  'EF-2.4-3': async (page, cas) => {
    await orienter(page, cas);
    await bouton(page, `Refuser l’orientation vers ${valeur(cas, 'equipe')}`).click();
    await bouton(page, 'Confirmer la réponse').click();
    await expect(messages(page)).toContainText(refus(cas));
    await verifierLAccessibilite(page, `${cas.id} — refus sans motif`);
    await fermerLesMessages(page);
    await champDuMotif(page).fill(valeur(cas, 'motifRefus'));
    await bouton(page, 'Confirmer la réponse').click();
    await expect(page.getByText(attendu(cas, 'statut'))).toBeVisible();
    await verifierLEtat(page, cas, 'orientation refusée');
  },

  // 2.5 — Listes d'attente
  'EF-2.5-1': async (page, cas) => {
    await expect(page.getByText("Choisissez un service pour voir sa liste d'attente.")).toBeVisible();
    await verifierLEtat(page, cas, 'aucun service choisi');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: valeur(cas, 'service') });
    const liste = page.getByRole('list', { name: 'Inscriptions en attente' });
    await expect(liste).toContainText(attendu(cas, 'usager'));
    await expect(liste).toContainText(attendu(cas, 'attente'));
    await verifierLEtat(page, cas, 'liste du service');
  },
  'EF-2.5-2': async (page, cas) => {
    const usager = valeur(cas, 'usager');
    const liste = await choisirLeService(page, cas);
    await bouton(page, `Changer la priorité de ${usager}`).click();
    await page.getByLabel('Nouvelle priorité').selectOption({ label: valeur(cas, 'priorite') });
    await verifierLEtat(page, cas, 'priorité en saisie');
    await bouton(page, 'Enregistrer la priorité').click();
    await expect(page.getByText(new RegExp(refus(cas))).first()).toBeVisible();
    await verifierLAccessibilite(page, `${cas.id} — priorité refusée sans motif`);
    await fermerLesMessages(page);
    await champDuMotif(page).fill(valeur(cas, 'motif'));
    await bouton(page, 'Enregistrer la priorité').click();
    await expect(liste).toContainText(valeur(cas, 'priorite'));
    await fermerLesMessages(page);
    await bouton(page, `Historique des priorités de ${usager}`).click();
    const historique = page.getByRole('list', { name: `Historique des priorités de ${usager}` });
    await expect(historique).toContainText(attendu(cas, 'inscription'));
    await expect(historique).toContainText(attendu(cas, 'changement'));
    await verifierLEtat(page, cas, 'historique des priorités');
  },
  'EF-2.5-3': async (page, cas) => {
    await choisirLeService(page, cas);
    await bouton(page, `Sortir ${valeur(cas, 'usager')} de la liste`).click();
    await page.getByLabel('Motif de la sortie').fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'sortie en saisie');
    await bouton(page, 'Confirmer la sortie').click();
    await expect(page.getByText(attendu(cas, 'vide'))).toBeVisible();
    await verifierLEtat(page, cas, 'liste vide');
  },

  'EF-2.5-5': async (page, cas) => {
    // Addenda no 1, réponse 33 (ADR-0175) : les usagers en attente d'un premier service, comparés à la cible fixée.
    const usagers = ligneDuSuivi(page, "Usagers en attente d'un premier service");
    await expect(usagers).toContainText(attendu(cas, 'mesure'));
    await expect(usagers).toContainText(attendu(cas, 'aFixer'));
    await verifierLEtat(page, cas, 'cible à fixer');
    await declarerUneCible(page, { cible: valeur(cas, 'negative'), du: valeur(cas, 'du') });
    await expect(messages(page)).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'cible négative refusée');
    await declarerUneCible(page, { cible: valeur(cas, 'cible'), du: valeur(cas, 'du'), source: valeur(cas, 'source') });
    await expect(messages(page)).toContainText(attendu(cas, 'declaree'));
    await expect(usagers).toContainText(attendu(cas, 'ecart'));
    await expect(usagers).toContainText(attendu(cas, 'statut'));
    const versions = cartesDesCibles(page).getByRole('region', { name: /Versions des cibles/ });
    await expect(versions).toContainText(valeur(cas, 'source'));
    await expect(versions).toContainText(attendu(cas, 'etat'));
    await verifierLEtat(page, cas, 'cible déclarée');
  },

  // 2.6 — I-CLSC
  'EF-2.6-1': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titre') })).toBeVisible();
    const flux = page.getByRole('row', { name: new RegExp(attendu(cas, 'flux')) });
    await expect(flux).toContainText(attendu(cas, 'direction'));
    await expect(flux).toContainText(attendu(cas, 'source'));
    await verifierLEtat(page, cas, 'flux sortant suivi');
  },

  // 2.7 — Continuité
  'EF-2.7-1': async (page, cas) => {
    await page.getByLabel('Intervenant à remplacer').fill(valeur(cas, 'absent'));
    await bouton(page, 'Afficher ses interventions').click();
    const aVenir = page.getByRole('list', { name: `Interventions à venir de ${valeur(cas, 'absent')}` });
    await expect(aVenir.getByRole('listitem')).toHaveCount(2);
    await bouton(page, valeur(cas, 'creneau')).click();
    const proposes = page.getByRole('list', { name: 'Remplaçants possibles' });
    await expect(proposes).toContainText(attendu(cas, 'bloque'));
    await page.getByLabel('Remplaçant', { exact: true }).fill(valeur(cas, 'remplacant'));
    await page.getByLabel('Motif', { exact: true }).first().selectOption({ label: valeur(cas, 'motif') });
    await verifierLEtat(page, cas, 'remplacement en saisie');
    await bouton(page, 'Remplacer').click();
    await expect(page.getByRole('alert').filter({ hasText: refus(cas) })).toBeVisible();
    await expect(page.getByRole('list', { name: 'Conflits du remplacement' })).toContainText(attendu(cas, 'conflit'));
    await verifierLEtat(page, cas, 'avertissement à accepter');
    await page.getByLabel("Motif d'acceptation des avertissements").fill(valeur(cas, 'acceptation'));
    await bouton(page, 'Remplacer').click();
    await expect(aVenir.getByRole('listitem')).toHaveCount(1);
    await verifierLEtat(page, cas, 'remplacement fait');
  },
  'EF-2.7-2': async (page, cas) => {
    await page.getByLabel('Intervenant qui part').fill(valeur(cas, 'part'));
    await page.getByLabel('Intervenant qui reçoit').fill(valeur(cas, 'part'));
    await page.locator('#transfert-date').fill(valeur(cas, 'date'));
    await page.locator('#transfert-motif').selectOption({ label: valeur(cas, 'motif') });
    await bouton(page, "Voir l'aperçu").click();
    await expect(page.getByRole('alert').filter({ hasText: refus(cas) })).toBeVisible();
    await verifierLEtat(page, cas, 'transfert refusé');
    await page.getByLabel('Intervenant qui reçoit').fill(valeur(cas, 'recoit'));
    await bouton(page, "Voir l'aperçu").click();
    await expect(page.getByRole('list', { name: 'Éléments de la charge' })).toContainText(attendu(cas, 'plan'));
    await expect(page.getByText(attendu(cas, 'apercu'))).toBeVisible();
    await verifierLEtat(page, cas, 'aperçu du transfert');
    await page.locator('#transfert-acceptation').fill(valeur(cas, 'acceptation'));
    await bouton(page, 'Transférer').click();
    await expect(page.getByRole('list', { name: 'Transferts récents' })).toContainText(attendu(cas, 'fait'));
    await verifierLEtat(page, cas, 'transfert exécuté');
  },
  'EF-2.7-4': async (page, cas) => {
    // Addenda no 1, réponse 14 (ADR-0166) : sans télésurveillance, le dossier de l'usager est celui du SAD — dans son
    // espace, l'onglet « Notes et formulaires » (US-571).
    await expect(page.getByRole('heading', { level: 2, name: 'Notes et formulaires' })).toBeVisible();
    await expect(page.getByText('Dossier de télésuivi')).toHaveCount(0);
    await expect(page.getByText('Taux de transmission')).toHaveCount(0);
    const priseEnCharge = page.getByRole('region', { name: 'Prise en charge' });
    await expect(priseEnCharge).toContainText(attendu(cas, 'aucune'));
    await verifierLEtat(page, cas, 'aucune prise en charge');
    await bouton(priseEnCharge, 'Ouvrir la prise en charge').click();
    await expect(priseEnCharge.getByRole('alert')).toHaveText(refus(cas));
    await verifierLEtat(page, cas, 'équipe manquante');
    await priseEnCharge.getByLabel("Équipe qui prend l'usager en charge").selectOption({ label: valeur(cas, 'equipe') });
    await bouton(priseEnCharge, 'Ouvrir la prise en charge').click();
    await expect(messages(page)).toContainText(attendu(cas, 'ouverte'));
    await expect(priseEnCharge).toContainText(attendu(cas, 'responsable'));
    await expect(bouton(priseEnCharge, 'Ouvrir la prise en charge')).toHaveCount(0);
    await verifierLEtat(page, cas, 'prise en charge ouverte');
  },

  // 3.1 — Index patient et doublons
  'EF-3.1-1': async (page, cas) => {
    const paire = page.getByRole('region', { name: valeur(cas, 'paire') });
    await expect(paire).toContainText(attendu(cas, 'nam'));
    await expect(bouton(paire, 'Fusionner')).toBeDisabled();
    await verifierLEtat(page, cas, 'fusion sans motif');
    await paire.getByLabel('Motif de la décision').fill(valeur(cas, 'motif'));
    await bouton(paire, 'Fusionner').click();
    await expect(page.getByText(attendu(cas, 'vide'))).toBeVisible();
    await verifierLEtat(page, cas, 'doublon fusionné');
  },
  'EF-3.1-2': async (page, cas) => {
    await page.getByLabel('Afficher aussi les doublons déjà décidés').check();
    const paire = page.getByRole('region', { name: valeur(cas, 'paire') });
    await paire.getByLabel('Motif de la décision').fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'annulation en saisie');
    await bouton(paire, 'Annuler la fusion').click();
    await expect(paire).toContainText(attendu(cas, 'annulee'));
    await verifierLEtat(page, cas, 'fusion annulée');
  },
  'EF-3.1-3': async (page, cas) => {
    await page.getByRole('tab', { name: 'Dossier clinique' }).click();
    await bouton(page, 'Chercher').click();
    await expect(page.getByText(attendu(cas, 'deja'))).toBeVisible();
    await verifierLEtat(page, cas, 'fiche déjà au registre');
    await page.getByRole('button', { name: /Comparer/ }).click();
    await expect(page.getByRole('heading', { name: /Écarts à arbitrer/ })).toBeVisible();
    await expect(page.getByRole('table', { name: /Écarts entre le dossier clinique/ })).toContainText(attendu(cas, 'ecart'));
    await verifierLEtat(page, cas, 'écarts à arbitrer');
  },
  'EF-3.1-4': async (page, cas) => {
    await bouton(page, 'Nouvelle fiche').click();
    const creer = bouton(page, 'Créer la fiche');
    await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill(valeur(cas, 'namFautif'));
    await page.getByLabel('Nom de famille').fill(valeur(cas, 'nom'));
    await page.getByLabel('Prénom').fill(valeur(cas, 'prenom'));
    await page.getByLabel('Date de naissance').fill(valeur(cas, 'naissance'));
    await expect(page.getByText(new RegExp(refus(cas)))).toBeVisible();
    await expect(creer).toBeDisabled();
    await verifierLEtat(page, cas, 'NAM fautif');
    await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill(valeur(cas, 'namValide'));
    await expect(creer).toBeEnabled();
    await verifierLEtat(page, cas, 'NAM valide');
  },

  'EF-3.1-7': async (page, cas) => {
    // Critère 19.7, US-637 (ADR-0243) : la redirection, défaut — le dossier versé mène au conservé, avis annoncé.
    await expect(page).toHaveURL(new RegExp(`${echapper(valeur(cas, 'conserve'))}$`));
    await expect(page.getByRole('status').filter({ hasText: attendu(cas, 'avis') })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Dossiers fusionnés' })).toHaveCount(0);
    await verifierLEtat(page, cas, 'redirigé vers le dossier conservé');
  },
  'EF-3.1-8': async (page, cas) => {
    // Critère 19.7, US-637 (ADR-0243) : la vue regroupée, ouverte d'emblée au dossier versé.
    const region = page.getByRole('region', { name: valeur(cas, 'region') });
    await expect(page.getByRole('status').filter({ hasText: attendu(cas, 'avis') })).toBeVisible();
    await expect(region.getByRole('link', { name: attendu(cas, 'lien') })).toBeVisible();
    const lignes = region.getByRole('table').locator('tbody').getByRole('row');
    await expect(lignes.first()).toContainText(attendu(cas, 'identifiants'));
    await expect(lignes.first()).toContainText(attendu(cas, 'lectureSeule'));
    await expect(lignes.nth(1)).toContainText(attendu(cas, 'conserve'));
    for (const largeur of valeur(cas, 'largeurs').split(',').map(Number)) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierLEtat(page, cas, `vue regroupée à ${largeur} px`);
    }
    await region.getByText('Vue regroupée', { exact: true }).click();
    await expect(region.getByRole('table')).toBeHidden();
    await verifierLEtat(page, cas, 'vue regroupée repliée');
  },
  'EF-3.1-5': async (page, cas) => {
    await page.goto(cas.chemin);
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'titre') })).toBeVisible();
    const demande = page.getByRole('region', { name: valeur(cas, 'demande') });
    const identifiant = page.getByRole('region', { name: valeur(cas, 'identifiant') });
    await expect(bouton(demande, 'Écarter')).toBeDisabled();
    await verifierLEtat(page, cas, 'faits à décider');
    await demande.getByLabel('Motif').fill(valeur(cas, 'motif'));
    await bouton(demande, 'Écarter').click();
    await expect(demande).toHaveCount(0);
    await bouton(identifiant, 'Porter l’identifiant à la fiche').click();
    await expect(page.getByText(attendu(cas, 'aucun'))).toBeVisible();
    await page.getByLabel('Afficher aussi les faits déjà décidés').check();
    await expect(page.getByText(new RegExp(attendu(cas, 'ecarte'))).first()).toBeVisible();
    await verifierLEtat(page, cas, 'faits décidés');
  },
  'EF-3.1-6': async (page, cas) => {
    await page.getByRole('tab', { name: 'Index patient' }).click();
    const panneau = page.getByRole('tabpanel');
    const interroger = bouton(panneau, 'Interroger l’index');
    await expect(interroger).toBeDisabled();
    await panneau.getByLabel('Nom de famille').fill(valeur(cas, 'nom'));
    await panneau.getByLabel('Prénom').fill(valeur(cas, 'prenom'));
    await interroger.click();
    await expect(panneau.getByRole('alert')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'index muet');
    await interroger.click();
    await expect(panneau.getByRole('listitem')).toHaveCount(2);
    await expect(panneau.getByText(attendu(cas, 'ecart'))).toBeVisible();
    await verifierLEtat(page, cas, 'réponses de l’index');
    await panneau.getByRole('button', { name: /^Inscrire/ }).click();
    await expect(page.getByText(attendu(cas, 'cree'))).toBeVisible();
  },

  // 3.2 — Fiche usager
  'EF-3.2-1': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1, name: attendu(cas, 'nom') })).toBeVisible();
    // Le NAM se montre masqué; le geste qui l'affiche en entier est consigné (US-570, maquette E06).
    await bouton(page, 'Afficher le NAM').click();
    for (const cle of ['nam', 'dossier', 'langue', 'personne', 'source']) {
      await expect(page.getByText(attendu(cas, cle), { exact: true }).first()).toBeVisible();
    }
    // Les allergies sont au bandeau de l'espace de l'usager, sur chaque onglet (US-569).
    await expect(page.getByRole('region', { name: 'Identité et consignes' })).toContainText(attendu(cas, 'allergies'));
    await verifierLEtat(page, cas, 'fiche synthèse');
  },
  'EF-3.2-2': async (page, cas) => {
    await bouton(page, 'Modifier la fiche').click();
    await verifierLEtat(page, cas, 'fiche en modification');
    await page.getByLabel('Municipalité').first().fill(valeur(cas, 'municipalite'));
    await bouton(page, 'Enregistrer la fiche').click();
    await expect(page.getByText(attendu(cas, 'enregistree')).first()).toBeVisible();
    await expect(page.getByText(new RegExp(echapper(attendu(cas, 'adresse'))))).toBeVisible();
    await verifierLEtat(page, cas, 'fiche enregistrée');
  },
  'EF-3.2-3': async (page, cas) => {
    await expect(bouton(page, 'Modifier la fiche')).toBeVisible();
    // Sans la consultation du dossier de santé, ni les allergies au bandeau ni l'onglet « Santé » (US-569).
    await expect(page.getByRole('region', { name: 'Identité et consignes' })).not.toContainText(attendu(cas, 'allergie'));
    await expect(page.getByRole('navigation', { name: 'Sections du dossier' })
      .getByRole('link', { name: attendu(cas, 'onglet'), exact: true })).toHaveCount(0);
    await verifierLEtat(page, cas, 'fiche sans santé');
  },

  'EF-3.2-5': async (page, cas) => {
    // Addenda no 1, réponse 15 (ADR-0172) : le milieu de vie au dossier, historisé, d'où la planification tire le lieu.
    const milieu = page.getByRole('region', { name: 'Milieu de vie' });
    await expect(milieu).toContainText(attendu(cas, 'domicile'));
    await expect(milieu).toContainText(attendu(cas, 'adresseDomicile'));
    await verifierLEtat(page, cas, 'milieu de vie au dossier');
    await bouton(milieu, 'Déclarer un milieu de vie').click();
    await bouton(milieu, 'Enregistrer le milieu de vie').click();
    await expect(milieu.getByRole('alert')).toHaveText(refus(cas));
    await verifierLEtat(page, cas, 'déclaration incomplète');
    await milieu.getByLabel('Type de milieu').selectOption({ label: valeur(cas, 'type') });
    await milieu.getByLabel('Ressource du répertoire des partenaires').selectOption({ label: valeur(cas, 'ressource') });
    await expect(milieu.getByLabel("Adresse où l'on intervient")).toHaveValue(attendu(cas, 'adresseRessource'));
    await milieu.getByLabel("Depuis le (premier jour où l'usager y vit)").fill(valeur(cas, 'depuis'));
    await verifierLEtat(page, cas, 'déclaration remplie');
    await bouton(milieu, 'Enregistrer le milieu de vie').click();
    await expect(messages(page)).toContainText(attendu(cas, 'declare'));
    const historique = milieu.getByRole('list', { name: 'Historique du milieu de vie' });
    await expect(historique.getByRole('listitem').first()).toContainText(attendu(cas, 'enVigueur'));
    await expect(historique.getByRole('listitem').first()).toContainText('En vigueur');
    await expect(historique.getByRole('listitem').last()).toContainText(attendu(cas, 'domicile'));
    await expect(historique.getByRole('listitem').last()).toContainText(/Du .+ au .+/);
    await verifierLEtat(page, cas, 'milieu de vie déclaré');
  },

  'EF-3.2-6': async (page, cas) => {
    // Addenda no 1, réponse 40 (ADR-0176) : une réaction observée au suivi de la médication est versée à la fiche.
    const carte = page.getByRole('region', { name: 'Médication en SAD : administrations et suivi infirmier' });
    await bouton(carte, 'Consigner un suivi').click();
    await carte.getByLabel('Adhésion observée à la prise').selectOption({ label: valeur(cas, 'adhesion') });
    await verifierLEtat(page, cas, 'suivi en saisie');
    await bouton(carte, 'Enregistrer').click();
    await expect(page.getByText(refus(cas)).first()).toBeVisible();
    await verifierLEtat(page, cas, 'écart sans intervention refusé');
    await carte.getByLabel('Réaction ou allergie observée').fill(valeur(cas, 'reaction'));
    await carte.getByLabel('Intervention qui en découle').fill(valeur(cas, 'intervention'));
    await carte.getByLabel('Verser la réaction au volet allergique').check();
    await carte.getByLabel('Substance en cause').fill(valeur(cas, 'substance'));
    await carte.getByLabel('Catégorie', { exact: true }).selectOption({ label: valeur(cas, 'categorie') });
    await carte.getByLabel('Criticité', { exact: true }).selectOption({ label: valeur(cas, 'criticite') });
    await carte.getByLabel('Ouvrir une tâche de suivi').check();
    await carte.getByLabel('Ce qu’il faut faire').fill(valeur(cas, 'suite'));
    await carte.getByLabel('Échéance').fill(valeur(cas, 'echeance'));
    await verifierLEtat(page, cas, 'suivi rempli, réaction versée et tâche');
    await bouton(carte, 'Enregistrer').click();
    await expect(messages(page)).toContainText(attendu(cas, 'consigne'));
    const suivis = carte.getByRole('list', { name: 'Suivi infirmier de la médication' });
    await expect(suivis.getByRole('listitem').first()).toContainText(attendu(cas, 'ecart'));
    await expect(suivis.getByRole('listitem').first()).toContainText(attendu(cas, 'versee'));
    await expect(suivis.getByRole('listitem').first()).toContainText(attendu(cas, 'tache'));
    await verifierLEtat(page, cas, 'suivi consigné');
  },

  'EF-3.2-7': async (page, cas) => {
    // Addenda no 1, réponse 13 (ADR-0177) : les évaluations du RSIPA versées, lues à la fiche avec leur provenance.
    const carte = page.getByRole('region', { name: attendu(cas, 'carte') });
    const plusRecente = carte.getByRole('listitem').first();
    await expect(plusRecente).toContainText(attendu(cas, 'profil'));
    await expect(plusRecente).toContainText(attendu(cas, 'plusRecente'));
    await expect(plusRecente).toContainText(attendu(cas, 'provenance'));
    await expect(carte.getByRole('button')).toHaveCount(0);
    await expect(carte.getByRole('textbox')).toHaveCount(0);
    await verifierLEtat(page, cas, 'évaluations du RSIPA à la fiche');
  },

  'EF-3.2-8': async (page, cas) => {
    // US-642, US-644 (ADR-0244) : l'invitation remise à l'écran — code et code QR montrés une seule fois —, puis révoquée.
    const carte = page.getByRole('region', { name: valeur(cas, 'region') });
    const annonce = carte.getByRole('status').first();
    await expect(carte).toContainText(attendu(cas, 'aucune'));
    await verifierLEtat(page, cas, 'aucune invitation');
    await bouton(carte, 'Inviter au portail').click();
    await expect(carte.getByRole('form', { name: valeur(cas, 'formulaire') })).toBeVisible();
    await verifierLEtat(page, cas, 'choix de la remise ouvert');
    await bouton(carte, "Émettre l'invitation").click();
    await expect(annonce).toHaveText(attendu(cas, 'emise'));
    await expect(carte.locator('[data-code]')).toHaveText(attendu(cas, 'code'));
    await expect(carte.getByRole('img', { name: attendu(cas, 'qr') })).toBeVisible();
    await expect(carte).toContainText(attendu(cas, 'active'));
    await expect(bouton(carte, 'Inviter au portail')).toHaveCount(0);
    for (const largeur of valeur(cas, 'largeurs').split(',').map(Number)) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierLEtat(page, cas, `code et code QR à ${largeur} px`);
    }
    await bouton(carte, "J'ai remis l'invitation").click();
    await expect(annonce).toHaveText(attendu(cas, 'retire'));
    await expect(page.getByText(attendu(cas, 'code'))).toHaveCount(0);
    await expect(page.locator('img[data-qr]')).toHaveCount(0);
    await bouton(carte, "Révoquer l'invitation").click();
    await expect(carte).toContainText(attendu(cas, 'question'));
    await verifierLEtat(page, cas, 'révocation à confirmer');
    await bouton(carte, 'Oui, révoquer').click();
    await expect(annonce).toHaveText(attendu(cas, 'revoquee'));
    await expect(carte.locator('.ts-badge').first()).toHaveText(attendu(cas, 'etatRevoquee'));
    await expect(bouton(carte, 'Inviter au portail')).toBeVisible();
    await verifierLEtat(page, cas, 'invitation révoquée');
  },

  'EF-3.2-9': async (page, cas) => {
    // US-642 (ADR-0244) : proches aidants liés par le consentement de l'usager, invités, déliés; nombre illimité.
    const carte = page.getByRole('region', { name: valeur(cas, 'region') });
    const annonce = carte.getByRole('status').first();
    const liste = carte.getByRole('list', { name: 'Proches aidants liés' });
    await expect(liste).toContainText(attendu(cas, 'deja'));
    await bouton(carte, 'Lier un proche déjà inscrit').click();
    await bouton(carte, 'Lier ce proche').click();
    await expect(carte.getByRole('alert')).toHaveText(refus(cas));
    await verifierLEtat(page, cas, 'liaison sans proche choisi');
    await carte.getByRole('combobox', { name: 'Proche aidant' }).pressSequentially(valeur(cas, 'saisie'));
    await carte.getByRole('option', { name: new RegExp(valeur(cas, 'proche')) }).click();
    await verifierLEtat(page, cas, 'proche choisi');
    await bouton(carte, 'Lier ce proche').click();
    await expect(annonce).toHaveText(attendu(cas, 'lie'));
    await expect(liste.getByRole('listitem').last()).toContainText(attendu(cas, 'portee'));
    await bouton(carte, 'Inviter un nouveau proche').click();
    await carte.getByLabel('Nom du proche').fill(valeur(cas, 'nouveau'));
    await verifierLEtat(page, cas, 'invitation de proche remplie');
    await bouton(carte, "Émettre l'invitation").click();
    await expect(carte).toContainText(attendu(cas, 'pourNouveau'));
    await expect(carte.locator('[data-code]')).toHaveText(attendu(cas, 'code'));
    await expect(carte.getByRole('list', { name: 'Invitations des proches' })).toContainText(valeur(cas, 'nouveau'));
    await bouton(carte, "J'ai remis l'invitation").click();
    await bouton(carte, `Délier ${attendu(cas, 'deja')}`).click();
    await verifierLEtat(page, cas, 'déliaison à confirmer');
    await bouton(carte, 'Oui, délier').click();
    await expect(annonce).toHaveText(attendu(cas, 'delie'));
    await expect(liste).not.toContainText(attendu(cas, 'deja'));
    for (const largeur of valeur(cas, 'largeurs').split(',').map(Number)) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierLEtat(page, cas, `proches à ${largeur} px`);
    }
  },

  'EF-3.2-10': async (page, cas) => {
    // US-644 (ADR-0244) : la remise à distance part aux coordonnées de la fiche, le code jamais par le canal du lien.
    const carte = page.getByRole('region', { name: valeur(cas, 'region') });
    const annonce = carte.getByRole('status').first();
    await bouton(carte, 'Inviter au portail').click();
    await carte.getByRole('radio', { name: valeur(cas, 'lienTexto'), exact: true }).check();
    await bouton(carte, "Émettre l'invitation").click();
    await expect(messages(page)).toContainText(refus(cas));
    await expect(carte.locator('[data-code]')).toHaveCount(0);
    await verifierLEtat(page, cas, 'texto refusé, formulaire gardé');
    await carte.getByRole('radio', { name: valeur(cas, 'lienCourriel'), exact: true }).check();
    await expect(carte).toContainText(attendu(cas, 'aideCode'));
    await carte.getByRole('radio', { name: valeur(cas, 'codeLettre'), exact: true }).check();
    await carte.getByRole('radio', { name: valeur(cas, 'langue'), exact: true }).check();
    await verifierLEtat(page, cas, 'lien par courriel, code par lettre');
    await bouton(carte, "Émettre l'invitation").click();
    await expect(carte.locator('[data-envoye="lien"]')).toHaveText(attendu(cas, 'envoye'));
    await expect(carte).toContainText(attendu(cas, 'consigne'));
    await expect(carte.locator('[data-code]')).toHaveText(attendu(cas, 'code'));
    await expect(carte.locator('img[data-qr]')).toHaveCount(0);
    for (const largeur of valeur(cas, 'largeurs').split(',').map(Number)) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierLEtat(page, cas, `lien parti, code à remettre à ${largeur} px`);
    }
    await verifierLaLettreImprimee(page, cas);
    await bouton(carte, "J'ai remis l'invitation").click();
    await expect(annonce).toHaveText(attendu(cas, 'retire'));
    await expect(page.locator('[data-lettre]')).toHaveCount(0);
  },

  // 3.3 — Recherche
  'EF-3.3-1': async (page, cas) => {
    await ouvrirLaRechercheDetaillee(page, cas);
    await bouton(page, 'Rechercher').click();
    await expect(page.getByText(refus(cas))).toBeVisible();
    await verifierLEtat(page, cas, 'aucun critère');
  },
  'EF-3.3-2': async (page, cas) => {
    await ouvrirLaRechercheDetaillee(page, cas);
    await page.getByLabel('Numéro de dossier').fill(valeur(cas, 'dossier'));
    await page.getByLabel('Adresse', { exact: true }).fill(valeur(cas, 'adresse'));
    await bouton(page, 'Rechercher').click();
    await expect(page.getByText(attendu(cas, 'trouve'))).toBeVisible();
    await verifierLEtat(page, cas, 'résultats');
    await page.getByRole('list', { name: 'Usagers trouvés' }).getByRole('link', { name: attendu(cas, 'usager') }).click();
    await expect(page).toHaveURL(new RegExp(`${echapper(attendu(cas, 'fiche'))}$`));
  },
  'EF-3.3-3': async (page, cas) => {
    await ouvrirLaRechercheDetaillee(page, cas);
    await page.getByLabel('Nom', { exact: true }).fill(valeur(cas, 'nom'));
    await bouton(page, 'Rechercher').click();
    await expect(page.getByText(attendu(cas, 'aucun'))).toBeVisible();
    await verifierLEtat(page, cas, 'aucun résultat');
  },

  // 3.4 — Historique
  'EF-3.4-1': async (page, cas) => {
    await expect(page.getByRole('heading', { name: new RegExp(attendu(cas, 'version')) })).toBeVisible();
    await expect(page.getByText(attendu(cas, 'auteur'))).toBeVisible();
    await expect(page.getByRole('columnheader', { name: 'Avant' })).toBeVisible();
    await expect(page.getByRole('columnheader', { name: 'Après' })).toBeVisible();
    await expect(page.getByRole('cell', { name: attendu(cas, 'valeur') })).toBeVisible();
    await verifierLEtat(page, cas, 'historique de la fiche');
  },
  'EF-3.4-2': async (page, cas) => {
    await modifierLaMunicipalite(page, cas);
    await fermerLesMessages(page);
    await page.getByRole('link', { name: 'Historique de la fiche' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(attendu(cas, 'version')) })).toBeVisible();
    await expect(page.getByRole('cell', { name: attendu(cas, 'adresse') })).toBeVisible();
    await verifierLEtat(page, cas, 'nouvelle version');
  },
  'EF-3.4-3': async (page, cas) => {
    const liste = page.getByRole('list', { name: 'Modifications du dossier' });
    // Titrées au niveau 3, sous le titre de l'onglet « Historique » de l'espace de l'usager (US-569).
    await expect(liste.getByRole('heading', { level: 3 })).toHaveText(attendus(cas, 'rubriques'));
    await expect(liste).toContainText(attendu(cas, 'modification'));
    await expect(liste).toContainText(attendu(cas, 'auteur'));
    await verifierLEtat(page, cas, 'historique du dossier');
  },

  // 3.5 — Consignes de sécurité
  'EF-3.5-1': async (page, cas) => {
    const bandeau = page.getByRole('region', { name: /consignes de sécurité en vigueur/ });
    await expect(bandeau).toContainText(attendu(cas, 'consigne'));
    await expect(bandeau).toContainText(attendu(cas, 'autre'));
    await verifierLEtat(page, cas, 'bandeau de la fiche');
    await page.goto(attendu(cas, 'sante'));
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ })).toContainText(attendu(cas, 'consigne'));
    await verifierLEtat(page, cas, 'bandeau du dossier de santé');
  },
  'EF-3.5-2': async (page, cas) => {
    await bouton(page, 'Ajouter une consigne').click();
    await page.getByLabel('Catégorie').selectOption({ label: valeur(cas, 'categorie') });
    await page.getByLabel('Consigne', { exact: true }).fill(valeur(cas, 'consigne'));
    await verifierLEtat(page, cas, 'consigne en saisie');
    await bouton(page, 'Enregistrer la consigne').click();
    await expect(page.getByText(attendu(cas, 'enregistree')).first()).toBeVisible();
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ })).toContainText(valeur(cas, 'consigne'));
    await verifierLEtat(page, cas, 'consigne ajoutée');
  },
  'EF-3.5-3': async (page, cas) => {
    await page.getByRole('button', { name: new RegExp(`Retirer la consigne « ${valeur(cas, 'consigne')}`) }).click();
    await page.getByLabel('Motif du retrait').fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'retrait en saisie');
    await bouton(page, 'Confirmer le retrait').click();
    await expect(page.getByText(attendu(cas, 'retiree')).first()).toBeVisible();
    await expect(page.getByText(new RegExp(attendu(cas, 'trace')))).toBeVisible();
    // Le bandeau ne garde que les consignes en vigueur : sans autre consigne, il disparaît tout entier.
    await expect(page.getByRole('region', { name: /consignes de sécurité en vigueur/ })
      .filter({ hasText: valeur(cas, 'consigne') })).toHaveCount(0);
    await verifierLEtat(page, cas, 'consigne retirée');
  },
  'EF-3.5-4': async (page, cas) => {
    await expect(bouton(page, 'Modifier la fiche')).toBeVisible();
    await expect(bouton(page, refus(cas))).toHaveCount(0);
    await verifierLEtat(page, cas, 'fiche sans consigne à donner');
  },

  // 3.6 — Chronologie
  'EF-3.6-1': async (page, cas) => {
    await expect(elementsDeLaChronologie(page)).toHaveText(attendus(cas, 'elements'));
    await expect(page.getByRole('list', { name: 'Signalements' }).first()).toContainText(attendu(cas, 'signalement'));
    await verifierLEtat(page, cas, 'chronologie');
    const details = bouton(page, `Détails — ${attendu(cas, 'deplie')}`);
    await details.click();
    await expect(details).toHaveAttribute('aria-expanded', 'true');
    await expect(page.getByRole('list', { name: 'Compléments' })).toContainText(attendu(cas, 'complement'));
    await verifierLEtat(page, cas, 'élément déplié');
  },
  'EF-3.6-2': async (page, cas) => {
    await ouvrirLesFiltres(page, cas);
    await page.getByRole('checkbox', { name: valeur(cas, 'rubrique') }).check();
    await bouton(page, 'Appliquer les filtres').click();
    await expect(elementsDeLaChronologie(page)).toHaveText(attendus(cas, 'elements'));
    await verifierLEtat(page, cas, 'filtrée par rubrique');
    await bouton(page, 'Effacer les filtres').click();
    await page.getByLabel('Texte cherché').fill(valeur(cas, 'texte'));
    await bouton(page, 'Appliquer les filtres').click();
    await expect(page.getByText(attendu(cas, 'vide'))).toBeVisible();
    await verifierLEtat(page, cas, 'aucun élément');
  },
  'EF-3.6-3': async (page, cas) => {
    await ouvrirLesFiltres(page, cas);
    await page.getByLabel('Acte réalisé').selectOption({ label: valeur(cas, 'acte') });
    await bouton(page, 'Appliquer les filtres').click();
    await expect(elementsDeLaChronologie(page)).toHaveText(attendus(cas, 'parActe'));
    await bouton(page, `Détails — ${attendus(cas, 'parActe')[0]}`).click();
    await expect(page.getByRole('list', { name: 'Éléments de la chronologie' })).toContainText(attendu(cas, 'actes'));
    await verifierLEtat(page, cas, 'filtrée par acte');
    await page.getByLabel('Acte réalisé').selectOption({ label: 'Tous les actes' });
    await page.locator('select[name="service"]').selectOption({ label: valeur(cas, 'service') });
    await bouton(page, 'Appliquer les filtres').click();
    await expect(elementsDeLaChronologie(page)).toHaveText(attendus(cas, 'parService'));
    await verifierLEtat(page, cas, 'filtrée par service');
  },
  'EF-3.6-4': async (page, cas) => {
    await ouvrirLesFiltres(page, cas);
    await page.getByLabel('Du (jour compris)').fill(valeur(cas, 'du'));
    await page.getByLabel('Au (jour compris)').fill(valeur(cas, 'au'));
    await bouton(page, 'Appliquer les filtres').click();
    await expect(page.getByLabel(refus(cas))).toHaveAttribute('aria-invalid', 'true');
    await verifierLEtat(page, cas, 'période inversée');
  },

  // 3.7 — Pièces jointes
  'EF-3.7-1': async (page, cas) => {
    await expect(sectionDesPieces(page)).toContainText(attendu(cas, 'vide'));
    await verifierLEtat(page, cas, 'aucune pièce');
    await joindre(page, cas, { name: valeur(cas, 'fichier'), mimeType: 'image/jpeg', buffer: JPEG });
    await expect(page.getByText(refus(cas))).toBeVisible();
    await expect(sectionDesPieces(page)).toContainText(attendu(cas, 'vide'));
    await verifierLEtat(page, cas, 'format refusé');
  },
  'EF-3.7-2': async (page, cas) => {
    await joindre(page, cas, pdf(cas));
    const liste = sectionDesPieces(page).getByRole('list', { name: 'Pièces jointes au dossier' });
    await expect(liste).toContainText(valeur(cas, 'titre'));
    await expect(liste).toContainText(valeur(cas, 'fichier'));
    await verifierLEtat(page, cas, 'pièce jointe');
    const telechargement = page.waitForEvent('download');
    await liste.getByRole('button', { name: /^Télécharger/ }).click();
    expect((await telechargement).suggestedFilename()).toBe(valeur(cas, 'fichier'));
  },
  'EF-3.7-3': async (page, cas) => {
    await joindre(page, cas, pdf(cas));
    const liste = sectionDesPieces(page).getByRole('list', { name: 'Pièces jointes au dossier' });
    await expect(liste).toContainText(valeur(cas, 'titre'));
    await fermerLesMessages(page);
    await liste.getByRole('button', { name: /^Retirer/ }).click();
    await liste.getByLabel('Motif du retrait').fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'retrait en saisie');
    await bouton(liste, 'Retirer la pièce').click();
    await expect(liste).toContainText(attendu(cas, 'retiree'));
    await expect(liste.getByRole('button', { name: /^Télécharger/ })).toHaveCount(0);
    await verifierLEtat(page, cas, 'pièce retirée');
  },
  'EF-3.7-4': async (page, cas) => {
    await expect(sectionDesPieces(page)).toContainText(attendu(cas, 'vide'));
    await expect(bouton(sectionDesPieces(page), refus(cas))).toHaveCount(0);
    await verifierLEtat(page, cas, 'pièces en lecture');
  },

  'EF-3.7-5': async (page, cas) => {
    const section = sectionDesPieces(page);
    await expect(section).toContainText(attendu(cas, 'annonce'));
    const liste = section.getByRole('list', { name: 'Pièces jointes au dossier' });
    const joindreUnPdf = async (titre: string, nom: string, contenu: string) => {
      await section.getByLabel('Type de pièce').selectOption({ label: valeur(cas, 'type') });
      await section.getByLabel('Titre de la pièce').fill(titre);
      await section.getByLabel('Fichier à joindre').setInputFiles({ name: nom, mimeType: 'application/pdf',
        buffer: Buffer.from(`%PDF-1.7\n${contenu}`, 'utf8') });
      await bouton(section, 'Joindre au dossier').click();
    };
    await joindreUnPdf(valeur(cas, 'titreSain'), 'compte-rendu.pdf', 'Compte rendu de visite');
    await expect(liste).toContainText(attendu(cas, 'sain'));
    await verifierLEtat(page, cas, 'pièce saine');
    await joindreUnPdf('Pièce suspecte', 'suspect.pdf', MARQUE_DE_MENACE);
    await expect(page.getByText(refus(cas)).first()).toBeVisible();
    await verifierLAccessibilite(page, `${cas.id} — fichier infecté refusé`);
    await fermerLesMessages(page);
    await expect(liste.getByRole('listitem')).toHaveCount(1);
    await joindreUnPdf(valeur(cas, 'titreNonAnalyse'), `${PREFIXE_NON_ANALYSE}.pdf`, 'Compte rendu');
    const nonAnalysee = liste.getByRole('listitem').filter({ hasText: valeur(cas, 'titreNonAnalyse') });
    await expect(nonAnalysee).toContainText(attendu(cas, 'nonAnalyse'));
    await verifierLEtat(page, cas, 'pièce non analysée');
  },

  // 3.8 — Export
  'EF-3.8-1': exporter,
  'EF-3.8-2': exporter,
  'EF-3.8-3': async (page, cas) => {
    await bouton(page, 'Exporter le dossier').click();
    const alerte = page.getByRole('alert').filter({ hasText: attendu(cas, 'echec') });
    await expect(alerte).toContainText(refus(cas));
    await expect(alerte).toContainText(attendu(cas, 'consigne'));
    await verifierLAccessibilite(page, `${cas.id} — refus, notification ouverte`);
    await verifierLEtat(page, cas, 'refus en clair');
  },
  'EF-3.8-4': async (page, cas) => {
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(bouton(page, refus(cas))).toHaveCount(0);
    await verifierLEtat(page, cas, 'documents sans export');
  },

  'EF-3.8-5': async (page, cas) => {
    await page.goto(cas.chemin);
    const reglages = page.getByRole('region', { name: 'Réglages d’archivage' });
    await expect(reglages).toContainText(attendu(cas, 'nonDeclare'));
    await expect(reglages).toContainText(attendu(cas, 'refuse'));
    await verifierLEtat(page, cas, 'réglages d’archivage non déclarés');
    await bouton(page, 'Consigner une nouvelle version pour Dossier de l’usager').click();
    await page.getByRole('radio', { name: 'Durée en mois' }).check();
    await page.getByLabel('Nombre de mois (1 à 1200)').fill(valeur(cas, 'mois'));
    await page.getByLabel('Point de départ').selectOption({ label: valeur(cas, 'depart') });
    await page.getByLabel('À l’échéance').selectOption({ label: valeur(cas, 'echeance') });
    await page.getByLabel('Référence de l’approbation du calendrier').fill(valeur(cas, 'reference'));
    await bouton(page, 'Consigner la version').click();
    await expect(page.getByText(new RegExp(refus(cas))).first()).toBeVisible();
    await verifierLAccessibilite(page, `${cas.id} — règle « archiver » refusée`);
  },

  // 4.1 — Champ d'exercice
  'EF-4.1-1': async (page, cas) => {
    await expect(page.getByRole('heading', { name: 'Règles de consignation', level: 1 })).toBeVisible();
    await page.getByLabel("Type d'information").selectOption(valeur(cas, 'type'));
    await page.locator('#reference-de-la-regle').selectOption({ label: valeur(cas, 'inconnu') });
    await page.getByRole('checkbox', { name: valeur(cas, 'champ') }).check();
    await verifierLEtat(page, cas, 'règle en saisie');
    await bouton(page, 'Enregistrer la règle').click();
    await expect(page.locator('.formulaire [role="alert"]')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'règle refusée');
    await page.locator('#reference-de-la-regle').selectOption({ label: valeur(cas, 'connu') });
    await bouton(page, 'Enregistrer la règle').click();
    await expect(page.getByRole('list', { name: 'Règles définies' })).toContainText(valeur(cas, 'connu'));
    await verifierLEtat(page, cas, 'règle enregistrée');
  },
  'EF-4.1-2': async (page, cas) => {
    const nature = blocDesNotes(page).getByRole('combobox', { name: /^Nature/ });
    await expect(nature.locator('option')).toHaveText(attendus(cas, 'types'));
    await verifierLEtat(page, cas, 'types permis');
  },
  'EF-4.1-3': async (page, cas) => {
    await expect(page.getByText(refus(cas))).toBeVisible();
    await verifierLEtat(page, cas, 'aucun type permis');
  },

  'EF-4.1-5': async (page, cas) => {
    // Les volets de l'onglet « Santé » sont des sections l'une sous l'autre, que des liens d'ancrage désignent (US-571).
    await expect(voletDuDossier(page, 'Problèmes de santé').getByText(attendu(cas, 'probleme')).first()).toBeVisible();
    await expect(bouton(page, 'Consigner un problème')).toHaveCount(0);
    await verifierLEtat(page, cas, 'problèmes en lecture seule');
    await page.getByRole('main').getByRole('link', { name: 'Allergies', exact: true }).click();
    await expect(bouton(voletDuDossier(page, 'Allergies et intolérances'), 'Consigner une allergie')).toBeVisible();
    await verifierLEtat(page, cas, 'allergies permises');
    await page.getByRole('main').getByRole('link', { name: 'Profil médicamenteux', exact: true }).click();
    await expect(voletDuDossier(page, 'Profil médicamenteux').getByText(attendu(cas, 'medicament')).first()).toBeVisible();
    await expect(bouton(page, 'Consigner un médicament')).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Arrêter/ })).toHaveCount(0);
    await verifierLEtat(page, cas, 'médication en lecture seule');
  },
  'EF-4.1-6': async (page, cas) => {
    // Addenda no 1, réponse 40 (ADR-0176) : l'administration consignée, acte délégué, sans circuit pharmaceutique.
    const carte = page.getByRole('region', { name: 'Médication en SAD : administrations et suivi infirmier' });
    const administrations = carte.getByRole('list', { name: 'Administrations' });
    await expect(administrations.getByRole('listitem').first()).toContainText(attendu(cas, 'prevue'));
    await expect(administrations.getByRole('listitem').first()).toContainText(attendu(cas, 'aFaire'));
    await expect(carte).toContainText(attendu(cas, 'horsCircuit'));
    await verifierLEtat(page, cas, 'médication en SAD');
    await bouton(carte, /^Documenter la prise prévue/).click();
    await carte.getByLabel('Dose', { exact: true }).fill('');
    await bouton(carte, 'Enregistrer').click();
    await expect(carte.getByRole('alert')).toHaveText(refus(cas));
    await verifierLEtat(page, cas, 'prise à documenter, incomplète');
    await carte.getByLabel('Dose', { exact: true }).fill(valeur(cas, 'dose'));
    await bouton(carte, 'Enregistrer').click();
    await expect(messages(page)).toContainText(attendu(cas, 'consignee'));
    await expect(administrations.getByRole('listitem').last()).toContainText(attendu(cas, 'documentee'));
    await verifierLEtat(page, cas, 'prise documentée');
    await bouton(carte, /^Corriger l'administration de/).first().click();
    await carte.getByLabel("Issue de l'administration").selectOption({ label: 'Non donnée' });
    await carte.getByLabel('Motif de non-administration').fill(valeur(cas, 'motif'));
    await carte.getByLabel("Motif de l'addendum").fill(valeur(cas, 'correction'));
    await verifierLEtat(page, cas, 'addendum en saisie');
    await bouton(carte, 'Enregistrer').click();
    await expect(administrations).toContainText(attendu(cas, 'corrigee'));
    await expect(administrations).toContainText(attendu(cas, 'addendum'));
    await verifierLEtat(page, cas, 'administration corrigée par addendum');
  },

  // 4.2 — Plans
  'EF-4.2-1': async (page, cas) => {
    await verifierLEtat(page, cas, 'recherche');
    await lireLePti(page);
    await expect(page.getByText(attendu(cas, 'profession'))).toBeVisible();
    await expect(page.getByText(attendu(cas, 'enVigueur')).first()).toBeVisible();
    await expect(page.getByText(attendu(cas, 'remplacee'))).toBeVisible();
    await expect(page.getByText(new RegExp(attendu(cas, 'changements')))).toBeVisible();
    await verifierLEtat(page, cas, 'plan lu');
  },
  'EF-4.2-8': async (page, cas) => {
    // Addenda no 1, réponse 19 (ADR-0179) : le plan remis à l'usager, en PDF, sans espace usager.
    await lireLePti(page);
    const remise = page.getByRole('region', { name: attendu(cas, 'titre') });
    await expect(remise).toContainText(attendu(cas, 'version'));
    await remise.getByLabel('Langue du document').selectOption({ label: valeur(cas, 'langue') });
    await verifierLEtat(page, cas, 'remise préparée');
    const telechargement = page.waitForEvent('download');
    await bouton(remise, 'Produire le PDF à remettre').click();
    expect((await telechargement).suggestedFilename()).toBe(attendu(cas, 'fichier'));
    await expect(remise.getByRole('status')).toContainText(attendu(cas, 'produit'));
    await verifierLEtat(page, cas, 'plan produit');
  },
  'EF-4.2-2': async (page, cas) => {
    await bouton(page, 'Voir les plans de Boucher, Sophie').click();
    await bouton(page, 'Ouvrir un plan').click();
    await page.getByLabel('Type de plan').selectOption({ label: valeur(cas, 'pti') });
    await page.getByLabel('Titre du plan').fill(valeur(cas, 'titre'));
    await page.getByLabel('Problématique').fill(valeur(cas, 'problematique'));
    await page.getByLabel('Objectif', { exact: true }).fill(valeur(cas, 'objectif'));
    await page.getByLabel('Moyens et interventions').fill(valeur(cas, 'moyens'));
    await page.getByLabel('Ajouter : sorte de responsable').selectOption({ label: 'Partenaire (hors établissement)' });
    await page.getByLabel('Nom du partenaire').fill(valeur(cas, 'partenaire'));
    await bouton(page, 'Ajouter le responsable à l’élément 1').click();
    await verifierLEtat(page, cas, 'plan en saisie');
    await bouton(page, 'Enregistrer').click();
    await expect(page.getByText(new RegExp(refus(cas))).first()).toBeVisible();
    await verifierLEtat(page, cas, 'partenaire refusé');
    await page.getByLabel('Type de plan').selectOption({ label: valeur(cas, 'psi') });
    await bouton(page, 'Enregistrer').click();
    await expect(page.getByRole('heading', { name: valeur(cas, 'titre') })).toBeVisible();
    await expect(page.getByText(`Partenaire : ${valeur(cas, 'partenaire')}`)).toBeVisible();
    await expect(page.getByText(attendu(cas, 'version')).first()).toBeVisible();
    await verifierLEtat(page, cas, 'PSI enregistré');
  },
  'EF-4.2-3': async (page, cas) => {
    await reviserLePti(page, cas);
    await expect(page.getByText(new RegExp(attendu(cas, 'bilan')))).toBeVisible();
    await verifierLEtat(page, cas, 'version 3');
  },
  'EF-4.2-4': async (page, cas) => {
    await lireLePti(page);
    await expect(bouton(page, 'Ouvrir un plan')).toHaveCount(0);
    await expect(bouton(page, refus(cas))).toHaveCount(0);
    await verifierLEtat(page, cas, 'plan en lecture seule');
  },
  'EF-4.2-5': async (page, cas) => {
    await lireLePti(page);
    const demande = page.getByRole('link', { name: valeur(cas, 'demande') });
    await expect(demande).toBeVisible();
    await verifierLEtat(page, cas, 'plan nommant sa demande');
    await demande.click();
    await expect(page).toHaveURL(/\/demandes\/d0000001-0000-4000-8000-000000000001$/);
    await expect(page.getByText(attendu(cas, 'rubrique'))).toBeVisible();
    await verifierLEtat(page, cas, 'demande nommant son plan');
    await page.getByRole('link', { name: valeur(cas, 'planIssu') }).click();
    await expect(page.getByRole('heading', { name: 'PTI — soins de plaie' })).toBeVisible();
    await bouton(page, 'Ouvrir un plan').click();
    await page.getByLabel('Type de plan').selectOption({ label: 'Plan thérapeutique infirmier (PTI)' });
    await page.getByLabel('Titre du plan').fill(valeur(cas, 'titre'));
    await page.getByLabel('Demande de services d’origine (facultatif)').selectOption({ index: 1 });
    await page.getByLabel('Problématique').fill('Retour à domicile');
    await page.getByLabel('Objectif', { exact: true }).fill('Autonomie aux soins');
    await page.getByLabel('Moyens et interventions').fill('Enseignement');
    await verifierLEtat(page, cas, 'ouverture sur une demande');
    await bouton(page, 'Enregistrer').click();
    await expect(page.getByText(attendu(cas, 'ouvert')).first()).toBeVisible();
    await expect(page.getByRole('heading', { name: valeur(cas, 'titre') })).toBeVisible();
    await expect(page.getByRole('link', { name: valeur(cas, 'demande') })).toBeVisible();
    await verifierLEtat(page, cas, 'plan ouvert sur sa demande');
  },

  'EF-4.2-6': async (page, cas) => {
    const gabarits = page.getByRole('region', { name: 'Gabarits de plan' });
    await expect(gabarits).toContainText(attendu(cas, 'rienDeSeme'));
    await verifierLEtat(page, cas, 'aucun gabarit');
    await gabarits.getByLabel('Fichier de gabarit (JSON)').setInputFiles(resolve(process.cwd(), valeur(cas, 'fichier')));
    const apercu = gabarits.getByRole('region', { name: new RegExp(`^Aperçu : ${echapper(valeur(cas, 'gabarit'))}`) });
    for (const texte of attendus(cas, 'apercu')) {
      await expect(apercu).toContainText(texte);
    }
    await verifierLEtat(page, cas, 'aperçu avant import');
    await bouton(apercu, 'Importer cette version').click();
    await expect(gabarits.getByRole('list', { name: 'Versions importées' })).toContainText(attendu(cas, 'importee'));
    await gabarits.locator('#activation-type').selectOption({ label: valeur(cas, 'type') });
    await gabarits.locator('#activation-gabarit').selectOption({ index: 1 });
    await bouton(gabarits, 'Enregistrer').click();
    await expect(gabarits.getByRole('list', { name: 'Gabarit de chaque type de plan' })).toContainText(attendu(cas, 'active'));
    await verifierLEtat(page, cas, 'gabarit activé pour le type');
  },

  'EF-4.2-7': async (page, cas) => {
    await bouton(page, 'Voir les plans de Boucher, Sophie').click();
    await bouton(page, 'Ouvrir un plan').click();
    await page.getByLabel('Type de plan').selectOption({ label: valeur(cas, 'psi') });
    await page.getByLabel('Titre du plan').fill(valeur(cas, 'titre'));
    await page.getByLabel('Problématique').fill(valeur(cas, 'problematique'));
    await page.getByLabel('Objectif', { exact: true }).fill(valeur(cas, 'objectif'));
    await page.getByLabel('Moyens et interventions').fill(valeur(cas, 'moyens'));
    await page.getByLabel('Ajouter : sorte de responsable').selectOption({ label: 'Partenaire (hors établissement)' });
    await page.getByLabel('Nom du partenaire').fill(valeur(cas, 'responsable'));
    await bouton(page, 'Ajouter le responsable à l’élément 1').click();
    await bouton(page, 'Enregistrer').click();
    const carte = page.getByRole('region', { name: attendu(cas, 'carte') });
    await expect(carte).toContainText(attendu(cas, 'rienDOuvert'));
    await expect(carte).toContainText(attendu(cas, 'lectures'));
    await verifierLEtat(page, cas, 'aucun partenaire nommé');
    await carte.getByLabel('Partenaire du répertoire').selectOption({ label: valeur(cas, 'partenaire') });
    await carte.getByLabel('Rôle au plan').fill(valeur(cas, 'role'));
    await bouton(carte, 'Nommer au plan').click();
    await expect(carte).toContainText(attendu(cas, 'nomme'));
    await expect(carte).toContainText(attendu(cas, 'aucunAcces'));
    await verifierLEtat(page, cas, 'partenaire nommé, rien d’ouvert');
    await carte.getByLabel('Dernier jour de l’accès').fill(valeur(cas, 'fin'));
    await bouton(carte, 'Ouvrir en lecture seule').click();
    await expect(carte.getByText(attendu(cas, 'ouvert'), { exact: true })).toBeVisible();
    await verifierLEtat(page, cas, 'accès en lecture seule ouvert');
  },

  // 4.3 — Formulaires configurables
  'EF-4.3-1': async (page, cas) => {
    await ouvrirLeQuestionnaire(page, cas);
    await page.locator('[id$="-ajouter-section"]').click();
    await page.locator('[id$="-section-code-0"]').fill(valeur(cas, 'section'));
    await page.locator('[id$="-section-libelle-0"]').fill(valeur(cas, 'libelle'));
    await page.locator('[id$="-ajouter-validation"]').click();
    await page.locator('[id$="-validation-code-0"]').fill(valeur(cas, 'validation'));
    await page.locator('[id$="-validation-expression-0"]').fill(valeur(cas, 'expression'));
    await page.locator('[id$="-validation-message-0"]').fill(valeur(cas, 'message'));
    await verifierLEtat(page, cas, 'structure en édition');
    await page.locator('[id$="-enregistrer-structure"]').click();
    await expect(page.getByText(attendu(cas, 'enregistree')).first()).toBeVisible();
    await verifierLEtat(page, cas, 'structure enregistrée');
  },
  'EF-4.3-2': async (page, cas) => {
    const section = await ouvrirLeSuiviDesPlaies(page);
    await saisirLesPlaies(section, cas);
    await expect(section.getByText(attendu(cas, 'total'), { exact: true })).toBeVisible();
    await verifierLEtat(page, cas, 'calcul affiché');
    await bouton(section, 'Finaliser la fiche').click();
    await expect(section.getByRole('alert')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'validation croisée en erreur');
  },
  'EF-4.3-3': async (page, cas) => {
    const section = await ouvrirLeSuiviDesPlaies(page);
    await saisirLesPlaies(section, cas);
    await expect(section.getByLabel(attendu(cas, 'conditionnel'))).toHaveCount(0);
    await section.getByRole('checkbox', { name: valeur(cas, 'condition') }).check();
    await expect(section.getByLabel(attendu(cas, 'conditionnel'))).toBeVisible();
    await section.getByLabel(attendu(cas, 'conditionnel')).fill(valeur(cas, 'avis'));
    await verifierLEtat(page, cas, 'champ conditionnel affiché');
    await bouton(section, 'Finaliser la fiche').click();
    await expect(section.getByRole('status').first()).toContainText(attendu(cas, 'fiche'));
    await verifierLEtat(page, cas, 'fiche finalisée');
  },

  // 4.4 — Préremplissage
  'EF-4.4-1': async (page, cas) => {
    const section = await ouvrirLeSuiviDesPlaies(page);
    const naissance = section.getByLabel('Date de naissance (obligatoire)');
    await expect(naissance).toHaveValue(attendu(cas, 'naissance'));
    await expect(section.getByText(new RegExp(echapper(attendu(cas, 'provenance'))))).toBeVisible();
    await expect(naissance).toHaveAttribute('aria-describedby', /provenance/);
    await expect(section.locator('output').first()).toHaveText(attendu(cas, 'age'));
    await verifierLEtat(page, cas, 'saisie préremplie');
  },
  'EF-4.4-2': async (page, cas) => {
    const section = await ouvrirLeSuiviDesPlaies(page);
    await section.getByLabel('Siège de la plaie (obligatoire)').fill(valeur(cas, 'siege1'));
    await section.getByLabel('Surface (cm²)').fill(valeur(cas, 'surface1'));
    await bouton(section, 'Finaliser la fiche').click();
    const fiche = section.getByRole('listitem').filter({ hasText: attendu(cas, 'fiche') });
    await expect(fiche).toContainText(attendu(cas, 'provenance'));
    await verifierLEtat(page, cas, 'fiche relue avec sa provenance');
  },

  'EF-4.4-3': async (page, cas) => {
    // Addenda no 1, réponse 13 (ADR-0177) : l'export du RSIPA s'essaie à blanc, l'ambiguë se tranche, puis se verse.
    const fichier = page.getByLabel('Fichier à lire');
    await verifierLEtat(page, cas, 'écran ouvert');
    await fichier.setInputFiles({ name: valeur(cas, 'fichier'), mimeType: 'text/csv',
      buffer: Buffer.from(valeur(cas, 'vide'), 'utf8') });
    await bouton(page, 'Essayer à blanc').click();
    await expect(messages(page)).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'fichier refusé');
    await fichier.setInputFiles({ name: valeur(cas, 'fichier'), mimeType: 'text/csv',
      buffer: Buffer.from(valeur(cas, 'contenu'), 'utf8') });
    await bouton(page, 'Essayer à blanc').click();
    const compteRendu = page.getByRole('region', { name: `Compte rendu de « ${valeur(cas, 'fichier')} »` });
    await expect(compteRendu.getByRole('status')).toContainText(attendu(cas, 'bilan'));
    await expect(compteRendu).toContainText(attendu(cas, 'ambigue'));
    await expect(compteRendu).toContainText(attendu(cas, 'motif'));
    await verifierLEtat(page, cas, 'compte rendu de l’essai');
    await compteRendu.getByLabel(valeur(cas, 'decision')).selectOption(valeur(cas, 'usager'));
    await verifierLEtat(page, cas, 'ligne ambiguë tranchée');
    await bouton(compteRendu, 'Verser aux dossiers').click();
    await expect(compteRendu.getByRole('status')).toContainText(attendu(cas, 'versees'));
    await verifierLEtat(page, cas, 'évaluations versées');
  },
  'EF-4.4-4': async (page, cas) => {
    // Addenda no 1, réponse 13 (ADR-0177) : le format réel de l'export se décrit à l'écran, en versions.
    const format = page.getByRole('region', { name: 'Format du fichier' });
    await bouton(format, 'Décrire le format').click();
    await format.getByLabel('NAM', { exact: true }).fill('');
    await format.getByLabel('Identifiant source de l’usager').fill('');
    await format.getByLabel('Motif de la version').fill(valeur(cas, 'motif'));
    await bouton(format, 'Enregistrer la version').click();
    await expect(format.getByRole('alert')).toHaveText(refus(cas));
    await verifierLEtat(page, cas, 'format incomplet');
    await format.getByLabel('NAM', { exact: true }).fill(valeur(cas, 'nam'));
    await format.getByLabel('Séparateur').selectOption({ label: valeur(cas, 'separateur') });
    await verifierLEtat(page, cas, 'format rempli');
    await bouton(format, 'Enregistrer la version').click();
    await expect(messages(page)).toContainText(attendu(cas, 'enregistre'));
    await expect(format).toContainText(attendu(cas, 'enVigueur'));
    await verifierLEtat(page, cas, 'version enregistrée');
  },

  // 4.5 — Saisie progressive
  'EF-4.5-1': async (page, cas) => {
    const bloc = blocDesNotes(page);
    const texte = bloc.getByRole('textbox', { name: 'Ce qui a été fait' });
    const etat = bloc.locator('p.etat[role="status"]');
    await texte.fill(valeur(cas, 'texte'));
    await expect(etat).toContainText(attendu(cas, 'enregistre'));
    await expect(bloc.getByRole('region', { name: 'Mes brouillons' })).toContainText(valeur(cas, 'texte'));
    await verifierLEtat(page, cas, 'brouillon enregistré');
    await page.reload();
    await bloc.getByRole('button', { name: new RegExp(`Reprendre le brouillon « ${echapper(valeur(cas, 'texte'))} »`) }).click();
    await expect(texte).toHaveValue(valeur(cas, 'texte'));
    await expect(etat).toContainText(attendu(cas, 'repris'));
    await verifierLEtat(page, cas, 'brouillon repris');
  },
  'EF-4.5-2': async (page, cas) => {
    const texte = blocDesNotes(page).getByRole('textbox', { name: 'Ce qui a été fait' });
    await texte.fill(valeur(cas, 'texte'));
    await page.evaluate(() => {
      window.history.pushState({}, '', '/accueil');
      window.dispatchEvent(new PopStateEvent('popstate'));
    });
    const sortie = page.getByRole('dialog', { name: attendu(cas, 'dialogue') });
    await expect(sortie).toBeVisible();
    await verifierLEtat(page, cas, 'avertissement de sortie');
    await bouton(sortie, 'Rester sur la page').click();
    await expect(sortie).toBeHidden();
    await expect(texte).toHaveValue(valeur(cas, 'texte'));
    await verifierLEtat(page, cas, 'saisie gardée');
  },
  'EF-4.5-3': async (page, cas) => {
    const section = await ouvrirLeSuiviDesPlaies(page);
    await section.getByLabel('Siège de la plaie (obligatoire)').fill(valeur(cas, 'siege'));
    await expect(section.locator('.sauvegarde')).toContainText('Brouillon enregistré à', { timeout: 10_000 });
    await verifierLEtat(page, cas, 'brouillon de formulaire');
    await page.reload();
    const apres = formulairesCliniques(page);
    await expect(apres.getByRole('heading', { name: attendu(cas, 'enCours') })).toBeVisible();
    await verifierLEtat(page, cas, 'saisies en cours');
    await apres.getByRole('button', { name: /Reprendre la saisie/ }).click();
    await expect(apres.getByLabel('Siège de la plaie (obligatoire)')).toHaveValue(valeur(cas, 'siege'));
    await bouton(apres, 'Abandonner la saisie').click();
    await expect(apres.getByRole('status').first()).toContainText(attendu(cas, 'abandon'));
    await expect(apres.getByRole('heading', { name: attendu(cas, 'enCours') })).toHaveCount(0);
    await verifierLEtat(page, cas, 'saisie abandonnée');
  },

  // 4.6 — Notes tardives, addendas, corrections
  'EF-4.6-1': async (page, cas) => {
    const bloc = blocDesNotes(page);
    await expect(bloc.getByText(attendu(cas, 'tardive'))).toBeVisible();
    await expect(bloc).toContainText(attendu(cas, 'delai'));
    await expect(bloc.getByRole('list', { name: 'Addenda de la note' })).toContainText(attendu(cas, 'addendaExistant'));
    await verifierLEtat(page, cas, 'note tardive');
    const envoyes = await capterLesEcritures(page, '**/api/interventions/*/addenda',
      { identifiant: 'ad-2', message: 'Addenda consigné.' });
    await bloc.getByRole('button', { name: /Ajouter un addenda/ }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter un addenda' });
    await expect(bouton(dialogue, 'Ajouter l’addenda')).toBeDisabled();
    await verifierLEtat(page, cas, 'addenda sans texte');
    await dialogue.getByRole('textbox', { name: 'Texte de l’addenda' }).fill(valeur(cas, 'addenda'));
    await bouton(dialogue, 'Ajouter l’addenda').click();
    await expect(dialogue).toBeHidden();
    expect(envoyes).toEqual([{ texte: valeur(cas, 'addenda') }]);
    await verifierLEtat(page, cas, 'addenda consigné');
  },
  'EF-4.6-2': async (page, cas) => {
    const envoyes = await capterLesEcritures(page, '**/api/interventions/*/rectification',
      { identifiant: 'n-2', message: 'Rectification consignée.' });
    await blocDesNotes(page).getByRole('button', { name: /Rectifier/ }).first().click();
    const dialogue = page.getByRole('dialog', { name: 'Rectifier la note' });
    await expect(dialogue).toContainText(attendu(cas, 'original'));
    const motif = dialogue.getByRole('textbox', { name: /Motif de la rectification \(obligatoire\)/ });
    await expect(motif).toHaveAttribute('required', '');
    await dialogue.getByRole('textbox', { name: 'Texte rectifié' }).fill(valeur(cas, 'texte'));
    await expect(bouton(dialogue, 'Rectifier')).toBeDisabled();
    await verifierLEtat(page, cas, 'rectification sans motif');
    await motif.fill(valeur(cas, 'motif'));
    await bouton(dialogue, 'Rectifier').click();
    await expect(dialogue).toBeHidden();
    expect(envoyes).toEqual([{ resume: valeur(cas, 'texte'), motif: valeur(cas, 'motif') }]);
    await verifierLEtat(page, cas, 'rectification envoyée');
  },
  'EF-4.6-3': async (page, cas) => {
    const notes = blocDesNotes(page).getByRole('listitem');
    await expect(notes.filter({ hasText: attendu(cas, 'correction') })).toContainText(attendu(cas, 'motif'));
    await expect(notes.filter({ hasText: attendu(cas, 'original') })).toBeVisible();
    await expect(notes.filter({ hasText: attendu(cas, 'original') })).not.toContainText('Motif');
    await verifierLEtat(page, cas, 'originale et rectification');
  },

  // 4.7 — Correction : auteur, date, motif
  'EF-4.7-1': async (page, cas) => {
    const formulaires = formulairesCliniques(page);
    await remplirUneGrilleDeChute(page, cas.chemin.split('/').pop() ?? '');
    await page.reload();
    await formulaires.getByRole('button', { name: /Corriger la fiche Grille de risque de chute/ }).click();
    await expect(formulaires.getByText('Motif de la correction (obligatoire)')).toBeVisible();
    await verifierLEtat(page, cas, 'correction ouverte');
    await bouton(formulaires, 'Enregistrer la correction').click();
    await expect(page.getByText(refus(cas))).toBeAttached();
    await verifierLEtat(page, cas, 'correction sans motif');
    await formulaires.getByLabel(/Motif de la correction/).fill(valeur(cas, 'motif'));
    await bouton(formulaires, 'Enregistrer la correction').click();
    await expect(formulaires.getByText(attendu(cas, 'corrigee'))).toBeVisible();
    await expect(formulaires.getByText(/Corrige une fiche antérieure, qui demeure lisible. Motif :/)).toBeVisible();
    await verifierLEtat(page, cas, 'fiche corrigée, originale lisible');
  },
  'EF-4.7-2': async (page, cas) => {
    const notes = blocDesNotes(page).getByRole('listitem');
    await expect(notes.filter({ hasText: 'Correction motivée' })).toContainText(attendu(cas, 'motive'));
    await expect(notes.filter({ hasText: 'Correction ancienne' })).toContainText(attendu(cas, 'ancienne'));
    await verifierLEtat(page, cas, 'motif de chaque rectification');
  },
  'EF-4.7-3': async (page, cas) => {
    const envoyes = await capterLesEcritures(page, '**/api/interventions/*/rectification',
      { identifiant: 'n-2', message: 'Rectification consignée.' });
    await blocDesNotes(page).getByRole('button', { name: /Rectifier/ }).first().click();
    const dialogue = page.getByRole('dialog', { name: 'Rectifier la note' });
    await expect(dialogue.getByRole('textbox', { name: /Motif de la rectification \(facultatif\)/ }))
      .not.toHaveAttribute('required', '');
    await dialogue.getByRole('textbox', { name: 'Texte rectifié' }).fill(valeur(cas, 'texte'));
    await verifierLEtat(page, cas, 'rectification à motif facultatif');
    await bouton(dialogue, 'Rectifier').click();
    await expect(dialogue).toBeHidden();
    expect(envoyes).toEqual([{ resume: valeur(cas, 'texte'), motif: null }]);
  },

  // 4.8 — Signature
  'EF-4.8-1': async (page, cas) => {
    await lireLePti(page);
    await expect(panneauDeSignature(page)).toContainText('À signer');
    await verifierLEtat(page, cas, 'version à signer');
    await bouton(panneauDeSignature(page), 'Signer le document').click();
    await confirmerSonIdentite(page, cas);
    for (const cle of ['signe', 'signataire', 'empreinte']) {
      await expect(panneauDeSignature(page)).toContainText(attendu(cas, cle));
    }
    await verifierLEtat(page, cas, 'version signée');
  },
  'EF-4.8-2': async (page, cas) => {
    await verifierLEtat(page, cas, 'file des signatures');
    await bouton(page, valeur(cas, 'document')).click();
    await expect(panneauDeSignature(page)).toContainText('Signé — cosignature attendue');
    await bouton(panneauDeSignature(page), 'Cosigner').click();
    await confirmerSonIdentite(page, cas);
    await expect(panneauDeSignature(page)).toContainText(attendu(cas, 'cosigne'));
    await verifierLEtat(page, cas, 'document cosigné');
  },
  'EF-4.8-3': async (page, cas) => {
    await bouton(page, valeur(cas, 'document')).click();
    await bouton(panneauDeSignature(page), 'Refuser la cosignature').click();
    await verifierLEtat(page, cas, 'refus ouvert');
    await bouton(panneauDeSignature(page), 'Confirmer le refus').click();
    await expect(panneauDeSignature(page).getByRole('alert')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'refus sans motif');
    await panneauDeSignature(page).getByLabel('Motif du refus').fill(valeur(cas, 'motif'));
    await bouton(panneauDeSignature(page), 'Confirmer le refus').click();
    await confirmerSonIdentite(page, cas);
    await expect(panneauDeSignature(page)).toContainText(attendu(cas, 'refuse'));
    await expect(panneauDeSignature(page)).toContainText(`motif : ${valeur(cas, 'motif')}`);
    await verifierLEtat(page, cas, 'cosignature refusée');
  },
  'EF-4.8-4': async (page, cas) => {
    await page.getByLabel('Type de document').selectOption(valeur(cas, 'type'));
    await bouton(page, 'Ajouter une étape').click();
    await page.getByLabel('Nature de l’étape').selectOption(valeur(cas, 'nature'));
    await page.getByLabel('Rôle ou équipe').selectOption(valeur(cas, 'groupe'));
    await bouton(page, 'Publier la version').click();
    await expect(page.getByRole('alert')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'règle sans motif');
    await page.getByLabel('Motif du changement').fill(valeur(cas, 'motif'));
    await bouton(page, 'Publier la version').click();
    await expect(page.getByRole('list', { name: 'Versions de la règle — Fiche de formulaire clinique' }))
      .toContainText(attendu(cas, 'version'));
    await verifierLEtat(page, cas, 'règle publiée');
  },
  'EF-4.8-5': async (page, cas) => {
    await lireLePti(page);
    await bouton(page, valeur(cas, 'version')).click();
    await bouton(panneauDeSignature(page), 'Vérifier la signature').click();
    for (const cle of ['integre', 'sceau', 'horodatage', 'niveau']) {
      await expect(panneauDeSignature(page)).toContainText(attendu(cas, cle));
    }
    await verifierLEtat(page, cas, 'signature vérifiée');
  },

  'EF-4.8-6': async (page, cas) => {
    await page.goto(cas.chemin);
    await bouton(page, valeur(cas, 'usager')).click();
    await bouton(page, valeur(cas, 'plan')).click();
    const signature = page.getByRole('region', { name: 'Signature' });
    await expect(signature).toContainText(attendu(cas, 'exigence'));
    await verifierLEtat(page, cas, 'à signer dans VinaSign');
    await bouton(signature, 'Signer le document').click();
    const confirmation = page.getByRole('dialog', { name: 'Confirmez votre identité' });
    await confirmation.getByLabel('Mot de passe').fill(valeur(cas, 'motDePasse'));
    await bouton(confirmation, 'Confirmer').click();
    const fenetre = page.getByRole('dialog', { name: 'Signer avec VinaSign' });
    await expect(fenetre.locator('iframe')).toHaveAttribute('title', 'Signature du document dans VinaSign');
    await verifierLEtat(page, cas, 'fenêtre de VinaSign ouverte');
    await page.frameLocator('iframe[title="Signature du document dans VinaSign"]').getByRole('button', { name: 'Signer' }).click();
    await expect(fenetre).toBeHidden();
    await expect(signature).toContainText(attendu(cas, 'signe'));
    await bouton(signature, 'Vérifier la signature').click();
    await expect(signature).toContainText(attendu(cas, 'verification'));
    await verifierLEtat(page, cas, 'signature personnelle vérifiée');
  },
  'EF-4.8-8': async (page, cas) => {
    await page.reload();
    const voie = page.getByRole('combobox', { name: new RegExp(`^${echapper(valeur(cas, 'parametre'))} — en vigueur`) });
    await expect(page.getByRole('main')).toContainText(attendu(cas, 'enVigueur'));
    await expect(voie.locator('option')).toHaveText(attendus(cas, 'voies'));
    await verifierLEtat(page, cas, 'voies proposées sans VinaSign');
  },
  'EF-4.8-9': async (page, cas) => {
    await page.reload();
    const formulaire = page.locator('form').filter({ hasText: `${valeur(cas, 'parametre')} — en vigueur` });
    await formulaire.getByRole('combobox', { name: new RegExp(`^${echapper(valeur(cas, 'parametre'))} — en vigueur`) })
      .selectOption(valeur(cas, 'voie'));
    await bouton(formulaire, new RegExp(`^Fixer ${echapper(valeur(cas, 'parametre'))}$`)).click();
    await expect(page.getByText(attendu(cas, 'fixe'))).toBeVisible();
    await expect(page.getByRole('main')).toContainText(attendu(cas, 'enVigueur'));
    await expect(page.getByRole('main')).toContainText(attendu(cas, 'historique'));
    await verifierLEtat(page, cas, 'VinaSign retenu');
  },
  'EF-4.8-7': async (page, cas) => {
    await bouton(page, valeur(cas, 'document')).click();
    await expect(panneauDeSignature(page)).toContainText(attendu(cas, 'ouverte'));
    await verifierLEtat(page, cas, 'étape 1 ouverte');
    await bouton(panneauDeSignature(page), 'Cosigner').click();
    await confirmerSonIdentite(page, cas);
    await expect(panneauDeSignature(page)).toContainText(attendu(cas, 'faite'));
    await expect(panneauDeSignature(page)).toContainText(attendu(cas, 'suivante'));
    await verifierLEtat(page, cas, 'étape 2 ouverte');
  },

  // 4.9 — Outils selon profession et contexte
  'EF-4.9-1': async (page, cas) => {
    await bouton(page, 'Voir les plans de Boucher, Sophie').click();
    await bouton(page, 'Ouvrir un plan').click();
    const nonProposes = page.locator('.non-proposes');
    await expect(nonProposes).toContainText(attendu(cas, 'raison'));
    await expect(page.getByLabel('Type de plan').locator('option', { hasText: 'Plan d\'intervention (PI)' })).toHaveCount(0);
    await verifierLEtat(page, cas, 'types non proposés expliqués');
    await page.getByLabel("Contexte d'intervention (facultatif)").selectOption({ label: valeur(cas, 'contexte') });
    await expect(page.getByLabel('Type de plan').locator('option', { hasText: attendu(cas, 'propose') })).toHaveCount(1);
    await verifierLEtat(page, cas, 'contexte déclaré');
  },
  'EF-4.9-2': async (page, cas) => {
    const ciblage = page.getByRole('region', { name: 'Ciblage des types de plan' });
    await ciblage.getByLabel('Type de plan', { exact: true }).selectOption({ label: valeur(cas, 'type') });
    await ciblage.getByRole('checkbox', { name: valeur(cas, 'profession') }).check();
    await ciblage.getByRole('checkbox', { name: valeur(cas, 'contexte') }).check();
    await verifierLEtat(page, cas, 'ciblage en saisie');
    await bouton(ciblage, 'Enregistrer le ciblage').click();
    await expect(ciblage.getByRole('list', { name: 'Ciblage de chaque type de plan' })).toContainText(attendu(cas, 'cible'));
    await verifierLEtat(page, cas, 'ciblage enregistré');
    await refuserLeCiblageInconnu(page, refus(cas));
    await bouton(ciblage, 'Enregistrer le ciblage').click();
    await expect(ciblage.getByRole('alert')).toContainText(refus(cas));
    await verifierLEtat(page, cas, 'ciblage refusé');
  },
  'EF-4.9-3': async (page, cas) => {
    const bloc = blocDesNotes(page);
    const gabarit = bloc.getByRole('combobox', { name: 'Gabarit' });
    await expect(gabarit.locator('option')).toHaveText(attendus(cas, 'avant'));
    await verifierLEtat(page, cas, 'gabarits hors contexte');
    await bloc.getByRole('combobox', { name: "Contexte d'intervention" }).selectOption(valeur(cas, 'contexte'));
    await expect(gabarit.locator('option', { hasText: attendu(cas, 'gabarit') })).toHaveCount(1);
    await verifierLEtat(page, cas, 'gabarit du contexte proposé');
  },
  'EF-4.9-4': async (page, cas) => {
    const section = formulairesCliniques(page);
    const offerts = section.getByLabel('Formulaire à remplir').locator('option', { hasText: attendu(cas, 'formulaire') });
    await expect(offerts).toHaveCount(0);
    await verifierLEtat(page, cas, 'formulaire hors contexte');
    await section.getByLabel("Contexte d'intervention").selectOption(valeur(cas, 'contexte'));
    await expect(offerts).toHaveCount(1);
    await verifierLEtat(page, cas, 'formulaire du contexte proposé');
  },

  // 4.10 — Cycle de vie des outils
  'EF-4.10-1': async (page, cas) => {
    await ouvrirLeQuestionnaire(page, cas);
    await page.locator('[id$="-essayer"]').click();
    const essai = page.getByRole('region', { name: 'Essai en bac à sable' });
    await essai.getByLabel('Date de naissance (obligatoire)').fill(valeur(cas, 'naissance'));
    await verifierLEtat(page, cas, 'essai en saisie');
    await page.locator('[id$="-verifier"]').click();
    await expect(page.locator('[id$="-verdict"]')).toContainText(attendu(cas, 'verdict'));
    await expect(page.locator('[id$="-verdict"]')).toContainText(attendu(cas, 'calcul'));
    await verifierLEtat(page, cas, 'verdict du serveur');
  },
  'EF-4.10-2': async (page, cas) => {
    await ouvrirLeQuestionnaire(page, cas);
    const retrait = page.getByRole('region', { name: "Retrait daté d'une version" });
    await retrait.locator('[id$="-retrait-version"]').selectOption(valeur(cas, 'version'));
    await retrait.locator('[id$="-retrait-motif"]').fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'retrait en saisie');
    await retrait.locator('[id$="-retirer-version"]').click();
    await expect(page.getByText(new RegExp(attendu(cas, 'retiree'))).first()).toBeVisible();
    await expect(retrait).toContainText(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'version retirée');
  },
  'EF-4.10-3': async (page, cas) => {
    const section = page.getByRole('region', { name: "Gabarits de notes d'intervention" });
    await section.getByRole('textbox', { name: 'Code du gabarit' }).fill(valeur(cas, 'code'));
    await section.getByRole('textbox', { name: 'Libellé du gabarit' }).fill(valeur(cas, 'libelle'));
    await section.getByRole('textbox', { name: 'Texte de départ' }).fill(valeur(cas, 'texte'));
    await section.getByRole('checkbox').first().check();
    await verifierLEtat(page, cas, 'gabarit en définition');
    await bouton(section, 'Essayer sans publier').click();
    await expect(section.getByRole('region', { name: "Résultat de l'essai" })).toContainText(attendu(cas, 'essai'));
    await verifierLEtat(page, cas, 'gabarit essayé sans publication');
    await bouton(section, 'Publier le gabarit').click();
    const gabarit = section.getByRole('listitem').filter({ hasText: valeur(cas, 'libelle') });
    await expect(gabarit).toContainText(attendu(cas, 'version'));
    await fermerLesMessages(page);
    await bouton(section, `Retirer le gabarit ${valeur(cas, 'libelle')}`).click();
    const retrait = section.getByRole('region', { name: new RegExp(`^Retrait daté de « ${echapper(valeur(cas, 'libelle'))} »`) });
    await retrait.getByRole('textbox', { name: 'Motif (obligatoire)' }).fill(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'retrait de gabarit en saisie');
    await bouton(retrait, 'Confirmer le retrait').click();
    await expect(gabarit).toContainText(attendu(cas, 'retire'));
    await expect(gabarit).toContainText(valeur(cas, 'motif'));
    await verifierLEtat(page, cas, 'gabarit retiré');
  },

  // 4.11 — Évolution des plans
  'EF-4.11-1': async (page, cas) => {
    await lireLePti(page);
    await bouton(page, 'Lire la version 1').click();
    await expect(page.getByRole('heading', { name: new RegExp(attendu(cas, 'version')) })).toBeVisible();
    await verifierLEtat(page, cas, 'version antérieure');
  },
  'EF-4.11-2': async (page, cas) => {
    await lireLePti(page);
    const changements = await comparer(page, 'Version 1', 'Version 2');
    await expect(page.getByRole('heading', { name: 'De la version 1 à la version 2' })).toBeVisible();
    for (const cle of ['modifie', 'avantApres', 'ajoute']) {
      await expect(changements).toContainText(attendu(cas, cle));
    }
    await verifierLEtat(page, cas, 'comparaison');
  },
  'EF-4.11-3': async (page, cas) => {
    await reviserLePti(page, cas);
    const changements = await comparer(page, 'Version 2', 'Version 3');
    for (const cle of ['atteint', 'cesse', 'motif']) {
      await expect(changements).toContainText(attendu(cas, cle));
    }
    await verifierLEtat(page, cas, 'comparaison de la révision');
  },
};

/** Préparation propre à certains cas, avant l'ouverture de l'écran. */
const PREPARATIONS: Readonly<Record<string, (page: Page) => Promise<void>>> = {
  'EF-4.10-2': publierUneVersionDuQuestionnaire,
  'EF-3.1-5': recevoirDesFaitsDICLSC,
  'EF-3.1-6': interrogerLIndexPatient,
  'EF-3.8-5': archivageNonDeclare,
  'EF-4.8-6': signerDansVinaSign,
  'EF-3.1-7': fusionParRedirection,
  'EF-3.1-8': fusionEnVueRegroupee,
  'EF-4.8-8': voiesDeSignatureSansVinaSign,
  'EF-4.8-9': voiesDeSignatureAvecVinaSign,
};

// ——— Cohérence : la matrice, les cas écrits et les données disent la même chose. ———

test('sections 1 à 4 : chaque critère de la matrice a ses cas, au même statut, et chaque cas écrit a ses données', () => {
  const statuts = new Map<string, string>();
  for (const ligne of readFileSync(MATRICE, 'utf-8').split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const id = colonnes[1] ?? '';
    // La première ligne d'un critère fait foi : la matrice en reprend certains plus bas, dans ses récapitulatifs.
    if (/^[1-4]\.\d+$/.test(id) && !statuts.has(id)) {
      statuts.set(id, colonnes[4] ?? '');
    }
  }
  expect(CRITERES.map((critere) => critere.id).sort()).toEqual([...statuts.keys()].sort());
  for (const critere of CRITERES) {
    const symbole = Object.keys(SYMBOLES).find((cle) => (statuts.get(critere.id) ?? '').startsWith(cle));
    expect(symbole && SYMBOLES[symbole], `${critere.id} : statut de la matrice`).toBe(critere.statut);
    expect(critere.cas.length, `${critere.id} : au moins deux cas`).toBeGreaterThanOrEqual(2);
    if (critere.statut === 'partielle') {
      expect(critere.reste, `${critere.id} : partiel, ce qui reste est rappelé`).toBeTruthy();
    }
  }

  const ecrits = [...readFileSync(CAS_ECRITS, 'utf-8').matchAll(/^\| (EF-\d+\.\d+-\d+) \|/gm)].map((m) => m[1]);
  const pilotes = CRITERES.flatMap((critere) => critere.cas.map((cas) => cas.id));
  expect(pilotes.sort()).toEqual([...ecrits].sort());
  for (const cas of CRITERES.flatMap((critere) => critere.cas)) {
    const prevu = cas.nonApplicable !== undefined || cas.acces === 'refuse' || SCENARIOS[cas.id] !== undefined;
    expect(prevu, `${cas.id} : un scénario, un refus d'accès ou un motif de non-applicabilité`).toBe(true);
  }
});

// ——— Un describe par critère, un test par cas. ———

for (const critere of CRITERES) {
  const etat = critere.statut === 'partielle' ? `partiel — reste : ${critere.reste}` : 'conforme';
  test.describe(`Devis ${critere.id} — ${critere.titre} [${etat}]`, () => {
    for (const cas of critere.cas) {
      const titre = `${cas.id} — ${cas.titre} (${cas.compte})`;
      if (cas.nonApplicable !== undefined) {
        test(`${titre} — non applicable`, () => {
          test.skip(true, cas.nonApplicable);
        });
        continue;
      }
      test(titre, async ({ page }) => {
        test.slow();
        if (cas.acces === 'refuse') {
          await verifierLAccesRefuse(page, cas);
          return;
        }
        const scenario = SCENARIOS[cas.id];
        if (!scenario) {
          throw new Error(`${cas.id} : aucun scénario`);
        }
        await ouvrir(page, cas);
        // Après la doublure générale : Playwright retient l'interception la plus récente.
        await PREPARATIONS[cas.id]?.(page);
        await scenario(page, cas);
      });
    }
  });
}
