import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/regles-des-types-de-partenaires.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { restreindreLePortail } from '../librairie/partenaires-simules';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-535 — Devis 8.3 (ADR-0141) : l'administration règle, par type de prestataire, les fonctions du portail, les
 * renseignements et catégories de pièces vus, la durée d'un mandat, les plages d'accès, les comptes et l'approbation
 * des services déclarés, puis publie une version motivée; le portail n'offre que ce que le type ouvre. Le second facteur
 * se lit sans se décocher : il est obligatoire pour tout compte de partenaire (US-624, ADR-0234).
 * Cas : `regles-des-types-de-partenaires.cas.md`.
 */

const RI = donnees.types[1]!.type;

async function ouvrir(page: Page): Promise<void> {
  await seConnecter(page, 'administration');
  await simulerLApi(page);
  await page.goto('/regles-des-types-de-partenaires');
  await expect(page.getByRole('heading', { name: 'Règles par type de prestataire', level: 1 })).toBeVisible();
  await expect(page.getByRole('heading', { name: /^Règles de Entreprise/, level: 2 })).toBeVisible();
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant de cliquer ou de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Règles par type de prestataire (critère 8.3, US-535)', () => {
  test('CE-E1 à CE-E3 — lit les règles en vigueur, règle un type fermé et publie sa première version', async ({ page }) => {
    test.slow();
    await ouvrir(page);
    await expect(page.getByText('Un type que vous n’avez pas réglé n’ouvre rien')).toBeVisible();
    await expect(page.getByText(/Version 1 en vigueur, publiée par plateforme/)).toBeVisible();
    await expect(page.getByRole('checkbox', { name: 'Confirmer les visites planifiées' })).toBeChecked();
    await expect(page.getByRole('button', { name: 'Publier la version 2' })).toBeVisible();
    await verifierLEtat(page, 'Règles par type — type réglé');

    await page.getByLabel('Type de prestataire').selectOption(RI.identifiant);
    await expect(page.getByText('Ce type n’a jamais été réglé')).toBeVisible();
    await expect(page.getByText('Aucune plage : le portail n’est ouvert à aucune heure.')).toBeVisible();
    await expect(page.getByRole('checkbox', { name: 'Écrire à l’établissement sur un mandat' })).not.toBeChecked();
    await verifierLEtat(page, 'Règles par type — type non réglé');

    const fonctions = page.getByRole('group', { name: 'Fonctions du portail ouvertes' });
    await fonctions.getByRole('checkbox', { name: /Recevoir des orientations/ }).check();
    await fonctions.getByRole('checkbox', { name: 'Écrire à l’établissement sur un mandat' }).check();
    await page.getByRole('group', { name: /Renseignements du dossier/ }).getByRole('checkbox', { name: 'Nom de l’usager' }).check();
    await page.getByRole('group', { name: 'Catégories de pièces que l’équipe peut lui ouvrir' })
      .getByRole('checkbox', { name: 'Rapport de visite' }).check();
    await page.getByRole('checkbox', { name: 'Aucune durée maximale' }).uncheck();
    await page.getByLabel('Durée maximale d’un mandat (jours)').fill(donnees.publicationDeLaRi.duree);
    await page.getByLabel('Nombre maximal de comptes par partenaire').fill(donnees.publicationDeLaRi.comptes);
    const facteur = page.getByRole('group', { name: 'Second facteur exigé de chaque compte' });
    await expect(facteur).toContainText('Application d’authentification (code à six chiffres)');
    await expect(facteur).toContainText('il ne s’écarte pas');
    await expect(facteur.getByRole('checkbox')).toHaveCount(0);
    await expect(page.getByRole('checkbox', { name: /second facteur/i })).toHaveCount(0);
    await page.getByRole('button', { name: 'Ajouter une plage' }).click();
    await expect(page.getByRole('group', { name: 'Plage 1' })).toBeVisible();
    await page.getByLabel('Motif du changement').fill(donnees.publicationDeLaRi.motif);
    await verifierLEtat(page, 'Règles par type — saisie d’un type');

    const publication = page.waitForRequest((requete) => requete.method() === 'POST'
      && requete.url().includes(`/regles-des-types-de-partenaires/${RI.identifiant}/versions`));
    await page.getByRole('button', { name: 'Publier la version 1' }).click();
    expect((await publication).postDataJSON()).toEqual({
      fonctions: ['ORIENTATIONS', 'MESSAGES'],
      renseignements: ['NOM_DE_L_USAGER'],
      piecesVisibles: [donnees.categoriesDePieces[1]!.identifiant],
      piecesDeposables: [],
      dureeMaximaleDuMandat: 180,
      secondFacteur: donnees.secondsFacteurs[0],
      plages: [{ jours: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'], debut: '00:00', fin: '23:59' }],
      comptesMaximum: 2,
      approbationDesServicesDeclares: true,
      motif: donnees.publicationDeLaRi.motif,
    });
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('Règles publiées');
    await expect(page.getByLabel('Type de prestataire')).toContainText('Ressource intermédiaire (RI) — version 1');
    await expect(page.getByRole('button', { name: 'Publier la version 2' })).toBeVisible();
    await fermerLesMessages(page);
    await page.getByRole('button', { name: /Voir les versions publiées de Ressource/ }).click();
    const historique = page.getByRole('region', { name: 'Versions publiées' });
    await expect(historique).toContainText(donnees.publicationDeLaRi.motif);
    await expect(historique).toContainText('Ouvre : Recevoir des orientations, les accepter, les refuser et les commenter, Écrire à l’établissement sur un mandat');
    await verifierLEtat(page, 'Règles par type — version publiée et historique');
  });

  test('CE-E4 et CE-E5 — sans motif, ou sans rien changer, rien n’est publié et le refus se lit', async ({ page }) => {
    await ouvrir(page);
    await page.getByLabel('Type de prestataire').selectOption(RI.identifiant);
    await page.getByRole('button', { name: 'Publier la version 1' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('motif du changement est obligatoire');
    await expect(page.getByText('Ce type n’a jamais été réglé')).toBeVisible();
    await verifierLEtat(page, 'Règles par type — refus du motif');

    await page.getByLabel('Type de prestataire').selectOption(donnees.types[0]!.type.identifiant);
    await page.getByLabel('Motif du changement').fill('Encore');
    await page.getByRole('button', { name: 'Publier la version 2' }).click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('aucune version n’est publiée');
  });

  test('CE-E6 — le portail d’un partenaire n’offre que les fonctions que son type ouvre', async ({ page }) => {
    await seConnecter(page, 'partenaire');
    await simulerLApi(page);
    restreindreLePortail(page, donnees.portailRestreint);
    await page.goto('/portail-partenaire');
    await expect(page.getByRole('heading', { name: 'Demandes orientées' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Écrire', exact: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /^Signaler/ })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: /Visites à confirmer/ })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: /Disponibilités/ })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: /Documents partagés/ })).toHaveCount(0);
    await verifierLEtat(page, 'Portail partenaire — type qui n’ouvre que les orientations');
  });
});
