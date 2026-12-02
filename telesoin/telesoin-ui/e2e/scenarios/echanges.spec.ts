import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/echanges.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { simulerLesEchanges } from '../librairie/echanges-simules';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-581 (addenda 1 Q35; Devis 10.1, 8.4 et 8.6; ADR-0182; maquette E16) : les échanges sécurisés entre intervenants
 * et avec les partenaires — colonne des discussions par nature, recherche, fil ouvert dans l'adresse, réponses privées,
 * réactions écrites, modification et suppression à leur place, pièces passées à l'antivirus, gestion d'un groupe
 * transverse, portée du partenaire, appels entrants, un volet à la fois sous 1024 px. Cas : `echanges.cas.md`;
 * données : `donnees/echanges.json`, servies par `librairie/echanges-simules.ts`.
 */
const { cas: CAS } = DONNEES;
const SAD_EST = DONNEES.discussions.discussions[0];
const COMITE = DONNEES.discussions.discussions[1];

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
}

/** Chaque état, éprouvé aux quatre largeurs : axe-core, débordement, recouvrements, cibles de 44 px. */
async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, etat);
  const { width, height } = page.viewportSize() ?? { width: 1280, height: 800 };
  for (const { nom, largeur, hauteur } of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${etat} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${etat} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${etat} — ${nom}`);
    await verifierLesCibles(page, `${etat} — ${nom}`, 44);
  }
  await page.setViewportSize({ width, height });
}

/** La doublure des échanges est déclarée après la doublure commune, qui sert une colonne vide. */
async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await simulerLesEchanges(page);
  await page.goto(chemin);
}

const colonne = (page: Page) => page.getByRole('region', { name: 'Discussions', exact: true });
const fil = (page: Page, nom: string) => page.getByRole('log', { name: `Messages : ${nom}` });
const messages = (page: Page, nom: string) => fil(page, nom).getByRole('article');
const annonce = (page: Page, texte: string) => page.getByRole('status').filter({ hasText: texte });

test.describe('Colonne des discussions (US-581)', () => {
  test('CE-E1 — les discussions par nature, les non-lus et l’appel écrits', async ({ page }) => {
    const { attendus } = CAS['CE-E1'];
    await ouvrir(page, 'intervenant', CAS['CE-E1'].chemin);
    for (const nature of attendus.nature) {
      await expect(colonne(page).getByRole('heading', { level: 3, name: nature })).toBeVisible();
    }
    const sadEst = colonne(page).getByRole('button', { name: attendus.nomAccessible, exact: true });
    await expect(sadEst).toContainText('2 non lu(s)');
    await expect(colonne(page).getByRole('button', { name: new RegExp(`^${COMITE.nom}`) })).toContainText('Appel en cours');
    await expect(colonne(page).getByRole('button', { name: 'Luc Roy', exact: true })).toBeVisible();
    await expect(page.getByText(attendus.vide)).toBeVisible();
    await verifierLEtat(page, 'Échanges — colonne');
  });

  test('CE-E2 — le nom des discussions se filtre à mesure', async ({ page }) => {
    await ouvrir(page, 'intervenant', CAS['CE-E2'].chemin);
    await page.getByLabel('Rechercher dans vos échanges').fill(CAS['CE-E2'].valeurs.recherche);
    const discussions = colonne(page).getByRole('listitem');
    await expect(discussions).toHaveCount(CAS['CE-E2'].attendus.discussions.length);
    await expect(discussions).toHaveText(CAS['CE-E2'].attendus.discussions.map((nom) => new RegExp(`^${nom}`)));
  });

  test('CE-E3 — la recherche dans les messages mène au fil', async ({ page }) => {
    await ouvrir(page, 'intervenant', CAS['CE-E3'].chemin);
    await page.getByLabel('Rechercher dans vos échanges').fill(CAS['CE-E3'].valeurs.recherche);
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    await expect(colonne(page).getByRole('heading', { name: CAS['CE-E3'].attendus.resultats })).toBeVisible();
    await verifierLEtat(page, 'Échanges — résultats de recherche');
    await colonne(page).getByRole('button', { name: /^Comité des plaies — Paul Côté : Pansement/ }).click();
    await expect(page).toHaveURL(new RegExp(`/echanges/${COMITE.identifiant}$`));
  });
});

test.describe('Fil ouvert (US-581)', () => {
  test('CE-E4 — le fil se lit, annonce son ouverture et éteint la pastille', async ({ page }) => {
    const { attendus } = CAS['CE-E4'];
    await ouvrir(page, 'intervenant', CAS['CE-E4'].chemin);
    await expect(messages(page, SAD_EST.nom)).toHaveCount(3);
    await expect(messages(page, SAD_EST.nom).nth(1)).toContainText(attendus.modifie);
    await expect(messages(page, SAD_EST.nom).nth(2)).toContainText(attendus.prive);
    await expect(annonce(page, attendus.annonce)).toHaveCount(1);
    await expect(colonne(page).getByRole('button', { name: new RegExp(`^${SAD_EST.nom}`) })).not.toContainText('non lu');
    await verifierLEtat(page, 'Échanges — fil ouvert');
  });

  test('CE-E5 — une réponse privée le dit avant et après l’envoi', async ({ page }) => {
    const { valeurs, attendus } = CAS['CE-E5'];
    await ouvrir(page, 'intervenant', CAS['CE-E5'].chemin);
    await messages(page, SAD_EST.nom).first().getByRole('button', { name: 'Répondre en privé' }).click();
    await expect(page.getByText(attendus.contexte)).toBeVisible();
    await verifierLEtat(page, 'Échanges — réponse privée en rédaction');
    await page.getByLabel('Message', { exact: true }).fill(valeurs.message);
    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();
    const envoye = messages(page, SAD_EST.nom).last();
    await expect(envoye).toContainText(valeurs.message);
    await expect(envoye).toContainText('Réponse privée à Luc Roy');
    await expect(annonce(page, attendus.annonce)).toHaveCount(1);
  });

  test('CE-E6 — une réaction à soi s’écrit et se dit pressée', async ({ page }) => {
    await ouvrir(page, 'intervenant', CAS['CE-E6'].chemin);
    const reactions = messages(page, SAD_EST.nom).first().getByRole('group', { name: 'Réactions' });
    await reactions.getByRole('button', { name: 'Merci', exact: true }).click();
    const merci = reactions.getByRole('button', { name: CAS['CE-E6'].attendus.reaction, exact: true });
    await expect(merci).toHaveAttribute('aria-pressed', 'true');
  });

  test('CE-E7 — son message se modifie, puis se supprime à sa place', async ({ page }) => {
    const { valeurs, attendus } = CAS['CE-E7'];
    await ouvrir(page, 'intervenant', CAS['CE-E7'].chemin);
    // Le message à soi : celui qu'on vient d'envoyer.
    await page.getByLabel('Message', { exact: true }).fill(CAS['CE-E5'].valeurs.message);
    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();
    const sien = messages(page, SAD_EST.nom).last();
    await expect(sien).toContainText(CAS['CE-E5'].valeurs.message);

    await sien.getByRole('button', { name: 'Modifier' }).click();
    await sien.getByLabel('Texte du message').fill(valeurs.texte);
    await verifierLEtat(page, 'Échanges — modification en cours');
    await sien.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(sien).toContainText(valeurs.texte);
    await expect(sien).toContainText(attendus.modifie);

    await sien.getByRole('button', { name: 'Supprimer' }).click();
    await expect(sien).toContainText(attendus.supprime);
    await expect(messages(page, SAD_EST.nom)).toHaveCount(4);
  });

  test('CE-E8 — une pièce jointe se télécharge, et l’absence d’analyse se dit', async ({ page }) => {
    const { valeurs, attendus } = CAS['CE-E8'];
    await ouvrir(page, 'intervenant', CAS['CE-E8'].chemin);
    await expect(messages(page, SAD_EST.nom).nth(1)).toContainText(attendus.nonAnalyse);
    await page.locator('#echanges-pieces').setInputFiles({
      name: valeurs.fichier, mimeType: 'application/pdf', buffer: Buffer.alloc(20480, 'a'),
    });
    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();
    const envoye = messages(page, SAD_EST.nom).last();
    await expect(envoye.getByRole('button', { name: new RegExp(`^${attendus.piece} \\(\\d+ Kio\\)$`) })).toBeVisible();
    await expect(envoye).not.toContainText(attendus.nonAnalyse);
    await verifierLEtat(page, 'Échanges — pièce envoyée');
  });
});

test.describe('Groupe transverse et partenaire (US-581)', () => {
  test('CE-E9 — le modérateur invite le compte d’un partenaire, dans le flux du fil', async ({ page }) => {
    const { valeurs, attendus } = CAS['CE-E9'];
    await ouvrir(page, 'pilote', CAS['CE-E9'].chemin);
    const gerer = page.getByRole('button', { name: 'Gérer le groupe', exact: true });
    await gerer.click();
    await expect(gerer).toHaveAttribute('aria-expanded', 'true');
    const panneau = page.getByRole('region', { name: 'Gérer le groupe' });
    await panneau.getByLabel('Personne à inviter').selectOption(valeurs.personne);
    await expect(panneau.getByText(attendus.aide)).toBeVisible();
    await verifierLEtat(page, 'Échanges — gestion du groupe');
    await panneau.getByRole('button', { name: 'Inviter', exact: true }).click();
    await expect(annonce(page, attendus.annonce)).toHaveCount(1);
    await expect(panneau.getByRole('listitem').filter({ hasText: 'Julie Cyr' })).toContainText('Partenaire : EÉSAD de la Côte');
  });

  test('CE-E10 — le partenaire n’entre que dans les groupes où il est invité', async ({ page }) => {
    const { valeurs, attendus } = CAS['CE-E10'];
    await ouvrir(page, 'partenaire', CAS['CE-E10'].chemin);
    await page.getByRole('link', { name: valeurs.lien }).click();
    await expect(page).toHaveURL(/\/echanges$/);
    await expect(colonne(page).getByRole('listitem')).toHaveText(attendus.discussions.map((nom) => new RegExp(`^${nom}`)));
    for (const absent of attendus.absents) {
      await expect(page.getByRole('button', { name: absent })).toHaveCount(0);
    }
    await verifierLEtat(page, 'Échanges — partenaire');
  });
});

test.describe('Appels et téléphone (US-581)', () => {
  test('CE-E11 — un appel qui sonne se dit en tête, et se rejoint ou se laisse sonner dans le fil', async ({ page }) => {
    const { attendus } = CAS['CE-E11'];
    await ouvrir(page, 'intervenant', CAS['CE-E11'].chemin);
    const entrants = page.getByRole('region', { name: 'Appels entrants' });
    await verifierLEtat(page, 'Échanges — appel entrant');
    await entrants.getByRole('button', { name: attendus.entrant }).click();
    await expect(page).toHaveURL(new RegExp(`/echanges/${COMITE.identifiant}$`));
    await expect(page.getByRole('button', { name: attendus.rejoindre })).toBeVisible();
    await expect(page.getByRole('button', { name: attendus.ignorer })).toBeVisible();
    await expect(entrants).toHaveCount(0);
    await verifierLEtat(page, 'Échanges — appel dans le fil');
  });

  test('CE-E12 — sous 1024 px, un volet à la fois', async ({ page }) => {
    const { largeur, attendus } = CAS['CE-E12'];
    await page.setViewportSize({ width: largeur, height: 844 });
    await ouvrir(page, 'intervenant', CAS['CE-E12'].chemin);
    await expect(fil(page, SAD_EST.nom)).toBeVisible();
    await expect(colonne(page)).toBeHidden();
    await verifierLEtat(page, 'Échanges — fil seul');

    await page.getByRole('button', { name: attendus.retour }).click();
    await expect(page).toHaveURL(/\/echanges$/);
    await expect(colonne(page)).toBeVisible();
    await expect(page.getByText('Choisissez une discussion')).toBeHidden();
    await verifierLEtat(page, 'Échanges — colonne seule');
  });
});
