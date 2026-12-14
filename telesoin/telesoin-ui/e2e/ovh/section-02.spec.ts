import { Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-02.json' with { type: 'json' };
import { DemandeACreer, autreGeste, confirmer, messages, ouvrirLaDemande, recevoirUneDemande } from './librairie/demandes-ovh';
import { DonneesDuCas, casOvh, ouvrir, seConnecter, suffixe, trouverDansLesPages } from './librairie/ovh';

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
  // Signalé le 2026-12-14 : une lecture facultative refusée (répertoire, équipes) annonçait « Opération refusée ».
  await expect(page.getByText('Opération refusée')).toHaveCount(0);
}

/** Le bouton d'une catégorie de la file : « Urgentes (12) ». */
const categorie = (page: Page, nom: string) => page.getByRole('list', { name: 'Catégories de la file' })
  .getByRole('button', { name: new RegExp(`^${nom} \\(\\d+\\)$`) });

async function compteur(page: Page, categorie: string): Promise<number> {
  const bouton = page.getByRole('list', { name: 'Catégories de la file' }).getByRole('button', { name: new RegExp(`^${categorie} \\(\\d+\\)$`) });
  const nom = (await bouton.textContent()) ?? '';
  return Number(/\((\d+)\)/.exec(nom)?.[1] ?? Number.NaN);
}

test.describe('Section 2 — demandes de services (OVH)', () => {
  casOvh(DONNEES, 'OVH-2.1-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    const demande = demandeDuCas(donnees);
    await dire('ouvrir');
    await page.goto('/demandes', { waitUntil: 'domcontentloaded' });
    await page.getByRole('button', { name: 'Recevoir une demande' }).click();
    await dire('usager');
    await page.getByLabel("Nom de l'usager").fill(demande.usager);
    await page.getByRole('button', { name: "Chercher l'usager" }).click();
    await expect(page.getByLabel('Usager', { exact: true })).not.toHaveValue('');
    await dire('service');
    await page.getByLabel('Service demandé').selectOption({ label: demande.service });
    await page.getByLabel('Provenance').selectOption({ label: demande.provenance });
    await dire('priorite');
    await page.getByLabel('Priorité', { exact: true }).selectOption({ label: demande.priorite });
    await page.getByLabel('Équipe qui la prend').selectOption({ label: demande.equipe });
    await dire('objet');
    await page.getByLabel('Objet de la demande').fill(suffixe(demande.objet));
    await dire('manquants');
    await page.getByLabel('Éléments manquants (facultatif)').fill(texte(demande.elementsManquants));
    const creation = page.waitForResponse(
      (reponse) => reponse.request().method() === 'POST' && new URL(reponse.url()).pathname === '/api/demandes',
    );
    await page.getByRole('button', { name: 'Enregistrer la demande' }).click();
    const reponse = await creation;
    expect(reponse.status(), 'la demande est reçue').toBe(201);
    const { identifiant } = (await reponse.json()) as { identifiant: string };
    await expect(messages(page)).toContainText(texte(donnees['message']));
    await dire('fiche');
    await ouvrirLaDemande(page, identifiant);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(`Demande — ${DONNEES.demande.nomUsager}`);
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(texte(donnees['priorite']));
    const fiche = page.getByRole('region', { name: 'La demande', exact: true });
    await expect(fiche).toContainText(texte(donnees['elementsManquants']));
    await expect(fiche).toContainText(DONNEES.demande.provenance);
  });

  casOvh(DONNEES, 'OVH-2.1-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrir(page, '/demandes', 'Demandes de services');
    const categories = donnees['categories'] as readonly string[];
    // Les compteurs affichent « (0) » tant que la file n'est pas chargée : la lecture de départ attend le réseau.
    await page.waitForLoadState('networkidle');
    const avant = new Map<string, number>();
    for (const categorie of categories) avant.set(categorie, await compteur(page, categorie));
    await dire('recevoir');
    const identifiant = await recevoirUneDemande(page, demandeDuCas(donnees));
    await dire('compteurs');
    await ouvrir(page, '/demandes', 'Demandes de services');
    for (const categorie of categories) {
      await expect.poll(() => compteur(page, categorie), `${categorie} augmente d'une unité`).toBe(avant.get(categorie)! + 1);
    }
    await dire('urgentes');
    await page.getByRole('list', { name: 'Catégories de la file' }).getByRole('button', { name: /^Urgentes/ }).click();
    await expect(page.getByRole('table', { name: /^Demandes — / })).toBeVisible();
    const lien = page.getByRole('table', { name: /^Demandes — / }).locator(`a[href$="/demandes/${identifiant}"]`);
    await trouverDansLesPages(page.locator('main'), lien);
    await dire('service');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.demande.service });
    await trouverDansLesPages(page.locator('main'), lien);
    await dire('incompletes');
    await categorie(page, 'Incomplètes').click();
    await expect(categorie(page, 'Incomplètes')).toHaveAttribute('aria-pressed', 'true');
    await trouverDansLesPages(page.locator('main'), lien);
    for (const autre of donnees['autresCategories'] as readonly string[]) {
      await expect(categorie(page, autre)).toBeVisible();
    }
    const [assignees, enAttente, echues] = donnees['autresCategories'] as readonly string[];
    await dire('assignees');
    await categorie(page, assignees!).click();
    await expect(categorie(page, assignees!)).toHaveAttribute('aria-pressed', 'true');
    await dire('attente');
    await categorie(page, enAttente!).click();
    await expect(categorie(page, enAttente!)).toHaveAttribute('aria-pressed', 'true');
    await dire('echues');
    await categorie(page, echues!).click();
    await expect(categorie(page, echues!)).toHaveAttribute('aria-pressed', 'true');
  });

  casOvh(DONNEES, 'OVH-2.1-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'usagere');
    await dire('accueil');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await dire('tenter');
    await page.goto(texte(donnees['chemin']), { waitUntil: 'domcontentloaded' });
    await dire('refus');
    await expect(page).not.toHaveURL(/\/demandes$/);
    await expect(page.getByRole('heading', { level: 1, name: 'Demandes de services' })).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-2.2-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('changer');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Changer la priorité' }).click();
    const panneau = page.getByRole('region', { name: 'Changer la priorité' });
    await panneau.getByLabel('Nouvelle priorité').selectOption({ label: texte(donnees['nouvellePriorite']) });
    await dire('sansMotif');
    await confirmer(page);
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dire('motif');
    await panneau.getByLabel('Motif').fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(messages(page)).toContainText('Priorité changée.');
    await dire('resultat');
    await expect(page.getByRole('region', { name: 'La demande', exact: true })).toContainText(texte(donnees['nouvellePriorite']));
    await expect(historique(page)).toContainText(texte(donnees['motif']));
    await historique(page).scrollIntoViewIfNeeded();

    const assigner = page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Assigner', exact: true });
    await dire('assigner');
    await assigner.click();
    await page.getByLabel('Intervenant de l\'équipe').selectOption(texte(donnees['porteur']));
    await confirmer(page);
    await expect(messages(page)).toContainText('Assignation enregistrée.');
    await expect(page.getByText(`Assignée à ${texte(donnees['porteur'])}`).first()).toBeVisible();
    await dire('reassigner');
    await assigner.click();
    await page.getByLabel('Intervenant de l\'équipe').selectOption(texte(donnees['collegue']));
    await dire('sansMotifReassignation');
    await confirmer(page);
    await expect(messages(page).getByText(texte(donnees['refusReassignation'])).first()).toBeVisible();
    await dire('motifReassignation');
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motifReassignation']));
    await confirmer(page);
    await expect(page.getByText(`Assignée à ${texte(donnees['collegue'])}`).first()).toBeVisible();
    await expect(historique(page)).toContainText(texte(donnees['motifReassignation']));
  });

  casOvh(DONNEES, 'OVH-2.2-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('prendre');
    await prendreEnCharge(page);
    await dire('suspendre');
    await autreGeste(page, 'Suspendre');
    await dire('sansMotif');
    await confirmer(page);
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dire('motif');
    await page.getByLabel('Motif (obligatoire)').fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motif']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Suspendue/);
    await dire('reprendre');
    await autreGeste(page, 'Reprendre');
    await confirmer(page);
    await expect(historique(page)).toContainText('Reprendre');
  });

  casOvh(DONNEES, 'OVH-2.2-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('prendre');
    await prendreEnCharge(page);
    await dire('fermer');
    await autreGeste(page, /^Fermer/);
    await dire('sansMotif');
    await confirmer(page);
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dire('motif');
    await page.getByLabel('Motif (obligatoire)').fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motif']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Fermée/);
    await dire('rouvrir');
    await autreGeste(page, 'Rouvrir');
    const motif = page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/);
    await motif.fill(texte(donnees['motifReouverture']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motifReouverture']));
    await dire('historique');
    const voirTout = page.getByRole('button', { name: /^Voir tout l'historique/ });
    if (await voirTout.isVisible()) await voirTout.click();
    await expect(historique(page)).toContainText('Fermer');
    await expect(historique(page)).toContainText('inf.tremblay');
    await historique(page).scrollIntoViewIfNeeded();
  });

  casOvh(DONNEES, 'OVH-2.2-4', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('refuser');
    await autreGeste(page, 'Refuser');
    await dire('motif');
    await page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/).fill(texte(donnees['motif']));
    await confirmer(page);
    await expect(historique(page)).toContainText(texte(donnees['motif']));
    await expect(page.getByRole('list', { name: 'Situation de la demande' })).toContainText(/Refusée/);
    await dire('rouvrir');
    await autreGeste(page, 'Rouvrir');
    await page.getByLabel(/^Motif \((obligatoire|facultatif)\)$/).fill(texte(donnees['motifReouverture']));
    await confirmer(page);
    await dire('historique');
    await expect(historique(page)).toContainText(texte(donnees['motifReouverture']));
    await historique(page).scrollIntoViewIfNeeded();
  });

  casOvh(DONNEES, 'OVH-2.3-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('assigner');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Assigner', exact: true }).click();
    await page.getByLabel('Intervenant de l\'équipe').selectOption(texte(donnees['porteur']));
    await confirmer(page);
    await expect(messages(page)).toContainText('Assignation enregistrée.');
    await dire('prendre');
    await prendreEnCharge(page);
    await dire('declarer');
    await autreGeste(page, 'Première intervention');
    const champ = page.getByLabel('Date et heure de la première intervention');
    if ((await champ.inputValue()) === '') {
      const maintenant = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
      await champ.fill(maintenant);
    }
    await dire('confirmer');
    await confirmer(page);
    await expect(messages(page)).toContainText(texte(donnees['message']));
    const jalons = page.getByRole('table', { name: 'Jalons et délais' });
    await dire('jalons');
    await jalons.scrollIntoViewIfNeeded();
    await expect(jalons.getByRole('row', { name: /^Première assignation/ })).not.toContainText('Aucune');
    await expect(jalons.getByRole('row', { name: /^Première intervention/ })).not.toContainText('Aucune');
    await expect(jalons.getByRole('row', { name: /^Prise en charge/ })).not.toContainText('Aucune');
    await expect(jalons.getByRole('row', { name: /^Réception/ })).toContainText(/min|h|j/);
  });

  casOvh(DONNEES, 'OVH-2.3-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, '/rapports', 'Rapports');
    await dire('periode');
    await page.getByRole('group', { name: 'Période du rapport' }).getByRole('button', { name: texte(donnees['periode']) }).click();
    await dire('rapport');
    await page.getByRole('region', { name: 'Rapports offerts' }).getByRole('button', { name: new RegExp(`^${texte(donnees['rapport'])}`) }).click();
    await dire('tableau');
    await expect(page.getByRole('heading', { name: texte(donnees['rapport']) }).first()).toBeVisible();
    await expect(page.getByRole('table').first()).toBeVisible();
    await page.getByRole('table').first().scrollIntoViewIfNeeded();
  });

  casOvh(DONNEES, 'OVH-2.4-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('orienter');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire, ou partenaire du réseau').selectOption({ label: DONNEES.demande.autreEquipe });
    await dire('motif');
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    const orientations = page.getByRole('region', { name: 'Orientations' });
    await expect(orientations).toContainText(`vers ${DONNEES.demande.autreEquipe}`);
    await dire('commentaire');
    await orientations.getByLabel('Commentaire', { exact: true }).fill(texte(donnees['commentaire']));
    await orientations.getByRole('button', { name: 'Commenter' }).click();
    await expect(page.getByRole('list', { name: /^Commentaires sur l’orientation/ })).toContainText(texte(donnees['commentaire']));
    await dire('accepter');
    await orientations.getByRole('button', { name: `Accepter l’orientation vers ${DONNEES.demande.autreEquipe}` }).click();
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(orientations).toContainText(`${texte(donnees['acceptee'])} — vers ${DONNEES.demande.autreEquipe}`);
    await dire('confiee');
    await expect(page.getByRole('region', { name: 'La demande', exact: true })).toContainText(DONNEES.demande.autreEquipe);
  });

  casOvh(DONNEES, 'OVH-2.4-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    await dire('orienter');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire, ou partenaire du réseau').selectOption({ label: DONNEES.demande.autreEquipe });
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    const orientations = page.getByRole('region', { name: 'Orientations' });
    await dire('retirer');
    await orientations.getByRole('button', { name: `Retirer l’orientation vers ${DONNEES.demande.autreEquipe}` }).click();
    await dire('sansMotif');
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(messages(page).getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dire('motif');
    await page.getByLabel(/^Motif/).last().fill(texte(donnees['motifRetrait']));
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(orientations).toContainText(/Retirée/);

    await dire('reorienter');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire, ou partenaire du réseau').selectOption({ label: DONNEES.demande.autreEquipe });
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await confirmer(page);
    const refuser = orientations.getByRole('button', { name: `Refuser l’orientation vers ${DONNEES.demande.autreEquipe}` });
    await expect(refuser).toBeVisible();
    await dire('refuser');
    await refuser.click();
    await page.getByLabel(/^Motif/).last().fill(texte(donnees['motifRefus']));
    await page.getByRole('button', { name: 'Confirmer la réponse' }).click();
    await expect(orientations).toContainText(`${texte(donnees['refusee'])} — vers ${DONNEES.demande.autreEquipe}`);
  });

  casOvh(DONNEES, 'OVH-2.5-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('recevoir');
    await nouvelleDemandeOuverte(page, donnees);
    const inscrire = page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: "Inscrire en liste d'attente" });
    await dire('inscrire');
    await inscrire.click();
    await expect(messages(page)).toContainText(texte(donnees['message']));
    await dire('encore');
    await inscrire.click();
    await expect(messages(page).getByText(texte(donnees['refus'])).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-2.5-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('recevoir');
    const identifiant = await nouvelleDemandeOuverte(page, donnees);
    await dire('inscrire');
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: "Inscrire en liste d'attente" }).click();
    await expect(messages(page)).toContainText('Demande inscrite en liste d’attente.');
    await dire('liste');
    await ouvrir(page, '/demandes/listes-d-attente', 'Demandes de services');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.demande.service });
    const liste = page.getByRole('list', { name: 'Inscriptions en attente' });
    // Les inscriptions d'autres exécutions portent le même nom d'usager : la demande du cas se reconnaît à son lien.
    const inscription = liste.getByRole('listitem').filter({ has: page.locator(`a[href$="/demandes/${identifiant}"]`) });
    await trouverDansLesPages(page.locator('main'), inscription);
    await dire('priorite');
    await inscription.getByRole('button', { name: /^Changer la priorité de / }).click();
    await page.getByLabel('Nouvelle priorité').selectOption({ label: texte(donnees['nouvellePriorite']) });
    await dire('sansMotif');
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    await expect(messages(page).getByText(/exige un motif/).first()).toBeVisible();
    await dire('motif');
    await page.getByLabel('Motif', { exact: true }).fill(texte(donnees['motif']));
    await page.getByRole('button', { name: 'Enregistrer la priorité' }).click();
    // La liste se relit, rangée par priorité, et l'inscription peut changer de page : on la rouvre depuis la première.
    await expect(messages(page).getByText(/^Priorité de .* changée\.$/).first()).toBeVisible();
    await dire('historique');
    await ouvrir(page, '/demandes/listes-d-attente', 'Demandes de services');
    await page.getByLabel('Service', { exact: true }).selectOption({ label: DONNEES.demande.service });
    await trouverDansLesPages(page.locator('main'), inscription);
    await inscription.getByRole('button', { name: /^Historique des priorités de / }).click();
    await expect(page.getByRole('list', { name: /^Historique des priorités de / }).last()).toContainText(texte(donnees['motif']));
    await dire('sortir');
    await inscription.getByRole('button', { name: /^Sortir .* de la liste$/ }).click();
    await page.getByLabel('Motif de la sortie').fill(texte(donnees['motifSortie']));
    await page.getByRole('button', { name: 'Confirmer la sortie' }).click();
    await expect(inscription).toHaveCount(0);
  });

  casOvh(DONNEES, 'OVH-2.6-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, texte(donnees['chemin']), texte(donnees['titreEcran']));
    await dire('periode');
    const periode = page.getByLabel('Derniers jours');
    await periode.selectOption({ index: (await periode.locator('option').count()) - 1 });
    await page.getByRole('button', { name: 'Actualiser', exact: true }).click();
    await dire('etat');
    await expect(page.locator('main')).not.toBeEmpty();
    await dire('reel');
    await page.locator('main').evaluate((principal) => principal.scrollIntoView({ block: 'end', behavior: 'smooth' }));
  });

  casOvh(DONNEES, 'OVH-2.7-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, '/continuite', 'Continuité des suivis');
    const transfert = page.getByRole('form', { name: 'Préparer un transfert de charge' });
    const demain = new Date(Date.now() + 86_400_000).toISOString().slice(0, 10);
    await dire('part');
    await transfert.getByLabel('Intervenant qui part').fill(texte(donnees['part']));
    await dire('meme');
    await transfert.getByLabel('Intervenant qui reçoit').fill(texte(donnees['part']));
    await transfert.getByLabel('À compter du').fill(demain);
    await transfert.getByLabel('Motif', { exact: true }).selectOption({ label: texte(donnees['motif']) });
    await dire('refus');
    await transfert.getByRole('button', { name: "Voir l'aperçu" }).click();
    await expect(page.getByRole('alert').or(messages(page).locator('strong')).first()).toBeVisible();
    await dire('recoit');
    await transfert.getByLabel('Intervenant qui reçoit').fill(texte(donnees['recoit']));
    await dire('apercu');
    await transfert.getByRole('button', { name: "Voir l'aperçu" }).click();
    await expect(page.getByRole('region', { name: 'Transférer une charge' })).toContainText(/Aperçu|aperçu/);
  });
});
