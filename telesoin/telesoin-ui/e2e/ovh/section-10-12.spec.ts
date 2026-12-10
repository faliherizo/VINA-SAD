import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-10-12.json' with { type: 'json' };
import { ecrireParLApi, statutDUneEcriture } from './librairie/api-ovh';
import { EXECUTION, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, sections 10 à 12 (campagne-ovh.md) : messagerie sécurisée, rapports et dictionnaires, paramétrage.
 * Chaque cas retire ce qu'il ajoute — vue supprimée, correspondance fermée, profession désactivée, cycle de vie
 * republié tel qu'il était —, parce que la démonstration est partagée et que la campagne se rejoue.
 */

test.describe.configure({ mode: 'serial' });

const texte = (valeur: unknown): string => String(valeur);

/** Hier, au calendrier de l'établissement. */
const jour = (decalage: number): string => new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montreal' })
  .format(new Date(Date.now() + decalage * 24 * 60 * 60 * 1000));
const HIER = jour(-1);
const DEMAIN = jour(1);

test.describe('Campagne OVH — section 10 : messagerie sécurisée (intervenante)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-10.1-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/echanges', 'Échanges entre intervenants');
    await dire('ecrire');
    await page.getByRole('button', { name: 'Écrire à un collègue' }).click();
    const collegue = page.getByLabel('Collègue', { exact: true });
    await expect(collegue.locator('option').filter({ hasText: DONNEES.collegue })).toHaveCount(1);
    await expect(collegue.locator('option').filter({ hasText: /Louise Tremblay|partenaire|Exploitation/ }),
      'ni l’usagère, ni son proche, ni un compte technique ou partenaire').toHaveCount(0);
    await dire('collegue');
    await collegue.selectOption({ index: await rangDuCollegue(collegue, DONNEES.collegue) });
    await page.getByRole('button', { name: 'Ouvrir le fil' }).click();

    const message = suffixe(texte(donnees['message']));
    await dire('message');
    await page.getByLabel('Message', { exact: true }).fill(message);
    await dire('envoyer');
    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();
    await expect(page.getByRole('log').getByText(message)).toBeVisible();

    expect(await statutDUneEcriture(page, '/api/echanges/a-deux', { compte: DONNEES.horsEquipe }),
      'un fil avec un destinataire hors de l’équipe est refusé').toBeGreaterThanOrEqual(400);
  });

  casOvh(DONNEES, 'OVH-10.1-2', async ({ page, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/messagerie', 'Messagerie et appels');
    const fils = page.locator('ts-messagerie button.fil');
    await dire('liste');
    await expect(fils.first(), 'au moins un fil avec un usager').toBeVisible();
    for (const date of await page.locator('ts-messagerie .fil__date').allTextContents()) {
      expect(date, 'le dernier auteur se lit par son nom').not.toMatch(IDENTIFIANT_BRUT);
    }
    await dire('fil');
    await fils.first().click();
    const auteurs = page.locator('ts-echanges .message__auteur');
    await dire('auteurs');
    await expect(auteurs.first(), 'le fil ouvert montre ses messages').toBeVisible();
    for (const auteur of await auteurs.allTextContents()) {
      expect(auteur.trim(), 'chaque auteur se lit par son nom').not.toMatch(IDENTIFIANT_BRUT);
    }
  });
});

/** Un identifiant de dossier (UUID) ou de connexion (« inf.tremblay ») : ce qui ne doit jamais tenir lieu de nom. */
const IDENTIFIANT_BRUT = /[0-9a-f]{8}-[0-9a-f]{4}-|(^|[\s·])[a-z]+\.[a-z.]+($|\s)/;

async function rangDuCollegue(liste: Locator, nom: string): Promise<number> {
  const libelles = await liste.locator('option').allTextContents();
  const rang = libelles.findIndex((libelle) => libelle.includes(nom));
  expect(rang, `${nom} est parmi les collègues proposés`).toBeGreaterThan(0);
  return rang;
}

const lignesDuRapport = (page: Page): Locator =>
  page.getByRole('region', { name: `Tableau : ${DONNEES.rapport}` }).locator('tbody tr');

async function ouvrirLesRapports(page: Page): Promise<void> {
  await ouvrir(page, '/rapports', 'Rapports');
  await page.getByRole('button', { name: '90 jours' }).click();
}

async function produireLeRapport(page: Page): Promise<void> {
  await page.getByRole('button', { name: new RegExp(`^${DONNEES.rapport}`) }).click();
  await expect(page.getByRole('region', { name: 'Résultat du rapport' })).toBeVisible();
  await expect(lignesDuRapport(page).first()).toBeVisible();
}

test.describe('Campagne OVH — section 11 : rapports et dictionnaires (pilote)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-11.1-1', async ({ page, dire }) => {
    await dire('ouvrir');
    await ouvrirLesRapports(page);
    await dire('produire');
    await produireLeRapport(page);
    const lignes = await lignesDuRapport(page).count();
    const exporter = page.getByRole('link', { name: /Exporter en CSV/ });
    await dire('exporter');
    await exporter.hover();
    const adresse = await exporter.getAttribute('href');
    expect(adresse, 'l’export a une adresse').toBeTruthy();
    const reponse = await page.request.get(adresse ?? '');
    expect(reponse.status()).toBe(200);
    const csv = (await reponse.text()).trim().split(/\r?\n/);
    expect(csv.length - 1, 'l’export porte les lignes du tableau').toBeGreaterThanOrEqual(lignes);
  });

  casOvh(DONNEES, 'OVH-11.2-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrirLesRapports(page);
    await dire('produire');
    await produireLeRapport(page);
    const entete = page.getByRole('columnheader').filter({ has: page.getByRole('button') }).first();
    await dire('trier');
    await entete.getByRole('button').click();
    await expect(entete).toHaveAttribute('aria-sort', 'ascending');
    await dire('decroissant');
    await entete.getByRole('button').click();
    await expect(entete).toHaveAttribute('aria-sort', 'descending');

    const lignes = await lignesDuRapport(page).count();
    await dire('filtrer');
    await page.getByLabel('Colonne', { exact: true }).selectOption({ index: 1 });
    await page.getByLabel('Comparaison').selectOption({ label: 'égal à' });
    await page.getByLabel('Valeur', { exact: true }).fill(`introuvable-${EXECUTION}`);
    await page.getByRole('button', { name: 'Ajouter le filtre' }).click();
    await expect(page.getByText('Aucune ligne ne correspond aux filtres.')).toBeVisible();
    await dire('retirer');
    await page.getByRole('button', { name: /^Retirer le filtre/ }).click();
    await expect(lignesDuRapport(page)).toHaveCount(lignes);

    const vue = suffixe(texte(donnees['vue']));
    await dire('vue');
    await page.getByLabel('Nom de la vue').fill(vue);
    await page.getByRole('button', { name: 'Enregistrer cette vue' }).click();
    const vues = page.getByRole('list', { name: 'Vues enregistrées' });
    await expect(vues).toContainText(vue);

    await dire('detail');
    await page.getByRole('button', { name: /^Voir le détail/ }).first().click();
    const titre = page.getByRole('heading', { name: `Détail — ${DONNEES.rapport}` });
    await expect(titre).toBeFocused();
    await dire('fermer');
    await page.getByRole('button', { name: 'Fermer le détail' }).click();
    await expect(titre).toHaveCount(0);

    await dire('supprimer');
    await page.getByRole('button', { name: `Supprimer la vue ${vue}` }).click();
    await expect(vues).not.toContainText(vue);
  });

  casOvh(DONNEES, 'OVH-11.3-1', async ({ page, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/dictionnaire-de-donnees', 'Dictionnaire de données');
    const tables = page.getByRole('list', { name: 'Tables décrites' }).getByRole('listitem');
    await expect.poll(() => tables.count(), { message: 'chaque table est décrite' }).toBeGreaterThan(100);
    const toutes = await tables.count();
    await dire('chercher');
    await page.getByRole('searchbox', { name: 'Chercher une table, une colonne ou un mot' })
      .fill(DONNEES.tableDuDictionnaire);
    await expect.poll(() => tables.count()).toBeLessThan(toutes);
    await expect(tables.first()).toContainText(DONNEES.tableDuDictionnaire);
    const telecharger = page.getByRole('link', { name: 'Télécharger le dictionnaire (CSV)' });
    await dire('telecharger');
    await telecharger.hover();
    const csv = await page.request.get((await telecharger.getAttribute('href')) ?? '');
    expect(csv.status()).toBe(200);
  });
});

test.describe('Campagne OVH — sections 11 et 12 : paramétrage (administration)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
  });

  casOvh(DONNEES, 'OVH-11.4-1', async ({ page, donnees, dire }) => {
    const type = await entreeLibre(page, texte(donnees['code']));
    await dire('ouvrir');
    await ouvrir(page, '/dictionnaire-des-interventions', 'Dictionnaire des interventions et des services');
    await dire('definir');
    await page.getByRole('button', { name: `Définir ${type}`, exact: true }).click();
    await page.getByLabel('Définition', { exact: true }).fill(suffixe(texte(donnees['definition'])));
    await dire('enregistrer');
    await page.getByRole('button', { name: 'Enregistrer la définition' }).click();
    await expect(page.getByRole('status').filter({ hasText: `Définition de « ${type} » enregistrée.` })).toHaveCount(1);

    const code = `${texte(donnees['code'])}-${EXECUTION}`;
    await dire('correspondance');
    await page.getByRole('button', { name: `Ajouter une correspondance à ${type}` }).click();
    await page.getByLabel('Nomenclature', { exact: true }).selectOption({ index: 1 });
    await page.getByLabel('Code dans la nomenclature').fill(code);
    // Partie d'hier : une correspondance ne se ferme pas le jour où elle commence (le serveur refuse une période vide).
    await page.getByLabel('Valide du').fill(HIER);
    await dire('ajouter');
    await page.getByRole('button', { name: 'Ajouter la correspondance' }).click();
    const correspondances = page.getByRole('list', { name: `Correspondances de ${type}` });
    await expect(correspondances).toContainText(code);

    await dire('fermer');
    await page.getByRole('button', { name: `Fermer la correspondance ${code} de ${type}` }).click();
    await expect(page.getByRole('status').filter({ hasText: `Correspondance ${code} de « ${type} » fermée aujourd'hui.` }))
      .toHaveCount(1);
    await expect(page.getByRole('button', { name: `Fermer la correspondance ${code} de ${type}` })).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-12.1-1', async ({ page, donnees, dire }) => {
    // Le catalogue des modules se lit dans le contexte de l'exploitant, hors de la vidéo : la narration n'en dit rien.
    await lireLeCatalogueDesModules(page);
    await desactiverLesRestes(page, `${texte(donnees['code'])}_`);
    await dire('ouvrir');
    await ouvrir(page, '/referentiels', 'Référentiels');
    await page.getByRole('button', { name: new RegExp(`^${DONNEES.referentielDesProfessions}`) }).click();
    const profession = suffixe(texte(donnees['profession']));
    await dire('ajouter');
    await page.getByRole('button', { name: 'Ajouter une valeur' }).click();
    await page.getByLabel('Libellé français (obligatoire)').fill(profession);
    await page.getByLabel('Code', { exact: true }).fill(`${texte(donnees['code'])}_${EXECUTION}`);
    await dire('enregistrer');
    await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    const ligne = await ligneDeLaValeur(page, profession);
    await expect(ligne).toContainText('Active');

    await dire('desactiver');
    await ligne.getByRole('button', { name: 'Désactiver' }).click();
    await expect(ligne).toContainText('Désactivée');

    // Les paramètres des modules se lisent en mots : ni clé technique, ni code, ni borne vide.
    await dire('parametres');
    await ouvrir(page, '/parametres', 'Paramètres');
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.moduleDeConservation })).toBeVisible();
    const parametres = page.locator('main');
    await expect(parametres).toContainText(DONNEES.parametreDeConservation);
    await expect(parametres).not.toContainText(/archivageDureeMois|NON_DECLARE|De\s+à\s*\./);
  });

  casOvh(DONNEES, 'OVH-12.2-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/cycles-de-vie', 'Cycles de vie');
    const enVigueur = page.getByRole('region', { name: /^Version \d+ en vigueur$/ });
    const avant = Number(/\d+/.exec((await enVigueur.getByRole('heading').textContent()) ?? '')?.[0]);
    await dire('renommer');
    await publier(page, DONNEES.etatDuCycle, suffixe(texte(donnees['libelle'])), avant + 1);
    await dire('historique');
    await expect(page.getByText(/^Versions antérieures :/)).toContainText(`version ${avant}`);
    await dire('retablir');
    await publier(page, suffixe(texte(donnees['libelle'])), DONNEES.etatDuCycle, avant + 2);
  });
});

/** La ligne d'une valeur, de page en page : la table des valeurs est paginée. */
async function ligneDeLaValeur(page: Page, libelle: string): Promise<Locator> {
  const ligne = page.getByRole('row').filter({ hasText: libelle });
  const suivante = page.getByRole('button', { name: 'Suivante' });
  await expect(async () => {
    if (await ligne.count() === 0 && await suivante.isEnabled()) {
      await suivante.click();
    }
    await expect(ligne).toHaveCount(1, { timeout: 1000 });
  }).toPass();
  return ligne;
}

/** Les professions de la campagne restées actives (exécution interrompue) se désactivent avant d'en ajouter une. */
async function desactiverLesRestes(page: Page, prefixe: string): Promise<void> {
  const valeurs = (await (await page.request.get('/api/referentiels/profession')).json()) as
    { id: string; code: string | null }[];
  for (const reste of valeurs.filter((valeur) => valeur.code?.startsWith(prefixe))) {
    await ecrireParLApi(page, `/api/administration/referentiels/profession/valeurs/${reste.id}/desactivation`, {});
  }
}

interface CorrespondanceLue { readonly identifiant: string; readonly code: string; readonly valideAu: string | null }
interface FicheLue {
  readonly type: string; readonly valeur: string; readonly libelle: string;
  readonly correspondances: readonly CorrespondanceLue[];
}

/**
 * Une entrée du dictionnaire où la correspondance de ce cas, partie d'hier, ne chevauche rien : aucune des siennes ne
 * court au-delà d'hier. Une correspondance de la campagne restée ouverte (exécution interrompue) se ferme d'abord, à
 * demain — le plus tôt que le serveur admette pour une période ouverte aujourd'hui.
 */
async function entreeLibre(page: Page, prefixe: string): Promise<string> {
  const lire = async (): Promise<FicheLue[]> =>
    (await (await page.request.get('/api/dictionnaire-des-interventions')).json()) as FicheLue[];
  for (const fiche of await lire()) {
    for (const reste of fiche.correspondances.filter((c) => c.code.startsWith(`${prefixe}-`) && !c.valideAu)) {
      await ecrireParLApi(page, `/api/dictionnaire-des-interventions/${fiche.type}/${fiche.valeur}/correspondances/`
        + `${reste.identifiant}/fermeture`, { le: DEMAIN });
    }
  }
  const libre = (await lire()).filter((fiche) => fiche.type === DONNEES.typeDIntervention)
    .find((fiche) => fiche.correspondances.every((c) => c.valideAu !== null && c.valideAu <= HIER));
  expect(libre, 'une entrée du dictionnaire accueille la correspondance du cas').toBeDefined();
  return libre?.libelle ?? '';
}

/** Renomme un état et publie la version suivante, qui entre en vigueur. */
async function publier(page: Page, de: string, vers: string, version: number): Promise<void> {
  const champs = page.getByRole('textbox', { name: /^Libellé de l’état \d+$/ });
  const valeurs = await champs.evaluateAll((elements) => elements.map((element) => (element as HTMLInputElement).value));
  const rang = valeurs.indexOf(de);
  expect(rang, `l’état « ${de} » est au cycle`).toBeGreaterThan(-1);
  await champs.nth(rang).fill(vers);
  await page.getByRole('button', { name: `Publier la version ${version}` }).click();
  await expect(page.getByRole('heading', { name: `Version ${version} en vigueur` })).toBeVisible();
}

/** L'exploitant, dans son propre contexte : le catalogue des modules, puis ceux offerts à l'établissement. */
async function lireLeCatalogueDesModules(page: Page): Promise<void> {
  const contexte = await page.context().browser()?.newContext();
  if (!contexte) {
    throw new Error('Aucun navigateur pour le contexte de l’exploitant.');
  }
  try {
    const exploitant = await contexte.newPage();
    await seConnecter(exploitant, 'exploitation');
    await ouvrir(exploitant, '/exploitation/modules', 'Catalogue des modules');
    const catalogue = exploitant.getByRole('table', { name: /^Modules du catalogue/ });
    await expect(catalogue.getByRole('row').filter({ hasText: 'Activable par établissement' }).first()).toBeVisible();
    await expect(catalogue.getByRole('button')).toHaveCount(0);
    await ouvrir(exploitant, '/exploitation', 'Registre des établissements');
    await exploitant.getByRole('button', { name: `Modules — ${DONNEES.etablissement}`, exact: true }).click();
    await expect(exploitant.getByRole('region', { name: new RegExp(DONNEES.etablissement) })).toBeVisible();
  } finally {
    await contexte.close();
  }
}
