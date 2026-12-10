import { Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-02.json' with { type: 'json' };
import { DemandeACreer, autreGeste, confirmer, messages, ouvrirLaDemande, recevoirUneDemande } from './librairie/demandes-ovh';
import { DonneesDuCas, casOvh, ouvrir, seConnecter, trouverDansLesPages } from './librairie/ovh';

/**
 * Campagne OVH, section 2 (campagne-ovh.md) : demandes de services sur la vraie démonstration. Chaque cas reçoit
 * sa propre demande (objet suffixé), la traite, et ne touche à aucune autre.
 */

const texte = (valeur: unknown): string => String(valeur);

function demandeDuCas(donnees: DonneesDuCas): DemandeACreer {
  return {
    usager: DONNEES.demande.usager,
    service: DONNEES.demande.service,
    provenance: DONNEES.demande.provenance,
    equipe: DONNEES.demande.equipe,
    priorite: texte(donnees['priorite']),
    objet: texte(donnees['objet']),
    elementsManquants: donnees['elementsManquants'] ? texte(donnees['elementsManquants']) : undefined,
    recueIlYADesJours: typeof donnees['recueIlYADesJours'] === 'number' ? donnees['recueIlYADesJours'] : undefined,
  };
}

async function nouvelleDemandeOuverte(page: Page, donnees: DonneesDuCas): Promise<string> {
  const identifiant = await recevoirUneDemande(page, demandeDuCas(donnees));
  await ouvrirLaDemande(page, identifiant);
  return identifiant;
}

const historique = (page: Page) => page.getByRole('table', { name: 'Historique de la demande' });

async function prendreEnCharge(page: Page): Promise<void> {
  await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Prendre en charge' }).click();
  await confirmer(page);
  await expect(historique(page)).toContainText('Prendre en charge');
}

/** Ouvre un geste motivé, le confirme sans motif (refus attendu), puis avec le motif. */
async function gesteMotive(page: Page, geste: string | RegExp, motif: string, refus: string): Promise<void> {
  await autreGeste(page, geste);
  await confirmer(page);
  await expect(messages(page).getByText(new RegExp(refus)).first()).toBeVisible();
  await page.getByLabel('Motif (obligatoire)').fill(motif);
  await confirmer(page);
  await expect(historique(page)).toContainText(motif);
}

async function compteur(page: Page, categorie: string): Promise<number> {
  const bouton = page.getByRole('list', { name: 'Catégories de la file' }).getByRole('button', { name: new RegExp(`^${categorie} \\(\\d+\\)$`) });
  const nom = (await bouton.textContent()) ?? '';
  return Number(/\((\d+)\)/.exec(nom)?.[1] ?? Number.NaN);
}

test.describe('Section 2 — demandes de services (OVH)', () => {
  casOvh(DONNEES, 'OVH-2.1-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    const identifiant = await recevoirUneDemande(page, demandeDuCas(donnees));
    await expect(messages(page)).toContainText(texte(donnees['message']));
    await ouvrirLaDemande(page, identifiant);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Demande — ${DONNEES.demande.nomUsager}`);
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(texte(donnees['priorite']));
    const fiche = page.getByRole('region', { name: 'La demande', exact: true });
    await expect(fiche).toContainText(texte(donnees['elementsManquants']));
    await expect(fiche).toContainText(DONNEES.demande.provenance);
  });

  casOvh(DONNEES, 'OVH-2.1-2', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await ouvrir(page, '/demandes', 'Demandes de services');
    const categories = donnees['categories'] as readonly string[];
    // Les compteurs affichent « (0) » tant que la file n'est pas chargée : la lecture de départ attend le réseau.
    await page.waitForLoadState('networkidle');
    const avant = new Map<string, number>();
    for (const categorie of categories) avant.set(categorie, await compteur(page, categorie));
    const identifiant = await recevoirUneDemande(page, demandeDuCas(donnees));
    await ouvrir(page, '/demandes', 'Demandes de services');
    for (const categorie of categories) {
      await expect.poll(() => compteur(page, categorie), `${categorie} augmente d'une unité`).toBe(avant.get(categorie)! + 1);
    }
    await page.getByRole('list', { name: 'Catégories de la file' }).getByRole('button', { name: /^Urgentes/ }).click();
    await expect(page.getByRole('table', { name: /^Demandes — / })).toBeVisible();
    await trouverDansLesPages(page.locator('main'),
      page.getByRole('table', { name: /^Demandes — / }).locator(`a[href$="/demandes/${identifiant}"]`));
  });

  casOvh(DONNEES, 'OVH-2.1-3', async ({ page, donnees }) => {
    await seConnecter(page, 'usagere');
    await page.goto(texte(donnees['chemin']), { waitUntil: 'domcontentloaded' });
    await expect(page).not.toHaveURL(/\/demandes$/);
    await expect(page.getByRole('heading', { level: 1, name: 'Demandes de services' })).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-2.2-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Changer la priorité' }).click();
    const panneau = page.getByRole('region', { name: 'Changer la priorité' });
    await panneau.getByLabel('Nouvelle priorité').selectOption({ label: texte(donnees['nouvellePriorite']) });
    await confirmer(page);
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await panneau.getByLabel('Motif').fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(messages(page)).toContainText('Priorité changée.');
    await expect(page.getByRole('region', { name: 'La demande', exact: true })).toContainText(texte(donnees['nouvellePriorite']));
    await expect(historique(page)).toContainText(texte(donnees['motif']));
  });

  casOvh(DONNEES, 'OVH-2.2-2', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await prendreEnCharge(page);
    await gesteMotive(page, 'Suspendre', texte(donnees['motif']), texte(donnees['refus']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Suspendue/);
    await autreGeste(page, 'Reprendre');
    await confirmer(page);
    await expect(historique(page)).toContainText('Reprendre');
  });

  casOvh(DONNEES, 'OVH-2.2-3', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await prendreEnCharge(page);
    await gesteMotive(page, /^Fermer/, texte(donnees['motif']), texte(donnees['refus']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Fermée/);
    await autreGeste(page, 'Rouvrir');
    const motif = page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/);
    await motif.fill(texte(donnees['motifReouverture']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motifReouverture']));
    const voirTout = page.getByRole('button', { name: /^Voir tout l'historique/ });
    if (await voirTout.isVisible()) await voirTout.click();
    await expect(historique(page)).toContainText('Fermer');
    await expect(historique(page)).toContainText('inf.tremblay');
  });

  casOvh(DONNEES, 'OVH-2.2-4', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await autreGeste(page, 'Refuser');
    await page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/).fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motif']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Refusée/);
    await autreGeste(page, 'Rouvrir');
    await page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/).fill(texte(donnees['motifReouverture']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motifReouverture']));
  });

  casOvh(DONNEES, 'OVH-2.3-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await autreGeste(page, 'Première intervention');
    const champ = page.getByLabel('Date et heure de la première intervention');
    if ((await champ.inputValue()) === '') {
      const maintenant = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
      await champ.fill(maintenant);
    }
    await confirmer(page);
    await expect(messages(page)).toContainText(texte(donnees['message']));
    const jalons = page.getByRole('table', { name: 'Jalons et délais' });
    await expect(jalons.getByRole('row', { name: /^Première intervention/ })).not.toContainText('Aucune');
    await expect(jalons.getByRole('row', { name: /^Réception/ })).toContainText(/min|h|j/);
  });

  casOvh(DONNEES, 'OVH-2.3-2', async ({ page, donnees }) => {
    await seConnecter(page, 'pilote');
    await ouvrir(page, '/rapports', 'Rapports');
    await page.getByRole('group', { name: 'Période du rapport' }).getByRole('button', { name: texte(donnees['periode']) }).click();
    await page.getByRole('region', { name: 'Rapports offerts' }).getByRole('button', { name: new RegExp(`^${texte(donnees['rapport'])}`) }).click();
    await expect(page.getByRole('heading', { name: texte(donnees['rapport']) }).first()).toBeVisible();
    await expect(page.getByRole('table').first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-2.4-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire, ou partenaire du réseau').selectOption({ label: DONNEES.demande.autreEquipe });
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    const orientations = page.getByRole('region', { name: 'Orientations' });
    await expect(orientations).toContainText(`vers ${DONNEES.demande.autreEquipe}`);
    await orientations.getByLabel('Commentaire', { exact: true }).fill(texte(donnees['commentaire']));
    await orientations.getByRole('button', { name: 'Commenter' }).click();
    await expect(page.getByRole('list', { name: /^Commentaires sur l’orientation/ })).toContainText(texte(donnees['commentaire']));
  });

  casOvh(DONNEES, 'OVH-2.4-2', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire, ou partenaire du réseau').selectOption({ label: DONNEES.demande.autreEquipe });
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    const orientations = page.getByRole('region', { name: 'Orientations' });
    await orientations.getByRole('button', { name: `Retirer l’orientation vers ${DONNEES.demande.autreEquipe}` }).click();
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await page.getByLabel(/^Motif/).last().fill(texte(donnees['motifRetrait']));
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(orientations).toContainText(/Retirée/);
  });

  casOvh(DONNEES, 'OVH-2.5-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await nouvelleDemandeOuverte(page, donnees);
    const inscrire = page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: "Inscrire en liste d'attente" });
    await inscrire.click();
    await expect(messages(page)).toContainText(texte(donnees['message']));
    await inscrire.click();
    await expect(messages(page).getByText(texte(donnees['refus'])).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-2.5-2', async ({ page, donnees }) => {
    await seConnecter(page, 'pilote');
    const identifiant = await nouvelleDemandeOuverte(page, donnees);
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: "Inscrire en liste d'attente" }).click();
    await expect(messages(page)).toContainText('Demande inscrite en liste d’attente.');
    await ouvrir(page, '/demandes/listes-d-attente', 'Demandes de services');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.demande.service });
    const liste = page.getByRole('list', { name: 'Inscriptions en attente' });
    // Les inscriptions d'autres exécutions portent le même nom d'usager : la demande du cas se reconnaît à son lien.
    const inscription = liste.getByRole('listitem').filter({ has: page.locator(`a[href$="/demandes/${identifiant}"]`) });
    await trouverDansLesPages(page.locator('main'), inscription);
    await inscription.getByRole('button', { name: /^Changer la priorité de / }).click();
    await page.getByLabel('Nouvelle priorité').selectOption({ label: texte(donnees['nouvellePriorite']) });
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    await expect(messages(page).getByText(/exige un motif/).first()).toBeVisible();
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    // La liste se relit, rangée par priorité, et l'inscription peut changer de page : on la rouvre depuis la première.
    await expect(messages(page).getByText(/^Priorité de .* changée\.$/).first()).toBeVisible();
    await ouvrir(page, '/demandes/listes-d-attente', 'Demandes de services');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.demande.service });
    await trouverDansLesPages(page.locator('main'), inscription);
    await inscription.getByRole('button', { name: /^Historique des priorités de / }).click();
    await expect(page.getByRole('list', { name: /^Historique des priorités de / }).last()).toContainText(texte(donnees['motif']));
    await inscription.getByRole('button', { name: /^Sortir .* de la liste$/ }).click();
    await page.getByLabel('Motif de la sortie').fill(texte(donnees['motifSortie']));
    await page.getByRole('button', { name: 'Confirmer la sortie' }).click();
    await expect(inscription).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-2.6-1', async ({ page, donnees }) => {
    await seConnecter(page, 'pilote');
    await ouvrir(page, texte(donnees['chemin']), texte(donnees['titreEcran']));
    await expect(page.locator('main')).not.toBeEmpty();
  });

  casOvh(DONNEES, 'OVH-2.7-1', async ({ page, donnees }) => {
    await seConnecter(page, 'pilote');
    await ouvrir(page, '/continuite', 'Continuité des suivis');
    const transfert = page.getByRole('form', { name: 'Préparer un transfert de charge' });
    const demain = new Date(Date.now() + 86_400_000).toISOString().slice(0, 10);
    await transfert.getByLabel('Intervenant qui part').selectOption(texte(donnees['part']));
    await transfert.getByLabel('Intervenant qui reçoit').selectOption(texte(donnees['part']));
    await transfert.getByLabel('À compter du').fill(demain);
    await transfert.getByLabel('Motif', { exact: true }).selectOption({ label: texte(donnees['motif']) });
    await transfert.getByRole('button', { name: "Voir l'aperçu" }).click();
    await expect(page.getByRole('alert').or(messages(page).locator('strong')).first()).toBeVisible();
    await transfert.getByLabel('Intervenant qui reçoit').selectOption(texte(donnees['recoit']));
    await transfert.getByRole('button', { name: "Voir l'aperçu" }).click();
    await expect(page.getByRole('region', { name: 'Transférer une charge' })).toContainText(/Aperçu|aperçu/);
  });
});
