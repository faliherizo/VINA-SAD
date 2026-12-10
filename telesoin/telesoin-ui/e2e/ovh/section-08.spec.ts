import { Browser, Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-08.json' with { type: 'json' };
import COMPTES from './donnees/comptes-ovh.json' with { type: 'json' };
import { ecrireParLApi } from './librairie/api-ovh';
import { confirmer, ouvrirLaDemande, recevoirUneDemande } from './librairie/demandes-ovh';
import { EXECUTION, Role, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, section 8 (campagne-ovh.md) : partenaires. La démonstration n'a aucun partenaire et ses types de
 * prestataires sont fermés : l'administration règle un type, le pilote inscrit un partenaire propre à l'exécution,
 * l'administration y rattache le compte du portail, et l'intervenante lui oriente une demande propre à l'exécution.
 * En fin de section, le mandat est terminé, le compte retiré et le partenaire suspendu : le compte du portail est
 * libre pour l'exécution suivante, et le répertoire dit, version à l'appui, pourquoi chaque partenaire d'essai est
 * suspendu.
 */

test.describe.configure({ mode: 'serial' });

const texte = (valeur: unknown): string => String(valeur);
const P = DONNEES.partenaire;
const NOM = `${P.nom} ${EXECUTION}`;
const USAGER = DONNEES.demande.nomUsager;
const OBJET = suffixe(DONNEES.demande.objet);
const AUJOURDHUI = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montreal' }).format(new Date());

let partenaire = '';

interface CompteRattache { readonly identifiant: string; readonly compte: string; readonly actif: boolean }
interface Choix { readonly identifiant: string }
interface Detail {
  readonly partenaire: { readonly identifiant: string; readonly fiche: {
    readonly nom: string; readonly type: Choix; readonly adresse: string | null; readonly telephone: string | null;
    readonly courriel: string | null; readonly territoires: readonly Choix[]; readonly services: readonly Choix[];
    readonly capacite: number | null; readonly responsables: readonly unknown[];
  } };
  readonly comptes: readonly CompteRattache[];
}

async function enCompte(browser: Browser, compte: Role, geste: (page: Page) => Promise<void>): Promise<void> {
  const contexte = await browser.newContext();
  try {
    const page = await contexte.newPage();
    await seConnecter(page, compte);
    await geste(page);
  } finally {
    await contexte.close();
  }
}

const lire = async <T>(page: Page, chemin: string): Promise<T> => (await (await page.request.get(chemin)).json()) as T;

/** Le compte du portail ne sert qu'un partenaire à la fois : on le retire de ceux d'une exécution antérieure. */
async function libererLeCompte(page: Page, sauf: string): Promise<void> {
  for (const { identifiant } of await lire<readonly { identifiant: string }[]>(page, '/api/partenaires')) {
    if (identifiant === sauf) continue;
    const detail = await lire<Detail>(page, `/api/partenaires/${identifiant}`);
    for (const rattachement of detail.comptes.filter((c) => c.actif && c.compte === P.compte)) {
      await ecrireParLApi(page, `/api/partenaires/${identifiant}/comptes/${rattachement.identifiant}/retrait`,
        { motif: DONNEES.motifDeNettoyage });
    }
  }
}

async function suspendre(page: Page, identifiant: string): Promise<void> {
  const { fiche } = (await lire<Detail>(page, `/api/partenaires/${identifiant}`)).partenaire;
  await ecrireParLApi(page, `/api/partenaires/${identifiant}/versions`, {
    nom: fiche.nom, type: fiche.type.identifiant, adresse: fiche.adresse, telephone: fiche.telephone,
    courriel: fiche.courriel, territoires: fiche.territoires.map((t) => t.identifiant),
    services: fiche.services.map((s) => s.identifiant), capacite: fiche.capacite, responsables: fiche.responsables,
    statut: 'SUSPENDU', motif: DONNEES.motifDeNettoyage,
  });
}

test.afterAll(async ({ browser }) => {
  if (!partenaire) return;
  await enCompte(browser, 'intervenante', async (page) => {
    const mandats = await lire<readonly { identifiant: string; partenaire?: { identifiant: string } | string;
      termineLe?: string | null }[]>(page, '/api/mandats-partenaires');
    for (const mandat of mandats.filter((m) => JSON.stringify(m).includes(partenaire) && !m.termineLe)) {
      await ecrireParLApi(page, `/api/mandats-partenaires/${mandat.identifiant}/fin`, { motif: DONNEES.motifDeNettoyage })
        .catch(() => undefined);
    }
  });
  await enCompte(browser, 'administration', (page) => libererLeCompte(page, ''));
  await enCompte(browser, 'pilote', (page) => suspendre(page, partenaire));
});

test.describe('Campagne OVH — section 8 : règles des types (administration)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
  });

  casOvh(DONNEES, 'OVH-8.3-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/regles-des-types-de-partenaires', 'Règles par type de prestataire');
    await dire('type');
    await choisir(page.getByLabel('Type de prestataire'), DONNEES.type);
    const regles = page.getByRole('region', { name: `Règles de ${DONNEES.type}` });
    await dire('fonctions');
    for (const fonction of donnees['fonctions'] as string[]) await regles.getByRole('checkbox', { name: fonction }).check();
    await dire('renseignements');
    for (const champ of donnees['renseignements'] as string[]) await regles.getByRole('checkbox', { name: champ }).check();
    await dire('limites');
    await regles.getByRole('checkbox', { name: 'Aucune durée maximale' }).check();
    await regles.getByRole('checkbox', { name: 'Aucun nombre maximal' }).check();
    await regles.getByRole('checkbox', { name: 'Exiger un second facteur pour ouvrir le portail' }).uncheck();
    await regles.getByRole('checkbox', { name: 'Les services déclarés attendent la reconnaissance de l’équipe' }).check();
    if (await regles.getByText('Aucune plage : le portail n’est ouvert à aucune heure.').isVisible()) {
      await regles.getByRole('button', { name: 'Ajouter une plage' }).click();
    }
    // Une version n'est publiée que si les règles changent : chaque exécution bascule une catégorie de pièces.
    const bascule = regles.getByRole('group', { name: 'Catégories de pièces que l’équipe peut lui ouvrir' })
      .getByRole('checkbox', { name: texte(donnees['bascule']) });
    await dire('pieces');
    await bascule.setChecked(!(await bascule.isChecked()));
    const motif = suffixe(texte(donnees['motif']));
    await dire('publier');
    await regles.getByLabel('Motif du changement').fill(motif);
    await regles.getByRole('button', { name: /^Publier la version \d+$/ }).click();
    await expect(page.getByText(texte(donnees['publiee'])).first()).toBeVisible();

    await dire('versions');
    await page.getByRole('button', { name: `Voir les versions publiées de ${DONNEES.type}` }).click();
    await expect(page.getByText(motif).first()).toBeVisible();
  });
});

test.describe('Campagne OVH — section 8 : répertoire des partenaires (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-8.1-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/partenaires', 'Répertoire des partenaires');
    await dire('inscrire');
    await page.getByRole('button', { name: 'Inscrire un partenaire' }).click();
    await dire('sansType');
    await page.getByLabel('Nom', { exact: true }).fill(NOM);
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('alert').filter({ hasText: texte(donnees['refus']) })).toBeVisible();

    await dire('type');
    await page.getByLabel('Type de partenaire').selectOption({ label: DONNEES.type });
    await page.getByLabel('Téléphone', { exact: true }).fill(P.telephone);
    await dire('territoires');
    await page.getByRole('group', { name: 'Territoires desservis' }).getByRole('checkbox', { name: P.territoire }).check();
    for (const service of P.services) {
      await page.getByRole('group', { name: 'Services offerts' }).getByRole('checkbox', { name: service }).check();
    }
    await dire('responsable');
    await page.getByLabel('Nom du responsable').fill(P.responsable);
    await page.getByLabel('Téléphone du responsable').fill(P.telephoneResponsable);
    await dire('enregistrer');
    const inscription = page.waitForResponse((r) => r.request().method() === 'POST'
      && new URL(r.url()).pathname === '/api/partenaires');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    const reponse = await inscription;
    expect(reponse.status(), 'le partenaire est inscrit').toBeLessThan(300);
    partenaire = ((await reponse.json()) as Detail).partenaire.identifiant;
    await expect(page.getByText(texte(donnees['inscrit'])).first()).toBeVisible();

    const ouvrirLaFiche = page.getByRole('button', { name: `Ouvrir la fiche de ${NOM}` });
    await dire('fiche');
    await expect(async () => {
      if ((await ouvrirLaFiche.getAttribute('aria-expanded')) !== 'true') await ouvrirLaFiche.click();
      await expect(ouvrirLaFiche).toHaveAttribute('aria-expanded', 'true', { timeout: 3000 });
    }).toPass();
    const fiche = page.getByRole('group', { name: `Fiche de ${NOM}` });
    const ligne = page.getByRole('list', { name: 'Partenaires du répertoire' }).getByRole('listitem')
      .filter({ hasText: NOM });
    await expect(ligne).not.toContainText('sur une capacité de');
    await expect(ligne).toContainText(P.territoire);
    for (const service of P.services) {
      await expect(ligne).toContainText(service);
    }
    await expect(fiche).toContainText(P.responsable);
    await expect(fiche).toContainText(texte(donnees['statut']));

    await dire('entente');
    await fiche.getByRole('button', { name: 'Ajouter une entente' }).click();
    await page.getByLabel('Référence de l\'entente').fill(`${P.entente}-${EXECUTION}`);
    await page.getByLabel('Premier jour').fill(AUJOURDHUI);
    await page.getByRole('group', { name: 'Services couverts' }).getByRole('checkbox', { name: P.services[0] }).check();
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await dire('ententeInscrite');
    await expect(page.getByText(texte(donnees['ententeInscrite'])).first()).toBeVisible();
    await expect(fiche).toContainText(`${P.entente}-${EXECUTION}`);

    // La fiche se modifie : une nouvelle version, qui porte maintenant la capacité du partenaire.
    await dire('modifier');
    await fiche.getByRole('button', { name: 'Modifier ou suspendre' }).click();
    const modification = page.getByRole('form', { name: 'Fiche du partenaire' });
    await modification.getByLabel('Capacité, en mandats (facultative)').fill(texte(donnees['capacite']));
    await dire('capacite');
    await modification.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(ligne).toContainText(`sur une capacité de ${texte(donnees['capacite'])}`);
  });
});

test.describe('Campagne OVH — section 8 : orientation (intervenante)', () => {
  test.beforeAll(async ({ browser }) => {
    expect(partenaire, 'le partenaire de l’exécution est inscrit (8.1-1)').not.toBe('');
    await enCompte(browser, 'administration', async (page) => {
      await libererLeCompte(page, partenaire);
      await ecrireParLApi(page, `/api/partenaires/${partenaire}/comptes`, { compte: P.compte });
    });
  });

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenante');
  });

  casOvh(DONNEES, 'OVH-8.4-1', async ({ page, donnees, dire }) => {
    await dire('recevoir');
    const demande = await recevoirUneDemande(page, { ...DONNEES.demande, usager: DONNEES.demande.usager });
    await dire('ouvrir');
    await ouvrirLaDemande(page, demande);
    await dire('orienter');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await choisir(page.getByLabel('Équipe destinataire, ou partenaire du réseau'), NOM);
    await dire('motif');
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    await dire('proposee');
    const orientations = page.getByRole('region', { name: 'Orientations' });
    await expect(orientations).toContainText(`${texte(donnees['proposee'])} ${NOM}`);
    await expect(page.getByRole('button', { name: `Accepter l’orientation vers ${NOM}` })).toHaveCount(0);
  });
});

test.describe('Campagne OVH — section 8 : portail du partenaire', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'partenaire');
  });

  casOvh(DONNEES, 'OVH-8.6-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/portail-partenaire', `Portail partenaire — ${NOM}`);
    const avis = page.getByRole('list', { name: 'Avis du portail' });
    await dire('avis');
    await expect(avis).toContainText(texte(donnees['action']));
    await dire('suivre');
    await avis.getByRole('link', { name: `Voir la demande de ${USAGER}` }).or(
      avis.getByRole('button', { name: `Voir la demande de ${USAGER}` })).first().click();
    await expect(page.getByRole('list', { name: 'Demandes orientées' })).toContainText(OBJET);
  });

  casOvh(DONNEES, 'OVH-8.2-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/portail-partenaire', `Portail partenaire — ${NOM}`);
    const demandes = page.getByRole('list', { name: 'Demandes orientées' });
    await dire('demande');
    await expect(demandes).toContainText(OBJET);
    await expect(demandes).toContainText(DONNEES['OVH-8.4-1'].motif);

    await dire('commenter');
    await page.getByRole('button', { name: `Commenter la demande de ${USAGER}` }).click();
    await page.getByLabel('Commentaire').fill(suffixe(texte(donnees['commentaire'])));
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await dire('commentaire');
    await expect(page.getByRole('list', { name: 'Commentaires sur la demande' }))
      .toContainText(suffixe(texte(donnees['commentaire'])));

    await dire('refuser');
    await page.getByRole('button', { name: `Refuser la demande de ${USAGER}` }).click();
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByRole('alert').filter({ hasText: texte(donnees['refus']) }).first()).toBeVisible();
    await dire('renoncer');
    await page.getByRole('button', { name: 'Annuler' }).click();

    await dire('accepter');
    await page.getByRole('button', { name: `Accepter la demande de ${USAGER}` }).click();
    await expect(page.getByText(texte(donnees['acceptee'])).first()).toBeVisible();
    await dire('mandat');
    await expect(page.getByRole('list', { name: 'Mes mandats' })).toContainText(USAGER);

    await dire('ferme');
    await page.goto('/demandes');
    await expect(page.getByText('Écran non accessible').first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-8.5-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/portail-partenaire', `Portail partenaire — ${NOM}`);
    await dire('service');
    await page.getByLabel('Jour du service').first().fill(AUJOURDHUI);
    await page.getByLabel('Durée (minutes)').first().fill(texte(donnees['duree']));
    const fait = suffixe(texte(donnees['fait']));
    await page.getByLabel('Ce qui a été fait').first().fill(fait);
    await dire('declarer');
    await page.getByRole('button', { name: 'Déclarer le service' }).first().click();
    await expect(page.getByText(`${fait} (${texte(donnees['enAttente'])}`).first()).toBeVisible();

    await dire('signaler');
    await page.getByRole('button', { name: `Signaler un écart ou un événement au sujet de ${USAGER}` }).click();
    await page.getByLabel('Nature', { exact: true }).selectOption({ label: texte(donnees['nature']) });
    const description = suffixe(texte(donnees['description']));
    await page.getByLabel('Description').fill(description);
    await dire('envoyer');
    await page.getByRole('button', { name: 'Envoyer' }).click();
    const mandats = page.getByRole('list', { name: 'Mes mandats' });
    await expect(mandats).toContainText(description);
    await expect(mandats).toContainText(texte(donnees['signalement']));
  });
});

test.describe('Campagne OVH — section 9 : factures des prestataires (pilotage)', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
  });

  casOvh(DONNEES, 'OVH-9.1-1', async ({ page, donnees, dire }) => {
    await dire('ouvrir');
    await ouvrir(page, '/services-rendus/factures-des-prestataires', 'Services rendus');
    await choisir(page.getByLabel('Prestataire', { exact: true }), NOM);

    await dire('tarif');
    await choisir(page.getByLabel('Entente', { exact: true }), `${P.entente}-${EXECUTION}`);
    await choisir(page.getByLabel('Service', { exact: true }), texte(donnees['service']));
    await page.getByLabel('Unité', { exact: true }).selectOption({ label: texte(donnees['unite']) });
    await page.getByLabel('Prix unitaire ($)').fill(texte(donnees['prix']));
    await page.getByLabel('À compter du').fill(AUJOURDHUI);
    await dire('tarifAjoute');
    await page.getByRole('button', { name: 'Ajouter le tarif' }).click();
    // Le montant se met en forme avec une espace insécable avant le symbole : « 40,00 $ ».
    await expect(page.getByText(new RegExp(`${texte(donnees['service'])} : ${texte(donnees['prix'])},00\\s\\$ par heure`))
      .first()).toBeVisible();

    const numero = `F-${EXECUTION}`;
    await dire('facture');
    await page.getByLabel('Numéro de la facture').fill(numero);
    await page.getByLabel('Période du').fill(AUJOURDHUI);
    await page.getByLabel('au', { exact: true }).fill(AUJOURDHUI);
    const ligne = [donnees['nam'], AUJOURDHUI, donnees['codeService'], donnees['quantite'], donnees['montant']]
      .map(texte).join(';');
    await page.getByLabel('Fichier de la facture').setInputFiles({ name: `${numero}.csv`, mimeType: 'text/csv',
      buffer: Buffer.from(`nam;date;service;quantite;montant\n${ligne}\n`) });
    await dire('rapprocher');
    await page.getByRole('button', { name: 'Importer et rapprocher' }).click();
    const detail = page.getByRole('region', { name: `Facture ${numero} : rapprochement` });
    await expect(detail.getByRole('table')).toBeVisible();
    await expect(detail.getByRole('table')).not.toContainText('Concorde');
    await expect(page.getByText(/1 ligne\(s\) en écart sur 1/).first()).toBeVisible();

    const motif = suffixe(texte(donnees['motif']));
    await dire('contester');
    await detail.getByLabel('Décision').selectOption('CONTESTEE');
    await detail.getByLabel('Motif').fill(motif);
    await detail.getByRole('button', { name: 'Décider' }).click();
    await dire('contestee');
    await expect(detail).toContainText(`Contestée par ${COMPTES.comptes.pilote.identifiant} — ${motif}`);
  });
});

/** Choisit l'option dont le libellé commence par ce texte : la liste y ajoute un état (« — non réglé, fermé »). */
async function choisir(liste: Locator, debut: string): Promise<void> {
  const option = liste.locator('option').filter({ hasText: debut }).first();
  await expect(option).toHaveCount(1);
  await liste.selectOption({ index: await option.evaluate((element) => (element as HTMLOptionElement).index) });
}
